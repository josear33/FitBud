package com.fitbud.core.ble.proform

sealed interface ProFormRxResult {
    data class TypeA(
        val cadenceSpm: Double,
        val paceSecondsPer500m: Int,
        val speedMps: Double,
    ) : ProFormRxResult

    data class TypeB(
        val resistanceLevel: Double,
        val powerWatts: Double,
        val distanceMeters: Double,
    ) : ProFormRxResult

    data class Ignored(
        val reason: String,
    ) : ProFormRxResult

    data object InvalidLength : ProFormRxResult
}

object ProFormSportRlCodec {
    private const val PACKET_SIZE = 20
    private const val BYTE_MASK = 0xFF
    private const val HEX_RADIX = 16
    private const val METERS_500 = 500.0
    private const val MIN_RESISTANCE = 1
    private const val MAX_RESISTANCE = 24
    private const val CHECKSUM_START = 6
    private const val CHECKSUM_END = 13
    private const val CHECKSUM_INDEX = 14
    private const val TYPE_B_SENTINEL_START = 12
    private const val TYPE_A_HEADER_0 = 0xFF
    private const val TYPE_A_HEADER_1 = 0x11
    private const val TYPE_A_HEADER_END = 9
    private const val TYPE_A_CADENCE_IDX = 12
    private const val TYPE_A_PACE_LO = 13
    private const val TYPE_A_PACE_HI = 14
    private const val TYPE_B_SUBTYPE_IDX = 5
    private const val TYPE_B_RES_IDX = 11
    private const val TYPE_B_WATTS_LO = 12
    private const val TYPE_B_WATTS_HI = 13
    private const val TYPE_B_DIST_LO = 14
    private const val TYPE_B_DIST_HI = 15

    private const val UNLOCK_HEX = "FE 02 0D 02"
    private const val TYPE_B_PREFIX_HEX = "00 12 01 04 02"
    private const val TYPE_B_SUBTYPES_HEX = "2E 30 31"
    private const val TX_RES_PREFIX_HEX = "FF 0D 02 04 02 09 14 09 02 01 04"

    private const val RESISTANCE_DECODE_SPEC =
        "01:1,03:2,04:3,06:4,07:5,08:5,09:6,0B:7,0C:8,0D:8,0E:9,10:10," +
            "11:11,13:12,14:13,15:13,16:14,18:15,19:16,1A:16,1B:17,1D:18," +
            "1E:19,20:20,22:21,23:22,25:23,26:24,27:24"

    private const val RESISTANCE_ENCODE_HEX =
        "76 01,17 03,B8 04,58 06,F9 07,9A 09,3A 0B,DB 0C," +
            "7C 0E,1C 10,BD 11,5E 13,FE 14,9F 16,40 18,E0 19," +
            "81 1B,22 1D,C2 1E,63 20,04 22,A4 23,45 25,E6 26"

    private val TYPE_B_PREFIX = parseHex(TYPE_B_PREFIX_HEX)
    private val TYPE_B_SUBTYPES = parseHex(TYPE_B_SUBTYPES_HEX).map { it.toInt() and BYTE_MASK }.toSet()
    private val TX_RES_PREFIX = parseHex(TX_RES_PREFIX_HEX)

    private val RESISTANCE_DECODE_MAP: Map<Int, Int> =
        RESISTANCE_DECODE_SPEC.split(',').associate { entry ->
            val (hexCode, level) = entry.split(':')
            hexCode.toInt(HEX_RADIX) to level.toInt()
        }

    private val RESISTANCE_ENCODE_PAIRS: List<ByteArray> =
        RESISTANCE_ENCODE_HEX.split(',').map(::parseHex)

    private val POLL_FRAMES_HEX =
        listOf(
            "FE 02 17 03",
            "00 12 02 04 02 13 14 13 02 00 0D 1C 9E 31 00 00 40 40 00 80",
            "FF 05 00 00 00 81 A2 00 00 00 00 00 00 00 00 00 00 00 00 00",
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00 00 00 00 00",
            "FF 07 00 00 00 00 E0 11 EB 00 00 00 00 00 00 00 00 00 00 00",
        )

