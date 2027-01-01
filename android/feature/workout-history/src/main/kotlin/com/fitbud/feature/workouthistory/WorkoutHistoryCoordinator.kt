package com.fitbud.feature.workouthistory

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.SyncState
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.google.HealthBiomarkerHistory
import com.fitbud.core.data.performance.TelemetryDownsampler
import com.fitbud.core.domain.analytics.CompletedSetMuscleSample
import com.fitbud.core.domain.analytics.MuscleHeatmapEngine
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.HeartRateZoneCalculator
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.StrengthAnalyticsEngine
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.ChartBarBucket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Aggregates unified workout history, multi-window visual analytics (`1S`, `1M`, `3M`, `1A`, `Todo`),
 * downsampled telemetry charts, heart-rate zone breakdowns, and per-exercise strength progression.
 */
class WorkoutHistoryCoordinator {
    private val mutableState = MutableStateFlow(WorkoutHistoryUiState())
    val uiState: StateFlow<WorkoutHistoryUiState> = mutableState.asStateFlow()
    private var referenceNowUtcMillis: Long? = null
    private var cachedStrengthSets: List<StrengthSetLogEntity> = emptyList()
    private var cachedCatalogById: Map<String, ExerciseDefinition> = emptyMap()

    fun loadSessions(
        sessions: List<WorkoutSessionEntity>,
        nowUtcMillis: Long,
    ) {
        referenceNowUtcMillis = nowUtcMillis
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(allSessions = sessions),
                nowUtcMillis,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun updateMuscleHeatmapInputs(
        sets: List<StrengthSetLogEntity>,
        catalog: List<ExerciseDefinition>,
        nowUtcMillis: Long? = null,
    ) {
        cachedStrengthSets = sets
        cachedCatalogById = catalog.associateBy { it.exerciseId }
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(current, effectiveNow, cachedStrengthSets, cachedCatalogById)
        }
    }

