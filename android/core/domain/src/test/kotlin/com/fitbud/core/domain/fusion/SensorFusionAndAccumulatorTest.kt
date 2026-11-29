package com.fitbud.core.domain.fusion

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricFreshness
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.PauseReason
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.SessionState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SensorFusionAndAccumulatorTest {
    private val sessionId = SessionId("session-1")
    private val pixelWatchId = DeviceId("pixel-watch")
    private val proformId = DeviceId("proform-sport-rl")

    private fun msToNanos(ms: Long): Long = ms * 1_000_000L

    private fun sample(
        deviceId: DeviceId,
        category: DeviceCategory,
        type: MetricType,
        value: Double,
        timeMs: Long,
    ): MetricSample =
        MetricSample(
            sampleId = SampleId("${deviceId.value}-$type-$timeMs"),
            sessionId = sessionId,
            sourceDeviceId = deviceId,
            sourceCategory = category,
            metricType = type,
            numericValue = value,
            timestamp = SampleTimestamp(monotonicNanos = msToNanos(timeMs), wallClockUtcEpochMillis = timeMs),
        )

    private fun ingestWatchHr(
        engine: SensorFusionEngine,
        bpm: Double,
        timeMs: Long,
    ) {
        engine.ingestSample(
            sample(pixelWatchId, DeviceCategory.WEARABLE_SMARTWATCH, MetricType.HEART_RATE, bpm, timeMs),
            SessionState.Active,
            msToNanos(timeMs),
        )
    }

    private fun ingestRowerHr(
        engine: SensorFusionEngine,
        bpm: Double,
        timeMs: Long,
    ) {
        engine.ingestSample(
            sample(proformId, DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.HEART_RATE, bpm, timeMs),
            SessionState.Active,
            msToNanos(timeMs),
        )
    }

    @Test
    fun `case A executes deterministic failover and failback between Pixel Watch and ProForm`() {
        val engine = SensorFusionEngine()
        engine.updateConnectionState(pixelWatchId, DeviceConnectionState.Connected)
        engine.updateConnectionState(proformId, DeviceConnectionState.Connected)

        ingestWatchHr(engine, 142.0, 1_000L)
        ingestRowerHr(engine, 139.0, 1_000L)
        var hr = engine.resolveMetric(MetricType.HEART_RATE, msToNanos(1_000L))
        assertEquals(pixelWatchId, hr?.activeSourceId)
        assertEquals(142.0, hr?.value)

        ingestRowerHr(engine, 145.0, 4_000L)
        hr = engine.resolveMetric(MetricType.HEART_RATE, msToNanos(4_000L))
        assertEquals(pixelWatchId, hr?.activeSourceId)
        assertEquals(MetricFreshness.FRESH, hr?.freshness)

        ingestRowerHr(engine, 148.0, 6_500L)
        hr = engine.resolveMetric(MetricType.HEART_RATE, msToNanos(6_500L))
        assertEquals(proformId, hr?.activeSourceId)
        assertEquals(148.0, hr?.value)

        ingestWatchHr(engine, 151.0, 12_000L)
        hr = engine.resolveMetric(MetricType.HEART_RATE, msToNanos(12_000L))
        assertEquals(pixelWatchId, hr?.activeSourceId)
        assertEquals(151.0, hr?.value)
    }

    @Test
    fun `case B monotonic accumulator detects BLE counter reset and preserves session total`() {
        val accumulator = MonotonicCounterAccumulator(MetricType.DISTANCE)

        val r1 = accumulator.recordSample(proformId, 0.0, SessionState.Active, SampleTimestamp(0L, 0L))
        assertEquals(0.0, r1.sessionTotal)
        assertNull(r1.resetEvent)

        val r2 =
            accumulator.recordSample(
                proformId,
                450.0,
                SessionState.Active,
                SampleTimestamp(msToNanos(30_000L), 30_000L),
            )
        assertEquals(450.0, r2.sessionTotal)
        assertNull(r2.resetEvent)

        val r3 =
            accumulator.recordSample(
                proformId,
                0.0,
                SessionState.Active,
                SampleTimestamp(msToNanos(38_000L), 38_000L),
            )
        assertEquals(450.0, r3.sessionTotal)
        assertNotNull(r3.resetEvent)
        assertEquals(450.0, r3.resetEvent?.previousRawValue)
        assertEquals(0.0, r3.resetEvent?.newRawValue)

        val r4 =
            accumulator.recordSample(
                proformId,
                150.0,
                SessionState.Active,
                SampleTimestamp(msToNanos(48_000L), 48_000L),
            )
        assertEquals(600.0, r4.sessionTotal)
        assertNull(r4.resetEvent)
    }

    @Test
    fun `case C monotonic accumulator ignores flywheel drift during manual pause`() {
        val accumulator = MonotonicCounterAccumulator(MetricType.DISTANCE)

        accumulator.recordSample(proformId, 0.0, SessionState.Active, SampleTimestamp(0L, 0L))
        val activeBeforePause =
            accumulator.recordSample(
                proformId,
                500.0,
                SessionState.Active,
                SampleTimestamp(msToNanos(60_000L), 60_000L),
            )
        assertEquals(500.0, activeBeforePause.sessionTotal)

        val duringPause =
            accumulator.recordSample(
                proformId,
                520.0,
                SessionState.Paused(PauseReason.MANUAL),
                SampleTimestamp(msToNanos(65_000L), 65_000L),
            )
        assertEquals(500.0, duringPause.sessionTotal)

        val afterResume =
            accumulator.recordSample(
                proformId,
                550.0,
                SessionState.Active,
                SampleTimestamp(msToNanos(125_000L), 125_000L),
            )
        assertEquals(530.0, afterResume.sessionTotal)
    }

    @Test
    fun `CA-FUS-02 calories priority favors machine when wearable lacks fresh heart rate`() {
        val engine = SensorFusionEngine()
        engine.updateConnectionState(pixelWatchId, DeviceConnectionState.Connected)
        engine.updateConnectionState(proformId, DeviceConnectionState.Connected)

        engine.ingestSample(
            sample(pixelWatchId, DeviceCategory.WEARABLE_SMARTWATCH, MetricType.ENERGY_KCAL, 50.0, 1_000L),
            SessionState.Active,
            msToNanos(1_000L),
        )
        engine.ingestSample(
            sample(proformId, DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.ENERGY_KCAL, 40.0, 1_000L),
            SessionState.Active,
            msToNanos(1_000L),
        )

        var resolvedCalories = engine.resolveMetric(MetricType.ENERGY_KCAL, msToNanos(1_000L))
        assertEquals(proformId, resolvedCalories?.activeSourceId)

        ingestWatchHr(engine, 140.0, 2_000L)
        resolvedCalories = engine.resolveMetric(MetricType.ENERGY_KCAL, msToNanos(2_000L))
        assertEquals(pixelWatchId, resolvedCalories?.activeSourceId)

        val invalidResult =
            engine.ingestSample(
                sample(proformId, DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.POWER, -10.0, 2_500L),
                SessionState.Active,
                msToNanos(2_500L),
            )
        assertNotNull(invalidResult.discarded)
    }
}
