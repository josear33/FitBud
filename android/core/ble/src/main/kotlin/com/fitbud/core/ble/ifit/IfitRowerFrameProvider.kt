package com.fitbud.core.ble.ifit

enum class ProFormRowerProfile {
    DEFAULT,
    SPORT_RL,
    ROWER_750R,
}

/**
 * Grouped frame command emitted during the ProForm `btinit()` handshake.
 */
data class HandshakeFrameStep(
    val frames: List<ByteArray>,
    val waitForRxMs: Long = 0L,
    val postDelayMs: Long = IfitRowerFrameProvider.DEFAULT_HANDSHAKE_STEP_DELAY_MS,
)

/**
 * Decoupled provider holding exact ProForm hexadecimal sequences extracted from
 * QDomyos-Zwift `proformrower.cpp` (`DEFAULT`, `proform_rower_sport_rl`, `proform_rower_750r`).
 */
object IfitRowerFrameProvider {
    const val DEFAULT_HANDSHAKE_STEP_DELAY_MS = 400L
    private const val DISCOVERY_WAIT_RX_MS = 400L
    private const val ENABLE_WAIT_RX_MS = 500L
    private const val HANDSHAKE_WAIT_RX_MS = 300L
    private const val CUSTOM_KEY_BYTES_LEN = 36

    private const val UNLOCK_RES_HEX = "FE 02 0D 02"
    private const val SPORT_RL_TEMPLATE_HEX =
        "FF 0D 02 04 02 09 14 09 02 01 04 00 00 00 00 00 00 00 00 00"
    private const val DEFAULT_LOW_TEMPLATE_HEX =
        "FF 0D 02 04 02 09 14 09 02 02 00 10 00 00 00 00 00 00 00 00"

    private const val SPORT_RL_LEVEL_HEX =
        "76 01,17 03,B8 04,58 06,F9 07,9A 09,3A 0B,DB 0C," +
            "7C 0E,1C 10,BD 11,5E 13,FE 14,9F 16,40 18,E0 19," +
            "81 1B,22 1D,C2 1E,63 20,04 22,A4 23,45 25,E6 26"

    private const val ROWER_750R_LEVEL_HEX =
        "9F 01,3F 03,DF 04,7F 06,1F 08,BF 09,5F 0B,FF 0C," +
            "9F 0E,3F 10,DF 11,7F 13,1F 15,BF 16,5F 18,FF 19," +
            "9F 1B,3F 1D,DF 1E,7F 20,1F 22,BF 23,5F 25,FF 26"

    private const val ENABLE_HDR_HEX = "FE 02 2C 04"
    private const val ENABLE_CMD_PREFIX_HEX = "02 04 02 28 14 28 90"

    private const val DEFAULT_ENABLE_10 =
        "00 12 02 04 02 28 14 28 90 07 01 ED E8 E9 E8 F5 F0 09 00 1D"
    private const val DEFAULT_ENABLE_11 =
        "01 12 28 39 48 55 60 99 B0 AD C8 E9 08 55 70 89 A0 FD 08 59"
    private const val DEFAULT_ENABLE_12 =
        "FF 08 68 B5 C0 98 02 00 00 55 00 00 00 00 00 00 00 00 00 00"

    private const val SPORT_RL_ENABLE_10 =
        "00 12 02 04 02 28 14 28 90 07 01 F2 F4 F4 F2 FE 08 00 1E 2A"
    private const val SPORT_RL_ENABLE_11 =
        "01 12 3C 4C 5A 66 90 88 A6 C2 E4 04 22 4E 98 B0 CE 1A 2C 7C"
    private const val SPORT_RL_ENABLE_12 =
        "FF 08 8A D6 20 98 02 00 00 00 00 00 00 00 00 00 00 00 00 00"

