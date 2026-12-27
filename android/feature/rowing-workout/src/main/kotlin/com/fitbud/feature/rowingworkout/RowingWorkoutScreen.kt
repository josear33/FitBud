@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.courses.ErgZoneLockDecision
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.programs.HybridWorkoutState
import com.fitbud.core.ui.components.CancelWorkoutDialog
import com.fitbud.core.ui.components.courseDifficultyLabelEs
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.components.sceneryThemeLabelEs
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import com.fitbud.feature.rowingworkout.engine3d.WorkoutSkyPhase
import kotlin.math.roundToInt

@Composable
fun RowingWorkoutScreen(
    state: RowingWorkoutUiState,
    onAdjustResistance: (Int) -> Unit = {},
    onResetSmartAdjust: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onRecordSplit: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
    onCancelWorkout: (saveToHistory: Boolean) -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    skyPhase: WorkoutSkyPhase = WorkoutSkyPhase.MAIN_WORK,
    zoneLockDecision: ErgZoneLockDecision? = null,
    hybridState: HybridWorkoutState? = null,
    initialBiome: Rowing3DBiome? = null,
) {
    var showCancelDialog by rememberSaveable { mutableStateOf(false) }
    val callbacks =
        RowingWorkoutCallbacks(
            onAdjustResistance = onAdjustResistance,
            onResetSmartAdjust = onResetSmartAdjust,
            onTogglePause = onTogglePause,
            onRecordSplit = onRecordSplit,
            onFinishWorkout = onFinishWorkout,
            onCancelWorkout = { showCancelDialog = true },
            onHomeClick = onHomeClick,
        )

    Box(modifier = modifier.fillMaxSize()) {
        RowingWorkoutSceneAndHud(
            state = state,
            callbacks = callbacks,
            extras = RowingSceneExtras(skyPhase, zoneLockDecision, hybridState, initialBiome),
        )
        if (showCancelDialog) {
            CancelWorkoutDialog(
                onSaveAndCancel = {
                    showCancelDialog = false
                    onCancelWorkout(true)
                },
                onDiscard = {
                    showCancelDialog = false
                    onCancelWorkout(false)
                },
                onKeepTraining = { showCancelDialog = false },
            )
        }
    }
}

private data class RowingWorkoutCallbacks(
    val onAdjustResistance: (Int) -> Unit,
    val onResetSmartAdjust: () -> Unit,
    val onTogglePause: () -> Unit,
    val onRecordSplit: () -> Unit,
    val onFinishWorkout: () -> Unit,
    val onCancelWorkout: () -> Unit,
    val onHomeClick: () -> Unit,
)

private data class RowingSceneExtras(
    val skyPhase: WorkoutSkyPhase,
    val zoneLockDecision: ErgZoneLockDecision?,
    val hybridState: HybridWorkoutState?,
    val initialBiome: Rowing3DBiome?,
)

