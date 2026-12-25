package com.fitbud.core.domain.rowing

import com.fitbud.core.domain.fusion.SensorFusionEngine
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.SessionState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Wave2GhostFtpBuilderTest {
    @Test
    fun `ghost pacer evaluates ahead and behind target pace vectors`() {
        val ahead =
            GhostPacerEngine.evaluate(
                config = GhostPacerConfig(GhostPacerMode.TARGET_PACE_500M, targetPaceSecPer500m = 120.0),
                elapsedSeconds = 120.0,
                athleteDistanceMeters = 600.0,
            )
        assertNotNull(ahead)
        assertEquals(500.0, ahead!!.ghostDistanceMeters, 1e-6)
        assertEquals(100.0, ahead.deltaMeters, 1e-6)
        assertTrue(ahead.isAhead)

        val behind =
            GhostPacerEngine.evaluate(
                config = GhostPacerConfig(GhostPacerMode.TARGET_PACE_500M, targetPaceSecPer500m = 100.0),
                elapsedSeconds = 60.0,
                athleteDistanceMeters = 285.0,
            )
        assertNotNull(behind)
        assertEquals(300.0, behind!!.ghostDistanceMeters, 1e-6)
        assertEquals(-15.0, behind.deltaMeters, 1e-6)
        assertFalse(behind.isAhead)

        assertNull(
            GhostPacerEngine.evaluate(GhostPacerConfig(GhostPacerMode.OFF), 60.0, 200.0),
        )
    }

    @Test
    fun `ghost pacer interpolates personal best reference curve`() {
        val curve =
            listOf(
                GhostReferencePoint(0.0, 0.0),
                GhostReferencePoint(60.0, 240.0),
                GhostReferencePoint(120.0, 500.0),
            )
        val result =
            GhostPacerEngine.evaluate(
                config = GhostPacerConfig(GhostPacerMode.PERSONAL_BEST),
                elapsedSeconds = 90.0,
                athleteDistanceMeters = 380.0,
                referenceCurve = curve,
            )
        assertNotNull(result)
        assertEquals(370.0, result!!.ghostDistanceMeters, 1e-6)
        assertEquals(10.0, result.deltaMeters, 1e-6)
        assertTrue(result.isAhead)
    }

    @Test
    fun `rowing ftp engine classifies P1 through P5 zones for 220W FTP`() {
        val ftp = 220.0
        assertEquals(RowingPowerZone.P1, RowingFtpEngine.zoneForWatts(100.0, ftp))
        assertEquals(RowingPowerZone.P2, RowingFtpEngine.zoneForWatts(145.0, ftp))
        assertEquals(RowingPowerZone.P3, RowingFtpEngine.zoneForWatts(180.0, ftp))
        assertEquals(RowingPowerZone.P4, RowingFtpEngine.zoneForWatts(215.0, ftp))
        assertEquals(RowingPowerZone.P5, RowingFtpEngine.zoneForWatts(250.0, ftp))
        assertEquals(190.0, RowingFtpEngine.estimateFtpFrom2000m(200.0), 1e-6)
        assertEquals(225.0, RowingFtpEngine.estimateFtpFromRamp(300.0), 1e-6)
    }

    @Test
    fun `course builder validator accepts contiguous course and rejects gap`() {
        val validBlocks =
            listOf(
                CourseBuilderBlockInput(0.0, 2000.0, 0.45, 20, 24, "Base"),
                CourseBuilderBlockInput(2000.0, 4000.0, 0.80, 26, 30, "Tempo"),
            )
        assertTrue(CustomCourseBuilderValidator.validate(4000.0, validBlocks).isValid)

        val gappedBlocks =
            listOf(
                CourseBuilderBlockInput(0.0, 800.0, 0.50, 20, 22, "Warmup"),
                CourseBuilderBlockInput(1000.0, 2000.0, 0.70, 24, 28, "Work"),
            )
        val invalid = CustomCourseBuilderValidator.validate(2000.0, gappedBlocks)
        assertFalse(invalid.isValid)
        assertTrue(invalid.errors.isNotEmpty())
    }

    @Test
    fun `sensor fusion prioritizes chest strap over smartwatch for heart rate`() {
        val engine = SensorFusionEngine()
        val now = 10_000_000_000L
        val ts = SampleTimestamp(monotonicNanos = now, wallClockUtcEpochMillis = 1_750_000_000_000L)
        engine.ingestSample(
            MetricSample(
                SampleId("w-hr"),
                SessionId("s-1"),
                DeviceId("watch-1"),
                DeviceCategory.WEARABLE_SMARTWATCH,
                MetricType.HEART_RATE,
                148.0,
                ts,
            ),
            SessionState.Active,
            now,
        )
        engine.ingestSample(
            MetricSample(
                SampleId("hrm-hr"),
                SessionId("s-1"),
                DeviceId("strap-1"),
                DeviceCategory.SENSOR_HEART_RATE_STRAP,
                MetricType.HEART_RATE,
                152.0,
                ts,
            ),
            SessionState.Active,
            now,
        )
        val resolved = engine.resolveMetric(MetricType.HEART_RATE, now)
        assertNotNull(resolved)
        assertEquals(DeviceCategory.SENSOR_HEART_RATE_STRAP, resolved!!.activeSourceCategory)
        assertEquals(152.0, resolved.value, 1e-6)
    }
}
