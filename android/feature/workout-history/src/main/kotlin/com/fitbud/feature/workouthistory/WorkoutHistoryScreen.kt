@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod")

package com.fitbud.feature.workouthistory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.MetricBarChart
import com.fitbud.core.ui.components.MetricReadoutCard
import com.fitbud.core.ui.components.MuscleHeatmapCard
import com.fitbud.core.ui.components.ZoneDistributionBar
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatHumanDuration
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val SESSION_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.getDefault())

private enum class HistorySubTab(
    val label: String,
) {
    SUMMARY("Resumen"),
    TRENDS("Tendencias"),
    SESSIONS("Sesiones"),
}

@Composable
fun WorkoutHistoryScreen(
    state: WorkoutHistoryUiState,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onSelectFilter: (HistoryModalityFilter) -> Unit = {},
    onSelectTimeWindow: (HistoryTimeWindow) -> Unit = {},
    onSelectBodyMetric: (BodyMetricTrendKind) -> Unit = {},
    onExportJsonClick: () -> Unit = {},
    onImportHevyClick: () -> Unit = {},
    importStatusMessage: String? = null,
    onOpenAhaSummary: (() -> Unit)? = null,
    onOpenChallenges: (() -> Unit)? = null,
    onLogMeasurementClick: (() -> Unit)? = null,
    onDeleteSession: (String) -> Unit = {},
    onRepeatSession: (WorkoutSessionEntity) -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeSubTab by rememberSaveable { mutableStateOf(HistorySubTab.SUMMARY) }
    var dataMenuExpanded by remember { mutableStateOf(false) }
    var hideShortStubs by rememberSaveable { mutableStateOf(true) }
    val stubSessionsCount =
        remember(state.visibleSessions) {
            state.visibleSessions.count { isShortStubSession(it) }
        }
    val displayedSessions =
        remember(state.visibleSessions, hideShortStubs) {
            if (hideShortStubs) state.visibleSessions.filterNot { isShortStubSession(it) } else state.visibleSessions
        }
    Column(modifier = modifier.fillMaxSize()) {
        FitBudTopBar(
            title = "Salud",
            onHomeClick = onHomeClick,
            showBackButton = false,
            actions = {
                Box {
                    TextButton(onClick = { dataMenuExpanded = true }) {
                        Text(text = "Datos ▾", fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(
                        expanded = dataMenuExpanded,
                        onDismissRequest = { dataMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Importar CSV de Hevy") },
                            onClick = {
                                dataMenuExpanded = false
                                onImportHevyClick()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Exportar historial JSON") },
                            onClick = {
                                dataMenuExpanded = false
                                onExportJsonClick()
                            },
                        )
                    }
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
            if (!importStatusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(FitBudDimens.CornerSm),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = importStatusMessage,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            onOpenAhaSummary?.let { openSummary ->
                                TextButton(onClick = openSummary) {
                                    Text(text = "Ver resumen")
                                }
                            }
                        }
                    }
                }
            }
            item { HistorySubTabsRow(selected = activeSubTab, onSelect = { activeSubTab = it }) }
            item {
                HistoryCompactFiltersRow(
                    timeWindow = state.timeWindow,
                    filter = state.filter,
                    onSelectTimeWindow = onSelectTimeWindow,
                    onSelectFilter = onSelectFilter,
                )
            }
            when (activeSubTab) {
                HistorySubTab.SUMMARY -> {
                    item {
                        DashboardKpiGrid(
                            state.visibleSessions,
                            state.periodAnalytics,
                            state.timeWindow,
                            unitSystem,
                        )
                    }
                    item { MuscleHeatmapCard(snapshot = state.muscleHeatmap) }
                    onOpenChallenges?.let { openChallenges ->
                        item { HistoryChallengesShortcutCard(onClick = openChallenges) }
                    }
                    item { ModalityBreakdownBar(state.visibleSessions) }
                }
                HistorySubTab.TRENDS -> {
                    item {
                        BodyMeasurementsTrendCard(
                            selectedKind = state.selectedBodyMetric,
                            series = state.bodyTrendSeries,
                            unitSystem = unitSystem,
                            onSelectKind = onSelectBodyMetric,
                            onLogMeasurementClick = onLogMeasurementClick,
                            onImportHevyClick = onImportHevyClick,
                        )
                    }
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
                    if (state.visibleSessions.isNotEmpty()) {
                        item { PersonalRecordsTableCard(state.visibleSessions, unitSystem) }
                    }
                }
                HistorySubTab.SESSIONS -> {
                    if (stubSessionsCount > 0) {
                        item {
                            ShortStubsToggleRow(
                                hiddenCount = stubSessionsCount,
                                hiding = hideShortStubs,
                                onToggle = { hideShortStubs = !hideShortStubs },
                            )
                        }
                    }
                    if (displayedSessions.isEmpty()) {
                        item {
                            EmptyHistoryCard(
                                onImportHevyClick = onImportHevyClick,
                                onHomeClick = onHomeClick,
                            )
                        }
                    } else {
                        items(displayedSessions, key = { it.sessionId }) { session ->
                            HistorySessionCard(
                                session = session,
                                unitSystem = unitSystem,
                                onRepeat = { onRepeatSession(session) },
                                onShare = { onShareSession(session) },
                                onExportTcx = { onExportTcxSession(session) },
                                onDelete = { onDeleteSession(session.sessionId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySubTabsRow(
    selected: HistorySubTab,
    onSelect: (HistorySubTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        HistorySubTab.entries.forEach { tab ->
            FilterChip(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                label = { Text(tab.label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
    }
}

@Composable
private fun HistoryChallengesShortcutCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin).clickable(onClick = onClick),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Desafíos del Mes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Progreso offline y tarjetas PNG compartibles",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(text = "Ver →", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

private fun isShortStubSession(session: WorkoutSessionEntity): Boolean =
    session.activeDurationMillis < 30_000L &&
        session.totalVolumeKg <= 0.0 &&
        session.totalDistanceMeters <= 0.0

@Composable
private fun ShortStubsToggleRow(
    hiddenCount: Int,
    hiding: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (hiding) {
                    "Ocultando $hiddenCount sesiones vacías (<30s)"
                } else {
                    "Mostrando $hiddenCount sesiones vacías (<30s)"
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onToggle) {
            Text(if (hiding) "Mostrar" else "Ocultar")
        }
    }
}

@Composable
private fun HistoryCompactFiltersRow(
    timeWindow: HistoryTimeWindow,
    filter: HistoryModalityFilter,
    onSelectTimeWindow: (HistoryTimeWindow) -> Unit,
    onSelectFilter: (HistoryModalityFilter) -> Unit,
) {
    val options =
        listOf(
            HistoryModalityFilter.ALL to "Todos",
            HistoryModalityFilter.MACHINES to "Máquinas",
            HistoryModalityFilter.STRENGTH to "Fuerza",
        )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HistoryTimeWindow.entries.forEach { window ->
            FilterChip(
                selected = timeWindow == window,
                onClick = { onSelectTimeWindow(window) },
                modifier = Modifier.heightIn(min = 38.dp),
                shape = RoundedCornerShape(7.dp),
                label = { Text(window.label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            )
        }
        VerticalDivider(
            modifier = Modifier.height(24.dp).padding(horizontal = 2.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        options.forEach { (itemFilter, label) ->
            FilterChip(
                selected = filter == itemFilter,
                onClick = { onSelectFilter(itemFilter) },
                modifier = Modifier.heightIn(min = 38.dp),
                shape = RoundedCornerShape(7.dp),
                label = { Text(label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            )
        }
    }
}

@Composable
private fun HistorySessionCard(
    session: WorkoutSessionEntity,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onRepeat: () -> Unit = {},
    onShare: () -> Unit = {},
    onExportTcx: () -> Unit = {},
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
    var expanded by remember(session.sessionId) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    color = MaterialTheme.colorScheme.secondary,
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (expanded) {
                session.notes?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = "Notas: $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                HeartRateStatsLine(session)
                if (!isStrength) {
                    ZoneDistributionBar(zoneDurationsMillis = defaultVisualZones(session))
                }
                HistorySessionActions(
                    isStrength = isStrength,
                    onRepeat = onRepeat,
                    onShare = onShare,
                    onExportTcx = onExportTcx,
                    onDelete = onDelete,
                )
            }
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(FitBudDimens.CornerXs),
            color =
                if (isStrength) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
        ) {
            Text(
                text = if (isStrength) "FUERZA" else "REMO",
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                style = MaterialTheme.typography.labelSmall,
                color =
                    if (isStrength) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
            )
        }
    }
}

@Composable
private fun HistorySessionActions(
    isStrength: Boolean,
    onRepeat: () -> Unit,
    onShare: () -> Unit,
    onExportTcx: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        if (!isStrength) {
            TextButton(onClick = onExportTcx, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
                Text(text = ".TCX", color = MaterialTheme.colorScheme.primary)
            }
        }
        TextButton(onClick = onShare, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
            Text(text = "Compartir", color = MaterialTheme.colorScheme.secondary)
        }
        TextButton(onClick = onRepeat, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
            Text(text = "Repetir")
        }
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = FitBudDimens.TouchMin)) {
            Text(text = "Eliminar", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun BodyMeasurementsTrendCard(
    selectedKind: BodyMetricTrendKind,
    series: BodyMeasurementTrendSeries,
    unitSystem: MeasurementUnitSystem,
    onSelectKind: (BodyMetricTrendKind) -> Unit,
    onLogMeasurementClick: (() -> Unit)? = null,
    onImportHevyClick: (() -> Unit)? = null,
) {
    val unitLabel = bodyMetricUnitLabel(selectedKind, unitSystem)
    val convert = { raw: Double -> convertBodyMetricValue(raw, selectedKind, unitSystem) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Evolución Corporal",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            BodyMetricChipsRow(selectedKind = selectedKind, onSelectKind = onSelectKind)
            if (series.buckets.isEmpty()) {
                Text(
                    text = "Registra tu peso o perímetros para seguir tu evolución.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    onLogMeasurementClick?.let { logMeasure ->
                        OutlinedButton(
                            onClick = logMeasure,
                            shape = RoundedCornerShape(FitBudDimens.CornerFull),
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Text("+ Registrar medida")
                        }
                    }
                    onImportHevyClick?.let { importHevy ->
                        TextButton(onClick = importHevy) {
                            Text("Importar Hevy")
                        }
                    }
                }
            } else {
                val latestStr = series.latestValue?.let { "%.1f $unitLabel".format(convert(it)) } ?: "--"
                val deltaStr =
                    series.deltaFromStart?.let { d ->
                        val converted = convert(d)
                        val sign = if (converted >= 0) "+" else ""
                        " · Cambio: $sign${"%.1f $unitLabel".format(converted)}"
                    }.orEmpty()
                Text(
                    text = "Actual: $latestStr$deltaStr",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = MaterialTheme.colorScheme.secondary,
                )
                MetricBarChart(
                    title = "${selectedKind.label} ($unitLabel)",
                    buckets = series.buckets.map { b -> b.copy(value = convert(b.value)) },
                    unitLabel = unitLabel,
                )
            }
        }
    }
}

@Composable
private fun BodyMetricChipsRow(
    selectedKind: BodyMetricTrendKind,
    onSelectKind: (BodyMetricTrendKind) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        BodyMetricTrendKind.entries.forEach { kind ->
            FilterChip(
                selected = selectedKind == kind,
                onClick = { onSelectKind(kind) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text(kind.label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
    }
}

private fun bodyMetricUnitLabel(
    kind: BodyMetricTrendKind,
    unitSystem: MeasurementUnitSystem,
): String {
    val isMetric = unitSystem == MeasurementUnitSystem.METRIC
    return when {
        kind == BodyMetricTrendKind.BODY_FAT -> "%"
        kind.isWeight -> if (isMetric) "kg" else "lb"
        else -> if (isMetric) "cm" else "in"
    }
}

private fun convertBodyMetricValue(
    raw: Double,
    kind: BodyMetricTrendKind,
    unitSystem: MeasurementUnitSystem,
): Double {
    val isMetric = unitSystem == MeasurementUnitSystem.METRIC
    return when {
        kind == BodyMetricTrendKind.BODY_FAT -> raw
        kind.isWeight -> UnitConverters.kgToDisplay(raw, unitSystem)
        isMetric -> raw
        else -> UnitConverters.cmToInches(raw)
    }
}

@Composable
private fun EmptyHistoryCard(
    onImportHevyClick: () -> Unit,
    onHomeClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Aún no tienes sesiones en esta ventana de tiempo.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onImportHevyClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = "Importar CSV de Hevy", color = MaterialTheme.colorScheme.onPrimary)
            }
            OutlinedButton(
                onClick = onHomeClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
            ) {
                Text(text = "Ir a Inicio")
            }
        }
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

@Composable
private fun DashboardKpiGrid(
    sessions: List<WorkoutSessionEntity>,
    analytics: PeriodAnalyticsSummary,
    timeWindow: HistoryTimeWindow,
    unitSystem: MeasurementUnitSystem,
) {
    val totalDistanceKm = sessions.sumOf { it.totalDistanceMeters } / 1000.0
    val totalCalories = sessions.sumOf { it.totalEnergyKcal }.roundToInt()
    val hrs = sessions.mapNotNull { it.averageHeartRateBpm }
    val avgHr = if (hrs.isNotEmpty()) "${hrs.average().roundToInt()} bpm" else "--"
    val volumeDisplay = UnitConverters.kgToDisplay(analytics.totalVolumeKg, unitSystem).roundToInt()
    val wUnit = UnitConverters.weightUnitLabel(unitSystem)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Cuadro de Mando (${timeWindow.label})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val deltaParts =
                listOfNotNull(
                    analytics.comparisonDelta.sessionCountDeltaPercent?.let { "Sesiones ${formatSignedPct(it)}" },
                    analytics.comparisonDelta.volumeDeltaPercent?.let { "Volumen ${formatSignedPct(it)}" },
                    analytics.comparisonDelta.durationDeltaPercent?.let { "Tiempo ${formatSignedPct(it)}" },
                )
            if (deltaParts.isNotEmpty()) {
                Text(
                    text = "vs periodo previo: ${deltaParts.joinToString(" · ")}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                MetricReadoutCard("Sesiones", "${analytics.sessionCount}", modifier = Modifier.weight(1f))
                MetricReadoutCard(
                    "Tiempo",
                    formatHumanDuration(analytics.totalDurationMillis / 1000L),
                    modifier = Modifier.weight(1f),
                )
                MetricReadoutCard(
                    "Calorías",
                    if (totalCalories > 0) "$totalCalories" else "--",
                    if (totalCalories > 0) "kcal" else "",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                MetricReadoutCard(
                    "Distancia",
                    "%.2f".format(totalDistanceKm),
                    "km",
                    modifier = Modifier.weight(1f),
                )
                MetricReadoutCard("Volumen", "$volumeDisplay", wUnit, modifier = Modifier.weight(1f))
                MetricReadoutCard("FC Media", avgHr, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ModalityBreakdownBar(sessions: List<WorkoutSessionEntity>) {
    if (sessions.isEmpty()) return
    val rowingCount = sessions.count { it.modality == WorkoutModality.ROWING.name }
    val strengthCount = sessions.count { it.modality == WorkoutModality.STRENGTH.name }
    val otherCount = (sessions.size - rowingCount - strengthCount).coerceAtLeast(0)
    val total = sessions.size.toFloat()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Distribución por Modalidad",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(FitBudDimens.SpaceMd)
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            RoundedCornerShape(FitBudDimens.CornerSm),
                        ),
            ) {
                if (rowingCount > 0) {
                    Box(
                        modifier =
                            Modifier
                                .weight(rowingCount / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.secondary),
                    )
                }
                if (strengthCount > 0) {
                    Box(
                        modifier =
                            Modifier
                                .weight(strengthCount / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary),
                    )
                }
                if (otherCount > 0) {
                    Box(
                        modifier =
                            Modifier
                                .weight(otherCount / total)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.tertiary),
                    )
                }
            }
            Text(
                text = "Remo: $rowingCount · Fuerza: $strengthCount · Otros/Mixto: $otherCount",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PersonalRecordsTableCard(
    sessions: List<WorkoutSessionEntity>,
    unitSystem: MeasurementUnitSystem,
) {
    val maxDist = sessions.maxOfOrNull { it.totalDistanceMeters }?.roundToInt() ?: 0
    val maxKcal = sessions.maxOfOrNull { it.totalEnergyKcal }?.roundToInt()
    val maxVol = UnitConverters.kgToDisplay(sessions.maxOfOrNull { it.totalVolumeKg } ?: 0.0, unitSystem).roundToInt()
    val maxDur = sessions.maxOfOrNull { it.activeDurationMillis } ?: 0L
    val peakHr = sessions.mapNotNull { it.maxHeartRateBpm }.maxOrNull()
    val wUnit = UnitConverters.weightUnitLabel(unitSystem)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "Mejores Marcas del Periodo",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TableRowLine("Mayor distancia en sesión", "$maxDist m")
            TableRowLine("Mayor volumen en sesión", "$maxVol $wUnit")
            TableRowLine("Sesión más larga", formatDurationSeconds(maxDur / 1000L))
            TableRowLine("Mayor gasto calórico", maxKcal?.let { "$it kcal" } ?: "--")
            TableRowLine("Pulso pico registrado", peakHr?.let { "$it bpm" } ?: "--")
        }
    }
}

@Composable
private fun TableRowLine(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = FitBudDimens.SpaceXs),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun formatSignedPct(value: Int): String = if (value >= 0) "+$value%" else "$value%"
