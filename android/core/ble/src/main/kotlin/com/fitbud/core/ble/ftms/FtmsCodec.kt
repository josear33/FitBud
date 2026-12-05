package com.fitbud.core.ble.ftms

import com.fitbud.core.ble.LittleEndianReader
import kotlin.math.roundToInt

sealed interface FtmsParseResult<out T> {
    data class Success<T>(
        val data: T,
    ) : FtmsParseResult<T>

    data object TruncatedPayload : FtmsParseResult<Nothing>
}

enum class MovementDirection {
    FORWARD,
    BACKWARD,
}

data class FtmsRowerData(
    val moreData: Boolean,
    val strokeRateSpm: Double? = null,
    val strokeCount: Int? = null,
    val averageStrokeRateSpm: Double? = null,
    val distanceMeters: Double? = null,
    val paceSecondsPer500m: Int? = null,
    val speedMps: Double? = null,
    val averagePaceSecondsPer500m: Int? = null,
    val powerWatts: Double? = null,
    val averagePowerWatts: Double? = null,
    val resistanceLevel: Double? = null,
    val totalEnergyKcal: Double? = null,
    val heartRateBpm: Int? = null,
)

data class FtmsTreadmillData(
    val moreData: Boolean,
    val speedMps: Double? = null,
    val averageSpeedMps: Double? = null,
    val distanceMeters: Double? = null,
    val inclinePercent: Double? = null,
    val rampAngleDegrees: Double? = null,
    val totalEnergyKcal: Double? = null,
    val heartRateBpm: Int? = null,
    val powerWatts: Double? = null,
)

data class FtmsIndoorBikeData(
    val moreData: Boolean,
    val speedMps: Double? = null,
    val averageSpeedMps: Double? = null,
    val cadenceRpm: Double? = null,
    val averageCadenceRpm: Double? = null,
    val distanceMeters: Double? = null,
    val resistanceLevel: Double? = null,
    val powerWatts: Double? = null,
    val averagePowerWatts: Double? = null,
    val totalEnergyKcal: Double? = null,
    val heartRateBpm: Int? = null,
)

data class FtmsCrossTrainerData(
    val moreData: Boolean,
    val speedMps: Double? = null,
    val averageSpeedMps: Double? = null,
    val distanceMeters: Double? = null,
    val cadenceSpm: Double? = null,
    val averageCadenceSpm: Double? = null,
    val strideCount: Int? = null,
    val inclinePercent: Double? = null,
    val resistanceLevel: Double? = null,
    val powerWatts: Double? = null,
    val averagePowerWatts: Double? = null,
    val totalEnergyKcal: Double? = null,
    val heartRateBpm: Int? = null,
    val direction: MovementDirection = MovementDirection.FORWARD,
)

data class FtmsControlResponse(
    val requestOpCode: Int,
    val resultCode: Int,
) {
    val isSuccess: Boolean
        get() = resultCode == RESULT_SUCCESS

    companion object {
        const val RESPONSE_OPCODE = 0x80
        const val RESULT_SUCCESS = 0x01
        const val RESULT_INVALID_PARAMETER = 0x03
    }
}

private class TruncatedException : RuntimeException()

private class FtmsCursor(
    bytes: ByteArray,
) {
    private val reader = LittleEndianReader(bytes)

    fun u8(): Int = reader.readUInt8() ?: throw TruncatedException()

    fun u16(): Int = reader.readUInt16() ?: throw TruncatedException()

    fun s16(): Int = reader.readSInt16() ?: throw TruncatedException()

    fun u24(): Int = reader.readUInt24() ?: throw TruncatedException()

    fun hasBit(
        flags: Int,
        bit: Int,
    ): Boolean = (flags and (1 shl bit)) != 0

    fun optU8(
        flags: Int,
        bit: Int,
    ): Int? = if (hasBit(flags, bit)) u8() else null

    fun optU16(
        flags: Int,
        bit: Int,
    ): Int? = if (hasBit(flags, bit)) u16() else null

    fun optS16(
        flags: Int,
        bit: Int,
    ): Int? = if (hasBit(flags, bit)) s16() else null

    fun optU24(
        flags: Int,
        bit: Int,
    ): Int? = if (hasBit(flags, bit)) u24() else null

    fun optSkip(
        flags: Int,
        bit: Int,
        bytesCount: Int,
    ) {
        if (hasBit(flags, bit) && !reader.skip(bytesCount)) {
            throw TruncatedException()
        }
    }
}

