package com.fitbud.core.ble.proform

import com.fitbud.core.ble.ifit.IfitFrameCodec
import com.fitbud.core.ble.ifit.IfitRowerFrameProvider

data class BtInitStep(
    val frame: ByteArray,
    val waitForRxMs: Long,
    val postDelayMs: Long,
)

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

    data class Ack(
        val command: Int,
        val status: Int,
    ) : ProFormRxResult {
        companion object {
            const val CMD_WRITE_READ = 0x02
            const val CMD_ENABLE = 0x90
            const val STATUS_OK = 0x02
            const val STATUS_REJECTED = 0x04
            const val STATUS_UNAUTHORIZED = 0x08
        }
    }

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
    private const val ACK_CMD_IDX = 8
    private const val ACK_STATUS_IDX = 9

    private const val TYPE_B_PREFIX_HEX = "00 12 01 04 02"
    private const val TYPE_B_SUBTYPES_HEX = "2E 30 31"

    private const val RESISTANCE_DECODE_SPEC =
        "01:1,03:2,04:3,06:4,07:5,08:5,09:6,0B:7,0C:8,0D:8,0E:9,10:10," +
            "11:11,13:12,14:13,15:13,16:14,18:15,19:16,1A:16,1B:17,1D:18," +
            "1E:19,20:20,22:21,23:22,25:23,26:24,27:24"

    private val TYPE_B_PREFIX = parseHex(TYPE_B_PREFIX_HEX)
    private val TYPE_B_SUBTYPES = parseHex(TYPE_B_SUBTYPES_HEX).map { it.toInt() and BYTE_MASK }.toSet()

    private val RESISTANCE_DECODE_MAP: Map<Int, Int> =
        RESISTANCE_DECODE_SPEC.split(',').associate { entry ->
            val (hexCode, level) = entry.split(':')
            hexCode.toInt(HEX_RADIX) to level.toInt()
        }

    fun decodeRx(bytes: ByteArray): ProFormRxResult =
        when {
            bytes.size != PACKET_SIZE -> ProFormRxResult.InvalidLength
            isTypeA(bytes) -> decodeTypeA(bytes)
            isTypeB(bytes) -> decodeTypeB(bytes)
            isAckFramePacket(bytes) ->
                ProFormRxResult.Ack(
                    command = u8(bytes, ACK_CMD_IDX),
                    status = u8(bytes, ACK_STATUS_IDX),
                )
            isTransportFragmentPacket(bytes, isTypeA(bytes)) -> ProFormRxResult.Ignored("IFIT_PROTOCOL_FRAGMENT")
            else -> ProFormRxResult.Ignored("UNRECOGNIZED_HEADER")
        }

    fun unlockResistancePacket(): ByteArray = IfitRowerFrameProvider.SPORT_RL_UNLOCK_HEADER

    fun buildResistancePacket(level: Int): ByteArray = IfitFrameCodec.buildSetResistanceFrames(level).last()

    fun pollSequence(): List<ByteArray> = IfitRowerFrameProvider.pollCommands().flatten()

    fun btInitSequence(): List<BtInitStep> =
        IfitRowerFrameProvider.handshakeCommands().flatMap { group ->
            group.frames.mapIndexed { idx, frame ->
                val isLastInGroup = idx == group.frames.lastIndex
                BtInitStep(
                    frame = frame,
                    waitForRxMs = if (isLastInGroup) group.waitForRxMs else 0L,
                    postDelayMs = group.postDelayMs,
                )
            }
        }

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
private const val ACK_HEADER_7 = 0x05
private const val ACK_CHK_START = 6
private const val ACK_STATUS_IDX_TOP = 9
private const val ACK_CHK_IDX_TOP = 10
private const val HDR_MAGIC_TOP = 0xFE
private const val HDR_VERSION_TOP = 0x02
private const val CHUNK_PAYLOAD_LEN_TOP = 0x12
private const val CONTINUATION_MAX_IDX_TOP = 8
private const val EOF_MARKER_TOP = 0xFF
private val ACK_PREFIX_BYTES = parseHex("FF 09 01 04 02 05")

private fun isAckFramePacket(bytes: ByteArray): Boolean {
    val matchesHeader =
        ACK_PREFIX_BYTES.indices.all { bytes[it] == ACK_PREFIX_BYTES[it] } &&
            u8(bytes, ACK_CHK_START + 1) == ACK_HEADER_7
    val expectedChk =
        (ACK_CHK_START..ACK_STATUS_IDX_TOP).sumOf { u8(bytes, it) } and UTIL_BYTE_MASK
    return matchesHeader && expectedChk == u8(bytes, ACK_CHK_IDX_TOP)
}

private fun isTransportFragmentPacket(
    bytes: ByteArray,
    alreadyTypeA: Boolean,
): Boolean {
    val b0 = u8(bytes, 0)
    val b1 = u8(bytes, 1)
    val isHdr = b0 == HDR_MAGIC_TOP && b1 == HDR_VERSION_TOP
    val isCont = b0 in 0..CONTINUATION_MAX_IDX_TOP && b1 == CHUNK_PAYLOAD_LEN_TOP
    val isEof = b0 == EOF_MARKER_TOP && b1 in 1..CHUNK_PAYLOAD_LEN_TOP && !alreadyTypeA
    return isHdr || isCont || isEof
}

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
