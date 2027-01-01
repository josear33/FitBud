@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.hevy.HevyCsvType
import com.fitbud.core.domain.audio.StrengthRestCueEngine
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.HybridWorkoutState
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.ui.components.AutoDismissNotificationModal
import com.fitbud.core.ui.components.ExternalImportBlockingOverlay
import com.fitbud.core.ui.components.KineticRailItem
import com.fitbud.core.ui.components.KineticRibbonScaffold
import com.fitbud.core.ui.components.MeridianMechanicalSwitch
import com.fitbud.core.ui.components.MeridianTopoMasthead
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryScreen
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.devicediscovery.HevyProfileImportState
import com.fitbud.feature.devicediscovery.UserProfileScreen
import com.fitbud.feature.workouthistory.HevyAhaModalData
import com.fitbud.feature.workouthistory.HevyImportAhaModal
import com.fitbud.feature.workouthistory.WorkoutHistoryScreen
import kotlinx.coroutines.delay
import java.util.UUID

private const val PROFILE_VITALS_REFRESH_MS = 20_000L

internal enum class RootTab(
    val label: String,
    val icon: ImageVector,
) {
    HOME("Inicio", FitBudIcons.RailHome),
    TRAIN("Entrenar", FitBudIcons.RailTrain),
    HEALTH("Progreso", FitBudIcons.History),
    SETTINGS("Perfil", FitBudIcons.Profile),
}

