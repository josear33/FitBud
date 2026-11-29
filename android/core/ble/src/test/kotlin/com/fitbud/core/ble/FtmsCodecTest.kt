package com.fitbud.core.ble

import com.fitbud.core.ble.ftms.FtmsControlPointCodec
import com.fitbud.core.ble.ftms.FtmsDataDecoder
import com.fitbud.core.ble.ftms.FtmsParseResult
import com.fitbud.core.ble.ftms.MovementDirection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class FtmsCodecTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val rootJson =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "ble-ftms/ftms-vectors.json").readText(),
            ).jsonObject

    private val telemetryById =
        rootJson
            .getValue("telemetryVectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    private val cpById =
        rootJson
            .getValue("controlPointVectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    private fun hex(str: String): ByteArray =
        str
            .trim()
            .split(Regex("\\s+"))
            .map { it.toInt(16).toByte() }
            .toByteArray()

    private fun payloadHexOf(id: String): ByteArray =
        hex(telemetryById.getValue(id).jsonObject.getValue("payloadHex").jsonPrimitive.content)

    @Test
    fun `FTMS rower telemetry vectors match PROTO-0001 specification`() {
        val v1 = telemetryById.getValue("FTMS-ROW-01").jsonObject
        val r1 = (FtmsDataDecoder.decodeRowerData(payloadHexOf("FTMS-ROW-01")) as FtmsParseResult.Success).data
        val e1 = v1.getValue("expected").jsonObject
        assertEquals(e1.getValue("moreData").jsonPrimitive.boolean, r1.moreData)
        assertEquals(e1.getValue("strokeRateSpm").jsonPrimitive.double, r1.strokeRateSpm)
        assertEquals(e1.getValue("strokeCount").jsonPrimitive.int, r1.strokeCount)
        assertEquals(e1.getValue("distanceMeters").jsonPrimitive.double, r1.distanceMeters)
        assertEquals(e1.getValue("paceSecondsPer500m").jsonPrimitive.int, r1.paceSecondsPer500m)
        assertEquals(e1.getValue("speedMps").jsonPrimitive.double, r1.speedMps!!, 1e-6)
        assertEquals(e1.getValue("powerWatts").jsonPrimitive.double, r1.powerWatts)
        assertEquals(e1.getValue("resistanceLevel").jsonPrimitive.double, r1.resistanceLevel)
        assertEquals(e1.getValue("totalEnergyKcal").jsonPrimitive.double, r1.totalEnergyKcal)
        assertEquals(e1.getValue("heartRateBpm").jsonPrimitive.int, r1.heartRateBpm)

        val r2 = (FtmsDataDecoder.decodeRowerData(payloadHexOf("FTMS-ROW-02")) as FtmsParseResult.Success).data
        assertTrue(r2.moreData)
        assertNull(r2.strokeRateSpm)
        assertNull(r2.strokeCount)
        assertEquals(195.0, r2.powerWatts)
        assertEquals(152, r2.heartRateBpm)

        assertEquals(
            FtmsParseResult.TruncatedPayload,
            FtmsDataDecoder.decodeRowerData(payloadHexOf("FTMS-ROW-03")),
        )
    }

    @Test
    fun `FTMS treadmill bike and cross trainer vectors decode accurately`() {
        val trdRes =
            (FtmsDataDecoder.decodeTreadmillData(payloadHexOf("FTMS-TRD-01")) as FtmsParseResult.Success).data
        assertEquals(3.0, trdRes.speedMps!!, 1e-6)
        assertEquals(2500.0, trdRes.distanceMeters)
        assertEquals(3.5, trdRes.inclinePercent!!, 1e-6)
        assertEquals(155, trdRes.heartRateBpm)

        val bikeRes =
            (FtmsDataDecoder.decodeIndoorBikeData(payloadHexOf("FTMS-BIKE-01")) as FtmsParseResult.Success).data
        assertEquals(8.0, bikeRes.speedMps!!, 1e-6)
        assertEquals(85.0, bikeRes.cadenceRpm)
        assertEquals(5000.0, bikeRes.distanceMeters)
        assertEquals(15.0, bikeRes.resistanceLevel)
        assertEquals(220.0, bikeRes.powerWatts)

        val xtRes =
            (FtmsDataDecoder.decodeCrossTrainerData(payloadHexOf("FTMS-XT-01")) as FtmsParseResult.Success).data
        assertEquals(2.0, xtRes.speedMps!!, 1e-6)
        assertEquals(800.0, xtRes.distanceMeters)
        assertEquals(130.0, xtRes.cadenceSpm)
        assertEquals(8.0, xtRes.resistanceLevel)
        assertEquals(160.0, xtRes.powerWatts)
        assertEquals(MovementDirection.FORWARD, xtRes.direction)
    }

    @Test
    fun `FTMS control point vectors encode commands and decode responses`() {
        assertCpHex("FTMS-CP-01", "payloadHex", FtmsControlPointCodec.encodeRequestControl())
        assertCpHex("FTMS-CP-02", "payloadHex", FtmsControlPointCodec.encodeSetInclination(5.0))
        assertCpHex(
            "FTMS-CP-03",
            "payloadHex",
            FtmsControlPointCodec.encodeSetResistance(5.0, useSint16Quirk = false),
        )
        assertCpHex(
            "FTMS-CP-03",
            "fallbackPayloadHex",
            FtmsControlPointCodec.encodeSetResistance(5.0, useSint16Quirk = true),
        )
        assertCpHex("FTMS-CP-04", "startPayloadHex", FtmsControlPointCodec.encodeStartOrResume())
        assertCpHex("FTMS-CP-04", "pausePayloadHex", FtmsControlPointCodec.encodeStopOrPause(pause = true))

        val cp5 = cpById.getValue("FTMS-CP-05").jsonObject
        val okHex = cp5.getValue("successResponseHex").jsonPrimitive.content
        val ok = FtmsControlPointCodec.decodeResponse(hex(okHex))
        assertTrue(ok!!.isSuccess)
        val invalidHex = cp5.getValue("invalidParameterResponseHex").jsonPrimitive.content
        val invalid = FtmsControlPointCodec.decodeResponse(hex(invalidHex))
        assertEquals(0x03, invalid!!.resultCode)
    }

    private fun assertCpHex(
        id: String,
        field: String,
        actual: ByteArray,
    ) {
        val expectedHex = cpById.getValue(id).jsonObject.getValue(field).jsonPrimitive.content
        assertArrayEquals(hex(expectedHex), actual, "$id:$field")
    }
}
