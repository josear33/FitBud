@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.app

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.hiit.HiitIntervalEngine
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PlateauDeloadEngine
import com.fitbud.core.domain.strength.PlateauEvaluation
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.ActiveSessionMiniBanner
import com.fitbud.core.ui.components.equipmentLabelEs
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.components.muscleLabelEs
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.rowingworkout.CourseBuilderScreen
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.fitbud.feature.rowingworkout.RowingWorkoutScreen
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.strengthworkout.HiitTimerScreen
import com.fitbud.feature.strengthworkout.StrengthProCallbacks
import com.fitbud.feature.strengthworkout.StrengthWorkoutScreen
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import com.fitbud.feature.workouthistory.SeasonChallengesScreen
import kotlin.math.roundToInt

internal var lastSelectedLaunchBiome: Rowing3DBiome? = null

internal enum class ActiveWorkoutOverlay {
    NONE,
    ROWING,
    STRENGTH,
    HIIT,
    CHALLENGES,
    COURSE_BUILDER,
}

@Composable
internal fun RootPlanEditorHost(
    plan: SavedWorkoutPlan,
    runtime: FitBudLiveRuntime,
    onDismiss: () -> Unit,
    onGoHome: () -> Unit,
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    WorkoutPlanEditorScreen(
        initialPlan = plan,
        exerciseCatalog = strengthState.catalog,
        courseCatalog = rowingState.allCourses,
        unitSystem = deviceState.profile.unitSystem,
        onSavePlan = { saved ->
            runtime.saveWorkoutPlan(saved)
            onDismiss()
        },
        onCancelEdit = onDismiss,
        onHomeClick = onGoHome,
    )
}

@Composable
internal fun RootActiveOverlayHost(
    activeOverlay: ActiveWorkoutOverlay,
    runtime: FitBudLiveRuntime,
    onSetOverlay: (ActiveWorkoutOverlay) -> Unit,
    onTabSelected: (RootTab) -> Unit,
    onShareBadgeUri: (Uri) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    when (activeOverlay) {
        ActiveWorkoutOverlay.ROWING ->
            LiveRowingOverlay(
                state = rowingState,
                runtime = runtime,
                onGoHome = {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HOME)
                },
                onCancel = { save ->
                    runtime.cancelRowingSession(saveToHistory = save)
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(if (save) RootTab.HEALTH else RootTab.HOME)
                },
                onFinish = {
                    runtime.finishRowingSession()
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HEALTH)
                },
            )
        ActiveWorkoutOverlay.STRENGTH ->
            LiveStrengthOverlay(
                state = strengthState,
                runtime = runtime,
                deviceState = deviceState,
                onGoHome = {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HOME)
                },
                onSwitchToRowing = { course ->
                    runtime.cancelStrengthSession(saveToHistory = false)
                    runtime.startRowingSession(course)
                    onSetOverlay(ActiveWorkoutOverlay.ROWING)
                },
                onCancel = { save ->
                    runtime.cancelStrengthSession(saveToHistory = save)
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(if (save) RootTab.HEALTH else RootTab.HOME)
                },
                onFinished = {
                    runtime.confirmStrengthCompletion()
                    val course = runtime.consumePendingMixedRowingCourse()
                    if (course != null) {
                        onSetOverlay(ActiveWorkoutOverlay.ROWING)
                    } else {
                        onSetOverlay(ActiveWorkoutOverlay.NONE)
                        onTabSelected(RootTab.HEALTH)
                    }
                },
            )
        ActiveWorkoutOverlay.HIIT -> {
            val activeHiit by runtime.activeHiitPlan.collectAsState()
            HiitTimerScreen(
                initialPlan = activeHiit ?: HiitIntervalEngine.presetTabata(),
                onAudioCue = runtime::emitAudioCue,
                onCompleteSession = { plan, elapsed ->
                    runtime.completeHiitSession(plan, elapsed)
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HEALTH)
                },
                onExit = {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HOME)
                },
            )
        }
        ActiveWorkoutOverlay.CHALLENGES -> {
            val historyState by runtime.history.uiState.collectAsState()
            val challenges = remember(historyState.allSessions) { computeMonthlyChallenges(historyState.allSessions) }
            SeasonChallengesScreen(
                challenges = challenges,
                onShareBadgeUri = onShareBadgeUri,
                onHomeClick = {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HOME)
                },
            )
        }
        ActiveWorkoutOverlay.COURSE_BUILDER ->
            CourseBuilderScreen(
                onSaveCourse = { course ->
                    runtime.rowing.addGeneratedCourse(course)
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.TRAIN)
                },
                onCancel = {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.TRAIN)
                },
            )
        ActiveWorkoutOverlay.NONE -> Unit
    }
}

