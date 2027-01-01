package com.fitbud.feature.workouthistory

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.google.HealthBiomarkerHistory
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.ui.components.ChartBarBucket
import com.fitbud.core.ui.components.RadarAxisPoint

enum class HistoryModalityFilter {
    ALL,
    MACHINES,
    STRENGTH,
}

private const val DAYS_WEEK = 7L
private const val DAYS_MONTH = 30L
private const val DAYS_THREE_MONTHS = 90L
private const val DAYS_YEAR = 365L

enum class HistoryTimeWindow(
    val label: String,
    val days: Long?,
) {
    WEEK_1("1S", DAYS_WEEK),
    MONTH_1("1M", DAYS_MONTH),
    MONTH_3("3M", DAYS_THREE_MONTHS),
    YEAR_1("1A", DAYS_YEAR),
    ALL("Todo", null),
}

enum class BodyMetricTrendKind(
    val label: String,
    val isWeight: Boolean,
) {
    WEIGHT("Peso", true),
    BODY_FAT("% Grasa", false),
    WAIST("Cintura", false),
    CHEST("Pecho", false),
    BICEP("Bíceps", false),
    THIGH("Muslo", false),
}

data class PeriodComparisonDelta(
    val sessionCountDeltaPercent: Int? = null,
    val volumeDeltaPercent: Int? = null,
    val durationDeltaPercent: Int? = null,
    val distanceDeltaPercent: Int? = null,
)

data class BodyMeasurementTrendSeries(
    val kind: BodyMetricTrendKind,
    val buckets: List<ChartBarBucket> = emptyList(),
    val latestValue: Double? = null,
    val deltaFromStart: Double? = null,
)

data class WeeklySummary(
    val sessionCount: Int = 0,
    val activeWeekStreak: Int = 0,
    val totalDurationMillis: Long = 0L,
    val totalMachineDistanceMeters: Double = 0.0,
    val totalStrengthVolumeKg: Double = 0.0,
)

data class PeriodAnalyticsSummary(
    val sessionCount: Int = 0,
    val totalDurationMillis: Long = 0L,
    val totalVolumeKg: Double = 0.0,
    val totalSets: Int = 0,
    val totalReps: Int = 0,
    val totalMachineDistanceMeters: Double = 0.0,
    val totalEnergyKcal: Double = 0.0,
    val volumeBuckets: List<ChartBarBucket> = emptyList(),
    val durationBuckets: List<ChartBarBucket> = emptyList(),
    val comparisonDelta: PeriodComparisonDelta = PeriodComparisonDelta(),
)

data class ExerciseProgressionPoint(
    val sessionId: String,
    val completedAtUtcMillis: Long,
    val maxWeightKg: Double?,
    val maxEstimated1RmKg: Double?,
    val sessionVolumeKg: Double,
)

data class SessionDetailTelemetry(
    val powerSeries: List<MetricSample> = emptyList(),
    val heartRateSeries: List<MetricSample> = emptyList(),
    val speedSeries: List<MetricSample> = emptyList(),
    val zoneDurationsMillis: Map<HeartRateZone, Long> = emptyMap(),
)

data class CoachModalitySplit(
    val strengthCount: Int = 0,
    val rowingCount: Int = 0,
    val otherCardioCount: Int = 0,
)

data class CoachSummaryAnalytics(
    val sessionsPerWeek: Double = 0.0,
    val avgDurationMinutes: Int = 0,
    val consistencyPercent: Int = 0,
    val radarAxes: List<RadarAxisPoint> = emptyList(),
    val modalitySplit: CoachModalitySplit = CoachModalitySplit(),
    val weekdayBuckets: List<ChartBarBucket> = emptyList(),
    val rpeHistogramBuckets: List<ChartBarBucket> = emptyList(),
)

data class BiomarkerSeriesSummary(
    val latest: Double? = null,
    val average: Double? = null,
    val delta: Double? = null,
    val points: List<ChartBarBucket> = emptyList(),
)

data class BiomarkerWindowSummary(
    val restingHeartRate: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val hrvRmssd: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val spo2Percent: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val sleepHours: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val vo2Max: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val activeCaloriesKcal: BiomarkerSeriesSummary = BiomarkerSeriesSummary(),
    val metabolicStatus: String = "Sin datos",
    val metabolicAdvice: String = "Sincroniza Google Health para evaluar tu respuesta metabólica.",
) {
    val hasAnyData: Boolean
        get() =
            restingHeartRate.latest != null ||
                hrvRmssd.latest != null ||
                spo2Percent.latest != null ||
                sleepHours.latest != null ||
                vo2Max.latest != null ||
                activeCaloriesKcal.latest != null
}

data class WorkoutHistoryUiState(
    val filter: HistoryModalityFilter = HistoryModalityFilter.ALL,
    val timeWindow: HistoryTimeWindow = HistoryTimeWindow.MONTH_1,
    val allSessions: List<WorkoutSessionEntity> = emptyList(),
    val visibleSessions: List<WorkoutSessionEntity> = emptyList(),
    val weeklySummary: WeeklySummary = WeeklySummary(),
    val periodAnalytics: PeriodAnalyticsSummary = PeriodAnalyticsSummary(),
    val muscleHeatmap: MuscleHeatmapSnapshot = MuscleHeatmapSnapshot(),
    val bodyMeasurements: List<BodyMeasurementEntry> = emptyList(),
    val selectedBodyMetric: BodyMetricTrendKind = BodyMetricTrendKind.WEIGHT,
    val bodyTrendSeries: BodyMeasurementTrendSeries = BodyMeasurementTrendSeries(BodyMetricTrendKind.WEIGHT),
    val coachSummary: CoachSummaryAnalytics = CoachSummaryAnalytics(),
    val biomarkerHistory: HealthBiomarkerHistory = HealthBiomarkerHistory(),
    val biomarkerSummary: BiomarkerWindowSummary = BiomarkerWindowSummary(),
)