@Composable
private fun RowingWorkoutSceneAndHud(
    state: RowingWorkoutUiState,
    callbacks: RowingWorkoutCallbacks,
    extras: RowingSceneExtras,
) {
    val theme = (state.activeCourse?.mediaSource as? SceneryMediaSource.Procedural2D)?.theme
    var selectedBiome by rememberSaveable(theme, extras.initialBiome) {
        mutableStateOf(extras.initialBiome ?: theme.toDefault3DBiome())
    }
    val effectiveCadence = if (state.cadenceSpm > 0.5) state.cadenceSpm else 22.0
    val effectiveSpeed = if (state.cadenceSpm > 0.5) state.scenerySpeedFactor.toFloat() else 0.75f

    Box(modifier = Modifier.fillMaxSize()) {
        Rowing3DViewport(
            biome = selectedBiome,
            speedFactor = effectiveSpeed,
            cadenceSpm = effectiveCadence,
            skyPhase = extras.skyPhase,
            ghostDeltaMeters = state.ghostPacerState?.deltaMeters?.toFloat(),
            modifier = Modifier.fillMaxSize(),
        )
        Rowing3DHudOverlay(
            hudState =
                RowingHudOverlayState(
                    workoutState = state,
                    selectedBiome = selectedBiome,
                    effectiveCadenceSpm = effectiveCadence,
                    zoneLockDecision = extras.zoneLockDecision,
                    hybridState = extras.hybridState,
                ),
            actions =
                RowingHudActions(
                    onSelectBiome = { selectedBiome = it },
                    onAdjustResistance = callbacks.onAdjustResistance,
                    onResetSmartAdjust = callbacks.onResetSmartAdjust,
                    onTogglePause = callbacks.onTogglePause,
                    onRecordSplit = callbacks.onRecordSplit,
                    onFinishWorkout = callbacks.onFinishWorkout,
                    onCancelWorkout = callbacks.onCancelWorkout,
                    onHomeClick = callbacks.onHomeClick,
                ),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun CountdownPill(
    nextLevel: Int,
    secondsRemaining: Int,
) {
    Surface(
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        color = FitBudColors.ScrimDark,
    ) {
        Text(
            text = "Nivel $nextLevel en ${secondsRemaining}s",
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.Bold,
            color = FitBudColors.WarmupAmber,
        )
    }
}

@Composable
internal fun SmartAdjustBannerIfActive(
    state: RowingWorkoutUiState,
    onResetSmartAdjust: () -> Unit,
) {
    val offset = state.resistanceState?.userOffsetSteps ?: 0
    if (offset != 0) {
        val signed = if (offset > 0) "+$offset" else "$offset"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Plan ajustado ($signed)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            OutlinedButton(
                onClick = onResetSmartAdjust,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(text = "Restablecer plan")
            }
        }
    }
}

@Composable
fun CourseBlockIntensityBar(
    course: MachineCourse,
    activeBlockIndex: Int,
    modifier: Modifier = Modifier,
    barHeight: Dp = FitBudDimens.CourseProfileHeight,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.Bottom,
    ) {
        course.blocks.forEach { block ->
            val durationWeight = (block.endOffset - block.startOffset).toFloat().coerceAtLeast(1f)
            val heightFraction = block.normalizedIntensity.toFloat().coerceIn(0.2f, 1f)
            val barColor =
                when {
                    block.blockIndex < activeBlockIndex -> MaterialTheme.colorScheme.primary
                    block.blockIndex == activeBlockIndex -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
            Box(
                modifier =
                    Modifier
                        .weight(durationWeight)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(FitBudDimens.CornerXs))
                        .background(barColor),
            )
        }
    }
}

@Composable
fun RowingCourseCatalogSection(
    state: RowingWorkoutUiState,
    allSessions: List<WorkoutSessionEntity> = emptyList(),
    isGeneratingAiCourse: Boolean = false,
    onGenerateAiCourse: (AiRowingCourseRequest, Boolean) -> Unit = { _, _ -> },
    onSelectFilter: (RowingCourseFilter) -> Unit = {},
    onStartCourse: (MachineCourse) -> Unit = {},
    onAddCourseToPlan: (MachineCourse) -> Unit = {},
    onStartFreeRow: () -> Unit = {},
    onCreateCourseClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var inspectedCourse by remember { mutableStateOf<MachineCourse?>(null) }
    var showAiDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        CourseFilterChipsRow(selectedFilter = state.selectedFilter, onSelectFilter = onSelectFilter)
        CourseCatalogActionButtons(
            isGeneratingAiCourse = isGeneratingAiCourse,
            onOpenAiDialog = { showAiDialog = true },
            onCreateCourseClick = onCreateCourseClick,
            onStartFreeRow = onStartFreeRow,
        )
        state.filteredCourses.forEach { course ->
            CourseCatalogItemCard(
                course = course,
                onInspect = { inspectedCourse = course },
                onStartCourse = { onStartCourse(course) },
                onAddToPlan = { onAddCourseToPlan(course) },
            )
        }
    }

    RowingCatalogModalsHost(
        showAiDialog = showAiDialog,
        isGeneratingAiCourse = isGeneratingAiCourse,
        inspectedCourse = inspectedCourse,
        allSessions = allSessions,
        onGenerateAiCourse = { request, autoStart ->
            showAiDialog = false
            onGenerateAiCourse(request, autoStart)
        },
        onDismissAiDialog = { showAiDialog = false },
        onStartCourse = { course ->
            inspectedCourse = null
            onStartCourse(course)
        },
        onAddCourseToPlan = { course ->
            inspectedCourse = null
            onAddCourseToPlan(course)
        },
        onDismissInspect = { inspectedCourse = null },
    )
}

