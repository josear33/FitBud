@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.app.runtime.LaunchedPlanModality
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.ActiveSessionMiniBanner
import com.fitbud.core.ui.components.ConnectivityStatusPill
import com.fitbud.core.ui.components.VisualHeroBanner
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.feature.devicediscovery.AppThemePreference
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryScreen
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.devicediscovery.UserProfileScreen
import com.fitbud.feature.rowingworkout.CourseBlockIntensityBar
import com.fitbud.feature.rowingworkout.RowingCourseCatalogSection
import com.fitbud.feature.rowingworkout.RowingCourseFilter
import com.fitbud.feature.rowingworkout.RowingWorkoutScreen
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.strengthworkout.ExerciseCatalogSection
import com.fitbud.feature.strengthworkout.StrengthWorkoutScreen
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import com.fitbud.feature.workouthistory.WorkoutHistoryScreen
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.roundToInt

private enum class RootTab(
    val label: String,
    val icon: ImageVector,
) {
    TRAIN("Entrenar", FitBudIcons.Train),
    EXPLORE("Explorar", FitBudIcons.Explore),
    HISTORY("Historial", FitBudIcons.History),
    DEVICES("Dispositivos", FitBudIcons.Devices),
    PROFILE("Perfil", FitBudIcons.Profile),
}

private enum class ActiveWorkoutOverlay {
    NONE,
    ROWING,
    STRENGTH,
}

private sealed interface ExploreAddTarget {
    data class Exercise(val exerciseId: String, val label: String) : ExploreAddTarget

    data class Course(val courseId: String, val label: String) : ExploreAddTarget
}

@Composable
fun FitBudApp(
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()

    var currentTab by remember { mutableStateOf(RootTab.TRAIN) }
    var activeOverlay by remember { mutableStateOf(ActiveWorkoutOverlay.NONE) }
    var editingPlan by remember { mutableStateOf<SavedWorkoutPlan?>(null) }

    LaunchedEffect(strengthState.restTimerState) {
        if (strengthState.restTimerState is RestTimerState.Running) {
            delay(1000L)
            runtime.strength.tickRestTimer(1)
        }
    }

    val minimizedRowing =
        activeOverlay != ActiveWorkoutOverlay.ROWING &&
            (rowingState.sessionState == SessionState.Active || rowingState.sessionState is SessionState.Paused)
    val minimizedStrength =
        activeOverlay != ActiveWorkoutOverlay.STRENGTH &&
            strengthState.sessionId != null &&
            !strengthState.sessionFinished

    BackHandler(enabled = editingPlan != null || activeOverlay != ActiveWorkoutOverlay.NONE) {
        if (editingPlan != null) {
            editingPlan = null
        } else {
            activeOverlay = ActiveWorkoutOverlay.NONE
        }
    }

    FitBudRootContent(
        editingPlan = editingPlan,
        activeOverlay = activeOverlay,
        currentTab = currentTab,
        minimizedRowing = minimizedRowing,
        minimizedStrength = minimizedStrength,
        runtime = runtime,
        onTabSelected = { currentTab = it },
        onSetOverlay = { activeOverlay = it },
        onSetEditingPlan = { editingPlan = it },
        onRequestPermissions = onRequestPermissions,
        onRequestExportJson = onRequestExportJson,
    )
}

@Composable
private fun FitBudRootContent(
    editingPlan: SavedWorkoutPlan? = null,
    activeOverlay: ActiveWorkoutOverlay = ActiveWorkoutOverlay.NONE,
    currentTab: RootTab = RootTab.TRAIN,
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    runtime: FitBudLiveRuntime,
    onTabSelected: (RootTab) -> Unit = {},
    onSetOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    onSetEditingPlan: (SavedWorkoutPlan?) -> Unit = {},
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
) {
    when {
        editingPlan != null ->
            RootPlanEditorHost(
                plan = editingPlan,
                runtime = runtime,
                onDismiss = { onSetEditingPlan(null) },
                onGoHome = {
                    onSetEditingPlan(null)
                    onTabSelected(RootTab.TRAIN)
                },
            )
        activeOverlay != ActiveWorkoutOverlay.NONE ->
            RootActiveOverlayHost(
                activeOverlay = activeOverlay,
                runtime = runtime,
                onSetOverlay = onSetOverlay,
                onTabSelected = onTabSelected,
            )
        else ->
            RootMainScaffoldHost(
                currentTab = currentTab,
                minimizedRowing = minimizedRowing,
                minimizedStrength = minimizedStrength,
                runtime = runtime,
                onTabSelected = onTabSelected,
                onSetOverlay = onSetOverlay,
                onSetEditingPlan = onSetEditingPlan,
                onRequestPermissions = onRequestPermissions,
                onRequestExportJson = onRequestExportJson,
            )
    }
}

