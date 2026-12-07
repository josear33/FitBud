package com.fitbud.core.domain.model

import kotlin.math.roundToInt

enum class HeartRateZone {
    BELOW_Z1,
    Z1,
    Z2,
    Z3,
    Z4,
    Z5,
}

data class HeartRateZoneConfig(
    val z1MinFraction: Double = DEFAULT_Z1_MIN,
    val z2MinFraction: Double = DEFAULT_Z2_MIN,
    val z3MinFraction: Double = DEFAULT_Z3_MIN,
    val z4MinFraction: Double = DEFAULT_Z4_MIN,
    val z5MinFraction: Double = DEFAULT_Z5_MIN,
) {
    init {
        require(
            z1MinFraction > 0.0 &&
                z1MinFraction < z2MinFraction &&
                z2MinFraction < z3MinFraction &&
                z3MinFraction < z4MinFraction &&
                z4MinFraction < z5MinFraction &&
                z5MinFraction < 1.0,
        ) {
            "Heart rate zone fractions must be strictly increasing within (0.0, 1.0)."
        }
    }

    companion object {
        private const val DEFAULT_Z1_MIN = 0.50
        private const val DEFAULT_Z2_MIN = 0.60
        private const val DEFAULT_Z3_MIN = 0.70
        private const val DEFAULT_Z4_MIN = 0.80
        private const val DEFAULT_Z5_MIN = 0.90
    }
}

data class EffectiveMaxHeartRate(
    val bpm: Int,
    val isEstimated: Boolean,
)

enum class BiologicalSex {
    UNSPECIFIED,
    MALE,
    FEMALE,
    OTHER,
}

enum class MeasurementUnitSystem {
    METRIC,
    IMPERIAL,
}

data class BodyMeasurements(
    val waistCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val leftBicepCm: Double? = null,
    val rightBicepCm: Double? = null,
    val chestCm: Double? = null,
    val forearmCm: Double? = null,
    val leftForearmCm: Double? = null,
    val rightForearmCm: Double? = null,
    val shoulderCm: Double? = null,
    val neckCm: Double? = null,
    val abdomenCm: Double? = null,
    val hipsCm: Double? = null,
    val thighCm: Double? = null,
    val leftThighCm: Double? = null,
    val rightThighCm: Double? = null,
    val calfCm: Double? = null,
    val leftCalfCm: Double? = null,
    val rightCalfCm: Double? = null,
)

data class BodyMeasurementEntry(
    val entryId: String,
    val recordedAtUtcMillis: Long,
    val weightKg: Double? = null,
    val measurements: BodyMeasurements = BodyMeasurements(),
    val source: String = "manual",
)

object UnitConverters {
    const val CM_PER_INCH = 2.54
    const val LB_PER_KG = 2.2046226218

    fun cmToInches(cm: Double): Double = cm / CM_PER_INCH

    fun inchesToCm(inches: Double): Double = inches * CM_PER_INCH

    fun kgToLb(kg: Double): Double = kg * LB_PER_KG

    fun lbToKg(lb: Double): Double = lb / LB_PER_KG

    fun kgToDisplay(
        kg: Double,
        unitSystem: MeasurementUnitSystem,
    ): Double = if (unitSystem == MeasurementUnitSystem.IMPERIAL) kgToLb(kg) else kg

    fun displayToKg(
        displayValue: Double,
        unitSystem: MeasurementUnitSystem,
    ): Double = if (unitSystem == MeasurementUnitSystem.IMPERIAL) lbToKg(displayValue) else displayValue

    fun weightUnitLabel(unitSystem: MeasurementUnitSystem): String =
        if (unitSystem == MeasurementUnitSystem.IMPERIAL) "lb" else "kg"
}

data class UserPhysiologyProfile(
    val birthYear: Int? = null,
    val weightKg: Double? = null,
    val customMaxHeartRateBpm: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val customZones: HeartRateZoneConfig? = null,
    val displayName: String = "",
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val heightCm: Double? = null,
    val bodyMeasurements: BodyMeasurements = BodyMeasurements(),
    val unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
)

object HeartRateZoneCalculator {
    private const val MIN_CUSTOM_HR_BPM = 100
    private const val MAX_CUSTOM_HR_BPM = 230
    private const val MIN_ESTIMATED_HR_BPM = 100
    private const val MAX_ESTIMATED_HR_BPM = 220
    private const val FALLBACK_MAX_HR_BPM = 190
    private const val TANAKA_INTERCEPT = 208.0
    private const val TANAKA_SLOPE = 0.7

    fun effectiveMaxHeartRate(
        profile: UserPhysiologyProfile,
        currentYear: Int,
    ): EffectiveMaxHeartRate {
        val custom = profile.customMaxHeartRateBpm
        return when {
            custom != null && custom in MIN_CUSTOM_HR_BPM..MAX_CUSTOM_HR_BPM ->
                EffectiveMaxHeartRate(bpm = custom, isEstimated = false)

            profile.birthYear != null -> {
                val age = (currentYear - profile.birthYear).coerceAtLeast(0)
                val tanaka =
                    (TANAKA_INTERCEPT - TANAKA_SLOPE * age)
                        .roundToInt()
                        .coerceIn(MIN_ESTIMATED_HR_BPM, MAX_ESTIMATED_HR_BPM)
                EffectiveMaxHeartRate(bpm = tanaka, isEstimated = true)
            }

            else -> EffectiveMaxHeartRate(bpm = FALLBACK_MAX_HR_BPM, isEstimated = true)
        }
    }

    fun zoneForHeartRate(
        heartRateBpm: Int,
        maxHeartRateBpm: Int,
        config: HeartRateZoneConfig = HeartRateZoneConfig(),
    ): HeartRateZone {
        val safeMax = maxHeartRateBpm.coerceAtLeast(1)
        val fraction = heartRateBpm.toDouble() / safeMax.toDouble()
        return when {
            fraction < config.z1MinFraction -> HeartRateZone.BELOW_Z1
            fraction < config.z2MinFraction -> HeartRateZone.Z1
            fraction < config.z3MinFraction -> HeartRateZone.Z2
            fraction < config.z4MinFraction -> HeartRateZone.Z3
            fraction < config.z5MinFraction -> HeartRateZone.Z4
            else -> HeartRateZone.Z5
        }
    }
}