@Composable
internal fun MixedWorkoutContinueDialog(
    onStartRowing: () -> Unit,
    onSkip: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onSkip,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Siguiente bloque: Remo", color = MaterialTheme.colorScheme.secondary) },
        text = {
            Text(
                text =
                    "Has terminado los ejercicios de fuerza de tu entrenamiento mixto. " +
                        "¿Continuamos con el recorrido de remo?",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onStartRowing,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Iniciar remo", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text("Terminar aquí") } },
    )
}

@Composable
internal fun MinimizedSessionBannerHost(
    minimizedRowing: Boolean,
    rowingState: RowingWorkoutUiState,
    strengthState: StrengthWorkoutUiState,
    deviceState: DeviceDiscoveryUiState,
    onResumeOverlay: (ActiveWorkoutOverlay) -> Unit,
) {
    if (minimizedRowing) {
        ActiveSessionMiniBanner(
            title = rowingState.activeCourse?.title ?: "Remo Libre",
            elapsedText = formatDurationSeconds(rowingState.activeDurationMillis / 1000L),
            liveMetricText = formatPaceSecondsPer500m(rowingState.paceSecondsPer500m) + " /500m",
            onResumeClick = { onResumeOverlay(ActiveWorkoutOverlay.ROWING) },
        )
    } else {
        val weightUnit = UnitConverters.weightUnitLabel(deviceState.profile.unitSystem)
        val vol =
            UnitConverters.kgToDisplay(
                strengthState.totalVolumeKg,
                deviceState.profile.unitSystem,
            ).roundToInt()
        ActiveSessionMiniBanner(
            title = strengthState.customSessionTitle ?: strengthState.activeRoutine?.name ?: "Fuerza en curso",
            elapsedText = "${strengthState.completedSetCount} series",
            liveMetricText = "$vol $weightUnit",
            onResumeClick = { onResumeOverlay(ActiveWorkoutOverlay.STRENGTH) },
        )
    }
}

@Composable
private fun LiveRowingOverlay(
    state: RowingWorkoutUiState,
    runtime: FitBudLiveRuntime,
    onGoHome: () -> Unit,
    onCancel: (Boolean) -> Unit,
    onFinish: () -> Unit,
) {
    val skyPhase by runtime.rowing.skyPhase.collectAsState()
    val zoneLock by runtime.rowing.zoneLockState.collectAsState()
    val hybridState by runtime.hybridWorkoutState.collectAsState()
    RowingWorkoutScreen(
        state = state,
        skyPhase = skyPhase,
        zoneLockDecision = zoneLock,
        hybridState = hybridState,
        initialBiome = lastSelectedLaunchBiome,
        onAdjustResistance = runtime::adjustRowingResistance,
        onResetSmartAdjust = runtime::resetRowingSmartAdjust,
        onTogglePause = runtime::toggleRowingPause,
        onRecordSplit = runtime.rowing::recordManualSplit,
        onFinishWorkout = onFinish,
        onCancelWorkout = onCancel,
        onHomeClick = onGoHome,
    )
}

@Composable
private fun LiveStrengthOverlay(
    state: StrengthWorkoutUiState,
    runtime: FitBudLiveRuntime,
    deviceState: DeviceDiscoveryUiState,
    onGoHome: () -> Unit = {},
    onSwitchToRowing: (MachineCourse) -> Unit = {},
    onCancel: (Boolean) -> Unit = {},
    onFinished: () -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val plateInv by runtime.plateInventory.collectAsState()
    val pinnedNotes by runtime.pinnedExerciseNotes.collectAsState()
    val allSets by runtime.allStrengthSets.collectAsState()
    val readiness by runtime.readinessSnapshot.collectAsState()
    val plateauMap = remember(allSets, readiness.score) { computePlateauMap(allSets, readiness.score) }
    var showAddPicker by remember { mutableStateOf(false) }

    StrengthWorkoutScreen(
        state = state.copy(plateauByExerciseId = plateauMap),
        unitSystem = deviceState.profile.unitSystem,
        onToggleSetCompleted = runtime::toggleStrengthSetCompleted,
        onUpdateSetWeightAndReps = runtime::updateStrengthSetWeightAndReps,
        onCycleSetType = runtime::cycleStrengthSetType,
        onSelectSetType = runtime::updateStrengthSetType,
        onAddSet = { entryId -> runtime.strength.addSet(entryId, StrengthSetType.NORMAL) },
        onAdjustRestTimer = runtime.strength::adjustRestTimer,
        onSkipRestTimer = runtime.strength::skipRestTimer,
        onAddExerciseClick = { showAddPicker = true },
        onFinishWorkout = {
            runtime.finishStrengthSession()
            if (!runtime.strength.uiState.value.pendingRoutineUpdatePrompt) {
                onFinished()
            }
        },
        onCancelWorkout = onCancel,
        onHomeClick = onGoHome,
        onDismissRoutinePrompt = { onFinished() },
        onDeleteSet = runtime.strength::deleteSet,
        onRestoreSet = runtime.strength::restoreSet,
        onToggleSuperset = runtime.strength::toggleSupersetWithNext,
        recentSetsByExerciseId = remember(allSets) { allSets.groupBy { it.exerciseId } },
        proCallbacks =
            StrengthProCallbacks(
                plateInventory = plateInv,
                pinnedNotesByExerciseId = pinnedNotes,
                onApplyPlateWeightKg = { entryId, setId, weightKg ->
                    val currentReps =
                        state.entries
                            .find { it.entryId == entryId }
                            ?.sets
                            ?.find { it.setId == setId }
                            ?.reps
                    runtime.updateStrengthSetWeightAndReps(entryId, setId, weightKg, currentReps)
                },
                onGenerateWarmups = { entryId, workingKg ->
                    runtime.strength.addWarmupSets(entryId, workingKg)
                },
                onSwapExercise = runtime::swapStrengthExercise,
                onSaveExerciseNotes = runtime::saveExerciseNotes,
                onUpdateSetRpe = runtime::updateStrengthSetRpe,
            ),
    )

    if (showAddPicker) {
        QuickAddActivityModal(
            exercises = state.catalog,
            courses = rowingState.allCourses,
            onAddStrengthExercise = { exercise, restSets, restAfter ->
                runtime.addStrengthExerciseToActiveSession(exercise.exerciseId, restSets, restAfter)
                showAddPicker = false
            },
            onSelectRowingCourse = { course ->
                showAddPicker = false
                onSwitchToRowing(course)
            },
            onDismiss = { showAddPicker = false },
        )
    }
}

@Composable
private fun QuickAddActivityModal(
    exercises: List<ExerciseDefinition>,
    courses: List<MachineCourse>,
    onAddStrengthExercise: (ExerciseDefinition, Int, Int) -> Unit,
    onSelectRowingCourse: (MachineCourse) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showRowingTab by remember { mutableStateOf(false) }
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var selectedEquipment by remember { mutableStateOf<EquipmentType?>(null) }
    var restSetsText by remember {
        mutableStateOf(QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS.toString())
    }
    var restAfterText by remember {
        mutableStateOf(QuickStrengthDefaults.DEFAULT_REST_AFTER_EXERCISE_SECONDS.toString())
    }

    val filteredExercises =
        remember(exercises, query, selectedMuscle, selectedEquipment) {
            exercises.filter { ex ->
                (query.isBlank() || ex.name.contains(query, ignoreCase = true)) &&
                    (selectedMuscle == null || ex.primaryMuscle == selectedMuscle) &&
                    (selectedEquipment == null || ex.equipment == selectedEquipment)
            }
        }
    val filteredCourses =
        remember(courses, query) {
            courses.filter { c -> query.isBlank() || c.title.contains(query, ignoreCase = true) }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Añadir ejercicio o recorrido", color = MaterialTheme.colorScheme.secondary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                    FilterChip(
                        selected = !showRowingTab,
                        onClick = { showRowingTab = false },
                        label = { Text("Fuerza (${exercises.size})") },
                    )
                    FilterChip(
                        selected = showRowingTab,
                        onClick = { showRowingTab = true },
                        label = { Text("Remo (${courses.size})") },
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar por nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!showRowingTab) {
                    Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                        OutlinedTextField(
                            value = restSetsText,
                            onValueChange = { restSetsText = it.filter(Char::isDigit) },
                            label = { Text("Desc. series (s)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = restAfterText,
                            onValueChange = { restAfterText = it.filter(Char::isDigit) },
                            label = { Text("Desc. fin ej. (s)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
                    ) {
                        (listOf(null) + MuscleGroup.entries.filterNot { it == MuscleGroup.CARDIO }).forEach { m ->
                            FilterChip(
                                selected = selectedMuscle == m,
                                onClick = { selectedMuscle = m },
                                label = { Text(m?.let(::muscleLabelEs) ?: "Todos") },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
                    ) {
                        (listOf(null) + EquipmentType.entries.filterNot { it == EquipmentType.OTHER }).forEach { eq ->
                            FilterChip(
                                selected = selectedEquipment == eq,
                                onClick = { selectedEquipment = eq },
                                label = { Text(eq?.let(::equipmentLabelEs) ?: "Todo equipo") },
                            )
                        }
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = FitBudDimens.SceneryPortraitHeight)) {
                    if (!showRowingTab) {
                        items(filteredExercises, key = { it.exerciseId }) { ex ->
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = FitBudDimens.SpaceXs)
                                        .clickable {
                                            val restSets = restSetsText.toIntOrNull() ?: 90
                                            val restAfter = restAfterText.toIntOrNull() ?: 120
                                            onAddStrengthExercise(ex, restSets, restAfter)
                                        },
                                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(FitBudDimens.SpaceSm)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${muscleLabelEs(ex.primaryMuscle)} · ${equipmentLabelEs(ex.equipment)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredCourses, key = { it.courseId }) { course ->
                            Surface(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = FitBudDimens.SpaceXs)
                                        .clickable { onSelectRowingCourse(course) },
                                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(FitBudDimens.SpaceSm)) {
                                    Text(
                                        text = course.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = course.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

private fun computePlateauMap(
    allSets: List<StrengthSetLogEntity>,
    readinessScore: Int,
): Map<String, PlateauEvaluation> =
    allSets
        .filter { it.isCompleted && (it.weightKg ?: 0.0) > 0.0 && (it.reps ?: 0) > 0 }
        .groupBy { it.exerciseId }
        .mapValues { (_, sets) ->
            val est1Rms =
                sets
                    .groupBy { it.sessionId }
                    .values
                    .mapNotNull { sessionSets ->
                        sessionSets.maxOfOrNull { s ->
                            val w = s.weightKg ?: 0.0
                            val r = s.reps ?: 0
                            w * (1.0 + r / 30.0)
                        }
                    }
            PlateauDeloadEngine.evaluate(
                recentEstimated1RmKg = est1Rms,
                recentReadinessScores = List(3) { readinessScore },
            )
        }
