@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.ui.components.CancelWorkoutDialog
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.HeartRateZonePill
import com.fitbud.core.ui.components.MetricReadoutCard
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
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
) {
    val theme =
        (state.activeCourse?.mediaSource as? SceneryMediaSource.Procedural2D)?.theme
            ?: SceneryTheme.NORDIC_FJORD
    var selectedBiome by remember(theme) { mutableStateOf(theme.toDefault3DBiome()) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showCancelDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        if (isLandscape) {
            RowingLandscapeLayout(
                state = state,
                biome = selectedBiome,
                onSelectBiome = { selectedBiome = it },
                onAdjustResistance = onAdjustResistance,
                onTogglePause = onTogglePause,
                onFinishWorkout = onFinishWorkout,
                onCancelClick = { showCancelDialog = true },
                onHomeClick = onHomeClick,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            RowingPortraitLayout(
                state = state,
                biome = selectedBiome,
                onSelectBiome = { selectedBiome = it },
                onAdjustResistance = onAdjustResistance,
                onResetSmartAdjust = onResetSmartAdjust,
                onTogglePause = onTogglePause,
                onRecordSplit = onRecordSplit,
                onFinishWorkout = onFinishWorkout,
                onCancelClick = { showCancelDialog = true },
                onHomeClick = onHomeClick,
                modifier = Modifier.fillMaxSize(),
            )
        }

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

@Composable
private fun RowingLandscapeLayout(
    state: RowingWorkoutUiState,
    biome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit = {},
    onAdjustResistance: (Int) -> Unit = {},
    onTogglePause: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
    onCancelClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Rowing3DViewport(
            biome = biome,
            speedFactor = state.scenerySpeedFactor.toFloat(),
            cadenceSpm = state.cadenceSpm,
            modifier = Modifier.fillMaxSize(),
        )
        RowingLandscapeTopHud(
            state = state,
            biome = biome,
            onSelectBiome = onSelectBiome,
            onCancelClick = onCancelClick,
            onHomeClick = onHomeClick,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(FitBudDimens.SpaceLg),
        )
        RowingLandscapeBottomHud(
            state = state,
            onAdjustResistance = onAdjustResistance,
            onTogglePause = onTogglePause,
            onFinishWorkout = onFinishWorkout,
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(FitBudDimens.SpaceLg),
        )
    }
}

@Composable
private fun RowingLandscapeTopHud(
    state: RowingWorkoutUiState,
    biome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit = {},
    onCancelClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(FitBudDimens.CornerMd), color = FitBudColors.ScrimDark) {
                IconButton(onClick = onHomeClick) {
                    Icon(
                        imageVector = FitBudIcons.Home,
                        contentDescription = "Volver a Inicio",
                        tint = FitBudColors.TextPrimaryDark,
                    )
                }
            }
            MetricReadoutCard(
                label = "Tiempo",
                value = formatDurationSeconds(state.activeDurationMillis / 1000L),
                containerColor = FitBudColors.ScrimDark,
            )
            MetricReadoutCard(
                label = "Distancia",
                value = "${state.distanceMeters.roundToInt()}",
                unit = "m",
                containerColor = FitBudColors.ScrimDark,
            )
            BiomeSelectorBadge(biome = biome, onSelectBiome = onSelectBiome)
        }
        state.resistanceState?.upcomingChange?.let { upcoming ->
            CountdownPill(upcoming.nextEffectiveLevel, upcoming.secondsRemaining.roundToInt())
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeartRateZonePill(
                bpm = state.heartRateBpm,
                zone = state.heartRateZone,
                sourceLabel = if (state.heartRateBpm != null) "Watch" else null,
            )
            Surface(shape = RoundedCornerShape(FitBudDimens.CornerMd), color = FitBudColors.ScrimDark) {
                TextButton(onClick = onCancelClick) {
                    Text("Cancelar", color = FitBudColors.FailureRed)
                }
            }
        }
    }
}