    fun decodeRx(bytes: ByteArray): ProFormRxResult =
        when {
            bytes.size != PACKET_SIZE -> ProFormRxResult.InvalidLength
            isTypeA(bytes) -> decodeTypeA(bytes)
            isTypeB(bytes) -> decodeTypeB(bytes)
            else -> ProFormRxResult.Ignored("UNRECOGNIZED_HEADER")
        }

    fun unlockResistancePacket(): ByteArray = parseHex(UNLOCK_HEX)

    fun buildResistancePacket(level: Int): ByteArray {
        val clamped = level.coerceIn(MIN_RESISTANCE, MAX_RESISTANCE)
        val payloadPair = RESISTANCE_ENCODE_PAIRS[clamped - 1]
        val packet = ByteArray(PACKET_SIZE)
        TX_RES_PREFIX.copyInto(packet)
        payloadPair.copyInto(packet, destinationOffset = TYPE_B_RES_IDX)
        var sum = 0
        for (i in CHECKSUM_START..CHECKSUM_END) {
            sum += packet[i].toInt() and BYTE_MASK
        }
        packet[CHECKSUM_INDEX] = (sum and BYTE_MASK).toByte()
        return packet
    }

    fun pollSequence(): List<ByteArray> = POLL_FRAMES_HEX.map(::parseHex)

    private fun isTypeA(bytes: ByteArray): Boolean =
        u8(bytes, 0) == TYPE_A_HEADER_0 &&
            u8(bytes, 1) == TYPE_A_HEADER_1 &&
            (2..TYPE_A_HEADER_END).all { u8(bytes, it) == 0 }

    private fun decodeTypeA(bytes: ByteArray): ProFormRxResult {
        val cadence = u8(bytes, TYPE_A_CADENCE_IDX)
        val pace = u16Le(bytes, TYPE_A_PACE_LO, TYPE_A_PACE_HI)
        return if (cadence == 0 && pace > 0) {
            ProFormRxResult.Ignored("ZERO_CADENCE_WITH_NONZERO_PACE")
        } else {
            ProFormRxResult.TypeA(
                cadenceSpm = cadence.toDouble(),
                paceSecondsPer500m = pace,
                speedMps = if (pace > 0) METERS_500 / pace else 0.0,
            )
        }
    }

    private fun isTypeB(bytes: ByteArray): Boolean =
        TYPE_B_PREFIX.indices.all { bytes[it] == TYPE_B_PREFIX[it] } &&
            u8(bytes, TYPE_B_SUBTYPE_IDX) in TYPE_B_SUBTYPES

    private fun decodeTypeB(bytes: ByteArray): ProFormRxResult {
        val isAllFf = (TYPE_B_SENTINEL_START until PACKET_SIZE).all { u8(bytes, it) == BYTE_MASK }
        return if (isAllFf) {
            ProFormRxResult.Ignored("ALL_FF_SENTINEL")
        } else {
            val resistance = (RESISTANCE_DECODE_MAP[u8(bytes, TYPE_B_RES_IDX)] ?: MIN_RESISTANCE).toDouble()
            val watts = u16Le(bytes, TYPE_B_WATTS_LO, TYPE_B_WATTS_HI).toDouble()
            val distance = u16Le(bytes, TYPE_B_DIST_LO, TYPE_B_DIST_HI).toDouble()
            ProFormRxResult.TypeB(
                resistanceLevel = resistance,
                powerWatts = watts,
                distanceMeters = distance,
            )
        }
    }
}

private const val UTIL_BYTE_MASK = 0xFF
private const val UTIL_SHIFT_8 = 8
private const val UTIL_HEX_RADIX = 16

private fun u8(
    bytes: ByteArray,
    index: Int,
): Int = bytes[index].toInt() and UTIL_BYTE_MASK

private fun u16Le(
    bytes: ByteArray,
    loIdx: Int,
    hiIdx: Int,
): Int = u8(bytes, loIdx) or (u8(bytes, hiIdx) shl UTIL_SHIFT_8)

private fun parseHex(hex: String): ByteArray =
    hex
        .trim()
        .split(' ')
        .map { it.toInt(UTIL_HEX_RADIX).toByte() }
        .toByteArray()
