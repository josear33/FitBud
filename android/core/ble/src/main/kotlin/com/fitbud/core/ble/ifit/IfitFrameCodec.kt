package com.fitbud.core.ble.ifit

import kotlin.math.ceil

/**
 * Pure-Kotlin iFIT protocol codec implementing SPEC-BLE-IFIT-RES-001 transport framing,
 * 8-bit arithmetic checksums, 20-byte chunk padding, handshake building, and
 * ProForm Sport RL resistance frame assembly (`proformrower.cpp` - issue #1643).
 */
object IfitFrameCodec {
    private const val HEADER_MAGIC = 0xFE.toByte()
    private const val HEADER_VERSION = 0x02.toByte()
    private const val HEADER_SIZE = 4
    private const val CHUNK_SIZE = 20
    private const val BYTE_MASK = 0xFF
    private const val MIN_RESISTANCE = 1
    private const val MAX_RESISTANCE = 24
    private const val RESISTANCE_LOW_BYTE_IDX = 11
    private const val RESISTANCE_HIGH_BYTE_IDX = 12
    private const val CHECKSUM_SLICE_START = 6
    private const val CHECKSUM_SLICE_END = 13
    private const val CHECKSUM_TARGET_IDX = 14

    /**
     * Exact 20-byte template extracted from QDomyos-Zwift `proformrower.cpp` (`proform_rower_sport_rl`,
     * issue #1643). Bytes 11..12 hold the level code and byte 14 holds `calculateChecksum(frame[6..13])`.
     */
    val SPORT_RL_RESISTANCE_TEMPLATE: ByteArray
        get() = IfitRowerFrameProvider.SPORT_RL_RESISTANCE_TEMPLATE

    fun calculateChecksum(payload: ByteArray): Byte {
        var sum = 0
        for (byte in payload) {
            sum += byte.toInt() and BYTE_MASK
        }
        return (sum and BYTE_MASK).toByte()
    }

    fun wrapAndChunk(payload: ByteArray): List<ByteArray> {
        val totalSize = HEADER_SIZE + payload.size
        val packetCount = ceil(totalSize / CHUNK_SIZE.toDouble()).toInt().coerceAtLeast(1)
        val header =
            byteArrayOf(
                HEADER_MAGIC,
                HEADER_VERSION,
                (payload.size and BYTE_MASK).toByte(),
                (packetCount and BYTE_MASK).toByte(),
            )
        val combined = header + payload
        val chunks = ArrayList<ByteArray>(packetCount)
        for (chunkIndex in 0 until packetCount) {
            val chunk = ByteArray(CHUNK_SIZE)
            val srcStart = chunkIndex * CHUNK_SIZE
            val srcEnd = minOf(srcStart + CHUNK_SIZE, combined.size)
            if (srcStart < srcEnd) {
                combined.copyInto(
                    destination = chunk,
                    destinationOffset = 0,
                    startIndex = srcStart,
                    endIndex = srcEnd,
                )
            }
            chunks.add(chunk)
        }
        return chunks
    }

    fun buildHandshakeFrames(): List<List<ByteArray>> =
        IfitRowerFrameProvider.handshakeCommands().map { step -> step.frames }

    fun buildSetResistanceFrames(
        level: Int,
        profile: ProFormRowerProfile = ProFormRowerProfile.SPORT_RL,
    ): List<ByteArray> {
        val clamped = level.coerceIn(MIN_RESISTANCE, MAX_RESISTANCE)
        val (lowByte, highByte) = IfitRowerFrameProvider.levelCodes(profile)[clamped - 1]
        val frame =
            SPORT_RL_RESISTANCE_TEMPLATE.also { tpl ->
                tpl[RESISTANCE_LOW_BYTE_IDX] = lowByte
                tpl[RESISTANCE_HIGH_BYTE_IDX] = highByte
            }
        val checksumRange = frame.sliceArray(CHECKSUM_SLICE_START..CHECKSUM_SLICE_END)
        frame[CHECKSUM_TARGET_IDX] = calculateChecksum(checksumRange)
        return listOf(IfitRowerFrameProvider.SPORT_RL_UNLOCK_HEADER, frame)
    }
}