@Composable
private fun BiomeSelectorBadge(
    biome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        Rowing3DBiome.entries.forEach { entry ->
            val selected = entry == biome
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerLg),
                color =
                    if (selected) {
                        FitBudColors.PrimaryEmerald.copy(alpha = 0.88f)
                    } else {
                        FitBudColors.ScrimDark
                    },
                modifier = Modifier.clickable { onSelectBiome(entry) },
            ) {
                Text(
                    text = entry.label,
                    modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXs),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) FitBudColors.BackgroundDark else FitBudColors.TextPrimaryDark,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun RowingLandscapeBottomHud(
    state: RowingWorkoutUiState,
    onAdjustResistance: (Int) -> Unit = {},
    onTogglePause: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                MetricReadoutCard(
                    label = "Ritmo",
                    value = formatPaceSecondsPer500m(state.paceSecondsPer500m),
                    unit = "/500m",
                    containerColor = FitBudColors.ScrimDark,
                )
                MetricReadoutCard("Potencia", "${state.powerWatts.roundToInt()}", "W", FitBudColors.ScrimDark)
                MetricReadoutCard("Cadencia", "${state.cadenceSpm.roundToInt()}", "spm", FitBudColors.ScrimDark)
            }
            state.activeCourse?.let { course ->
                CourseBlockIntensityBar(course, state.resistanceState?.currentBlockIndex ?: 0)
            }
        }
        SmartAdjustControlRow(
            state = state,
            onAdjustResistance = onAdjustResistance,
            onTogglePause = onTogglePause,
            onFinishWorkout = onFinishWorkout,
        )
    }
}

@Composable
private fun RowingPortraitLayout(
    state: RowingWorkoutUiState,
    biome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit = {},
    onAdjustResistance: (Int) -> Unit = {},
    onResetSmartAdjust: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onRecordSplit: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
    onCancelClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(FitBudColors.BackgroundDark)
                .statusBarsPadding()
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        FitBudTopBar(
            title = state.activeCourse?.title ?: "Remo Libre",
            onHomeClick = onHomeClick,
            actions = {
                TextButton(onClick = onCancelClick) {
                    Text("Cancelar", color = FitBudColors.FailureRed)
                }
            },
        )
        Box(modifier = Modifier.fillMaxWidth().height(FitBudDimens.SceneryPortraitHeight)) {
            Rowing3DViewport(
                biome = biome,
                speedFactor = state.scenerySpeedFactor.toFloat(),
                cadenceSpm = state.cadenceSpm,
                modifier = Modifier.fillMaxSize(),
            )
            BiomeSelectorBadge(
                biome = biome,
                onSelectBiome = onSelectBiome,
                modifier = Modifier.align(Alignment.BottomStart).padding(FitBudDimens.SpaceSm),
            )
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(FitBudDimens.SpaceMd)) {
                HeartRateZonePill(
                    bpm = state.heartRateBpm,
                    zone = state.heartRateZone,
                    sourceLabel = if (state.heartRateBpm != null) "Watch" else null,
                )
            }
            state.resistanceState?.upcomingChange?.let { upcoming ->
                Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = FitBudDimens.SpaceMd)) {
                    CountdownPill(upcoming.nextEffectiveLevel, upcoming.secondsRemaining.roundToInt())
                }
            }
        }
        PortraitBodySection(
            state = state,
            onAdjustResistance = onAdjustResistance,
            onResetSmartAdjust = onResetSmartAdjust,
            onTogglePause = onTogglePause,
            onRecordSplit = onRecordSplit,
            onFinishWorkout = onFinishWorkout,
        )
    }
}