private const val SENTINEL_U16 = 0xFFFF
private const val SENTINEL_U8 = 0xFF
private const val ENERGY_TAIL_BYTES = 3

private fun FtmsCursor.optEnergyKcal(
    flags: Int,
    bit: Int,
): Double? {
    if (!hasBit(flags, bit)) return null
    val rawTotal = u16()
    optSkip(flags, bit, ENERGY_TAIL_BYTES)
    return rawTotal.takeIf { it != SENTINEL_U16 }?.toDouble()
}

private fun FtmsCursor.optHeartRate(
    flags: Int,
    bit: Int,
): Int? {
    if (!hasBit(flags, bit)) return null
    val rawHr = u8()
    return rawHr.takeIf { it != 0 && it != SENTINEL_U8 }
}

object FtmsDataDecoder {
    private const val BIT_0 = 0
    private const val BIT_1 = 1
    private const val BIT_2 = 2
    private const val BIT_3 = 3
    private const val BIT_4 = 4
    private const val BIT_5 = 5
    private const val BIT_6 = 6
    private const val BIT_7 = 7
    private const val BIT_8 = 8
    private const val BIT_9 = 9
    private const val BIT_10 = 10
    private const val BIT_11 = 11
    private const val BIT_12 = 12
    private const val BIT_13 = 13
    private const val BIT_14 = 14
    private const val BIT_15 = 15

    private const val HALF_SCALE = 0.5
    private const val TENTH_SCALE = 0.1
    private const val FTMS_SPEED_TO_MPS = 360.0
    private const val METERS_500 = 500.0
    private const val SENTINEL_U16 = 0xFFFF
    private const val UINT16_BYTES = 2

    fun decodeRowerData(bytes: ByteArray): FtmsParseResult<FtmsRowerData> =
        parseSafely {
            val c = FtmsCursor(bytes)
            val flags = c.u16()
            val moreData = c.hasBit(flags, BIT_0)
            val strokeRate = if (!moreData) c.u8() * HALF_SCALE else null
            val strokeCount = if (!moreData) c.u16() else null
            val avgStrokeRate = c.optU8(flags, BIT_1)?.let { it * HALF_SCALE }
            val distance = c.optU24(flags, BIT_2)?.toDouble()
            val instPace = c.optU16(flags, BIT_3)?.takeIf { it in 1 until SENTINEL_U16 }
            val avgPace = c.optU16(flags, BIT_4)?.takeIf { it in 1 until SENTINEL_U16 }
            val instPower = c.optS16(flags, BIT_5)?.toDouble()
            val avgPower = c.optS16(flags, BIT_6)?.toDouble()
            val resistance = c.optS16(flags, BIT_7)?.toDouble()
            val totalEnergy = c.optEnergyKcal(flags, BIT_8)
            val hr = c.optHeartRate(flags, BIT_9)
            c.optSkip(flags, BIT_10, 1)
            c.optSkip(flags, BIT_11, UINT16_BYTES)
            c.optSkip(flags, BIT_12, UINT16_BYTES)

            FtmsRowerData(
                moreData = moreData,
                strokeRateSpm = strokeRate,
                strokeCount = strokeCount,
                averageStrokeRateSpm = avgStrokeRate,
                distanceMeters = distance,
                paceSecondsPer500m = instPace,
                speedMps = instPace?.let { METERS_500 / it },
                averagePaceSecondsPer500m = avgPace,
                powerWatts = instPower,
                averagePowerWatts = avgPower,
                resistanceLevel = resistance,
                totalEnergyKcal = totalEnergy,
                heartRateBpm = hr,
            )
        }