    fun updateBodyMeasurements(
        entries: List<BodyMeasurementEntry>,
        nowUtcMillis: Long? = null,
    ) {
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(bodyMeasurements = entries),
                effectiveNow,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun updateHealthBiomarkers(
        history: HealthBiomarkerHistory,
        nowUtcMillis: Long? = null,
    ) {
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(biomarkerHistory = history),
                effectiveNow,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun selectBodyMetricTrend(
        kind: BodyMetricTrendKind,
        nowUtcMillis: Long? = null,
    ) {
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(selectedBodyMetric = kind),
                effectiveNow,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun selectFilter(
        filter: HistoryModalityFilter,
        nowUtcMillis: Long? = null,
    ) {
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(filter = filter),
                effectiveNow,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun selectTimeWindow(
        window: HistoryTimeWindow,
        nowUtcMillis: Long? = null,
    ) {
        val effectiveNow = nowUtcMillis ?: referenceNowUtcMillis ?: System.currentTimeMillis()
        referenceNowUtcMillis = effectiveNow
        mutableState.update { current ->
            recomputeHistoryState(
                current.copy(timeWindow = window),
                effectiveNow,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun softDeleteSession(
        sessionId: String,
        deletedAtUtcMillis: Long,
        nowUtcMillis: Long,
    ) {
        mutableState.update { current ->
            val updatedAll =
                current.allSessions.map { session ->
                    if (session.sessionId == sessionId) {
                        session.copy(
                            deletedAtUtcMillis = deletedAtUtcMillis,
                            updatedAtUtcMillis = deletedAtUtcMillis,
                            syncState = SyncState.PENDING.name,
                        )
                    } else {
                        session
                    }
                }
            recomputeHistoryState(
                current.copy(allSessions = updatedAll),
                nowUtcMillis,
                cachedStrengthSets,
                cachedCatalogById,
            )
        }
    }

    fun buildSessionTelemetry(
        samples: List<MetricSample>,
        maxHeartRateBpm: Int,
        maxChartPoints: Int = TelemetryDownsampler.DEFAULT_MAX_POINTS,
    ): SessionDetailTelemetry {
        val power =
            samples.filter { it.metricType == MetricType.POWER }
                .sortedBy { it.timestamp.monotonicNanos }
        val hr =
            samples.filter { it.metricType == MetricType.HEART_RATE }
                .sortedBy { it.timestamp.monotonicNanos }
        val speed =
            samples.filter { it.metricType == MetricType.SPEED }
                .sortedBy { it.timestamp.monotonicNanos }

        return SessionDetailTelemetry(
            powerSeries = TelemetryDownsampler.downsample(power, maxChartPoints),
            heartRateSeries = TelemetryDownsampler.downsample(hr, maxChartPoints),
            speedSeries = TelemetryDownsampler.downsample(speed, maxChartPoints),
            zoneDurationsMillis = computeZoneDurationsMillis(hr, maxHeartRateBpm),
        )
    }

    fun computeExerciseProgression(
        exerciseId: String,
        activeSessionIds: Set<String>,
        sets: List<StrengthSetLogEntity>,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
    ): List<ExerciseProgressionPoint> {
        val eligibleSets =
            sets.filter { set ->
                set.exerciseId == exerciseId &&
                    set.sessionId in activeSessionIds &&
                    set.deletedAtUtcMillis == null &&
                    set.isCompleted &&
                    set.setType != StrengthSetType.WARMUP.name
            }

        return eligibleSets
            .groupBy { it.sessionId }
            .map { (sessionId, sessionSets) ->
                val maxWeight = sessionSets.mapNotNull { it.weightKg }.maxOrNull()
                val max1Rm =
                    sessionSets.mapNotNull { row ->
                        val weight = row.weightKg
                        val reps = row.reps
                        if (weight != null && reps != null) {
                            StrengthAnalyticsEngine.estimateOneRepMaxKg(weight, reps)
                        } else {
                            null
                        }
                    }.maxOrNull()
                val sessionVolume =
                    sessionSets.sumOf { row ->
                        val domainSet =
                            StrengthSetLog(
                                setId = row.setId,
                                orderIndex = row.orderIndex,
                                setType = StrengthSetType.valueOf(row.setType),
                                weightKg = row.weightKg,
                                reps = row.reps,
                                durationSeconds = row.durationSeconds,
                                rpe = row.rpe,
                                isCompleted = row.isCompleted,
                                completedAtUtcEpochMillis = row.completedAtUtcMillis,
                            )
                        StrengthAnalyticsEngine.calculateSetVolumeKg(domainSet, trackingType)
                    }
                val timestamp = sessionSets.mapNotNull { it.completedAtUtcMillis }.maxOrNull() ?: 0L
                ExerciseProgressionPoint(
                    sessionId = sessionId,
                    completedAtUtcMillis = timestamp,
                    maxWeightKg = maxWeight,
                    maxEstimated1RmKg = max1Rm,
                    sessionVolumeKg = sessionVolume,
                )
            }.sortedBy { it.completedAtUtcMillis }
    }

    companion object {
        internal const val NANOS_PER_MILLI = 1_000_000L
        internal const val MILLIS_PER_DAY = 86_400_000L
        internal const val MILLIS_PER_MINUTE = 60_000.0
        internal const val CHART_BUCKETS_COUNT = 5
    }
}

private fun recomputeHistoryState(
    state: WorkoutHistoryUiState,
    nowUtcMillis: Long,
    allStrengthSets: List<StrengthSetLogEntity>,
    catalogById: Map<String, ExerciseDefinition>,
): WorkoutHistoryUiState {
    val activeSessions =
        state.allSessions
            .filter { it.deletedAtUtcMillis == null }
            .sortedByDescending { it.startedAtUtcMillis }
    val modalityFiltered = applyFilter(activeSessions, state.filter)
    val windowFiltered = applyTimeWindow(modalityFiltered, state.timeWindow, nowUtcMillis)
    val previousWindowSessions = applyPreviousTimeWindow(modalityFiltered, state.timeWindow, nowUtcMillis)
    val delta = computeComparisonDelta(windowFiltered, previousWindowSessions, state.timeWindow)
    val activeSessionIds = windowFiltered.map { it.sessionId }.toSet()
    val activeWindowSets = allStrengthSets.filter { it.deletedAtUtcMillis == null && it.sessionId in activeSessionIds }
    val heatmap = buildWindowHeatmap(activeWindowSets, catalogById, state.timeWindow, nowUtcMillis)
    val coachSummary =
        computeCoachSummaryAnalytics(
            sessions = windowFiltered,
            activeSets = activeWindowSets,
            heatmap = heatmap,
            window = state.timeWindow,
            nowUtcMillis = nowUtcMillis,
        )
    val biomarkerSummary =
        computeBiomarkerWindowSummary(
            history = state.biomarkerHistory,
            window = state.timeWindow,
            nowUtcMillis = nowUtcMillis,
        )
    val bodyTrend =
        computeBodyTrendSeries(state.bodyMeasurements, state.selectedBodyMetric, state.timeWindow, nowUtcMillis)
    return state.copy(
        visibleSessions = windowFiltered,
        weeklySummary = computeWeeklySummary(activeSessions, nowUtcMillis),
        periodAnalytics = computePeriodAnalytics(windowFiltered, state.timeWindow, nowUtcMillis, delta),
        muscleHeatmap = heatmap,
        bodyTrendSeries = bodyTrend,
        coachSummary = coachSummary,
        biomarkerSummary = biomarkerSummary,
    )
}

private fun buildWindowHeatmap(
    activeWindowSets: List<StrengthSetLogEntity>,
    catalogById: Map<String, ExerciseDefinition>,
    timeWindow: HistoryTimeWindow,
    nowUtcMillis: Long,
): MuscleHeatmapSnapshot {
    val heatmapSamples =
        activeWindowSets.map { set ->
            CompletedSetMuscleSample(
                exerciseId = set.exerciseId,
                setType = runCatching { StrengthSetType.valueOf(set.setType) }.getOrDefault(StrengthSetType.NORMAL),
                isCompleted = set.isCompleted,
                completedAtUtcMillis = set.completedAtUtcMillis ?: set.updatedAtUtcMillis,
            )
        }
    val minFullScale =
        when (timeWindow) {
            HistoryTimeWindow.WEEK_1 -> WEEK_HEATMAP_FULL_SCALE_SETS
            HistoryTimeWindow.MONTH_1 -> MONTH_HEATMAP_FULL_SCALE_SETS
            else -> 0.0
        }
    return MuscleHeatmapEngine.compute(
        samples = heatmapSamples,
        catalogById = catalogById,
        nowUtcMillis = nowUtcMillis,
        minFullScaleSets = minFullScale,
    )
}

private fun applyFilter(
    sessions: List<WorkoutSessionEntity>,
    filter: HistoryModalityFilter,
): List<WorkoutSessionEntity> =
    when (filter) {
        HistoryModalityFilter.ALL -> sessions
        HistoryModalityFilter.MACHINES ->
            sessions.filter { it.modality != WorkoutModality.STRENGTH.name }

        HistoryModalityFilter.STRENGTH ->
            sessions.filter { it.modality == WorkoutModality.STRENGTH.name }
    }

private fun applyTimeWindow(
    sessions: List<WorkoutSessionEntity>,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): List<WorkoutSessionEntity> {
    val days = window.days ?: return sessions
    val cutoff = nowUtcMillis - days * WorkoutHistoryCoordinator.MILLIS_PER_DAY
    return sessions.filter { it.startedAtUtcMillis >= cutoff }
}

private fun computePeriodAnalytics(
    sessions: List<WorkoutSessionEntity>,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
    comparisonDelta: PeriodComparisonDelta = PeriodComparisonDelta(),
): PeriodAnalyticsSummary {
    val spanDays = window.days ?: YEAR_DAYS_FALLBACK
    val totalWindowMillis = spanDays * WorkoutHistoryCoordinator.MILLIS_PER_DAY
    val bucketCount = WorkoutHistoryCoordinator.CHART_BUCKETS_COUNT
    val bucketMillis = (totalWindowMillis / bucketCount).coerceAtLeast(1L)
    val startMillis = nowUtcMillis - totalWindowMillis

    val volBuckets = MutableList(bucketCount) { 0.0 }
    val durBuckets = MutableList(bucketCount) { 0.0 }
    sessions.forEach { session ->
        val idx = ((session.startedAtUtcMillis - startMillis) / bucketMillis).toInt().coerceIn(0, bucketCount - 1)
        volBuckets[idx] += session.totalVolumeKg
        durBuckets[idx] += session.activeDurationMillis / WorkoutHistoryCoordinator.MILLIS_PER_MINUTE
    }

    val dateFormatter =
        if (window == HistoryTimeWindow.YEAR_1 || window == HistoryTimeWindow.ALL) {
            DateTimeFormatter.ofPattern("MMM", Locale("es", "ES"))
        } else {
            DateTimeFormatter.ofPattern("dd/MM", Locale("es", "ES"))
        }
    val volumeChart =
        volBuckets.mapIndexed { idx, value ->
            val bucketEndMillis = startMillis + (idx + 1) * bucketMillis
            val label = Instant.ofEpochMilli(bucketEndMillis).atZone(ZoneId.systemDefault()).format(dateFormatter)
            ChartBarBucket(label = label, value = value)
        }
    val durationChart =
        durBuckets.mapIndexed { idx, value ->
            val bucketEndMillis = startMillis + (idx + 1) * bucketMillis
            val label = Instant.ofEpochMilli(bucketEndMillis).atZone(ZoneId.systemDefault()).format(dateFormatter)
            ChartBarBucket(label = label, value = value)
        }

    return PeriodAnalyticsSummary(
        sessionCount = sessions.size,
        totalDurationMillis = sessions.sumOf { it.activeDurationMillis },
        totalVolumeKg = sessions.sumOf { it.totalVolumeKg },
        totalSets = sessions.sumOf { it.totalSets },
        totalReps = sessions.sumOf { it.totalReps },
        totalMachineDistanceMeters = sessions.sumOf { it.totalDistanceMeters },
        totalEnergyKcal = sessions.sumOf { it.totalEnergyKcal },
        volumeBuckets = volumeChart,
        durationBuckets = durationChart,
        comparisonDelta = comparisonDelta,
    )
}

private fun computeWeeklySummary(
    activeSessions: List<WorkoutSessionEntity>,
    nowUtcMillis: Long,
): WeeklySummary {
    val currentWeekStart = weekStartForMillis(nowUtcMillis)
    val thisWeekSessions =
        activeSessions.filter { weekStartForMillis(it.startedAtUtcMillis) == currentWeekStart }
    val activeWeeks =
        activeSessions.map { weekStartForMillis(it.startedAtUtcMillis) }.toSet()

    var streak = 0
    var cursorWeek = currentWeekStart
    while (cursorWeek in activeWeeks) {
        streak += 1
        cursorWeek = cursorWeek.minusWeeks(1)
    }

    val totalDuration = thisWeekSessions.sumOf { it.activeDurationMillis }
    val totalDistance =
        thisWeekSessions
            .filter { it.modality != WorkoutModality.STRENGTH.name }
            .sumOf { it.totalDistanceMeters }
    val totalVolume =
        thisWeekSessions
            .filter { it.modality == WorkoutModality.STRENGTH.name }
            .sumOf { it.totalVolumeKg }

    return WeeklySummary(
        sessionCount = thisWeekSessions.size,
        activeWeekStreak = streak,
        totalDurationMillis = totalDuration,
        totalMachineDistanceMeters = totalDistance,
        totalStrengthVolumeKg = totalVolume,
    )
}

private fun weekStartForMillis(utcMillis: Long): LocalDate =
    Instant
        .ofEpochMilli(utcMillis)
        .atOffset(ZoneOffset.UTC)
        .toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

private fun computeZoneDurationsMillis(
    sortedHrSamples: List<MetricSample>,
    maxHeartRateBpm: Int,
): Map<HeartRateZone, Long> {
    if (sortedHrSamples.size < MIN_PAIR_SAMPLES) {
        return emptyMap()
    }
    val durations = mutableMapOf<HeartRateZone, Long>()
    for (index in 1 until sortedHrSamples.size) {
        val prev = sortedHrSamples[index - 1]
        val curr = sortedHrSamples[index]
        val elapsedNanos = curr.timestamp.monotonicNanos - prev.timestamp.monotonicNanos
        val deltaMillis = (elapsedNanos / WorkoutHistoryCoordinator.NANOS_PER_MILLI).coerceAtLeast(0L)
        if (deltaMillis > 0L) {
            val zone =
                HeartRateZoneCalculator.zoneForHeartRate(
                    heartRateBpm = prev.numericValue.roundToInt(),
                    maxHeartRateBpm = maxHeartRateBpm,
                )
            durations[zone] = (durations[zone] ?: 0L) + deltaMillis
        }
    }
    return durations
}

private const val MIN_PAIR_SAMPLES = 2
private const val YEAR_DAYS_FALLBACK = 365L
private const val WEEK_HEATMAP_FULL_SCALE_SETS = 10.0
private const val MONTH_HEATMAP_FULL_SCALE_SETS = 24.0
