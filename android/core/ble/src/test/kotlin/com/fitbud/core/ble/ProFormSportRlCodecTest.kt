package com.fitbud.core.ble

import com.fitbud.core.ble.ifit.IfitFrameCodec
import com.fitbud.core.ble.ifit.ProFormRowerProfile
import com.fitbud.core.ble.proform.ProForm750rTelemetryParser
import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.ble.proform.ProFormSportRlCodec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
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

            val pkt750r = IfitFrameCodec.buildSetResistanceFrames(level, ProFormRowerProfile.ROWER_750R).last()
            assertEquals(20, pkt750r.size)
            val sum750r = (6..13).sumOf { pkt750r[it].toInt() and 0xFF } and 0xFF
            assertEquals(sum750r, pkt750r[14].toInt() and 0xFF)
        }
        assertEquals(6, ProFormSportRlCodec.pollSequence().size)
    }

    @Test
    fun `iFIT ACK vectors including captured 425364-PP rejections decode deterministically`() {
        val ackVectors = rootJson.getValue("ackVectors").jsonArray
        ackVectors.forEach { el ->
            val obj = el.jsonObject
            val expected = obj.getValue("expected").jsonObject
            val payload = hex(obj.getValue("payloadHex").jsonPrimitive.content)
            val ack = ProFormSportRlCodec.decodeRx(payload) as ProFormRxResult.Ack
            assertEquals(expected.getValue("command").jsonPrimitive.int, ack.command)
            assertEquals(expected.getValue("status").jsonPrimitive.int, ack.status)
        }
    }

    @Test
    fun `750R TX resistance vectors match exact res_table bytes`() {
        val vectors = rootJson.getValue("tx750rResistanceVectors").jsonArray
        vectors.forEach { el ->
            val obj = el.jsonObject
            val level = obj.getValue("targetLevel").jsonPrimitive.int
            val frames = IfitFrameCodec.buildSetResistanceFrames(level, ProFormRowerProfile.ROWER_750R)
            assertArrayEquals(hex(obj.getValue("unlockHex").jsonPrimitive.content), frames[0])
            assertArrayEquals(hex(obj.getValue("commandHex").jsonPrimitive.content), frames[1])
        }
    }

    @Test
    fun `ProForm750rTelemetryParser reassembles 50B stroke and 33B pace frames and rejects invalid continuations`() {
        val parser = ProForm750rTelemetryParser()
        val multiVectors =
            rootJson
                .getValue("multiPacket750rVectors")
                .jsonArray
                .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

        val strokeFragments =
            multiVectors
                .getValue("PF-750R-STROKE-01")
                .jsonObject
                .getValue("fragmentsHex")
                .jsonArray
                .map { hex(it.jsonPrimitive.content) }
        var strokeDecoded = parser.consumeFragment(strokeFragments[0])
        assertNull(strokeDecoded)
        assertNull(parser.consumeFragment(strokeFragments[1]))
        assertNull(parser.consumeFragment(strokeFragments[2]))
        strokeDecoded = parser.consumeFragment(strokeFragments[3])
        assertNotNull(strokeDecoded)
        assertEquals(1, strokeDecoded?.strokeCount)
        assertEquals(10.0, strokeDecoded?.cadenceSpm)

        val paceFragments =
            multiVectors
                .getValue("PF-750R-PACE-01")
                .jsonObject
                .getValue("fragmentsHex")
                .jsonArray
                .map { hex(it.jsonPrimitive.content) }
        paceFragments.dropLast(1).forEach { assertNull(parser.consumeFragment(it)) }
        val paceDecoded = parser.consumeFragment(paceFragments.last())
        assertNotNull(paceDecoded)
        assertEquals(153, paceDecoded?.paceSecondsPer500m)
        assertEquals(500.0 / 153.0, paceDecoded?.speedMps ?: 0.0, 1e-6)

        val standard1fBody =
            hex(
                "01 04 02 1F 14 1F 02 02 00 00 FF FF FF FF FF FF FF FF " +
                    "00 00 00 00 00 00 00 00 11 00 14 84 00 E8 00 00 C0",
            )
        val non750rHdr = hex("FE 02 23 03 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00")
        val p0 = byteArrayOf(0x00, 0x12) + standard1fBody.sliceArray(0 until 18)
        val p1 = byteArrayOf(0xFF.toByte(), 0x11) + standard1fBody.sliceArray(18 until 35)
        assertNull(parser.consumeFragment(non750rHdr))
        assertNull(parser.consumeFragment(p0))
        assertNull(parser.consumeFragment(p1))
    }
}
