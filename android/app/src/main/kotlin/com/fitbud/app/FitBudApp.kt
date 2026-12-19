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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.app.runtime.LaunchedPlanModality
import com.fitbud.app.runtime.WorkoutRecommendation
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.analytics.ReadinessEngine
import com.fitbud.core.domain.analytics.ReadinessInputs
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.domain.audio.StrengthRestCueEngine
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.hiit.HiitIntervalEngine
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
import com.fitbud.core.ui.components.AutoDismissNotificationModal
import com.fitbud.core.ui.components.ConnectivityStatusPill
import com.fitbud.core.ui.components.ReadinessBadgeCard
import com.fitbud.core.ui.components.VisualHeroBanner
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.components.techGridBackground
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryScreen
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.devicediscovery.HevyProfileImportState
import com.fitbud.feature.devicediscovery.UserProfileScreen
import com.fitbud.feature.rowingworkout.RowingCourseCatalogSection
import com.fitbud.feature.rowingworkout.RowingCourseFilter
import com.fitbud.feature.rowingworkout.RowingWorkoutScreen
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.strengthworkout.ExerciseCatalogFiltersHeader
import com.fitbud.feature.strengthworkout.ExerciseCatalogItemCard
import com.fitbud.feature.strengthworkout.ExerciseDetailDialogHost
import com.fitbud.feature.strengthworkout.HiitTimerScreen
import com.fitbud.feature.strengthworkout.StrengthProCallbacks
import com.fitbud.feature.strengthworkout.StrengthWorkoutScreen
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import com.fitbud.feature.workouthistory.WorkoutHistoryScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