    private const val R750_ENABLE_14 =
        "00 12 02 04 02 28 14 28 90 07 01 1B 20 37 44 53 60 77 9C BB"
    private const val R750_ENABLE_15 =
        "01 12 C0 E7 04 23 40 67 8C DB E0 37 44 93 A0 F7 3C 7B 80 C7"
    private const val R750_ENABLE_16 =
        "FF 08 04 43 80 98 02 00 00 CB 00 00 00 00 00 00 00 00 00 00"

    val SPORT_RL_UNLOCK_HEADER: ByteArray
        get() = parseHexBytes(UNLOCK_RES_HEX)

    val SPORT_RL_RESISTANCE_TEMPLATE: ByteArray
        get() = parseHexBytes(SPORT_RL_TEMPLATE_HEX)

    val DEFAULT_LOW_RESISTANCE_TEMPLATE: ByteArray
        get() = parseHexBytes(DEFAULT_LOW_TEMPLATE_HEX)

    val SPORT_RL_LEVEL_CODES: List<Pair<Byte, Byte>> by lazy { parseLevelPairs(SPORT_RL_LEVEL_HEX) }

    val ROWER_750R_LEVEL_CODES: List<Pair<Byte, Byte>> by lazy { parseLevelPairs(ROWER_750R_LEVEL_HEX) }

    fun handshakeCommands(): List<HandshakeFrameStep> =
        discoveryHandshakeSteps() +
            listOf(enableCommand(ProFormRowerProfile.SPORT_RL)) +
            postEnableHandshakeSteps(ProFormRowerProfile.SPORT_RL)

    fun discoveryHandshakeSteps(): List<HandshakeFrameStep> =
        DISCOVERY_GROUPS_HEX.map { hexGroup ->
            HandshakeFrameStep(
                frames = hexGroup.map(::parseHexBytes),
                waitForRxMs = DISCOVERY_WAIT_RX_MS,
            )
        }

    fun enableCommand(profile: ProFormRowerProfile): HandshakeFrameStep {
        val framesHex =
            when (profile) {
                ProFormRowerProfile.DEFAULT ->
                    listOf(ENABLE_HDR_HEX, DEFAULT_ENABLE_10, DEFAULT_ENABLE_11, DEFAULT_ENABLE_12)
                ProFormRowerProfile.SPORT_RL ->
                    listOf(ENABLE_HDR_HEX, SPORT_RL_ENABLE_10, SPORT_RL_ENABLE_11, SPORT_RL_ENABLE_12)
                ProFormRowerProfile.ROWER_750R ->
                    listOf(ENABLE_HDR_HEX, R750_ENABLE_14, R750_ENABLE_15, R750_ENABLE_16)
            }
        return HandshakeFrameStep(
            frames = framesHex.map(::parseHexBytes),
            waitForRxMs = ENABLE_WAIT_RX_MS,
        )
    }

    fun buildCustomEnableCommand(activationCodeHex: String): HandshakeFrameStep? {
        val clean = activationCodeHex.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        val keyBytes =
            if (clean.length == CUSTOM_KEY_BYTES_LEN * 2) {
                clean.chunked(2).map { it.toInt(HEX_RADIX).toByte() }.toByteArray()
            } else {
                return null
            }
        val body = ByteArray(ENABLE_PAYLOAD_LEN)
        val cmdPrefix = parseHexBytes(ENABLE_CMD_PREFIX_HEX)
        cmdPrefix.copyInto(body, destinationOffset = 0)
        keyBytes.copyInto(body, destinationOffset = cmdPrefix.size)
        var chkSum = 0
        for (idx in ENABLE_CHK_START until ENABLE_PAYLOAD_LEN - 1) {
            chkSum += body[idx].toInt() and BYTE_MASK
        }
        body[ENABLE_PAYLOAD_LEN - 1] = (chkSum and BYTE_MASK).toByte()
        return HandshakeFrameStep(
            frames = chunk44ByteEnablePayload(body),
            waitForRxMs = ENABLE_WAIT_RX_MS,
        )
    }

