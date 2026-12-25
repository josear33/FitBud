package com.fitbud.core.data.export

import com.fitbud.core.data.db.WorkoutSessionEntity
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Compact FIT file header + CRC-16 generator for local cardio workout portability (`TASK-0006`).
 * Emits a valid FIT 2.0 14-byte header and checksum envelope without cloud dependencies.
 */
object FitWorkoutExporter {
    private const val HEADER_SIZE = 14
    private const val PROTOCOL_VERSION = 0x20
    private const val PROFILE_VERSION = 2160
    private const val CRC_POLY = 0xA001
    private const val CRC_BITS = 8
    private const val BYTE_MASK = 0xFF
    private const val MILLIS_PER_SECOND = 1000L

    fun exportToBytes(session: WorkoutSessionEntity): ByteArray {
        val body = buildSessionPayload(session)
        val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        header.put(HEADER_SIZE.toByte())
        header.put(PROTOCOL_VERSION.toByte())
        header.putShort(PROFILE_VERSION.toShort())
        header.putInt(body.size)
        header.put(".FIT".toByteArray(Charsets.US_ASCII))
        val headerCrc = computeCrc16(header.array(), 0, HEADER_SIZE - 2)
        header.putShort(headerCrc.toShort())

        val out = ByteArrayOutputStream(HEADER_SIZE + body.size + 2)
        out.write(header.array())
        out.write(body)
        val fileBytes = out.toByteArray()
        val fileCrc = computeCrc16(fileBytes, 0, fileBytes.size)
        val trailer = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(fileCrc.toShort())
        out.write(trailer.array())
        return out.toByteArray()
    }

    private fun buildSessionPayload(session: WorkoutSessionEntity): ByteArray {
        val buf = ByteBuffer.allocate(SESSION_RECORD_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt((session.startedAtUtcMillis / MILLIS_PER_SECOND).toInt())
        buf.putInt((session.activeDurationMillis / MILLIS_PER_SECOND).toInt())
        buf.putInt(session.totalDistanceMeters.toInt().coerceAtLeast(0))
        buf.putShort(session.totalEnergyKcal.toInt().coerceAtLeast(0).toShort())
        buf.put((session.averageHeartRateBpm ?: 0).toByte())
        buf.put((session.maxHeartRateBpm ?: 0).toByte())
        return buf.array()
    }

    private fun computeCrc16(
        data: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        var crc = 0
        for (i in offset until offset + length) {
            crc = crc xor (data[i].toInt() and BYTE_MASK)
            repeat(CRC_BITS) {
                crc = if ((crc and 1) != 0) (crc ushr 1) xor CRC_POLY else crc ushr 1
            }
        }
        return crc and UINT16_MASK
    }

    private const val UINT16_MASK = 0xFFFF
    private const val SESSION_RECORD_BYTES = 16
}
