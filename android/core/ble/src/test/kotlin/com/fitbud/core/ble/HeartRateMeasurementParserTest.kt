package com.fitbud.core.ble

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HeartRateMeasurementParserTest {
    @Test
    fun `parses uint8 heart rate with contact energy and rr intervals`() {
        // flags: contact supported (0x04) + detected (0x02) + energy (0x08) + rr (0x10) = 0x1E
        val payload = byteArrayOf(0x1E, 0x94.toByte(), 0x2A, 0x00, 0x00, 0x04)
        val parsed = HeartRateMeasurementParser.parse(payload)
        assertNotNull(parsed)
        assertEquals(148, parsed!!.heartRateBpm)
        assertEquals(true, parsed.sensorContactDetected)
        assertEquals(42, parsed.energyExpendedKcal)
        assertEquals(1, parsed.rrIntervalsMillis.size)
        assertEquals(1000.0, parsed.rrIntervalsMillis.first(), 0.5)
    }

    @Test
    fun `parses uint16 heart rate and rejects out of range or truncated frames`() {
        val uint16Frame = byteArrayOf(0x01, 0xA2.toByte(), 0x00)
        val parsed = HeartRateMeasurementParser.parse(uint16Frame)
        assertNotNull(parsed)
        assertEquals(162, parsed!!.heartRateBpm)
        assertNull(parsed.sensorContactDetected)

        assertNull(HeartRateMeasurementParser.parse(byteArrayOf()))
        assertNull(HeartRateMeasurementParser.parse(byteArrayOf(0x00, 10)))
        assertNull(HeartRateMeasurementParser.parse(byteArrayOf(0x01, 0xF4.toByte(), 0x01)))
        assertTrue(HeartRateMeasurementParser.parse(byteArrayOf(0x00, 0x50))?.heartRateBpm == 80)
    }
}