@Composable
private fun RootPlanEditorHost(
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
private fun RootActiveOverlayHost(
    activeOverlay: ActiveWorkoutOverlay,
    runtime: FitBudLiveRuntime,
    onSetOverlay: (ActiveWorkoutOverlay) -> Unit,
    onTabSelected: (RootTab) -> Unit,
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    if (activeOverlay == ActiveWorkoutOverlay.ROWING) {
        LiveRowingOverlay(
            state = rowingState,
            runtime = runtime,
            onGoHome = {
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(RootTab.TRAIN)
            },
            onCancel = { save ->
                runtime.cancelRowingSession(saveToHistory = save)
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(if (save) RootTab.HISTORY else RootTab.TRAIN)
            },
            onFinish = {
                runtime.finishRowingSession()
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(RootTab.HISTORY)
            },
        )
    } else if (activeOverlay == ActiveWorkoutOverlay.STRENGTH) {
        LiveStrengthOverlay(
            state = strengthState,
            runtime = runtime,
            deviceState = deviceState,
            onGoHome = {
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(RootTab.TRAIN)
            },
            onCancel = { save ->
                runtime.cancelStrengthSession(saveToHistory = save)
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(if (save) RootTab.HISTORY else RootTab.TRAIN)
            },
            onFinished = {
                runtime.confirmStrengthCompletion()
                val course = runtime.consumePendingMixedRowingCourse()
                if (course != null) {
                    onSetOverlay(ActiveWorkoutOverlay.ROWING)
                } else {
                    onSetOverlay(ActiveWorkoutOverlay.NONE)
                    onTabSelected(RootTab.HISTORY)
                }
            },
        )
    }
}

@Composable
private fun RootMainScaffoldHost(
    currentTab: RootTab = RootTab.TRAIN,
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    runtime: FitBudLiveRuntime,
    onTabSelected: (RootTab) -> Unit = {},
    onSetOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    onSetEditingPlan: (SavedWorkoutPlan?) -> Unit = {},
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
) {
    val strengthState by runtime.strength.uiState.collectAsState()
    val pendingMixedCourseId by runtime.pendingMixedRowingCourseId.collectAsState()

    FitBudMainScaffold(
        currentTab = currentTab,
        onTabSelected = onTabSelected,
        runtime = runtime,
        onRequestPermissions = onRequestPermissions,
        onRequestExportJson = onRequestExportJson,
        onEditPlan = onSetEditingPlan,
        minimizedRowing = minimizedRowing,
        minimizedStrength = minimizedStrength,
        onResumeOverlay = onSetOverlay,
    )
    if (pendingMixedCourseId != null && strengthState.sessionFinished) {
        MixedWorkoutContinueDialog(
            onStartRowing = {
                if (runtime.consumePendingMixedRowingCourse() != null) {
                    onSetOverlay(ActiveWorkoutOverlay.ROWING)
                }
            },
            onSkip = runtime::dismissPendingMixedRowingCourse,
        )
    }
}

@Composable
private fun MixedWorkoutContinueDialog(
    onStartRowing: () -> Unit,
    onSkip: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Siguiente bloque: Remo") },
        text = {
            Text(
                "Has terminado los ejercicios de fuerza de tu entrenamiento mixto. " +
                    "¿Continuamos con el recorrido de remo?",
            )
        },
        confirmButton = {
            Button(
                onClick = onStartRowing,
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text("Iniciar remo", color = FitBudColors.BackgroundDark)
            }
        },
        dismissButton = { TextButton(onClick = onSkip) { Text("Terminar aquí") } },
    )
}

