@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.app.runtime.LaunchedPlanModality
import com.fitbud.app.runtime.WorkoutRecommendation
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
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
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryScreen
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.devicediscovery.UserProfileScreen
import com.fitbud.feature.rowingworkout.RowingCourseCatalogSection
import com.fitbud.feature.rowingworkout.RowingCourseFilter
import com.fitbud.feature.rowingworkout.RowingWorkoutScreen
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.strengthworkout.ExerciseCatalogSection
import com.fitbud.feature.strengthworkout.StrengthWorkoutScreen
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import com.fitbud.feature.workouthistory.WorkoutHistoryScreen
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

private enum class RootTab(
    val label: String,
    val icon: ImageVector,
) {
    TRAIN("Inicio", FitBudIcons.Train),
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
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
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
        onRequestGoogleSignIn = onRequestGoogleSignIn,
        onRequestSyncDrive = onRequestSyncDrive,
        onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
        onSendBleLogsEmail = onSendBleLogsEmail,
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
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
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
                onRequestGoogleSignIn = onRequestGoogleSignIn,
                onRequestSyncDrive = onRequestSyncDrive,
                onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
                onSendBleLogsEmail = onSendBleLogsEmail,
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
            onSwitchToRowing = { course ->
                runtime.cancelStrengthSession(saveToHistory = false)
                runtime.startRowingSession(course)
                onSetOverlay(ActiveWorkoutOverlay.ROWING)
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
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
) {
    val strengthState by runtime.strength.uiState.collectAsState()
    val pendingMixedCourseId by runtime.pendingMixedRowingCourseId.collectAsState()

    FitBudMainScaffold(
        currentTab = currentTab,
        onTabSelected = onTabSelected,
        runtime = runtime,
        onRequestPermissions = onRequestPermissions,
        onRequestExportJson = onRequestExportJson,
        onRequestGoogleSignIn = onRequestGoogleSignIn,
        onRequestSyncDrive = onRequestSyncDrive,
        onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
        onSendBleLogsEmail = onSendBleLogsEmail,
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
        containerColor = FitBudColors.SurfaceDark,
        title = { Text("Siguiente bloque: Remo", color = FitBudColors.HudGlowCyan) },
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
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    onResumeOverlay: (ActiveWorkoutOverlay) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (currentTab == RootTab.TRAIN) {
                FloatingActionButton(
                    onClick = {
                        runtime.startStrengthSession(null)
                        onResumeOverlay(ActiveWorkoutOverlay.STRENGTH)
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = FitBudIcons.Add,
                        contentDescription = "Entreno rápido",
                    )
                }
            }
        },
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
            onNavigateToTab = onTabSelected,
            runtime = runtime,
            onRequestPermissions = onRequestPermissions,
            onRequestExportJson = onRequestExportJson,
            onRequestGoogleSignIn = onRequestGoogleSignIn,
            onRequestSyncDrive = onRequestSyncDrive,
            onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
            onSendBleLogsEmail = onSendBleLogsEmail,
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
    onNavigateToTab: (RootTab) -> Unit = {},
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val historyState by runtime.history.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    Box(modifier = modifier) {
        when (currentTab) {
            RootTab.TRAIN ->
                TrainTabContent(
                    runtime = runtime,
                    onOpenExplore = { onNavigateToTab(RootTab.EXPLORE) },
                    onOpenOverlay = onOpenOverlay,
                )
            RootTab.EXPLORE ->
                ExploreTabContent(
                    runtime = runtime,
                    onGoHome = onGoHome,
                    onEditPlan = onEditPlan,
                    onOpenOverlay = onOpenOverlay,
                )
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
            RootTab.DEVICES ->
                DevicesTabContent(
                    runtime = runtime,
                    onRequestPermissions = onRequestPermissions,
                    onSendBleLogsEmail = onSendBleLogsEmail,
                    onGoHome = onGoHome,
                )
            RootTab.PROFILE ->
                UserProfileScreen(
                    state = deviceState,
                    onSaveProfile = { updated ->
                        runtime.updatePhysiologyProfile(updated, DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR)
                    },
                    onPreferencesChange = { unit, autoPause ->
                        runtime.updatePreferences(unit, autoPause, deviceState.themePreference)
                    },
                    onToggleTheme = { theme ->
                        runtime.updatePreferences(deviceState.weightUnit, deviceState.autoPauseEnabled, theme)
                    },
                    onGoogleSignIn = onRequestGoogleSignIn,
                    onGoogleSignOut = runtime::signOutGoogle,
                    onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
                    onRefreshHealthConnect = runtime::refreshHealthConnect,
                    onToggleDriveAutoSync = runtime::toggleDriveAutoSync,
                    onSyncDriveNow = onRequestSyncDrive,
                    onHomeClick = onGoHome,
                )
        }
    }
}

@Composable
private fun TrainTabContent(
    runtime: FitBudLiveRuntime,
    onOpenExplore: () -> Unit,
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit,
) {
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val rowingState by runtime.rowing.uiState.collectAsState()
    val historyState by runtime.history.uiState.collectAsState()
    val savedPlans by runtime.savedPlans.collectAsState()
    val recommendation by runtime.recommendation.collectAsState()

    val userName =
        deviceState.profile.displayName.ifBlank {
            deviceState.googleAccount.displayName
        }

    TrainHubScreen(
        data =
            TrainHubData(
                userName = userName,
                hasMachine = deviceState.connectedMachineId != null,
                hasWatch = deviceState.connectedWearableId != null,
                unitSystem = deviceState.profile.unitSystem,
                allSessions = historyState.allSessions,
                allCourses = rowingState.allCourses,
                savedPlans = savedPlans,
                recommendation = recommendation,
            ),
        callbacks =
            TrainHubCallbacks(
                onRefreshRecommendation = runtime::refreshRecommendation,
                onStartRecommendation = { rec ->
                    when (rec) {
                        is WorkoutRecommendation.RowingCourseRec -> {
                            runtime.startRowingSession(rec.course)
                            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        }
                        is WorkoutRecommendation.GeneratedStrengthRec -> {
                            when (runtime.startWorkoutFromPlan(rec.plan)) {
                                LaunchedPlanModality.STRENGTH -> onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                                LaunchedPlanModality.ROWING -> onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                                null -> Unit
                            }
                        }
                    }
                },
                onOpenExplore = onOpenExplore,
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
            ),
    )
}

@Composable
private fun ExploreTabContent(
    runtime: FitBudLiveRuntime,
    onGoHome: () -> Unit,
    onEditPlan: (SavedWorkoutPlan) -> Unit,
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
        data =
            ExploreData(
                rowingState = rowingState,
                strengthState = strengthState,
                deviceState = deviceState,
                allSessions = historyState.allSessions,
                allStrengthSets = allStrengthSets,
                savedPlans = savedPlans,
            ),
        callbacks =
            ExploreCallbacks(
                onHomeClick = onGoHome,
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
                    runtime.strength.filterCatalog(
                        query,
                        strengthState.selectedMuscle,
                        strengthState.selectedEquipment,
                    )
                },
                onStrengthMuscle = { muscle ->
                    runtime.strength.filterCatalog(
                        strengthState.searchQuery,
                        muscle,
                        strengthState.selectedEquipment,
                    )
                },
                onStrengthEquipment = { eq ->
                    runtime.strength.filterCatalog(
                        strengthState.searchQuery,
                        strengthState.selectedMuscle,
                        eq,
                    )
                },
            ),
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
        containerColor = FitBudColors.SurfaceDark,
        title = { Text("Añadir a entrenamiento", color = FitBudColors.HudGlowCyan) },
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
    onSendBleLogsEmail: () -> Unit,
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
        onReconnectKnownDevice = runtime::reconnectKnownDevice,
        onRemoveKnownDevice = runtime::removeKnownDevice,
        onSendBleLogsEmail = onSendBleLogsEmail,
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
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            RootTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = currentTab == tab,
                    onClick = { onTabSelected(tab) },
                    icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                    label = { Text(text = tab.label) },
                    colors =
                        NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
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
    onSwitchToRowing: (MachineCourse) -> Unit = {},
    onCancel: (Boolean) -> Unit = {},
    onFinished: () -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    var showAddPicker by remember { mutableStateOf(false) }

    StrengthWorkoutScreen(
        state = state,
        unitSystem = deviceState.profile.unitSystem,
        onToggleSetCompleted = runtime::toggleStrengthSetCompleted,
        onUpdateSetWeightAndReps = runtime::updateStrengthSetWeightAndReps,
        onCycleSetType = runtime::cycleStrengthSetType,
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
            courses.filter { c ->
                query.isBlank() || c.title.contains(query, ignoreCase = true)
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FitBudColors.SurfaceDark,
        title = { Text("Añadir ejercicio o recorrido", color = FitBudColors.HudGlowCyan) },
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
                                label = { Text(m?.name?.lowercase()?.replace('_', ' ') ?: "Todos") },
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
                                label = { Text(eq?.name?.lowercase()?.replace('_', ' ') ?: "Todo equipo") },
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
                                color = FitBudColors.SurfaceElevatedDark,
                            ) {
                                Column(modifier = Modifier.padding(FitBudDimens.SpaceSm)) {
                                    Text(text = ex.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${ex.primaryMuscle.name} · ${ex.equipment.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FitBudColors.TextSecondaryDark,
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
                                color = FitBudColors.SurfaceElevatedDark,
                            ) {
                                Column(modifier = Modifier.padding(FitBudDimens.SpaceSm)) {
                                    Text(text = course.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = course.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FitBudColors.TextSecondaryDark,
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

private data class FrequentWorkoutItem(
    val title: String,
    val modality: String,
    val count: Int,
    val matchedPlan: SavedWorkoutPlan? = null,
    val matchedCourse: MachineCourse? = null,
)

private data class MonthlyActivitySummary(
    val sessionsCount: Int,
    val totalMinutes: Int,
    val totalMeters: Int,
    val totalVolumeKg: Double,
)

private fun computeMonthlySummary(sessions: List<WorkoutSessionEntity>): MonthlyActivitySummary {
    val cal = Calendar.getInstance()
    val currentYear = cal.get(Calendar.YEAR)
    val currentMonth = cal.get(Calendar.MONTH)
    val monthSessions =
        sessions.filter { session ->
            cal.timeInMillis = session.startedAtUtcMillis
            cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth
        }
    return MonthlyActivitySummary(
        sessionsCount = monthSessions.size,
        totalMinutes = (monthSessions.sumOf { it.activeDurationMillis } / 60_000L).toInt(),
        totalMeters = monthSessions.sumOf { it.totalDistanceMeters ?: 0.0 }.roundToInt(),
        totalVolumeKg = monthSessions.sumOf { it.totalVolumeKg ?: 0.0 },
    )
}

private fun computeFrequentWorkouts(
    sessions: List<WorkoutSessionEntity>,
    savedPlans: List<SavedWorkoutPlan>,
    courses: List<MachineCourse>,
): List<FrequentWorkoutItem> {
    if (sessions.isEmpty()) {
        return savedPlans.take(3).map { plan ->
            FrequentWorkoutItem(
                title = plan.name,
                modality = "PLAN GUARDADO",
                count = 0,
                matchedPlan = plan,
            )
        }
    }
    return sessions
        .groupBy { session ->
            val label = session.courseTitle?.takeIf { it.isNotBlank() } ?: session.modality
            label to session.modality
        }.entries
        .sortedByDescending { it.value.size }
        .take(4)
        .map { (key, list) ->
            val (title, modality) = key
            FrequentWorkoutItem(
                title = title,
                modality = modality,
                count = list.size,
                matchedPlan = savedPlans.firstOrNull { it.name.equals(title, ignoreCase = true) },
                matchedCourse = courses.firstOrNull { it.title.equals(title, ignoreCase = true) },
            )
        }
}

private data class TrainHubData(
    val userName: String,
    val hasMachine: Boolean,
    val hasWatch: Boolean,
    val unitSystem: MeasurementUnitSystem,
    val allSessions: List<WorkoutSessionEntity>,
    val allCourses: List<MachineCourse>,
    val savedPlans: List<SavedWorkoutPlan>,
    val recommendation: WorkoutRecommendation? = null,
)

private data class TrainHubCallbacks(
    val onRefreshRecommendation: () -> Unit = {},
    val onStartRecommendation: (WorkoutRecommendation) -> Unit = {},
    val onOpenExplore: () -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartCourse: (MachineCourse) -> Unit = {},
    val onStartEmptyStrength: () -> Unit = {},
)

@Composable
private fun TrainHubScreen(
    data: TrainHubData,
    callbacks: TrainHubCallbacks,
) {
    val monthlySummary = remember(data.allSessions) { computeMonthlySummary(data.allSessions) }
    val frequentWorkouts =
        remember(data.allSessions, data.savedPlans, data.allCourses) {
            computeFrequentWorkouts(data.allSessions, data.savedPlans, data.allCourses)
        }
    val greeting =
        if (data.userName.isNotBlank()) {
            "¡Hola, ${data.userName}!"
        } else {
            "¡Bienvenido a FitBud!"
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item {
            VisualHeroBanner(
                title = greeting,
                subtitle = "Tu resumen del mes y la sesión recomendada por IA",
                badgeText = "FitBud · Inicio",
            )
        }
        item { TrainConnectivityRow(hasMachine = data.hasMachine, hasWatch = data.hasWatch) }
        item {
            MonthlyActivitySummaryCard(
                summary = monthlySummary,
                unitSystem = data.unitSystem,
            )
        }
        data.recommendation?.let { rec ->
            item {
                RecommendationCard(
                    recommendation = rec,
                    onStart = { callbacks.onStartRecommendation(rec) },
                    onRefresh = callbacks.onRefreshRecommendation,
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (data.allSessions.isEmpty()) "Accesos rápidos" else "Tus entrenamientos frecuentes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = callbacks.onOpenExplore) {
                    Text(text = "Explorar catálogo")
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                frequentWorkouts.forEach { item ->
                    FrequentWorkoutCard(
                        item = item,
                        onStart = {
                            when {
                                item.matchedPlan != null -> callbacks.onStartPlan(item.matchedPlan)
                                item.matchedCourse != null -> callbacks.onStartCourse(item.matchedCourse)
                                item.modality == WorkoutModality.ROWING.name && data.allCourses.isNotEmpty() ->
                                    callbacks.onStartCourse(data.allCourses.first())
                                else -> callbacks.onStartEmptyStrength()
                            }
                        },
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                Button(
                    onClick = callbacks.onStartEmptyStrength,
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(text = "+ Entreno rápido", color = MaterialTheme.colorScheme.onPrimary)
                }
                OutlinedButton(
                    onClick = callbacks.onOpenExplore,
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(text = "Ver todos los planes")
                }
            }
        }
    }
}

@Composable
private fun MonthlyActivitySummaryCard(
    summary: MonthlyActivitySummary,
    unitSystem: MeasurementUnitSystem,
) {
    val volValue = UnitConverters.kgToDisplay(summary.totalVolumeKg, unitSystem).roundToInt()
    val volUnit = UnitConverters.weightUnitLabel(unitSystem)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "ACTIVIDAD DEL MES EN CURSO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                MonthKpiTile(label = "Sesiones", value = "${summary.sessionsCount}", modifier = Modifier.weight(1f))
                MonthKpiTile(label = "Tiempo", value = "${summary.totalMinutes} min", modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                MonthKpiTile(label = "Remo", value = "${summary.totalMeters} m", modifier = Modifier.weight(1f))
                MonthKpiTile(label = "Fuerza", value = "$volValue $volUnit", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MonthKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FrequentWorkoutCard(
    item: FrequentWorkoutItem,
    onStart: () -> Unit,
) {
    val badgeText =
        if (item.count > 0) {
            "${item.count} sesiones · ${item.modality}"
        } else {
            item.modality
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onStart,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = "Iniciar", color = MaterialTheme.colorScheme.onPrimary)
            }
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

    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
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
private fun RecommendationCard(
    recommendation: WorkoutRecommendation,
    onStart: () -> Unit,
    onRefresh: () -> Unit,
) {
    val recShape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = recShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                Text(
                    text = "RECOMENDACIÓN DEL DÍA · ${recommendation.sourceLabel.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = onRefresh) { Text("Otra sugerencia") }
            }
            Text(text = recommendation.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = recommendation.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = FitBudColors.TextSecondaryDark,
            )
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text(text = "Iniciar recomendación", color = FitBudColors.BackgroundDark)
            }
        }
    }
}

private data class ExploreData(
    val rowingState: RowingWorkoutUiState,
    val strengthState: StrengthWorkoutUiState,
    val deviceState: DeviceDiscoveryUiState,
    val allSessions: List<WorkoutSessionEntity>,
    val allStrengthSets: List<com.fitbud.core.data.db.StrengthSetLogEntity>,
    val savedPlans: List<SavedWorkoutPlan>,
)

private data class ExploreCallbacks(
    val onHomeClick: () -> Unit = {},
    val onCreateNewPlan: () -> Unit = {},
    val onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    val onDeletePlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onRowingFilter: (RowingCourseFilter) -> Unit = {},
    val onStartCourse: (MachineCourse) -> Unit = {},
    val onStartFreeRow: () -> Unit = {},
    val onQuickStartExercise: (com.fitbud.core.domain.strength.ExerciseDefinition) -> Unit = {},
    val onAddExerciseToPlan: (com.fitbud.core.domain.strength.ExerciseDefinition) -> Unit = {},
    val onAddCourseToPlan: (MachineCourse) -> Unit = {},
    val onStrengthQuery: (String) -> Unit = {},
    val onStrengthMuscle: (MuscleGroup?) -> Unit = {},
    val onStrengthEquipment: (EquipmentType?) -> Unit = {},
)

@Composable
private fun ExploreScreen(
    data: ExploreData,
    callbacks: ExploreCallbacks,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        com.fitbud.core.ui.components.FitBudTopBar(title = "Explorar", onHomeClick = callbacks.onHomeClick)
        LazyColumn(
            modifier = Modifier.weight(1f).padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceLg),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "Planes guardados", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = callbacks.onCreateNewPlan) {
                        Text(text = "+ Crear plan")
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                    data.savedPlans.forEach { plan ->
                        SavedPlanHubCard(
                            plan = plan,
                            onStart = { callbacks.onStartPlan(plan) },
                            onEdit = { callbacks.onEditPlan(plan) },
                            onDelete = { callbacks.onDeletePlan(plan) },
                        )
                    }
                }
            }
            item { Text(text = "Recorridos de Remo", style = MaterialTheme.typography.titleLarge) }
            item {
                RowingCourseCatalogSection(
                    state = data.rowingState,
                    allSessions = data.allSessions,
                    onSelectFilter = callbacks.onRowingFilter,
                    onStartCourse = callbacks.onStartCourse,
                    onAddCourseToPlan = callbacks.onAddCourseToPlan,
                    onStartFreeRow = callbacks.onStartFreeRow,
                )
            }
            item { Text(text = "Catálogo de Fuerza", style = MaterialTheme.typography.titleLarge) }
            item {
                ExerciseCatalogSection(
                    state = data.strengthState,
                    unitSystem = data.deviceState.profile.unitSystem,
                    allStrengthSets = data.allStrengthSets,
                    onQueryChange = callbacks.onStrengthQuery,
                    onSelectMuscle = callbacks.onStrengthMuscle,
                    onSelectEquipment = callbacks.onStrengthEquipment,
                    onQuickStartExercise = callbacks.onQuickStartExercise,
                    onAddExerciseToPlan = callbacks.onAddExerciseToPlan,
                )
            }
        }
    }
}