@Composable
private fun RowingCatalogModalsHost(
    showAiDialog: Boolean = false,
    isGeneratingAiCourse: Boolean = false,
    inspectedCourse: MachineCourse? = null,
    allSessions: List<WorkoutSessionEntity> = emptyList(),
    onGenerateAiCourse: (AiRowingCourseRequest, Boolean) -> Unit = { _, _ -> },
    onDismissAiDialog: () -> Unit = {},
    onStartCourse: (MachineCourse) -> Unit = {},
    onAddCourseToPlan: (MachineCourse) -> Unit = {},
    onDismissInspect: () -> Unit = {},
) {
    if (showAiDialog) {
        AiRowingCourseDialog(
            isGenerating = isGeneratingAiCourse,
            onGenerate = onGenerateAiCourse,
            onDismiss = onDismissAiDialog,
        )
    }

    inspectedCourse?.let { course ->
        val coordinator = remember { RowingSessionCoordinator(courses = emptyList()) }
        val stats =
            coordinator.computeCourseThreeMonthStats(
                courseId = course.courseId,
                sessions = allSessions,
                nowUtcMillis = System.currentTimeMillis(),
            )
        RowingCourseDetailModal(
            course = course,
            stats = stats,
            onStartCourse = { onStartCourse(course) },
            onAddToPlan = { onAddCourseToPlan(course) },
            onDismiss = onDismissInspect,
        )
    }
}

@Composable
private fun CourseCatalogActionButtons(
    isGeneratingAiCourse: Boolean,
    onOpenAiDialog: () -> Unit,
    onCreateCourseClick: (() -> Unit)?,
    onStartFreeRow: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
        Button(
            onClick = onOpenAiDialog,
            enabled = !isGeneratingAiCourse,
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(
                text = if (isGeneratingAiCourse) "Generando con IA..." else "Generar recorrido con IA",
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            onCreateCourseClick?.let { openBuilder ->
                OutlinedButton(
                    onClick = openBuilder,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                ) {
                    Text(text = "+ Personalizado", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onStartFreeRow,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
            ) {
                Text(text = "Remo Libre", maxLines = 1)
            }
        }
    }
}

@Composable
private fun CourseFilterChipsRow(
    selectedFilter: RowingCourseFilter,
    onSelectFilter: (RowingCourseFilter) -> Unit,
) {
    val filters =
        listOf(
            RowingCourseFilter.ALL to "Todos",
            RowingCourseFilter.DISTANCE to "Distancia",
            RowingCourseFilter.TIME to "Tiempo",
            RowingCourseFilter.FREE_ROW to "Remo Libre",
        )
    Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        filters.forEach { (filter, label) ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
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
private fun CourseCatalogItemCard(
    course: MachineCourse,
    onInspect: () -> Unit,
    onStartCourse: () -> Unit,
    onAddToPlan: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onInspect),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            CourseCatalogTitleRow(title = course.title)
            if (course.courseId.startsWith("course_ai_")) {
                Surface(
                    shape = RoundedCornerShape(FitBudDimens.CornerXs),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "IA · AUTO-RESISTENCIA",
                        modifier =
                            Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CourseBlockIntensityBar(course = course, activeBlockIndex = -1)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                OutlinedButton(
                    onClick = onStartCourse,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                ) {
                    Text(text = "Iniciar", color = MaterialTheme.colorScheme.primary)
                }
                TextButton(
                    onClick = onAddToPlan,
                    modifier = Modifier.heightIn(min = 42.dp),
                ) {
                    Text("+ Plan")
                }
            }
        }
    }
}

@Composable
private fun CourseCatalogTitleRow(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun RowingCourseDetailModal(
    course: MachineCourse,
    stats: RowingCourseThreeMonthStats,
    onStartCourse: () -> Unit,
    onAddToPlan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sceneryRaw = (course.mediaSource as? SceneryMediaSource.Procedural2D)?.theme?.name ?: "FREE"
    val sceneryLabel = if (sceneryRaw == "FREE") "Libre" else sceneryThemeLabelEs(sceneryRaw)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(course.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Text(
                    text =
                        "${courseDifficultyLabelEs(course.difficulty)} · " +
                            "Escenario $sceneryLabel · ${course.blocks.size} bloques",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(text = course.description, style = MaterialTheme.typography.bodyMedium)
                CourseBlockIntensityBar(course = course, activeBlockIndex = -1)
                CourseThreeMonthStatsBox(stats = stats)
            }
        },
        confirmButton = {
            Button(
                onClick = onStartCourse,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Iniciar recorrido", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(onClick = onAddToPlan) { Text("+ Entrenamiento") }
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

@Composable
private fun CourseThreeMonthStatsBox(stats: RowingCourseThreeMonthStats) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "Historial últimos 3 meses",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (stats.timesCompleted == 0) {
                Text(
                    text = "Aún no has completado este recorrido en los últimos 3 meses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Completado: ${stats.timesCompleted} veces · ${stats.totalDistanceMeters.roundToInt()} m",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                val paceTxt = formatPaceSecondsPer500m(stats.averagePaceSecondsPer500m)
                Text(
                    text = "Ritmo medio: $paceTxt/500m · FC media: ${stats.averageHeartRateBpm ?: "--"} bpm",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