    fun decodeTreadmillData(bytes: ByteArray): FtmsParseResult<FtmsTreadmillData> =
        parseSafely {
            val c = FtmsCursor(bytes)
            val flags = c.u16()
            val moreData = c.hasBit(flags, BIT_0)
            val speed = if (!moreData) c.u16() / FTMS_SPEED_TO_MPS else null
            val avgSpeed = c.optU16(flags, BIT_1)?.let { it / FTMS_SPEED_TO_MPS }
            val distance = c.optU24(flags, BIT_2)?.toDouble()
            val incline = c.optS16(flags, BIT_3)?.let { it * TENTH_SCALE }
            val ramp = c.optS16(flags, BIT_3)?.let { it * TENTH_SCALE }
            c.optSkip(flags, BIT_4, UINT16_BYTES * 2)
            c.optSkip(flags, BIT_5, 1)
            c.optSkip(flags, BIT_6, 1)
            val energy = c.optEnergyKcal(flags, BIT_7)
            val hr = c.optHeartRate(flags, BIT_8)
            c.optSkip(flags, BIT_9, 1)
            c.optSkip(flags, BIT_10, UINT16_BYTES)
            c.optSkip(flags, BIT_11, UINT16_BYTES)
            c.optSkip(flags, BIT_12, UINT16_BYTES)
            val power = c.optS16(flags, BIT_12)?.toDouble()

            FtmsTreadmillData(
                moreData = moreData,
                speedMps = speed,
                averageSpeedMps = avgSpeed,
                distanceMeters = distance,
                inclinePercent = incline,
                rampAngleDegrees = ramp,
                totalEnergyKcal = energy,
                heartRateBpm = hr,
                powerWatts = power,
            )
        }

    fun decodeIndoorBikeData(bytes: ByteArray): FtmsParseResult<FtmsIndoorBikeData> =
        parseSafely {
            val c = FtmsCursor(bytes)
            val flags = c.u16()
            val moreData = c.hasBit(flags, BIT_0)
            val speed = if (!moreData) c.u16() / FTMS_SPEED_TO_MPS else null
            val avgSpeed = c.optU16(flags, BIT_1)?.let { it / FTMS_SPEED_TO_MPS }
            val cadence = c.optU16(flags, BIT_2)?.let { it * HALF_SCALE }
            val avgCadence = c.optU16(flags, BIT_3)?.let { it * HALF_SCALE }
            val distance = c.optU24(flags, BIT_4)?.toDouble()
            val resistance = c.optS16(flags, BIT_5)?.toDouble()
            val power = c.optS16(flags, BIT_6)?.toDouble()
            val avgPower = c.optS16(flags, BIT_7)?.toDouble()
            val energy = c.optEnergyKcal(flags, BIT_8)
            val hr = c.optHeartRate(flags, BIT_9)
            c.optSkip(flags, BIT_10, 1)
            c.optSkip(flags, BIT_11, UINT16_BYTES)
            c.optSkip(flags, BIT_12, UINT16_BYTES)

            FtmsIndoorBikeData(
                moreData = moreData,
                speedMps = speed,
                averageSpeedMps = avgSpeed,
                cadenceRpm = cadence,
                averageCadenceRpm = avgCadence,
                distanceMeters = distance,
                resistanceLevel = resistance,
                powerWatts = power,
                averagePowerWatts = avgPower,
                totalEnergyKcal = energy,
                heartRateBpm = hr,
            )
        }

    fun decodeCrossTrainerData(bytes: ByteArray): FtmsParseResult<FtmsCrossTrainerData> =
        parseSafely {
            val c = FtmsCursor(bytes)
            val flags = c.u24()
            val moreData = c.hasBit(flags, BIT_0)
            val speed = if (!moreData) c.u16() / FTMS_SPEED_TO_MPS else null
            val avgSpeed = c.optU16(flags, BIT_1)?.let { it / FTMS_SPEED_TO_MPS }
            val distance = c.optU24(flags, BIT_2)?.toDouble()
            val stepRate = c.optU16(flags, BIT_3)?.toDouble()
            val avgStepRate = c.optU16(flags, BIT_3)?.toDouble()
            val strideCount = c.optU16(flags, BIT_4)?.let { (it * TENTH_SCALE).roundToInt() }
            c.optSkip(flags, BIT_5, UINT16_BYTES)
            c.optSkip(flags, BIT_6, UINT16_BYTES)
            val incline = c.optS16(flags, BIT_7)?.let { it * TENTH_SCALE }
            c.optSkip(flags, BIT_7, UINT16_BYTES)
            val resistance = c.optS16(flags, BIT_8)?.toDouble()
            val instPower = c.optS16(flags, BIT_9)?.toDouble()
            val avgPower = c.optS16(flags, BIT_9)?.toDouble()
            val energy = c.optEnergyKcal(flags, BIT_10)
            val hr = c.optHeartRate(flags, BIT_11)
            c.optSkip(flags, BIT_12, 1)
            c.optSkip(flags, BIT_13, UINT16_BYTES)
            c.optSkip(flags, BIT_14, UINT16_BYTES)

            FtmsCrossTrainerData(
                moreData = moreData,
                speedMps = speed,
                averageSpeedMps = avgSpeed,
                distanceMeters = distance,
                cadenceSpm = stepRate,
                averageCadenceSpm = avgStepRate,
                strideCount = strideCount,
                inclinePercent = incline,
                resistanceLevel = resistance,
                powerWatts = instPower,
                averagePowerWatts = avgPower,
                totalEnergyKcal = energy,
                heartRateBpm = hr,
                direction = if (c.hasBit(flags, BIT_15)) MovementDirection.BACKWARD else MovementDirection.FORWARD,
            )
        }