    fun postEnableHandshakeSteps(profile: ProFormRowerProfile): List<HandshakeFrameStep> =
        when (profile) {
            ProFormRowerProfile.ROWER_750R ->
                R750_POST_ENABLE_GROUPS_HEX.map { hexGroup ->
                    HandshakeFrameStep(frames = hexGroup.map(::parseHexBytes))
                }
            ProFormRowerProfile.DEFAULT, ProFormRowerProfile.SPORT_RL ->
                STANDARD_POST_ENABLE_HEX.mapIndexed { idx, hexGroup ->
                    HandshakeFrameStep(
                        frames = hexGroup.map(::parseHexBytes),
                        waitForRxMs = if (idx >= 1) HANDSHAKE_WAIT_RX_MS else 0L,
                    )
                }
        }

    fun pollCommands(profile: ProFormRowerProfile = ProFormRowerProfile.SPORT_RL): List<List<ByteArray>> {
        val rawGroups =
            if (profile == ProFormRowerProfile.ROWER_750R) {
                R750_POLL_GROUPS_HEX
            } else {
                STANDARD_POLL_GROUPS_HEX
            }
        return rawGroups.map { hexGroup -> hexGroup.map(::parseHexBytes) }
    }

    fun levelCodes(profile: ProFormRowerProfile = ProFormRowerProfile.SPORT_RL): List<Pair<Byte, Byte>> =
        if (profile == ProFormRowerProfile.ROWER_750R) ROWER_750R_LEVEL_CODES else SPORT_RL_LEVEL_CODES
}

private const val BYTE_MASK = 0xFF
private const val HEX_RADIX = 16
private const val PACKET_LEN = 20
private const val CHUNK_DATA_LEN = 18
private const val ENABLE_PAYLOAD_LEN = 44
private const val ENABLE_CHK_START = 4
private const val FINAL_CHUNK_MARKER = 0xFF
private const val FINAL_CHUNK_LEN = 8
private const val SPLIT_2_OFFSET = 36

private val DISCOVERY_GROUPS_HEX =
    listOf(
        listOf("FE 02 08 02", "FF 08 02 04 02 04 02 04 81 87 00 00 00 00 00 00 00 00 00 00"),
        listOf("FE 02 08 02", "FF 08 02 04 02 04 14 04 80 98 00 00 00 00 00 00 00 00 00 00"),
        listOf("FE 02 08 02", "FF 08 02 04 02 04 14 04 88 A0 00 00 00 00 00 00 00 00 00 00"),
        listOf("FE 02 0A 02", "FF 0A 02 04 02 06 02 06 82 00 00 8A 00 00 00 00 00 00 00 00"),
        listOf("FE 02 0A 02", "FF 0A 02 04 02 06 02 06 84 00 00 8C 00 00 00 00 00 00 00 00"),
        listOf("FE 02 08 02", "FF 08 02 04 02 04 02 04 95 9B 00 00 00 00 00 00 00 00 00 00"),
    )

private val STANDARD_POST_ENABLE_HEX =
    listOf(
        // Clear iFIT hold/pause bit (02 0C ... 00 80 00 00, chk 0xB5) so local console stays active
        listOf(
            "FE 02 17 03",
            "00 12 02 04 02 13 14 13 02 0C 00 00 00 00 00 00 00 00 00 00",
            "FF 05 00 80 00 00 B5 00 00 00 00 00 00 00 00 00 00 00 00 00",
        ),
        // Release/start active workout state (02 05 ... 10 00 00, chk 0x37)
        listOf(
            "FE 02 10 02",
            "FF 10 02 04 02 0C 14 0C 02 05 00 00 00 00 10 00 00 37 00 00",
        ),
        // Initial read-only telemetry status poll (02 00 0F ..., chk 0x6A)
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 00 10 00 C0 1C 4C 00 00 E0",
            "FF 07 00 00 00 10 00 08 6A 00 00 00 00 00 00 00 00 00 00 00",
        ),
    )

