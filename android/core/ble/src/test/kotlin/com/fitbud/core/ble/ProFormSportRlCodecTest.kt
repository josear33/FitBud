package com.fitbud.core.ble

import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.ble.proform.ProFormSportRlCodec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

class ProFormSportRlCodecTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val rootJson =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "proform-sport-rl/proform-sport-rl-vectors.json").readText(),
            ).jsonObject

    private val rxById =
        rootJson
            .getValue("rxVectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    private val txById =
        rootJson
            .getValue("txResistanceVectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    private fun hex(str: String): ByteArray =
        str
            .trim()
            .split(Regex("\\s+"))
            .map { it.toInt(16).toByte() }
            .toByteArray()

    private fun rxPayload(id: String): ByteArray =
        hex(rxById.getValue(id).jsonObject.getValue("payloadHex").jsonPrimitive.content)

    @Test
    fun `ProForm RX Type A and Type B vectors decode and sanitize per PROTO-0002`() {
        val resA1 = ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-A-01")) as ProFormRxResult.TypeA
        assertEquals(26.0, resA1.cadenceSpm)
        assertEquals(125, resA1.paceSecondsPer500m)
        assertEquals(4.0, resA1.speedMps, 1e-6)

        val resA2 = ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-A-02")) as ProFormRxResult.Ignored
        assertEquals("ZERO_CADENCE_WITH_NONZERO_PACE", resA2.reason)

        val resA3 = ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-A-03")) as ProFormRxResult.TypeA
        assertEquals(0.0, resA3.speedMps)

        val resB1 = ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-B-01")) as ProFormRxResult.TypeB
        assertEquals(12.0, resB1.resistanceLevel)
        assertEquals(185.0, resB1.powerWatts)
        assertEquals(1420.0, resB1.distanceMeters)

        val resB2 = ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-B-02")) as ProFormRxResult.Ignored
        assertEquals("ALL_FF_SENTINEL", resB2.reason)

        assertEquals(
            ProFormRxResult.InvalidLength,
            ProFormSportRlCodec.decodeRx(rxPayload("PF-RX-ERR-01")),
        )
    }

    @Test
    fun `ProForm TX resistance vectors and all 24 checksums match PROTO-0002`() {
        txById.values.forEach { el ->
            val obj = el.jsonObject
            val level = obj.getValue("targetLevel").jsonPrimitive.int
            assertArrayEquals(
                hex(obj.getValue("unlockHex").jsonPrimitive.content),
                ProFormSportRlCodec.unlockResistancePacket(),
            )
            assertArrayEquals(
                hex(obj.getValue("commandHex").jsonPrimitive.content),
                ProFormSportRlCodec.buildResistancePacket(level),
            )
        }

        for (level in 1..24) {
            val pkt = ProFormSportRlCodec.buildResistancePacket(level)
            assertEquals(20, pkt.size)
            val sum = (6..13).sumOf { pkt[it].toInt() and 0xFF } and 0xFF
            assertEquals(sum, pkt[14].toInt() and 0xFF)
        }
        assertEquals(6, ProFormSportRlCodec.pollSequence().size)
    }
}