internal enum class SettingsSubTab(
    val label: String,
) {
    PROFILE("Perfil"),
    DEVICES("Equipo"),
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
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
    onShareBadgeUri: (Uri) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val actionFeedback by runtime.actionFeedback.collectAsState()
    val hybridState by runtime.hybridWorkoutState.collectAsState()
    val externalImportProgress by runtime.externalImportProgress.collectAsState()
    val hevySummary by runtime.lastHevyImportSummary.collectAsState()

    var currentTab by rememberSaveable { mutableStateOf(RootTab.HOME) }
    var settingsSubTab by rememberSaveable { mutableStateOf(SettingsSubTab.PROFILE) }
    var activeOverlay by rememberSaveable { mutableStateOf(ActiveWorkoutOverlay.NONE) }
    var editingPlan by remember { mutableStateOf<SavedWorkoutPlan?>(null) }
    var lastCountdownSecond by remember { mutableIntStateOf(-1) }
    var restCueCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(hybridState) {
        if (hybridState == HybridWorkoutState.STRENGTH_BLOCK && activeOverlay == ActiveWorkoutOverlay.ROWING) {
            runtime.startStrengthSession(null)
            activeOverlay = ActiveWorkoutOverlay.STRENGTH
        } else if (hybridState == HybridWorkoutState.ROWING_BLOCK && activeOverlay == ActiveWorkoutOverlay.STRENGTH) {
            activeOverlay = ActiveWorkoutOverlay.ROWING
        }
    }

    LaunchedEffect(currentTab) {
        if (currentTab == RootTab.SETTINGS) {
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
            RestTimerState.Idle -> lastCountdownSecond = -1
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
        if (editingPlan != null) editingPlan = null else activeOverlay = ActiveWorkoutOverlay.NONE
    }
    BackHandler(enabled = externalImportProgress != null) {
        // Blocked until external data import finishes
    }

    FitBudRootContent(
        editingPlan = editingPlan,
        activeOverlay = activeOverlay,
        currentTab = currentTab,
        minimizedRowing = minimizedRowing,
        minimizedStrength = minimizedStrength,
        runtime = runtime,
        onTabSelected = { currentTab = it },
        settingsSubTab = settingsSubTab,
        onSettingsSubTabSelected = { settingsSubTab = it },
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
        onExportTcxSession = onExportTcxSession,
        onShareBadgeUri = onShareBadgeUri,
    )

    actionFeedback?.let { notice ->
        AutoDismissNotificationModal(notice = notice, onDismiss = runtime::dismissActionFeedback)
    }

    val qolPrefs by runtime.qolPrefs.collectAsState()
    val historyState by runtime.history.uiState.collectAsState()
    val recoverableDraft by runtime.recoverableDraft.collectAsState()
    val summarySession by runtime.lastCompletedSummarySession.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()

    if (!qolPrefs.onboardingCompleted && historyState.allSessions.isEmpty()) {
        OnboardingFlowDialog(
            onPreviewVoice = runtime::previewAudioCoachVoice,
            onFinish = { goal, unit, importHevy ->
                runtime.completeOnboarding(goal, unit)
                if (importHevy) onRequestImportHevyCsv()
            },
            onSkip = { runtime.completeOnboarding("HYBRID", deviceState.weightUnit) },
        )
    }

    recoverableDraft?.let { draft ->
        AlertDialog(
            onDismissRequest = runtime::dismissRecoverableDraft,
            title = { Text("¿Reanudar tu sesión anterior?") },
            text = { Text("Encontramos un borrador de '${draft.title}' guardado recientemente.") },
            confirmButton = {
                Button(
                    onClick = {
                        runtime.dismissRecoverableDraft()
                        if (draft.modality == WorkoutModality.ROWING.name) {
                            runtime.startRowingSession(null)
                            activeOverlay = ActiveWorkoutOverlay.ROWING
                        } else {
                            runtime.startStrengthSession(null)
                            activeOverlay = ActiveWorkoutOverlay.STRENGTH
                        }
                    },
                ) { Text("Reanudar") }
            },
            dismissButton = { TextButton(onClick = runtime::dismissRecoverableDraft) { Text("Descartar") } },
        )
    }

    summarySession?.let { completed ->
        WorkoutSummarySheet(
            session = completed,
            unitSystem = deviceState.profile.unitSystem,
            onSharePng = { session ->
                runtime.dismissWorkoutSummary()
                onShareSession(session)
            },
            onDismiss = runtime::dismissWorkoutSummary,
        )
    }

    val eligibleAhaSummary =
        hevySummary?.takeIf {
            externalImportProgress == null &&
                it.type == HevyCsvType.WORKOUTS &&
                it.workoutsImported > 0
        }
    eligibleAhaSummary?.let { ahaSummary ->
        val topSessions =
            remember(historyState.allSessions) {
                historyState.allSessions
                    .filter { it.totalVolumeKg > 0.0 }
                    .sortedByDescending { it.totalVolumeKg }
                    .take(3)
            }
        val totalVol = remember(historyState.allSessions) { historyState.allSessions.sumOf { it.totalVolumeKg } }
        HevyImportAhaModal(
            data =
                HevyAhaModalData(
                    workoutsImported = ahaSummary.workoutsImported,
                    totalVolumeKg = totalVol,
                    topSessions = topSessions,
                    muscleHeatmap = historyState.muscleHeatmap,
                    unitSystem = deviceState.profile.unitSystem,
                ),
            onDismiss = runtime::dismissHevyImportSummary,
        )
    }

    externalImportProgress?.let { progress ->
        ExternalImportBlockingOverlay(
            sourceLabel = progress.sourceLabel,
            stageLabel = progress.stageLabel,
            fraction = progress.fraction,
        )
    }
}

@Composable
private fun FitBudRootContent(
    editingPlan: SavedWorkoutPlan? = null,
    activeOverlay: ActiveWorkoutOverlay = ActiveWorkoutOverlay.NONE,
    currentTab: RootTab = RootTab.HOME,
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    runtime: FitBudLiveRuntime,
    onTabSelected: (RootTab) -> Unit = {},
    settingsSubTab: SettingsSubTab = SettingsSubTab.PROFILE,
    onSettingsSubTabSelected: (SettingsSubTab) -> Unit = {},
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
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
    onShareBadgeUri: (Uri) -> Unit = {},
) {
    val screenState =
        when {
            editingPlan != null -> 0
            activeOverlay != ActiveWorkoutOverlay.NONE -> 1
            else -> 2
        }
    AnimatedContent(
        targetState = screenState,
        transitionSpec = {
            if (targetState < initialState) {
                (slideInVertically(tween(240)) { it / 8 } + fadeIn(tween(220))) togetherWith
                    fadeOut(tween(150))
            } else {
                fadeIn(tween(220)) togetherWith
                    (slideOutVertically(tween(180)) { it / 10 } + fadeOut(tween(150)))
            }
        },
        label = "rootScreenTransition",
    ) { mode ->
        when (mode) {
            0 ->
                editingPlan?.let { plan ->
                    RootPlanEditorHost(
                        plan = plan,
                        runtime = runtime,
                        onDismiss = { onSetEditingPlan(null) },
                        onGoHome = {
                            onSetEditingPlan(null)
                            onTabSelected(RootTab.HOME)
                        },
                    )
                }
            1 ->
                RootActiveOverlayHost(
                    activeOverlay = activeOverlay,
                    runtime = runtime,
                    onSetOverlay = onSetOverlay,
                    onTabSelected = onTabSelected,
                    onShareBadgeUri = onShareBadgeUri,
                )
            else ->
                RootMainScaffoldHost(
                    currentTab = currentTab,
                    minimizedRowing = minimizedRowing,
                    minimizedStrength = minimizedStrength,
                    runtime = runtime,
                    onTabSelected = onTabSelected,
                    settingsSubTab = settingsSubTab,
                    onSettingsSubTabSelected = onSettingsSubTabSelected,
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
                    onExportTcxSession = onExportTcxSession,
                )
        }
    }
}

@Composable
private fun RootMainScaffoldHost(
    currentTab: RootTab = RootTab.HOME,
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    runtime: FitBudLiveRuntime,
    onTabSelected: (RootTab) -> Unit = {},
    settingsSubTab: SettingsSubTab = SettingsSubTab.PROFILE,
    onSettingsSubTabSelected: (SettingsSubTab) -> Unit = {},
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
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
) {
    val strengthState by runtime.strength.uiState.collectAsState()
    val pendingMixedCourseId by runtime.pendingMixedRowingCourseId.collectAsState()

    FitBudMainScaffold(
        currentTab = currentTab,
        onTabSelected = onTabSelected,
        settingsSubTab = settingsSubTab,
        onSettingsSubTabSelected = onSettingsSubTabSelected,
        runtime = runtime,
        onRequestPermissions = onRequestPermissions,
        onRequestExportJson = onRequestExportJson,
        onRequestImportHevyCsv = onRequestImportHevyCsv,
        onRequestGoogleSignIn = onRequestGoogleSignIn,
        onRequestSyncDrive = onRequestSyncDrive,
        onRequestSelectDriveFolder = onRequestSelectDriveFolder,
        onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
        onShareSession = onShareSession,
        onExportTcxSession = onExportTcxSession,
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
private fun FitBudMainScaffold(
    currentTab: RootTab,
    onTabSelected: (RootTab) -> Unit,
    settingsSubTab: SettingsSubTab = SettingsSubTab.PROFILE,
    onSettingsSubTabSelected: (SettingsSubTab) -> Unit = {},
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit = {},
    onRequestExportJson: () -> Unit = {},
    onRequestImportHevyCsv: () -> Unit = {},
    onRequestGoogleSignIn: () -> Unit = {},
    onRequestSyncDrive: () -> Unit = {},
    onRequestSelectDriveFolder: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onShareSession: (WorkoutSessionEntity) -> Unit = {},
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    minimizedRowing: Boolean = false,
    minimizedStrength: Boolean = false,
    onResumeOverlay: (ActiveWorkoutOverlay) -> Unit = {},
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    var showQuickLaunch by remember { mutableStateOf(false) }
    val railItems =
        remember {
            RootTab.entries.map { tab ->
                KineticRailItem(id = tab.name, label = tab.label, icon = tab.icon)
            }
        }
    val hasBanner = minimizedRowing || minimizedStrength

    KineticRibbonScaffold(
        railItems = railItems,
        selectedRailId = currentTab.name,
        onSelectRailItem = { item ->
            RootTab.entries.find { it.name == item.id }?.let(onTabSelected)
        },
        onQuickAddClick = { showQuickLaunch = true },
        bottomBanner =
            if (hasBanner) {
                {
                    MinimizedSessionBannerHost(
                        minimizedRowing = minimizedRowing,
                        rowingState = rowingState,
                        strengthState = strengthState,
                        deviceState = deviceState,
                        onResumeOverlay = onResumeOverlay,
                    )
                }
            } else {
                null
            },
    ) {
        FitBudTabBody(
            currentTab = currentTab,
            settingsSubTab = settingsSubTab,
            onSettingsSubTabSelected = onSettingsSubTabSelected,
            onGoHome = { onTabSelected(RootTab.HOME) },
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
            onExportTcxSession = onExportTcxSession,
            onEditPlan = onEditPlan,
            onOpenOverlay = onResumeOverlay,
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (showQuickLaunch) {
        MeridianQuickLaunchDialog(
            callbacks =
                QuickLaunchCallbacks(
                    onStartStrength = {
                        showQuickLaunch = false
                        runtime.startStrengthSession(null)
                        onResumeOverlay(ActiveWorkoutOverlay.STRENGTH)
                    },
                    onStartRowing = {
                        showQuickLaunch = false
                        runtime.startRowingSession(rowingState.allCourses.firstOrNull())
                        onResumeOverlay(ActiveWorkoutOverlay.ROWING)
                    },
                    onStartHiit = {
                        showQuickLaunch = false
                        onResumeOverlay(ActiveWorkoutOverlay.HIIT)
                    },
                    onStartHybrid = {
                        showQuickLaunch = false
                        runtime.startRowingSession(rowingState.allCourses.firstOrNull())
                        runtime.startHybridSession(targetMeters = 500.0, totalBlocks = 3)
                        onResumeOverlay(ActiveWorkoutOverlay.ROWING)
                    },
                    onCreatePlan = {
                        showQuickLaunch = false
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
                    onDismiss = { showQuickLaunch = false },
                ),
        )
    }
}

@Composable
private fun FitBudTabBody(
    currentTab: RootTab,
    settingsSubTab: SettingsSubTab = SettingsSubTab.PROFILE,
    onSettingsSubTabSelected: (SettingsSubTab) -> Unit = {},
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
    onExportTcxSession: (WorkoutSessionEntity) -> Unit = {},
    onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val historyState by runtime.history.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val bodyMeasurements by runtime.bodyMeasurements.collectAsState()
    var openProfileBodyTab by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(220)) { dir * it / 6 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(170)) { -dir * it / 8 } + fadeOut(tween(150)))
            },
            label = "rootTabTransition",
        ) { tab ->
            when (tab) {
                RootTab.HOME ->
                    TrainTabContent(
                        runtime = runtime,
                        onOpenExplore = { onNavigateToTab(RootTab.TRAIN) },
                        onOpenSettings = { subTab ->
                            openProfileBodyTab = false
                            onSettingsSubTabSelected(subTab)
                            onNavigateToTab(RootTab.SETTINGS)
                        },
                        onRequestImportHevyCsv = onRequestImportHevyCsv,
                        onOpenOverlay = onOpenOverlay,
                    )
                RootTab.TRAIN ->
                    ExploreTabContent(
                        runtime = runtime,
                        actions =
                            ExploreTabActions(
                                onGoHome = onGoHome,
                                onEditPlan = onEditPlan,
                                onOpenOverlay = onOpenOverlay,
                                onRequestPermissions = onRequestPermissions,
                                onRequestImportHevyCsv = onRequestImportHevyCsv,
                            ),
                    )
                RootTab.HEALTH ->
                    WorkoutHistoryScreen(
                        state = historyState,
                        unitSystem = deviceState.profile.unitSystem,
                        onSelectFilter = runtime.history::selectFilter,
                        onSelectTimeWindow = runtime.history::selectTimeWindow,
                        onSelectBodyMetric = runtime.history::selectBodyMetricTrend,
                        onExportJsonClick = onRequestExportJson,
                        onImportHevyClick = onRequestImportHevyCsv,
                        importStatusMessage = null,
                        onOpenAhaSummary = null,
                        onOpenChallenges = { onOpenOverlay(ActiveWorkoutOverlay.CHALLENGES) },
                        onLogMeasurementClick = {
                            openProfileBodyTab = true
                            onSettingsSubTabSelected(SettingsSubTab.PROFILE)
                            onNavigateToTab(RootTab.SETTINGS)
                        },
                        onRefreshHealthConnect = { runtime.refreshLiveVitals(userInitiated = true) },
                        onDeleteSession = runtime::softDeleteHistorySession,
                        onShareSession = onShareSession,
                        onExportTcxSession = onExportTcxSession,
                        onHomeClick = onGoHome,
                    )
                RootTab.SETTINGS ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        MeridianTopoMasthead(kicker = "ATLETA Y AJUSTES", title = "PERFIL")
                        SettingsSubTabRow(
                            selected = settingsSubTab,
                            onSelect = { sub ->
                                if (sub != SettingsSubTab.PROFILE) openProfileBodyTab = false
                                onSettingsSubTabSelected(sub)
                            },
                        )
                        AnimatedContent(
                            targetState = settingsSubTab,
                            transitionSpec = {
                                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (slideInHorizontally(tween(200)) { dir * it / 6 } + fadeIn(tween(180))) togetherWith
                                    (slideOutHorizontally(tween(150)) { -dir * it / 8 } + fadeOut(tween(140)))
                            },
                            label = "settingsSubTabTransition",
                        ) { subTab ->
                            if (subTab == SettingsSubTab.DEVICES) {
                                DevicesTabContent(
                                    runtime = runtime,
                                    onRequestPermissions = onRequestPermissions,
                                    onGoHome = onGoHome,
                                    showTopBar = false,
                                )
                            } else {
                                val audioPrefs by runtime.audioCoachPrefs.collectAsState()
                                val qolPrefs by runtime.qolPrefs.collectAsState()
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
                                        runtime.updatePreferences(
                                            deviceState.weightUnit,
                                            deviceState.autoPauseEnabled,
                                            theme,
                                        )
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
                                    onUpdateAudioCoachPrefs = runtime::updateAudioCoachPreferences,
                                    onPreviewAudioCoachVoice = runtime::previewAudioCoachVoice,
                                    volumeButtonsEnabled = qolPrefs.volumeButtonsControlEnabled,
                                    autoDaylightEnabled = qolPrefs.autoDaylightThemeEnabled,
                                    onUpdateQolToggles = runtime::updateQolToggles,
                                    onHomeClick = onGoHome,
                                    showTopBar = false,
                                    openBodyTabInitially = openProfileBodyTab,
                                )
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun DevicesTabContent(
    runtime: FitBudLiveRuntime,
    onRequestPermissions: () -> Unit,
    onGoHome: () -> Unit,
    showTopBar: Boolean = true,
) {
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val equipmentInv by runtime.equipmentInventory.collectAsState()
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
        showTopBar = showTopBar,
        equipmentInventory = equipmentInv,
        onUpdateEquipmentInventory = runtime::updateEquipmentInventory,
    )
}

@Composable
private fun SettingsSubTabRow(
    selected: SettingsSubTab,
    onSelect: (SettingsSubTab) -> Unit,
) {
    MeridianMechanicalSwitch(
        options = SettingsSubTab.entries.map { it.label },
        selectedIndex = SettingsSubTab.entries.indexOf(selected).coerceAtLeast(0),
        onSelect = { idx -> onSelect(SettingsSubTab.entries[idx]) },
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
    )
}