    private inline fun <T> parseSafely(block: () -> T): FtmsParseResult<T> =
        try {
            FtmsParseResult.Success(block())
        } catch (_: TruncatedException) {
            FtmsParseResult.TruncatedPayload
        }
}

object FtmsControlPointCodec {
    private const val OP_REQUEST_CONTROL = 0x00
    private const val OP_SET_TARGET_INCLINATION = 0x03
    private const val OP_SET_TARGET_RESISTANCE = 0x04
    private const val OP_START_OR_RESUME = 0x07
    private const val OP_STOP_OR_PAUSE = 0x08
    private const val PARAM_STOP = 0x01
    private const val PARAM_PAUSE = 0x02
    private const val SCALE_TENTH = 10.0
    private const val BYTE_MASK = 0xFF
    private const val SHIFT_8 = 8
    private const val MIN_RESPONSE_BYTES = 3

    fun encodeRequestControl(): ByteArray = byteArrayOf(OP_REQUEST_CONTROL.toByte())

    fun encodeSetInclination(percent: Double): ByteArray {
        val scaled = (percent * SCALE_TENTH).roundToInt()
        return byteArrayOf(
            OP_SET_TARGET_INCLINATION.toByte(),
            (scaled and BYTE_MASK).toByte(),
            ((scaled shr SHIFT_8) and BYTE_MASK).toByte(),
        )
    }

    fun encodeSetResistance(
        level: Double,
        useSint16Quirk: Boolean = false,
    ): ByteArray {
        val scaled = (level * SCALE_TENTH).roundToInt()
        return if (useSint16Quirk) {
            byteArrayOf(
                OP_SET_TARGET_RESISTANCE.toByte(),
                (scaled and BYTE_MASK).toByte(),
                ((scaled shr SHIFT_8) and BYTE_MASK).toByte(),
            )
        } else {
            byteArrayOf(
                OP_SET_TARGET_RESISTANCE.toByte(),
                (scaled.coerceIn(0, BYTE_MASK) and BYTE_MASK).toByte(),
            )
        }
    }

    fun encodeSetResistanceRaw(level: Int): ByteArray =
        byteArrayOf(
            OP_SET_TARGET_RESISTANCE.toByte(),
            (level.coerceIn(0, BYTE_MASK) and BYTE_MASK).toByte(),
        )

    fun encodeStartOrResume(): ByteArray = byteArrayOf(OP_START_OR_RESUME.toByte())

    fun encodeStopOrPause(pause: Boolean): ByteArray =
        byteArrayOf(
            OP_STOP_OR_PAUSE.toByte(),
            (if (pause) PARAM_PAUSE else PARAM_STOP).toByte(),
        )

    fun decodeResponse(bytes: ByteArray): FtmsControlResponse? =
        if (bytes.size < MIN_RESPONSE_BYTES ||
            (bytes[0].toInt() and BYTE_MASK) != FtmsControlResponse.RESPONSE_OPCODE
        ) {
            null
        } else {
            FtmsControlResponse(
                requestOpCode = bytes[1].toInt() and BYTE_MASK,
                resultCode = bytes[2].toInt() and BYTE_MASK,
            )
        }
}