@Composable
private fun FitBudMainScaffold(
    currentTab: RootTab,
    onTabSelected: (RootTab) -> Unit,
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    onResumeOverlay: (ActiveWorkoutOverlay) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    Scaffold(
        bottomBar = {
            FitBudBottomBar(
                currentTab = currentTab,
                onTabSelected = onTabSelected,
                minimizedRowing = minimizedRowing,
                minimizedStrength = minimizedStrength,
                rowingState = rowingState,
                strengthState = strengthState,
                deviceState = deviceState,
                onResumeOverlay = onResumeOverlay,
            )
        },
    ) { innerPadding ->
        FitBudTabBody(
            currentTab = currentTab,
            onGoHome = { onTabSelected(RootTab.TRAIN) },
            runtime = runtime,
            onRequestPermissions = onRequestPermissions,
            onRequestExportJson = onRequestExportJson,
            onEditPlan = onEditPlan,
            onOpenOverlay = onResumeOverlay,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        )
    }
}

@Composable
private fun FitBudTabBody(
    currentTab: RootTab,
    onGoHome: () -> Unit = {},
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val historyState by runtime.history.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    Box(modifier = modifier) {
        when (currentTab) {
            RootTab.TRAIN -> TrainTabContent(runtime, onEditPlan, onOpenOverlay)
            RootTab.EXPLORE -> ExploreTabContent(runtime, onGoHome, onOpenOverlay)
            RootTab.HISTORY ->
                WorkoutHistoryScreen(
                    state = historyState,
                    unitSystem = deviceState.profile.unitSystem,
                    onSelectFilter = runtime.history::selectFilter,
                    onSelectTimeWindow = runtime.history::selectTimeWindow,
                    onExportJsonClick = onRequestExportJson,
                    onDeleteSession = runtime::softDeleteHistorySession,
                    onHomeClick = onGoHome,
                )
            RootTab.DEVICES -> DevicesTabContent(runtime, onRequestPermissions, onGoHome)
            RootTab.PROFILE ->
                UserProfileScreen(
                    state = deviceState,
                    onSaveProfile = { updated ->
                        runtime.updatePhysiologyProfile(updated, DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR)
                    },
                    onHomeClick = onGoHome,
                )
        }
    }
}

@Composable
private fun TrainTabContent(
    runtime: FitBudLiveRuntime,
    onEditPlan: (SavedWorkoutPlan) -> Unit,
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit,
) {
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val rowingState by runtime.rowing.uiState.collectAsState()
    val savedPlans by runtime.savedPlans.collectAsState()

    TrainHubScreen(
        hasMachine = deviceState.connectedMachineId != null,
        hasWatch = deviceState.connectedWearableId != null,
        featuredCourse = rowingState.allCourses.firstOrNull(),
        savedPlans = savedPlans,
        onCreateNewPlan = {
            val now = System.currentTimeMillis()
            onEditPlan(
                SavedWorkoutPlan(
                    planId = UUID.randomUUID().toString(),
                    name = "Nuevo entrenamiento",
                    activities = emptyList(),
                    createdAtUtcEpochMillis = now,
                    updatedAtUtcEpochMillis = now,
                ),
            )
        },
        onEditPlan = onEditPlan,
        onDeletePlan = { plan -> runtime.deleteWorkoutPlan(plan.planId) },
        onStartPlan = { plan ->
            when (runtime.startWorkoutFromPlan(plan)) {
                LaunchedPlanModality.STRENGTH -> onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                LaunchedPlanModality.ROWING -> onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                null -> Unit
            }
        },
        onStartCourse = { course ->
            runtime.startRowingSession(course)
            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
        },
        onStartEmptyStrength = {
            runtime.startStrengthSession(null)
            onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
        },
    )
}

