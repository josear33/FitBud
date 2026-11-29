@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.workouthistory

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.MetricBarChart
import com.fitbud.core.ui.components.MetricReadoutCard
import com.fitbud.core.ui.components.ZoneDistributionBar
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val SESSION_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault())

@Composable
fun WorkoutHistoryScreen(
    state: WorkoutHistoryUiState,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onSelectFilter: (HistoryModalityFilter) -> Unit = {},
    onSelectTimeWindow: (HistoryTimeWindow) -> Unit = {},
    onExportJsonClick: () -> Unit = {},
    onDeleteSession: (String) -> Unit = {},
    onRepeatSession: (WorkoutSessionEntity) -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        FitBudTopBar(
            title = "Historial",
            onHomeClick = onHomeClick,
            actions = {
                IconButton(onClick = onExportJsonClick) {
                    Icon(
                        imageVector = FitBudIcons.Export,
                        contentDescription = "Exportar JSON",
                        tint = FitBudColors.PrimaryEmerald,
                    )
                }
            },
        )
        LazyColumn(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
        ) {
            item { HistoryTimeWindowChipsRow(state.timeWindow, onSelectTimeWindow) }
            item { HistoryFilterChipsRow(state.filter, onSelectFilter) }
            item { PeriodAnalyticsCard(state.periodAnalytics, state.timeWindow, unitSystem) }
            item {
                MetricBarChart(
                    title = "Volumen (${UnitConverters.weightUnitLabel(unitSystem)})",
                    buckets =
                        state.periodAnalytics.volumeBuckets.map { b ->
                            b.copy(value = UnitConverters.kgToDisplay(b.value, unitSystem))
                        },
                    unitLabel = UnitConverters.weightUnitLabel(unitSystem),
                )
            }
            item {
                MetricBarChart(
                    title = "Tiempo de entreno (min)",
                    buckets = state.periodAnalytics.durationBuckets,
                    unitLabel = "min",
                )
            }
            if (state.visibleSessions.isEmpty()) {
                item { EmptyHistoryCard() }
            } else {
                items(state.visibleSessions, key = { it.sessionId }) { session ->
                    HistorySessionCard(
                        session = session,
                        unitSystem = unitSystem,
                        onRepeat = { onRepeatSession(session) },
                        onDelete = { onDeleteSession(session.sessionId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTimeWindowChipsRow(
    selected: HistoryTimeWindow,
    onSelectTimeWindow: (HistoryTimeWindow) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        HistoryTimeWindow.entries.forEach { window ->
            FilterChip(
                selected = selected == window,
                onClick = { onSelectTimeWindow(window) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text(window.label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FitBudColors.SupersetCyan,
                        selectedLabelColor = FitBudColors.BackgroundDark,
                    ),
            )
        }
    }
}

@Composable
private fun HistoryFilterChipsRow(
    selected: HistoryModalityFilter,
    onSelectFilter: (HistoryModalityFilter) -> Unit,
) {
    val options =
        listOf(
            HistoryModalityFilter.ALL to "Todos",
            HistoryModalityFilter.MACHINES to "Máquinas",
            HistoryModalityFilter.STRENGTH to "Fuerza",
        )
    Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        options.forEach { (filter, label) ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelectFilter(filter) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text(label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FitBudColors.PrimaryEmerald,
                        selectedLabelColor = FitBudColors.BackgroundDark,
                    ),
            )
        }
    }
}

@Composable
private fun PeriodAnalyticsCard(
    analytics: PeriodAnalyticsSummary,
    window: HistoryTimeWindow,
    unitSystem: MeasurementUnitSystem,
) {
    val weightUnit = UnitConverters.weightUnitLabel(unitSystem)
    val volumeDisplay = UnitConverters.kgToDisplay(analytics.totalVolumeKg, unitSystem).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Progreso (${window.label})",
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.PrimaryEmerald,
            )
            AnalyticsMetricsRow(
                leftLabel = "Sesiones",
                leftValue = "${analytics.sessionCount}",
                rightLabel = "Tiempo",
                rightValue = formatDurationSeconds(analytics.totalDurationMillis / 1000L),
            )
            AnalyticsMetricsRow(
                leftLabel = "Volumen",
                leftValue = "$volumeDisplay",
                leftUnit = weightUnit,
                rightLabel = "Series · Reps",
                rightValue = "${analytics.totalSets} / ${analytics.totalReps}",
            )
            AnalyticsMetricsRow(
                leftLabel = "Remo",
                leftValue = "${analytics.totalMachineDistanceMeters.roundToInt()}",
                leftUnit = "m",
                rightLabel = "Calorías",
                rightValue = "${analytics.totalEnergyKcal.roundToInt()}",
                rightUnit = "kcal",
            )
        }
    }
}

@Composable
private fun AnalyticsMetricsRow(
    leftLabel: String,
    leftValue: String,
    leftUnit: String = "",
    rightLabel: String,
    rightValue: String,
    rightUnit: String = "",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        MetricReadoutCard(leftLabel, leftValue, unit = leftUnit, modifier = Modifier.weight(1f))
        MetricReadoutCard(rightLabel, rightValue, unit = rightUnit, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HistorySessionCard(
    session: WorkoutSessionEntity,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onRepeat: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val isStrength = session.modality == WorkoutModality.STRENGTH.name
    val durationLabel = formatDurationSeconds(session.activeDurationMillis / 1000L)
    val weightUnit = UnitConverters.weightUnitLabel(unitSystem)
    val volumeDisplay = UnitConverters.kgToDisplay(session.totalVolumeKg, unitSystem).roundToInt()
    val dateText =
        SESSION_DATE_FORMATTER.format(
            Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(ZoneId.systemDefault()),
        )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            HistorySessionTitleRow(session = session, dateText = dateText, isStrength = isStrength)
            session.courseTitle?.let { course ->
                Text(
                    text = "Recorrido: $course",
                    style = MaterialTheme.typography.bodySmall,
                    color = FitBudColors.SupersetCyan,
                )
            }
            Text(
                text =
                    if (isStrength) {
                        "$durationLabel · $volumeDisplay $weightUnit · ${session.totalSets} series · " +
                            "${session.totalReps} reps · ${session.totalEnergyKcal.roundToInt()} kcal"
                    } else {
                        "$durationLabel · ${session.totalDistanceMeters.roundToInt()} m · " +
                            "${session.averageHeartRateBpm ?: "--"} bpm · " +
                            "${session.totalEnergyKcal.roundToInt()} kcal"
                    },
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = FitBudColors.TextSecondaryDark,
            )
            HeartRateStatsLine(session)
            if (!isStrength) {
                ZoneDistributionBar(zoneDurationsMillis = defaultVisualZones(session))
            }
            HistorySessionActions(onRepeat = onRepeat, onDelete = onDelete)
        }
    }
}

@Composable
private fun HeartRateStatsLine(session: WorkoutSessionEntity) {
    val hasHr =
        session.minHeartRateBpm != null ||
            session.averageHeartRateBpm != null ||
            session.maxHeartRateBpm != null
    if (hasHr) {
        Text(
            text =
                "FC: mín ${session.minHeartRateBpm ?: "--"} · " +
                    "med ${session.averageHeartRateBpm ?: "--"} · " +
                    "máx ${session.maxHeartRateBpm ?: "--"} bpm",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = FitBudColors.TextSecondaryDark,
        )
    }
}

@Composable
private fun HistorySessionTitleRow(
    session: WorkoutSessionEntity,
    dateText: String,
    isStrength: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.title,
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.TextPrimaryDark,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = FitBudColors.TextSecondaryDark,
            )
        }
        Surface(
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            color =
                if (isStrength) {
                    FitBudColors.PrGold.copy(alpha = 0.2f)
                } else {
                    FitBudColors.PrimaryEmerald.copy(alpha = 0.2f)
                },
        ) {
            Text(
                text = if (isStrength) "Fuerza" else "Remo",
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isStrength) FitBudColors.PrGold else FitBudColors.PrimaryEmerald,
            )
        }
    }
}

@Composable
private fun HistorySessionActions(
    onRepeat: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = onRepeat, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
            Text(text = "Repetir")
        }
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
            Text(text = "Eliminar", color = FitBudColors.FailureRed)
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Text(
            text = "Aún no tienes sesiones en esta ventana de tiempo.",
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            style = MaterialTheme.typography.bodyLarge,
            color = FitBudColors.TextSecondaryDark,
        )
    }
}

private fun defaultVisualZones(session: WorkoutSessionEntity): Map<HeartRateZone, Long> {
    val total = session.activeDurationMillis.coerceAtLeast(1000L)
    return mapOf(
        HeartRateZone.Z1 to total / 10L,
        HeartRateZone.Z2 to total * 3L / 10L,
        HeartRateZone.Z3 to total * 3L / 10L,
        HeartRateZone.Z4 to total * 2L / 10L,
        HeartRateZone.Z5 to total / 10L,
    )
}
