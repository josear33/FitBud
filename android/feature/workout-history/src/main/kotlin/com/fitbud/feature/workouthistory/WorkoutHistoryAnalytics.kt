@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.workouthistory

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.google.HealthBiomarkerHistory
import com.fitbud.core.data.google.TimestampedBiomarkerPoint
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.components.ChartBarBucket
import com.fitbud.core.ui.components.RadarAxisPoint
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val PERCENT_SCALE = 100.0
private const val TARGET_SESSIONS_PER_WEEK = 4.0
private const val RADAR_POINTS_CAP = 6
private const val BIOMARKER_MAX_POINTS = 10

internal fun applyPreviousTimeWindow(
    sessions: List<WorkoutSessionEntity>,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): List<WorkoutSessionEntity> {
    val days = window.days ?: return emptyList()
    val currentCutoff = nowUtcMillis - days * WorkoutHistoryCoordinator.MILLIS_PER_DAY
    val previousCutoff = currentCutoff - days * WorkoutHistoryCoordinator.MILLIS_PER_DAY
    return sessions.filter { it.startedAtUtcMillis >= previousCutoff && it.startedAtUtcMillis < currentCutoff }
}

internal fun computeComparisonDelta(
    current: List<WorkoutSessionEntity>,
    previous: List<WorkoutSessionEntity>,
    window: HistoryTimeWindow,
): PeriodComparisonDelta =
    if (window.days == null || previous.isEmpty()) {
        PeriodComparisonDelta()
    } else {
        PeriodComparisonDelta(
            sessionCountDeltaPercent = percentDelta(current.size.toDouble(), previous.size.toDouble()),
            volumeDeltaPercent = percentDelta(current.sumOf { it.totalVolumeKg }, previous.sumOf { it.totalVolumeKg }),
            durationDeltaPercent =
                percentDelta(
                    current.sumOf { it.activeDurationMillis }.toDouble(),
                    previous.sumOf { it.activeDurationMillis }.toDouble(),
                ),
            distanceDeltaPercent =
                percentDelta(
                    current.sumOf { it.totalDistanceMeters },
                    previous.sumOf { it.totalDistanceMeters },
                ),
        )
    }

internal fun computeBodyTrendSeries(
    entries: List<BodyMeasurementEntry>,
    kind: BodyMetricTrendKind,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): BodyMeasurementTrendSeries {
    val cutoff = window.days?.let { nowUtcMillis - it * WorkoutHistoryCoordinator.MILLIS_PER_DAY } ?: 0L
    val points =
        entries
            .filter { it.recordedAtUtcMillis >= cutoff }
            .sortedBy { it.recordedAtUtcMillis }
            .mapNotNull { entry ->
                val value = extractBodyMetricValue(entry, kind) ?: return@mapNotNull null
                entry.recordedAtUtcMillis to value
            }
    return if (points.isEmpty()) {
        BodyMeasurementTrendSeries(kind = kind)
    } else {
        val recent = points.takeLast(BIOMARKER_MAX_POINTS)
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM", Locale("es", "ES"))
        val buckets =
            recent.map { (ts, value) ->
                val label = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(dateFmt)
                ChartBarBucket(label = label, value = value)
            }
        val latest = points.last().second
        val delta = if (points.size >= 2) latest - points.first().second else null
        BodyMeasurementTrendSeries(
            kind = kind,
            buckets = buckets,
            latestValue = latest,
            deltaFromStart = delta,
        )
    }
}

internal fun computeCoachSummaryAnalytics(
    sessions: List<WorkoutSessionEntity>,
    activeSets: List<StrengthSetLogEntity>,
    heatmap: MuscleHeatmapSnapshot,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): CoachSummaryAnalytics {
    val weeksSpan = resolveWeeksSpan(sessions, window, nowUtcMillis)
    val freq = ((sessions.size / weeksSpan) * 10.0).roundToInt() / 10.0
    val avgDurMin =
        if (sessions.isEmpty()) {
            0
        } else {
            (sessions.sumOf { it.activeDurationMillis } / sessions.size / WorkoutHistoryCoordinator.MILLIS_PER_MINUTE)
                .roundToInt()
        }
    val consistency = ((freq / TARGET_SESSIONS_PER_WEEK) * PERCENT_SCALE).roundToInt().coerceIn(0, 100)
    val strengthCount = sessions.count { it.modality == WorkoutModality.STRENGTH.name }
    val rowingCount = sessions.count { it.modality == WorkoutModality.ROWING.name }
    val otherCount = (sessions.size - strengthCount - rowingCount).coerceAtLeast(0)
    val radar = buildCoachRadarAxes(heatmap, sessions, strengthCount, rowingCount + otherCount)
    val weekdayBuckets = buildWeekdayHistogram(sessions)
    val rpeBuckets = buildRpeHistogram(activeSets)
    return CoachSummaryAnalytics(
        sessionsPerWeek = freq,
        avgDurationMinutes = avgDurMin,
        consistencyPercent = consistency,
        radarAxes = radar,
        modalitySplit = CoachModalitySplit(strengthCount, rowingCount, otherCount),
        weekdayBuckets = weekdayBuckets,
        rpeHistogramBuckets = rpeBuckets,
    )
}