private const val PROFILE_VITALS_REFRESH_MS = 20_000L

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
    HIIT,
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
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val actionFeedback by runtime.actionFeedback.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(RootTab.TRAIN) }
    var activeOverlay by rememberSaveable { mutableStateOf(ActiveWorkoutOverlay.NONE) }
    var editingPlan by remember { mutableStateOf<SavedWorkoutPlan?>(null) }
    var lastCountdownSecond by remember { mutableIntStateOf(-1) }
    var restCueCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentTab) {
        if (currentTab == RootTab.PROFILE) {
            while (true) {
                runtime.refreshLiveVitals(userInitiated = false)
                delay(PROFILE_VITALS_REFRESH_MS)
            }
        }
    }

    LaunchedEffect(strengthState.restTimerState) {
        when (val timer = strengthState.restTimerState) {
            is RestTimerState.Running -> {
                if (timer.remainingSeconds != lastCountdownSecond) {
                    lastCountdownSecond = timer.remainingSeconds
                    StrengthRestCueEngine.cueForRunningSecond(timer.remainingSeconds, timer.restKind)?.let { cue ->
                        runtime.emitAudioCue(cue)
                    }
                }
                delay(1000L)
                runtime.strength.tickRestTimer(1)
            }
            is RestTimerState.Finished -> {
                lastCountdownSecond = -1
                val cue = StrengthRestCueEngine.cueForRestFinished(timer.restKind, restCueCounter++)
                runtime.emitAudioCue(cue)
            }
            RestTimerState.Idle -> {
                lastCountdownSecond = -1
            }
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
        onRequestImportHevyCsv = onRequestImportHevyCsv,
        onRequestGoogleSignIn = onRequestGoogleSignIn,
        onRequestSyncDrive = onRequestSyncDrive,
        onRequestSelectDriveFolder = onRequestSelectDriveFolder,
        onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
        onShareSession = onShareSession,
    )

    actionFeedback?.let { notice ->
        AutoDismissNotificationModal(
            notice = notice,
            onDismiss = runtime::dismissActionFeedback,
        )
    }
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
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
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
                onRequestImportHevyCsv = onRequestImportHevyCsv,
                onRequestGoogleSignIn = onRequestGoogleSignIn,
                onRequestSyncDrive = onRequestSyncDrive,
                onRequestSelectDriveFolder = onRequestSelectDriveFolder,
                onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
                onShareSession = onShareSession,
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
    } else if (activeOverlay == ActiveWorkoutOverlay.HIIT) {
        val activeHiit by runtime.activeHiitPlan.collectAsState()
        HiitTimerScreen(
            initialPlan = activeHiit ?: HiitIntervalEngine.presetTabata(),
            onAudioCue = runtime::emitAudioCue,
            onCompleteSession = { plan, elapsed ->
                runtime.completeHiitSession(plan, elapsed)
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(RootTab.HISTORY)
            },
            onExit = {
                onSetOverlay(ActiveWorkoutOverlay.NONE)
                onTabSelected(RootTab.TRAIN)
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
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
) {
    val strengthState by runtime.strength.uiState.collectAsState()
    val pendingMixedCourseId by runtime.pendingMixedRowingCourseId.collectAsState()

    FitBudMainScaffold(
        currentTab = currentTab,
        onTabSelected = onTabSelected,
        runtime = runtime,
        onRequestPermissions = onRequestPermissions,
        onRequestExportJson = onRequestExportJson,
        onRequestImportHevyCsv = onRequestImportHevyCsv,
        onRequestGoogleSignIn = onRequestGoogleSignIn,
        onRequestSyncDrive = onRequestSyncDrive,
        onRequestSelectDriveFolder = onRequestSelectDriveFolder,
        onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
        onShareSession = onShareSession,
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
private fun FitBudMainScaffold(
    currentTab: RootTab,
    onTabSelected: (RootTab) -> Unit,
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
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
                    shape = RoundedCornerShape(FitBudDimens.CornerLg),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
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
            onRequestImportHevyCsv = onRequestImportHevyCsv,
            onRequestGoogleSignIn = onRequestGoogleSignIn,
            onRequestSyncDrive = onRequestSyncDrive,
            onRequestSelectDriveFolder = onRequestSelectDriveFolder,
            onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
            onShareSession = onShareSession,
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
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val historyState by runtime.history.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val bodyMeasurements by runtime.bodyMeasurements.collectAsState()
    val hevySummary by runtime.lastHevyImportSummary.collectAsState()
    val hevyMessage = hevySummary?.toUserMessage()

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
                    onSelectBodyMetric = runtime.history::selectBodyMetricTrend,
                    onExportJsonClick = onRequestExportJson,
                    onImportHevyClick = onRequestImportHevyCsv,
                    importStatusMessage = hevyMessage,
                    onDeleteSession = runtime::softDeleteHistorySession,
                    onShareSession = onShareSession,
                    onHomeClick = onGoHome,
                )
            RootTab.DEVICES ->
                DevicesTabContent(
                    runtime = runtime,
                    onRequestPermissions = onRequestPermissions,
                    onGoHome = onGoHome,
                )
            RootTab.PROFILE ->
                run {
                    val audioPrefs by runtime.audioCoachPrefs.collectAsState()
                    val plateInv by runtime.plateInventory.collectAsState()
                    UserProfileScreen(
                        state = deviceState,
                        onSaveProfile = { updated ->
                            runtime.updatePhysiologyProfile(
                                updated,
                                DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR,
                                notifyUser = true,
                            )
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
                        onRefreshHealthConnect = { runtime.refreshLiveVitals(userInitiated = true) },
                        onToggleDriveAutoSync = runtime::toggleDriveAutoSync,
                        onSelectDriveFolder = onRequestSelectDriveFolder,
                        onSyncDriveNow = onRequestSyncDrive,
                        hevyImport =
                            HevyProfileImportState(
                                measurements = bodyMeasurements,
                                statusMessage = null,
                            ),
                        onImportHevyCsv = onRequestImportHevyCsv,
                        audioCoachPrefs = audioPrefs,
                        plateInventory = plateInv,
                        onUpdateAudioCoachPrefs = runtime::updateAudioCoachPreferences,
                        onPreviewAudioCoachVoice = runtime::previewAudioCoachVoice,
                        onUpdatePlateInventory = runtime::updatePlateInventory,
                        onHomeClick = onGoHome,
                    )
                }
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
    val isRefreshingRecommendation by runtime.isRefreshingRecommendation.collectAsState()
    val readiness by runtime.readinessSnapshot.collectAsState()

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
                isRefreshingRecommendation = isRefreshingRecommendation,
                readiness = readiness,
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
                                LaunchedPlanModality.HIIT -> onOpenOverlay(ActiveWorkoutOverlay.HIIT)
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
                        LaunchedPlanModality.HIIT -> onOpenOverlay(ActiveWorkoutOverlay.HIIT)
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
                onStartHiitQuick = {
                    onOpenOverlay(ActiveWorkoutOverlay.HIIT)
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
    val isGeneratingAiCourse by runtime.isGeneratingRowingCourse.collectAsState()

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
                isGeneratingAiCourse = isGeneratingAiCourse,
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
                        LaunchedPlanModality.HIIT -> onOpenOverlay(ActiveWorkoutOverlay.HIIT)
                        null -> Unit
                    }
                },
                onRowingFilter = runtime.rowing::selectFilter,
                onGenerateAiRowingCourse = { request, autoStart ->
                    runtime.generateAiRowingCourse(request = request, autoStart = autoStart) {
                        if (autoStart) {
                            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        }
                    }
                },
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
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Añadir a entrenamiento", color = MaterialTheme.colorScheme.secondary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                Text(text = "Elige entrenamiento para «$targetName»:", style = MaterialTheme.typography.bodyMedium)
                if (plans.isEmpty()) {
                    Text(
                        text = "No tienes entrenamientos guardados. Crea uno en Explorar primero.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        onReconnectKnownDevice = runtime::reconnectKnownDevice,
        onRemoveKnownDevice = runtime::removeKnownDevice,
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
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            RootTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = currentTab == tab,
                    onClick = { onTabSelected(tab) },
                    icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                    label = { Text(text = tab.label) },
                    colors =
                        NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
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
    val plateInv by runtime.plateInventory.collectAsState()
    val pinnedNotes by runtime.pinnedExerciseNotes.collectAsState()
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
            courses.filter { c ->
                query.isBlank() || c.title.contains(query, ignoreCase = true)
            }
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
                                        text = "${ex.primaryMuscle.name} · ${ex.equipment.name}",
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
    val isRefreshingRecommendation: Boolean = false,
    val readiness: ReadinessSnapshot =
        ReadinessEngine.calculate(ReadinessInputs(acuteLoad7d = 0.0, chronicLoad28d = 0.0)),
)

private data class TrainHubCallbacks(
    val onRefreshRecommendation: () -> Unit = {},
    val onStartRecommendation: (WorkoutRecommendation) -> Unit = {},
    val onOpenExplore: () -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartCourse: (MachineCourse) -> Unit = {},
    val onStartEmptyStrength: () -> Unit = {},
    val onStartHiitQuick: () -> Unit = {},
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
                subtitle = "Tu actividad mensual y sesión recomendada",
                badgeText = null,
            )
        }
        item { TrainConnectivityRow(hasMachine = data.hasMachine, hasWatch = data.hasWatch) }
        item { ReadinessBadgeCard(snapshot = data.readiness) }
        item {
            MonthlyActivitySummaryCard(
                summary = monthlySummary,
                unitSystem = data.unitSystem,
            )
        }
        item {
            CurrentMonthCalendarCard(sessions = data.allSessions)
        }
        data.recommendation?.let { rec ->
            item {
                RecommendationCard(
                    recommendation = rec,
                    isRefreshing = data.isRefreshingRecommendation,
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
                    onClick = callbacks.onStartHiitQuick,
                    modifier = Modifier.weight(0.75f).heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(text = "HIIT")
                }
                OutlinedButton(
                    onClick = callbacks.onOpenExplore,
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(text = "Explorar")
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
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "ACTIVIDAD DEL MES EN CURSO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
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
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXxs),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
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
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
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
            accentColor = MaterialTheme.colorScheme.secondary,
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

    val cardShape = RoundedCornerShape(FitBudDimens.CornerMd)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = plan.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = FitBudIcons.Edit,
                    contentDescription = "Editar",
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = FitBudIcons.Delete,
                    contentDescription = "Eliminar",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = "Iniciar", color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    recommendation: WorkoutRecommendation,
    isRefreshing: Boolean,
    onStart: () -> Unit,
    onRefresh: () -> Unit,
) {
    val recShape = RoundedCornerShape(FitBudDimens.CornerMd)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = recShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.techGridBackground().padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(FitBudDimens.CornerXs),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "SUGERENCIA DEL DÍA · ${recommendation.sourceLabel.uppercase()}",
                        modifier =
                            Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TextButton(onClick = onRefresh, enabled = !isRefreshing) {
                    Text(
                        text = if (isRefreshing) "Generando..." else "Otra sugerencia",
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Text(text = recommendation.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = recommendation.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onStart,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(text = "Iniciar recomendación", color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

private const val EXERCISE_PAGE_SIZE = 30
private const val SCROLL_PREFETCH_THRESHOLD = 5

private data class ExploreData(
    val rowingState: RowingWorkoutUiState,
    val strengthState: StrengthWorkoutUiState,
    val deviceState: DeviceDiscoveryUiState,
    val allSessions: List<WorkoutSessionEntity>,
    val allStrengthSets: List<com.fitbud.core.data.db.StrengthSetLogEntity>,
    val savedPlans: List<SavedWorkoutPlan>,
    val isGeneratingAiCourse: Boolean = false,
)

private data class ExploreCallbacks(
    val onHomeClick: () -> Unit = {},
    val onCreateNewPlan: () -> Unit = {},
    val onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    val onDeletePlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onRowingFilter: (RowingCourseFilter) -> Unit = {},
    val onGenerateAiRowingCourse: (AiRowingCourseRequest, Boolean) -> Unit = { _, _ -> },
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
    val listState = rememberLazyListState()
    var visibleExerciseCount by rememberSaveable { mutableIntStateOf(EXERCISE_PAGE_SIZE) }
    var inspectedExercise by remember { mutableStateOf<ExerciseDefinition?>(null) }
    val filteredCatalog = data.strengthState.filteredCatalog
    val totalFiltered = filteredCatalog.size
    val visibleExercises =
        remember(filteredCatalog, visibleExerciseCount) {
            filteredCatalog.take(visibleExerciseCount)
        }

    LaunchedEffect(
        data.strengthState.searchQuery,
        data.strengthState.selectedMuscle,
        data.strengthState.selectedEquipment,
    ) {
        visibleExerciseCount = EXERCISE_PAGE_SIZE
    }

    LaunchedEffect(listState, totalFiltered) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to layout.totalItemsCount
        }.distinctUntilChanged().collect { (lastVisible, totalItems) ->
            val nearBottom = totalItems > 0 && lastVisible >= totalItems - SCROLL_PREFETCH_THRESHOLD
            if (nearBottom && visibleExerciseCount < totalFiltered) {
                visibleExerciseCount = (visibleExerciseCount + EXERCISE_PAGE_SIZE).coerceAtMost(totalFiltered)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        com.fitbud.core.ui.components.FitBudTopBar(title = "Explorar", onHomeClick = callbacks.onHomeClick)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceLg),
        ) {
            item(key = "plans_header") {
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
            item(key = "plans_list") {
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
            item(key = "rowing_header") {
                Text(text = "Recorridos de Remo", style = MaterialTheme.typography.titleLarge)
            }
            item(key = "rowing_section") {
                RowingCourseCatalogSection(
                    state = data.rowingState,
                    allSessions = data.allSessions,
                    isGeneratingAiCourse = data.isGeneratingAiCourse,
                    onGenerateAiCourse = callbacks.onGenerateAiRowingCourse,
                    onSelectFilter = callbacks.onRowingFilter,
                    onStartCourse = callbacks.onStartCourse,
                    onAddCourseToPlan = callbacks.onAddCourseToPlan,
                    onStartFreeRow = callbacks.onStartFreeRow,
                )
            }
            item(key = "strength_header") {
                Text(text = "Catálogo de Fuerza", style = MaterialTheme.typography.titleLarge)
            }
            item(key = "strength_filters") {
                ExerciseCatalogFiltersHeader(
                    state = data.strengthState,
                    visibleCount = visibleExercises.size,
                    onQueryChange = callbacks.onStrengthQuery,
                    onSelectMuscle = callbacks.onStrengthMuscle,
                    onSelectEquipment = callbacks.onStrengthEquipment,
                )
            }
            items(items = visibleExercises, key = { it.exerciseId }) { exercise ->
                ExerciseCatalogItemCard(
                    exercise = exercise,
                    onInspect = { inspectedExercise = exercise },
                    onQuickStart = { callbacks.onQuickStartExercise(exercise) },
                    onAddToPlan = { callbacks.onAddExerciseToPlan(exercise) },
                )
            }
            if (visibleExercises.size < totalFiltered) {
                item(key = "strength_load_more") {
                    ExploreLoadMoreFooter(
                        visibleCount = visibleExercises.size,
                        totalCount = totalFiltered,
                        onLoadMore = {
                            visibleExerciseCount =
                                (visibleExerciseCount + EXERCISE_PAGE_SIZE).coerceAtMost(totalFiltered)
                        },
                    )
                }
            }
        }
    }

    inspectedExercise?.let { exercise ->
        ExerciseDetailDialogHost(
            exercise = exercise,
            unitSystem = data.deviceState.profile.unitSystem,
            allStrengthSets = data.allStrengthSets,
            onQuickStart = {
                inspectedExercise = null
                callbacks.onQuickStartExercise(exercise)
            },
            onAddToPlan = {
                inspectedExercise = null
                callbacks.onAddExerciseToPlan(exercise)
            },
            onDismiss = { inspectedExercise = null },
        )
    }
}

@Composable
private fun ExploreLoadMoreFooter(
    visibleCount: Int,
    totalCount: Int,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = FitBudDimens.SpaceSm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        Text(
            text = "Mostrando $visibleCount de $totalCount ejercicios",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = onLoadMore,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("Cargar más ejercicios")
        }
    }
}