@Composable
private fun ExploreTabContent(
    runtime: FitBudLiveRuntime,
    onGoHome: () -> Unit,
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit,
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val historyState by runtime.history.uiState.collectAsState()
    val allStrengthSets by runtime.allStrengthSets.collectAsState()
    val savedPlans by runtime.savedPlans.collectAsState()

    var pendingAddTarget by remember { mutableStateOf<ExploreAddTarget?>(null) }

    ExploreScreen(
        rowingState = rowingState,
        strengthState = strengthState,
        deviceState = deviceState,
        allSessions = historyState.allSessions,
        allStrengthSets = allStrengthSets,
        onHomeClick = onGoHome,
        onRowingFilter = runtime.rowing::selectFilter,
        onStartCourse = { course ->
            runtime.startRowingSession(course)
            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
        },
        onStartFreeRow = {
            runtime.startRowingSession(null)
            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
        },
        onQuickStartExercise = { exercise ->
            runtime.startQuickStrengthExercise(exercise.exerciseId)
            onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
        },
        onAddExerciseToPlan = { ex ->
            pendingAddTarget = ExploreAddTarget.Exercise(ex.exerciseId, ex.name)
        },
        onAddCourseToPlan = { c ->
            pendingAddTarget = ExploreAddTarget.Course(c.courseId, c.title)
        },
        onStrengthQuery = { query ->
            runtime.strength.filterCatalog(query, strengthState.selectedMuscle, strengthState.selectedEquipment)
        },
        onStrengthMuscle = { muscle ->
            runtime.strength.filterCatalog(strengthState.searchQuery, muscle, strengthState.selectedEquipment)
        },
    )

    pendingAddTarget?.let { target ->
        ExplorePlanPickerOverlay(
            target = target,
            savedPlans = savedPlans,
            runtime = runtime,
            onDismiss = { pendingAddTarget = null },
        )
    }
}