private val R750_POST_ENABLE_GROUPS_HEX =
    listOf(
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 0E 00 00 00 00 00 00 00 00 00 00",
            "FF 07 00 00 00 10 01 00 4A 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf(
            "FE 02 17 03",
            "00 12 02 04 02 13 14 13 02 0C 00 00 00 00 00 00 00 00 00 00",
            "FF 05 00 80 01 00 B6 00 00 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 00 10 00 C0 1C 4C 00 00 E0",
            "FF 07 00 00 00 10 00 08 6A 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf(
            "FE 02 18 03",
            "00 12 02 04 02 14 14 14 02 00 0E 1C 96 31 00 10 40 40 00 80",
            "FF 06 00 00 00 81 60 0C 00 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf("FE 02 11 02", "FF 11 02 04 02 0D 14 0D 02 05 00 00 00 00 08 58 02 00 8A 00"),
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 0E 00 00 00 00 00 00 00 00 00 00",
            "FF 07 00 00 00 10 01 00 4A 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf("FE 02 10 02", "FF 10 02 04 02 0C 14 0C 02 04 00 00 00 02 E4 1F 00 2B 00 00"),
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00 00 00 00 00",
            "FF 07 00 00 00 10 80 11 9B 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf("FE 02 10 02", "FF 10 02 04 02 0C 14 0C 02 05 00 00 00 00 10 00 00 37 00 00"),
    )

private val STANDARD_POLL_GROUPS_HEX =
    listOf(
        listOf(
            "FE 02 17 03",
            "00 12 02 04 02 13 14 13 02 00 0D 1C 9E 31 00 00 40 40 00 80",
            "FF 05 00 00 00 81 A2 00 00 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00 00 00 00 00",
            "FF 07 00 00 00 00 E0 11 EB 00 00 00 00 00 00 00 00 00 00 00",
        ),
    )

private val R750_POLL_GROUPS_HEX =
    listOf(
        listOf(
            "FE 02 18 03",
            "00 12 02 04 02 14 14 14 02 00 0E 1C 96 31 00 10 40 40 00 80",
            "FF 06 00 00 00 81 60 0C 00 00 00 00 00 00 00 00 00 00 00 00",
        ),
        listOf(
            "FE 02 19 03",
            "00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00 00 00 00 00",
            "FF 07 00 00 00 10 80 11 9B 00 00 00 00 00 00 00 00 00 00 00",
        ),
    )

private fun parseLevelPairs(specHex: String): List<Pair<Byte, Byte>> =
    specHex.split(',').map { pairHex ->
        val bytes = parseHexBytes(pairHex)
        bytes[0] to bytes[1]
    }

private fun chunk44ByteEnablePayload(body: ByteArray): List<ByteArray> {
    val hdr = parseHexBytes("FE 02 2C 04")
    val p0 =
        ByteArray(PACKET_LEN).also { chunk ->
            chunk[0] = 0x00
            chunk[1] = CHUNK_DATA_LEN.toByte()
            body.copyInto(chunk, destinationOffset = 2, startIndex = 0, endIndex = CHUNK_DATA_LEN)
        }
    val p1 =
        ByteArray(PACKET_LEN).also { chunk ->
            chunk[0] = 0x01
            chunk[1] = CHUNK_DATA_LEN.toByte()
            body.copyInto(chunk, destinationOffset = 2, startIndex = CHUNK_DATA_LEN, endIndex = SPLIT_2_OFFSET)
        }
    val p2 =
        ByteArray(PACKET_LEN).also { chunk ->
            chunk[0] = FINAL_CHUNK_MARKER.toByte()
            chunk[1] = FINAL_CHUNK_LEN.toByte()
            body.copyInto(chunk, destinationOffset = 2, startIndex = SPLIT_2_OFFSET, endIndex = ENABLE_PAYLOAD_LEN)
        }
    return listOf(hdr, p0, p1, p2)
}

private fun parseHexBytes(hex: String): ByteArray =
    hex
        .trim()
        .split(' ')
        .map { (it.toInt(HEX_RADIX) and BYTE_MASK).toByte() }
        .toByteArray()