internal fun computeBiomarkerWindowSummary(
    history: HealthBiomarkerHistory,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): BiomarkerWindowSummary {
    val cutoff = window.days?.let { nowUtcMillis - it * WorkoutHistoryCoordinator.MILLIS_PER_DAY } ?: 0L
    val rhr = summarizeBiomarker(history.restingHeartRate, cutoff)
    val hrv = summarizeBiomarker(history.hrvRmssdMillis, cutoff)
    val spo2 = summarizeBiomarker(history.spo2Percent, cutoff)
    val sleep =
        summarizeBiomarker(
            history.sleepMinutes.map { it.copy(value = it.value / 60.0) },
            cutoff,
        )
    val vo2 = summarizeBiomarker(history.vo2Max, cutoff)
    val kcal = summarizeBiomarker(history.activeCaloriesKcal, cutoff)
    val (status, advice) = evaluateMetabolicStatus(rhr, hrv, sleep, spo2)
    return BiomarkerWindowSummary(
        restingHeartRate = rhr,
        hrvRmssd = hrv,
        spo2Percent = spo2,
        sleepHours = sleep,
        vo2Max = vo2,
        activeCaloriesKcal = kcal,
        metabolicStatus = status,
        metabolicAdvice = advice,
    )
}

private fun summarizeBiomarker(
    raw: List<TimestampedBiomarkerPoint>,
    cutoffMillis: Long,
): BiomarkerSeriesSummary {
    val filtered = raw.filter { it.timestampUtcMillis >= cutoffMillis }.sortedBy { it.timestampUtcMillis }
    if (filtered.isEmpty()) return BiomarkerSeriesSummary()
    val dateFmt = DateTimeFormatter.ofPattern("dd/MM", Locale("es", "ES"))
    val chartPoints =
        downsamplePoints(filtered, BIOMARKER_MAX_POINTS).map { p ->
            ChartBarBucket(
                label = Instant.ofEpochMilli(p.timestampUtcMillis).atZone(ZoneId.systemDefault()).format(dateFmt),
                value = p.value,
            )
        }
    val latest = filtered.last().value
    val avg = filtered.sumOf { it.value } / filtered.size
    val delta = if (filtered.size >= 2) latest - filtered.first().value else null
    return BiomarkerSeriesSummary(latest = latest, average = avg, delta = delta, points = chartPoints)
}

private fun downsamplePoints(
    points: List<TimestampedBiomarkerPoint>,
    maxCount: Int,
): List<TimestampedBiomarkerPoint> {
    if (points.size <= maxCount) return points
    val step = (points.size - 1).toDouble() / (maxCount - 1).toDouble()
    return (0 until maxCount).map { i -> points[(i * step).roundToInt().coerceIn(points.indices)] }
}

private fun evaluateMetabolicStatus(
    rhr: BiomarkerSeriesSummary,
    hrv: BiomarkerSeriesSummary,
    sleep: BiomarkerSeriesSummary,
    spo2: BiomarkerSeriesSummary,
): Pair<String, String> {
    val hasAny = listOf(rhr.latest, hrv.latest, sleep.latest, spo2.latest).any { it != null }
    val rhrRising = (rhr.delta ?: 0.0) >= 4.0
    val hrvDropping = (hrv.delta ?: 0.0) <= -8.0
    val sleepLow = (sleep.latest ?: 7.5) < 6.5
    val spo2Low = (spo2.latest ?: 98.0) < 95.0
    return when {
        !hasAny -> "Sin datos" to "Sincroniza Google Health para evaluar tu recuperación metabólica."
        spo2Low || (rhrRising && hrvDropping) ->
            "Vigilar carga" to "FCR al alza o VFC/SpO₂ bajos: prioriza movilidad, sueño y zona aeróbica suave."
        sleepLow || rhrRising || hrvDropping ->
            "Moderado" to "Recuperación parcial: mantén volumen controlado antes de subir cargas máximas."
        else ->
            "Óptimo" to "Tus marcadores acompañan el entrenamiento: ventana ideal para progresar en intensidad."
    }
}