@Composable
private fun ExplorePlanPickerOverlay(
    target: ExploreAddTarget,
    savedPlans: List<SavedWorkoutPlan>,
    runtime: FitBudLiveRuntime,
    onDismiss: () -> Unit,
) {
    val targetLabel =
        when (target) {
            is ExploreAddTarget.Exercise -> target.label
            is ExploreAddTarget.Course -> target.label
        }
    SelectPlanDialog(
        targetName = targetLabel,
        plans = savedPlans,
        onSelectPlan = { plan ->
            when (target) {
                is ExploreAddTarget.Exercise -> runtime.addExerciseToPlan(plan.planId, target.exerciseId)
                is ExploreAddTarget.Course -> runtime.addCourseToPlan(plan.planId, target.courseId)
            }
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun SelectPlanDialog(
    targetName: String,
    plans: List<SavedWorkoutPlan>,
    onSelectPlan: (SavedWorkoutPlan) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir a entrenamiento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                Text(text = "Elige entrenamiento para «$targetName»:", style = MaterialTheme.typography.bodyMedium)
                if (plans.isEmpty()) {
                    Text(
                        text = "No tienes entrenamientos guardados. Crea uno en Entrenar primero.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FitBudColors.TextSecondaryDark,
                    )
                } else {
                    plans.forEach { plan ->
                        TextButton(onClick = { onSelectPlan(plan) }, modifier = Modifier.fillMaxWidth()) {
                            Text(text = plan.name, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun DevicesTabContent(
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit,
    onGoHome: () -> Unit,
) {
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    DeviceDiscoveryScreen(
        state = deviceState,
        onToggleScan = {
            if (deviceState.permissionStatus != BlePermissionStatus.GRANTED) {
                onRequestPermissions()
            } else {
                runtime.toggleBleScan()
            }
        },
        onConnectDevice = runtime::connectDevice,
        onDisconnectDevice = runtime::disconnectDevice,
        onToggleFavorite = runtime::toggleFavorite,
        onPreferencesChange = { unit, autoPause ->
            runtime.updatePreferences(unit, autoPause, AppThemePreference.DARK)
        },
        onHomeClick = onGoHome,
    )
}

@Composable
private fun FitBudBottomBar(
    currentTab: RootTab,
    onTabSelected: (RootTab) -> Unit,
    rowingState: RowingWorkoutUiState,
    strengthState: StrengthWorkoutUiState,
    deviceState: DeviceDiscoveryUiState,
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    onResumeOverlay: (ActiveWorkoutOverlay) -> Unit = {},
) {
    Column {
        if (minimizedRowing) {
            ActiveSessionMiniBanner(
                title = rowingState.activeCourse?.title ?: "Remo Libre",
                elapsedText = formatDurationSeconds(rowingState.activeDurationMillis / 1000L),
                liveMetricText = formatPaceSecondsPer500m(rowingState.paceSecondsPer500m) + " /500m",
                onResumeClick = { onResumeOverlay(ActiveWorkoutOverlay.ROWING) },
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd),
            )
        } else if (minimizedStrength) {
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
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd),
            )
        }
        NavigationBar(containerColor = FitBudColors.SurfaceDark) {
            RootTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = currentTab == tab,
                    onClick = { onTabSelected(tab) },
                    icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                    label = { Text(text = tab.label) },
                )
            }
        }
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
    RowingWorkoutScreen(
        state = state,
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
    onCancel: (Boolean) -> Unit = {},
    onFinished: () -> Unit = {},
) {
    StrengthWorkoutScreen(
        state = state,
        unitSystem = deviceState.profile.unitSystem,
        onToggleSetCompleted = runtime::toggleStrengthSetCompleted,
        onUpdateSetWeightAndReps = runtime::updateStrengthSetWeightAndReps,
        onCycleSetType = runtime::cycleStrengthSetType,
        onAddSet = { entryId -> runtime.strength.addSet(entryId, StrengthSetType.NORMAL) },
        onAdjustRestTimer = runtime.strength::adjustRestTimer,
        onSkipRestTimer = runtime.strength::skipRestTimer,
        onAddExerciseClick = { runtime.strength.addExercise("ex_db_hammer_curl", restTimerSeconds = 60) },
        onFinishWorkout = {
            runtime.finishStrengthSession()
            if (!runtime.strength.uiState.value.pendingRoutineUpdatePrompt) {
                onFinished()
            }
        },
        onCancelWorkout = onCancel,
        onHomeClick = onGoHome,
        onDismissRoutinePrompt = { onFinished() },
    )
}

@Composable
private fun TrainHubScreen(
    hasMachine: Boolean,
    hasWatch: Boolean,
    featuredCourse: MachineCourse?,
    savedPlans: List<SavedWorkoutPlan>,
    onCreateNewPlan: () -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    onDeletePlan: (SavedWorkoutPlan) -> Unit = {},
    onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    onStartCourse: (MachineCourse) -> Unit = {},
    onStartEmptyStrength: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item {
            VisualHeroBanner(
                title = "FitBud · Tu sesión de hoy",
                subtitle = "Combina máquinas FTMS, Wear OS y entrenamientos de fuerza en tiempo real",
                badgeText = "Entrenar",
            )
        }
        item { TrainConnectivityRow(hasMachine = hasMachine, hasWatch = hasWatch) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Entrenamientos guardados", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onCreateNewPlan) { Text("+ Crear") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                savedPlans.forEach { plan ->
                    SavedPlanHubCard(
                        plan = plan,
                        onStart = { onStartPlan(plan) },
                        onEdit = { onEditPlan(plan) },
                        onDelete = { onDeletePlan(plan) },
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onStartEmptyStrength,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(text = "+ Entreno rápido vacío")
            }
        }
        featuredCourse?.let { course ->
            item { FeaturedCourseCard(course = course, onStartCourse = { onStartCourse(course) }) }
        }
    }
}

@Composable
private fun TrainConnectivityRow(
    hasMachine: Boolean,
    hasWatch: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        ConnectivityStatusPill(
            label = if (hasMachine) "Máquina BLE · Conectada" else "Sin máquina BLE",
            connected = hasMachine,
            modifier = Modifier.weight(1f),
        )
        ConnectivityStatusPill(
            label = if (hasWatch) "Pixel Watch · Listo" else "Watch no conectado",
            connected = hasWatch,
            accentColor = FitBudColors.SecondaryTeal,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SavedPlanHubCard(
    plan: SavedWorkoutPlan,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val strengthCount = plan.activities.count { it is WorkoutPlanActivity.StrengthActivity }
    val rowingCount = plan.activities.count { it is WorkoutPlanActivity.RowingCourseActivity }
    val summary =
        buildList {
            if (strengthCount > 0) add("$strengthCount fuerza")
            if (rowingCount > 0) add("$rowingCount remo")
        }.joinToString(" · ").ifEmpty { "Sin actividades" }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Row(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = plan.name, style = MaterialTheme.typography.titleMedium)
                Text(text = summary, style = MaterialTheme.typography.bodySmall, color = FitBudColors.TextSecondaryDark)
            }
            IconButton(onClick = onEdit) {
                Icon(imageVector = FitBudIcons.Edit, contentDescription = "Editar", tint = FitBudColors.SupersetCyan)
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = FitBudIcons.Delete, contentDescription = "Eliminar", tint = FitBudColors.FailureRed)
            }
            Button(
                onClick = onStart,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text(text = "Iniciar", color = FitBudColors.BackgroundDark)
            }
        }
    }
}

@Composable
private fun FeaturedCourseCard(
    course: MachineCourse,
    onStartCourse: () -> Unit,
) {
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
                text = "Remo guiado destacado",
                style = MaterialTheme.typography.labelMedium,
                color = FitBudColors.PrimaryEmerald,
            )
            Text(text = course.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = course.description,
                style = MaterialTheme.typography.bodyMedium,
                color = FitBudColors.TextSecondaryDark,
            )
            CourseBlockIntensityBar(course = course, activeBlockIndex = -1)
            Button(
                onClick = onStartCourse,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text(text = "Iniciar recorrido", color = FitBudColors.BackgroundDark)
            }
        }
    }
}