@Composable
private fun PortraitBodySection(
    state: RowingWorkoutUiState,
    onAdjustResistance: (Int) -> Unit = {},
    onResetSmartAdjust: () -> Unit = {},
    onTogglePause: () -> Unit = {},
    onRecordSplit: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
) {
    Column(
        modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        state.activeCourse?.let { course ->
            CourseBlockIntensityBar(course, state.resistanceState?.currentBlockIndex ?: 0)
        }
        SmartAdjustBannerIfActive(state, onResetSmartAdjust)
        PortraitMetricsGrid(state)
        SmartAdjustControlRow(state, onAdjustResistance, onTogglePause, onFinishWorkout)
        OutlinedButton(
            onClick = onRecordSplit,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text(text = "Parcial (${state.splits.size})")
        }
    }
}

@Composable
private fun PortraitMetricsGrid(state: RowingWorkoutUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            MetricReadoutCard(
                label = "Ritmo",
                value = formatPaceSecondsPer500m(state.paceSecondsPer500m),
                unit = "/500m",
                modifier = Modifier.weight(1f),
            )
            MetricReadoutCard(
                label = "Potencia",
                value = "${state.powerWatts.roundToInt()}",
                unit = "W",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            MetricReadoutCard(
                label = "Distancia",
                value = "${state.distanceMeters.roundToInt()}",
                unit = "m",
                modifier = Modifier.weight(1f),
            )
            MetricReadoutCard(
                label = "Cadencia",
                value = "${state.cadenceSpm.roundToInt()}",
                unit = "spm",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            MetricReadoutCard(
                label = "Tiempo",
                value = formatDurationSeconds(state.activeDurationMillis / 1000L),
                modifier = Modifier.weight(1f),
            )
            MetricReadoutCard(
                label = "Calorías",
                value = "${state.energyKcal.roundToInt()}",
                unit = "kcal",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SmartAdjustControlRow(
    state: RowingWorkoutUiState,
    onAdjustResistance: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onFinishWorkout: () -> Unit,
) {
    val isPaused = state.sessionState is SessionState.Paused
    val offset = state.resistanceState?.userOffsetSteps ?: 0
    val offsetLabel =
        when {
            offset == 0 -> ""
            offset > 0 -> " · +$offset"
            else -> " · $offset"
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmartAdjustStepButton("−", "Reducir resistencia") { onAdjustResistance(-1) }
        Surface(shape = RoundedCornerShape(FitBudDimens.CornerMd), color = FitBudColors.ScrimDark) {
            Text(
                text = "Nivel ${state.manualResistanceLevel}$offsetLabel",
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = FitBudColors.TextPrimaryDark,
            )
        }
        SmartAdjustStepButton("+", "Aumentar resistencia") { onAdjustResistance(1) }
        OutlinedButton(onClick = onTogglePause, modifier = Modifier.heightIn(min = FitBudDimens.TouchWorkout)) {
            Text(text = if (isPaused) "Reanudar" else "Pausar")
        }
        Button(
            onClick = onFinishWorkout,
            modifier = Modifier.heightIn(min = FitBudDimens.TouchWorkout),
            colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
        ) {
            Text(text = "Fin", color = FitBudColors.BackgroundDark)
        }
    }
}

@Composable
private fun SmartAdjustStepButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier =
            Modifier
                .heightIn(min = FitBudDimens.TouchWorkout)
                .widthIn(min = FitBudDimens.TouchWorkout)
                .semantics { contentDescription = description },
    ) {
        Text(text = symbol, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun CountdownPill(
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
private fun SmartAdjustBannerIfActive(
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
                color = FitBudColors.PrimaryEmerald,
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
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(FitBudDimens.CourseProfileHeight),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.Bottom,
    ) {
        course.blocks.forEach { block ->
            val durationWeight = (block.endOffset - block.startOffset).toFloat().coerceAtLeast(1f)
            val heightFraction = block.normalizedIntensity.toFloat().coerceIn(0.2f, 1f)
            val barColor =
                when {
                    block.blockIndex < activeBlockIndex -> FitBudColors.PrimaryEmerald
                    block.blockIndex == activeBlockIndex -> FitBudColors.WarmupAmber
                    else -> FitBudColors.SurfaceElevatedDark
                }
            Box(
                modifier =
                    Modifier
                        .weight(durationWeight)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(FitBudDimens.CornerSm))
                        .background(barColor),
            )
        }
    }
}

@Composable
fun RowingCourseCatalogSection(
    state: RowingWorkoutUiState,
    allSessions: List<WorkoutSessionEntity> = emptyList(),
    onSelectFilter: (RowingCourseFilter) -> Unit = {},
    onStartCourse: (MachineCourse) -> Unit = {},
    onAddCourseToPlan: (MachineCourse) -> Unit = {},
    onStartFreeRow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var inspectedCourse by remember { mutableStateOf<MachineCourse?>(null) }
    val coordinator = remember { RowingSessionCoordinator() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        CourseFilterChipsRow(selectedFilter = state.selectedFilter, onSelectFilter = onSelectFilter)
        OutlinedButton(
            onClick = onStartFreeRow,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text(text = "Iniciar Remo Libre")
        }
        state.filteredCourses.forEach { course ->
            CourseCatalogItemCard(
                course = course,
                onInspect = { inspectedCourse = course },
                onStartCourse = { onStartCourse(course) },
                onAddToPlan = { onAddCourseToPlan(course) },
            )
        }
    }

    inspectedCourse?.let { course ->
        val stats =
            coordinator.computeCourseThreeMonthStats(
                courseId = course.courseId,
                sessions = allSessions,
                nowUtcMillis = System.currentTimeMillis(),
            )
        RowingCourseDetailModal(
            course = course,
            stats = stats,
            onStartCourse = {
                inspectedCourse = null
                onStartCourse(course)
            },
            onAddToPlan = {
                inspectedCourse = null
                onAddCourseToPlan(course)
            },
            onDismiss = { inspectedCourse = null },
        )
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
private fun CourseCatalogItemCard(
    course: MachineCourse,
    onInspect: () -> Unit,
    onStartCourse: () -> Unit,
    onAddToPlan: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onInspect),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = course.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onInspect) { Text("Detalle") }
            }
            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = FitBudColors.TextSecondaryDark,
            )
            CourseBlockIntensityBar(course = course, activeBlockIndex = -1)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Button(
                    onClick = onStartCourse,
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                    colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
                ) {
                    Text(text = "Iniciar recorrido", color = FitBudColors.BackgroundDark)
                }
                OutlinedButton(
                    onClick = onAddToPlan,
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text("+ Entrenamiento")
                }
            }
        }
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
    val sceneryLabel =
        (course.mediaSource as? SceneryMediaSource.Procedural2D)?.theme?.name?.replace('_', ' ') ?: "LIBRE"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(course.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Text(
                    text = "${course.difficulty.name} · Escenario $sceneryLabel · ${course.blocks.size} bloques",
                    style = MaterialTheme.typography.labelLarge,
                    color = FitBudColors.PrimaryEmerald,
                )
                Text(text = course.description, style = MaterialTheme.typography.bodyMedium)
                CourseBlockIntensityBar(course = course, activeBlockIndex = -1)
                CourseThreeMonthStatsBox(stats = stats)
            }
        },
        confirmButton = {
            Button(
                onClick = onStartCourse,
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text("Iniciar recorrido", color = FitBudColors.BackgroundDark)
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
        color = FitBudColors.SurfaceElevatedDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "Historial últimos 3 meses",
                style = MaterialTheme.typography.titleSmall,
                color = FitBudColors.SupersetCyan,
            )
            if (stats.timesCompleted == 0) {
                Text(
                    text = "Aún no has completado este recorrido en los últimos 3 meses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FitBudColors.TextSecondaryDark,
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
                    color = FitBudColors.TextSecondaryDark,
                )
            }
        }
    }
}