private fun buildCoachRadarAxes(
    heatmap: MuscleHeatmapSnapshot,
    sessions: List<WorkoutSessionEntity>,
    strengthCount: Int,
    cardioCount: Int,
): List<RadarAxisPoint> {
    val legsSets =
        listOf(
            MuscleGroup.QUADRICEPS,
            MuscleGroup.HAMSTRINGS,
            MuscleGroup.GLUTES,
            MuscleGroup.CALVES,
        ).sumOf { heatmap.weightedSetsByMuscle[it] ?: 0.0 }
    val coreSets = heatmap.weightedSetsByMuscle[MuscleGroup.CORE] ?: 0.0
    val push = heatmap.pushSets
    val pull = heatmap.pullSets
    val maxMuscle = maxOf(push, pull, legsSets, coreSets, 1.0)
    val totalSess = sessions.size.coerceAtLeast(1).toDouble()
    return listOf(
        RadarAxisPoint("Empuje", (push / maxMuscle).toFloat(), "${push.roundToInt()} s"),
        RadarAxisPoint("Tracción", (pull / maxMuscle).toFloat(), "${pull.roundToInt()} s"),
        RadarAxisPoint("Pierna", (legsSets / maxMuscle).toFloat(), "${legsSets.roundToInt()} s"),
        RadarAxisPoint("Core", (coreSets / maxMuscle).toFloat(), "${coreSets.roundToInt()} s"),
        RadarAxisPoint("Cardio", (cardioCount / totalSess).toFloat(), "$cardioCount"),
        RadarAxisPoint("Fuerza", (strengthCount / totalSess).toFloat(), "$strengthCount"),
    ).take(RADAR_POINTS_CAP)
}

private fun buildWeekdayHistogram(sessions: List<WorkoutSessionEntity>): List<ChartBarBucket> {
    val labels = listOf("L", "M", "X", "J", "V", "S", "D")
    val counts = IntArray(7)
    val zone = ZoneId.systemDefault()
    sessions.forEach { session ->
        val day = Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(zone).dayOfWeek
        val idx = (day.value - DayOfWeek.MONDAY.value).coerceIn(0, 6)
        counts[idx] += 1
    }
    return labels.mapIndexed { idx, label -> ChartBarBucket(label = label, value = counts[idx].toDouble()) }
}

private fun buildRpeHistogram(activeSets: List<StrengthSetLogEntity>): List<ChartBarBucket> {
    val ranges = listOf("≤6", "7", "8", "9", "10")
    val counts = IntArray(ranges.size)
    activeSets.filter { it.isCompleted && it.rpe != null }.forEach { set ->
        val rpe = set.rpe ?: return@forEach
        val idx =
            when {
                rpe <= 6.5 -> 0
                rpe <= 7.5 -> 1
                rpe <= 8.5 -> 2
                rpe <= 9.5 -> 3
                else -> 4
            }
        counts[idx] += 1
    }
    return ranges.mapIndexed { idx, label -> ChartBarBucket(label = label, value = counts[idx].toDouble()) }
}

private fun resolveWeeksSpan(
    sessions: List<WorkoutSessionEntity>,
    window: HistoryTimeWindow,
    nowUtcMillis: Long,
): Double {
    val days =
        window.days
            ?: sessions.minOfOrNull { it.startedAtUtcMillis }?.let { minTs ->
                ((nowUtcMillis - minTs) / WorkoutHistoryCoordinator.MILLIS_PER_DAY).coerceAtLeast(7L)
            } ?: 30L
    return (days / 7.0).coerceAtLeast(1.0)
}

private fun percentDelta(
    current: Double,
    previous: Double,
): Int? = if (previous <= 0.0) null else (((current - previous) / previous) * PERCENT_SCALE).roundToInt()

private fun extractBodyMetricValue(
    entry: BodyMeasurementEntry,
    kind: BodyMetricTrendKind,
): Double? =
    when (kind) {
        BodyMetricTrendKind.WEIGHT -> entry.weightKg
        BodyMetricTrendKind.BODY_FAT -> entry.measurements.bodyFatPercent
        BodyMetricTrendKind.WAIST -> entry.measurements.waistCm
        BodyMetricTrendKind.CHEST -> entry.measurements.chestCm
        BodyMetricTrendKind.BICEP -> entry.measurements.rightBicepCm ?: entry.measurements.leftBicepCm
        BodyMetricTrendKind.THIGH -> entry.measurements.thighCm ?: entry.measurements.rightThighCm
    }