@Composable
private fun ExploreScreen(
    rowingState: RowingWorkoutUiState,
    strengthState: StrengthWorkoutUiState,
    deviceState: DeviceDiscoveryUiState,
    allSessions: List<com.fitbud.core.data.db.WorkoutSessionEntity>,
    allStrengthSets: List<com.fitbud.core.data.db.StrengthSetLogEntity>,
    onHomeClick: () -> Unit = {},
    onRowingFilter: (RowingCourseFilter) -> Unit = {},
    onStartCourse: (MachineCourse) -> Unit = {},
    onStartFreeRow: () -> Unit = {},
    onQuickStartExercise: (com.fitbud.core.domain.strength.ExerciseDefinition) -> Unit = {},
    onAddExerciseToPlan: (com.fitbud.core.domain.strength.ExerciseDefinition) -> Unit = {},
    onAddCourseToPlan: (MachineCourse) -> Unit = {},
    onStrengthQuery: (String) -> Unit = {},
    onStrengthMuscle: (MuscleGroup?) -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        com.fitbud.core.ui.components.FitBudTopBar(title = "Explorar", onHomeClick = onHomeClick)
        LazyColumn(
            modifier = Modifier.weight(1f).padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceLg),
        ) {
            item { Text(text = "Recorridos de Remo", style = MaterialTheme.typography.titleLarge) }
            item {
                RowingCourseCatalogSection(
                    state = rowingState,
                    allSessions = allSessions,
                    onSelectFilter = onRowingFilter,
                    onStartCourse = onStartCourse,
                    onAddCourseToPlan = onAddCourseToPlan,
                    onStartFreeRow = onStartFreeRow,
                )
            }
            item { Text(text = "Catálogo de Fuerza", style = MaterialTheme.typography.titleLarge) }
            item {
                ExerciseCatalogSection(
                    state = strengthState,
                    unitSystem = deviceState.profile.unitSystem,
                    allStrengthSets = allStrengthSets,
                    onQueryChange = onStrengthQuery,
                    onSelectMuscle = onStrengthMuscle,
                    onQuickStartExercise = onQuickStartExercise,
                    onAddExerciseToPlan = onAddExerciseToPlan,
                )
            }
        }
    }
}
