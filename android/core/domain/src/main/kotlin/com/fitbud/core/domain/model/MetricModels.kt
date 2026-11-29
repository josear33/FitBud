package com.fitbud.core.domain.model

enum class MetricCategory {
    VITAL,
    MECHANICAL,
    ENERGY,
}

enum class MetricNature {
    INSTANTANEOUS,
    CUMULATIVE,
}

enum class MetricType(
    val category: MetricCategory,
    val nature: MetricNature,
) {
    HEART_RATE(MetricCategory.VITAL, MetricNature.INSTANTANEOUS),
    SPO2(MetricCategory.VITAL, MetricNature.INSTANTANEOUS),
    HRV_RMSSD(MetricCategory.VITAL, MetricNature.INSTANTANEOUS),
    SPEED(MetricCategory.MECHANICAL, MetricNature.INSTANTANEOUS),
    POWER(MetricCategory.MECHANICAL, MetricNature.INSTANTANEOUS),
    CADENCE(MetricCategory.MECHANICAL, MetricNature.INSTANTANEOUS),
    DISTANCE(MetricCategory.MECHANICAL, MetricNature.CUMULATIVE),
    STROKE_COUNT(MetricCategory.MECHANICAL, MetricNature.CUMULATIVE),
    RESISTANCE_LEVEL(MetricCategory.MECHANICAL, MetricNature.INSTANTANEOUS),
    INCLINE_PERCENT(MetricCategory.MECHANICAL, MetricNature.INSTANTANEOUS),
    ENERGY_KCAL(MetricCategory.ENERGY, MetricNature.CUMULATIVE),
}

enum class SampleQuality {
    VALID,
    ESTIMATED,
    LOW_CONFIDENCE,
}

enum class SampleValidationError {
    NON_FINITE,
    OUT_OF_RANGE,
}

data class MetricSample(
    val sampleId: SampleId,
    val sessionId: SessionId,
    val sourceDeviceId: DeviceId,
    val sourceCategory: DeviceCategory,
    val metricType: MetricType,
    val numericValue: Double,
    val timestamp: SampleTimestamp,
    val quality: SampleQuality = SampleQuality.VALID,
)

data class InvalidSampleDiscarded(
    val sourceDeviceId: DeviceId,
    val metricType: MetricType,
    val rawValue: Double,
    val reason: SampleValidationError,
)

object MetricSanitizer {
    private const val MIN_HEART_RATE_BPM = 25.0
    private const val MAX_HEART_RATE_BPM = 240.0
    private const val MIN_SPO2_PERCENT = 50.0
    private const val MAX_SPO2_PERCENT = 100.0
    private const val MIN_HRV_RMSSD_MS = 1.0
    private const val MAX_HRV_RMSSD_MS = 300.0
    private const val MAX_SPEED_MPS = 30.0
    private const val MAX_POWER_WATTS = 3000.0
    private const val MAX_CADENCE = 250.0
    private const val MAX_RESISTANCE = 100.0
    private const val MIN_INCLINE_PERCENT = -20.0
    private const val MAX_INCLINE_PERCENT = 40.0

    fun validate(
        metricType: MetricType,
        value: Double,
    ): SampleValidationError? =
        if (!value.isFinite()) {
            SampleValidationError.NON_FINITE
        } else if (!isWithinValidRange(metricType, value)) {
            SampleValidationError.OUT_OF_RANGE
        } else {
            null
        }

    private fun isWithinValidRange(
        metricType: MetricType,
        value: Double,
    ): Boolean =
        when (metricType) {
            MetricType.HEART_RATE -> value in MIN_HEART_RATE_BPM..MAX_HEART_RATE_BPM
            MetricType.SPO2 -> value in MIN_SPO2_PERCENT..MAX_SPO2_PERCENT
            MetricType.HRV_RMSSD -> value in MIN_HRV_RMSSD_MS..MAX_HRV_RMSSD_MS
            MetricType.SPEED -> value in 0.0..MAX_SPEED_MPS
            MetricType.POWER -> value in 0.0..MAX_POWER_WATTS
            MetricType.CADENCE -> value in 0.0..MAX_CADENCE
            MetricType.DISTANCE -> value >= 0.0
            MetricType.STROKE_COUNT -> value >= 0.0
            MetricType.RESISTANCE_LEVEL -> value in 0.0..MAX_RESISTANCE
            MetricType.INCLINE_PERCENT -> value in MIN_INCLINE_PERCENT..MAX_INCLINE_PERCENT
            MetricType.ENERGY_KCAL -> value >= 0.0
        }
}

sealed interface Pace {
    data object Unavailable : Pace

    data class Available(
        val speedMps: Double,
    ) : Pace {
        val secondsPer500m: Double
            get() = METERS_PER_500M / speedMps

        val secondsPerKm: Double
            get() = METERS_PER_KM / speedMps

        val kmPerHour: Double
            get() = speedMps * MPS_TO_KMH
    }

    companion object {
        private const val MIN_ACTIVE_SPEED_MPS = 0.05
        private const val METERS_PER_500M = 500.0
        private const val METERS_PER_KM = 1000.0
        private const val MPS_TO_KMH = 3.6

        fun fromSpeed(speedMps: Double?): Pace =
            if (speedMps == null || !speedMps.isFinite() || speedMps < MIN_ACTIVE_SPEED_MPS) {
                Unavailable
            } else {
                Available(speedMps)
            }
    }
}
