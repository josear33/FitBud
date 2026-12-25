package com.fitbud.core.ble

import java.util.UUID

object BleProtocolUuids {
    const val PROFORM_NAME_PREFIX: String = "I_RW"

    private const val SIG_UUID_SUFFIX = "-0000-1000-8000-00805f9b34fb"

    val FTMS_SERVICE: UUID = UUID.fromString("00001826$SIG_UUID_SUFFIX")
    val FTMS_FEATURE: UUID = UUID.fromString("00002acc$SIG_UUID_SUFFIX")
    val FTMS_TREADMILL_DATA: UUID = UUID.fromString("00002acd$SIG_UUID_SUFFIX")
    val FTMS_CROSS_TRAINER_DATA: UUID = UUID.fromString("00002ace$SIG_UUID_SUFFIX")
    val FTMS_ROWER_DATA: UUID = UUID.fromString("00002ad1$SIG_UUID_SUFFIX")
    val FTMS_INDOOR_BIKE_DATA: UUID = UUID.fromString("00002ad2$SIG_UUID_SUFFIX")
    val FTMS_TRAINING_STATUS: UUID = UUID.fromString("00002ad3$SIG_UUID_SUFFIX")
    val FTMS_INCLINATION_RANGE: UUID = UUID.fromString("00002ad5$SIG_UUID_SUFFIX")
    val FTMS_RESISTANCE_RANGE: UUID = UUID.fromString("00002ad6$SIG_UUID_SUFFIX")
    val FTMS_CONTROL_POINT: UUID = UUID.fromString("00002ad9$SIG_UUID_SUFFIX")
    val FTMS_STATUS: UUID = UUID.fromString("00002ada$SIG_UUID_SUFFIX")
    val CCCD_DESCRIPTOR: UUID = UUID.fromString("00002902$SIG_UUID_SUFFIX")

    val PROFORM_SERVICE: UUID = UUID.fromString("00001533-1412-efde-1523-785feabcd123")
    val PROFORM_WRITE_CHAR: UUID = UUID.fromString("00001534-1412-efde-1523-785feabcd123")
    val PROFORM_NOTIFY_CHAR: UUID = UUID.fromString("00001535-1412-efde-1523-785feabcd123")

    val HEART_RATE_SERVICE: UUID = UUID.fromString("0000180d$SIG_UUID_SUFFIX")
    val HEART_RATE_MEASUREMENT: UUID = UUID.fromString("00002a37$SIG_UUID_SUFFIX")
}

internal class LittleEndianReader(
    private val bytes: ByteArray,
) {
    private var offset: Int = 0

    fun hasRemaining(count: Int): Boolean = offset + count <= bytes.size

    fun readUInt8(): Int? =
        if (!hasRemaining(1)) {
            null
        } else {
            bytes[offset++].toInt() and BYTE_MASK
        }

    fun readUInt16(): Int? =
        if (!hasRemaining(UINT16_BYTES)) {
            null
        } else {
            val lo = bytes[offset++].toInt() and BYTE_MASK
            val hi = bytes[offset++].toInt() and BYTE_MASK
            lo or (hi shl SHIFT_8)
        }

    fun readSInt16(): Int? = readUInt16()?.toShort()?.toInt()

    fun readUInt24(): Int? =
        if (!hasRemaining(UINT24_BYTES)) {
            null
        } else {
            val b0 = bytes[offset++].toInt() and BYTE_MASK
            val b1 = bytes[offset++].toInt() and BYTE_MASK
            val b2 = bytes[offset++].toInt() and BYTE_MASK
            b0 or (b1 shl SHIFT_8) or (b2 shl SHIFT_16)
        }

    fun skip(count: Int): Boolean =
        if (!hasRemaining(count)) {
            false
        } else {
            offset += count
            true
        }

    private companion object {
        const val BYTE_MASK = 0xFF
        const val UINT16_BYTES = 2
        const val UINT24_BYTES = 3
        const val SHIFT_8 = 8
        const val SHIFT_16 = 16
    }
}
