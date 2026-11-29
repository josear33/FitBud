package com.fitbud.core.ble

import com.fitbud.core.ble.ftms.FtmsRowerData
import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BleTelemetryMapperTest {
    @Test
    fun `device id hasher is deterministic and hides raw mac address`() {
        val rawMac = "AA:BB:CC:DD:EE:FF"
        val id1 = BleDeviceIdHasher.hashAddress(rawMac)
        val id2 = BleDeviceIdHasher.hashAddress("aa:bb:cc:dd:ee:ff")

        assertEquals(id1, id2)
        assertTrue(id1.value.startsWith("ble_"))
        assertFalse(id1.value.contains("AA"))
        assertFalse(id1.value.contains(":"))
    }

    @Test
    fun `mapper converts proform type a and type b packets into domain samples`() {
        val deviceId = BleDeviceIdHasher.hashAddress("11:22:33:44:55:66")
        val ts = SampleTimestamp(monotonicNanos = 1_000L, wallClockUtcEpochMillis = 2_000L)
        val session = SessionId("sess-ble-1")

        val typeASamples =
            BleTelemetryMapper.fromProForm(
                rx = ProFormRxResult.TypeA(cadenceSpm = 24.0, paceSecondsPer500m = 125, speedMps = 4.0),
                sessionId = session,
                deviceId = deviceId,
                timestamp = ts,
            )
        assertEquals(setOf(MetricType.CADENCE, MetricType.SPEED), typeASamples.map { it.metricType }.toSet())
        assertTrue(typeASamples.all { it.sourceCategory == DeviceCategory.FITNESS_MACHINE_ROWER })

        val typeBSamples =
            BleTelemetryMapper.fromProForm(
                rx = ProFormRxResult.TypeB(resistanceLevel = 12.0, powerWatts = 210.0, distanceMeters = 450.0),
                sessionId = session,
                deviceId = deviceId,
                timestamp = ts,
            )
        assertEquals(
            setOf(MetricType.RESISTANCE_LEVEL, MetricType.POWER, MetricType.DISTANCE),
            typeBSamples.map { it.metricType }.toSet(),
        )
    }

    @Test
    fun `mapper converts ftms rower data into domain samples`() {
        val deviceId = BleDeviceIdHasher.hashAddress("22:33:44:55:66:77")
        val ts = SampleTimestamp(monotonicNanos = 5_000L, wallClockUtcEpochMillis = 6_000L)
        val samples =
            BleTelemetryMapper.fromFtmsRower(
                data =
                    FtmsRowerData(
                        moreData = false,
                        strokeRateSpm = 26.0,
                        strokeCount = 42,
                        distanceMeters = 520.0,
                        speedMps = 3.8,
                        powerWatts = 195.0,
                        resistanceLevel = 10.0,
                        totalEnergyKcal = 35.0,
                        heartRateBpm = 148,
                    ),
                sessionId = SessionId("sess-ftms"),
                deviceId = deviceId,
                timestamp = ts,
            )

        assertEquals(8, samples.size)
        assertEquals(148.0, samples.first { it.metricType == MetricType.HEART_RATE }.numericValue)
    }
}
