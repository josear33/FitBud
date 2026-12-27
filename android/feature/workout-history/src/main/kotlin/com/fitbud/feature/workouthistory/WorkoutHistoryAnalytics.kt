package com.fitbud.feature.workouthistory

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.ui.components.ChartBarBucket
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val PERCENT_SCALE = 100.0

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
        val recent = points.takeLast(WorkoutHistoryCoordinator.CHART_BUCKETS_COUNT)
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
