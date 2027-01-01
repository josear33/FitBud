@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app.runtime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.SystemClock
import com.fitbud.app.BuildConfig
import com.fitbud.app.audio.AudioCueEngine
import com.fitbud.app.service.WorkoutForegroundService
import com.fitbud.core.ble.BleScanEvent
import com.fitbud.core.ble.BleScanner
import com.fitbud.core.ble.FitnessMachineBleClient
import com.fitbud.core.data.ai.AiRecommendationEngine
import com.fitbud.core.data.ai.AiRecommendationRequest
import com.fitbud.core.data.ai.AiRowingCourseGenerator
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.backup.WeeklyAutoBackupWorker
import com.fitbud.core.data.db.KnownDeviceDao
import com.fitbud.core.data.db.KnownDeviceEntity
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.UserPhysiologyProfileEntity
import com.fitbud.core.data.db.UserProfileDao
import com.fitbud.core.data.db.WorkoutSegmentEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.db.toEntity
import com.fitbud.core.data.google.DriveAuthResult
import com.fitbud.core.data.google.GoogleAccountProfile
import com.fitbud.core.data.google.GoogleAuthManager
import com.fitbud.core.data.google.GoogleDriveSyncManager
import com.fitbud.core.data.google.GoogleSignInOutcome
import com.fitbud.core.data.google.HealthConnectReader
import com.fitbud.core.data.google.HealthExerciseSegmentPayload
import com.fitbud.core.data.google.HealthUserVitalsWritePayload
import com.fitbud.core.data.hevy.ExternalImportProgress
import com.fitbud.core.data.hevy.HevyCsvType
import com.fitbud.core.data.hevy.HevyImportSummary
import com.fitbud.core.data.preferences.ActiveSessionDraft
import com.fitbud.core.data.preferences.AppPreferencesStore
import com.fitbud.core.data.preferences.ExerciseRememberedPrefs
import com.fitbud.core.data.preferences.QolPreferencesStore
import com.fitbud.core.data.preferences.QolUserPrefs
import com.fitbud.core.data.preferences.ThumbRailSide
import com.fitbud.core.data.repository.WorkoutPersistenceRepository
import com.fitbud.core.domain.analytics.HealthProfileHydrator
import com.fitbud.core.domain.analytics.HealthSnapshotFields
import com.fitbud.core.domain.analytics.ReadinessEngine
import com.fitbud.core.domain.analytics.ReadinessInputs
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.audio.AudioCueEvent
import com.fitbud.core.domain.audio.AudioCueType
import com.fitbud.core.domain.audio.StrengthRestCueEngine
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.hiit.HiitIntervalPlan
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.PauseReason
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SegmentId
import com.fitbud.core.domain.model.SegmentMetrics
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.model.WorkoutSegment
import com.fitbud.core.domain.programs.HybridBlockSnapshot
import com.fitbud.core.domain.programs.HybridWorkoutEngine
import com.fitbud.core.domain.programs.HybridWorkoutState
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.qol.SessionRecoveryEvaluator
import com.fitbud.core.domain.strength.ExerciseHistoricalBest
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import com.fitbud.core.domain.strength.StrengthRoutine
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.domain.strength.UserEquipmentInventory
import com.fitbud.core.ui.components.ActionFeedbackNotice
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.wearable.ControlCommandType
import com.fitbud.core.wearable.WearOsDataLayerBridge
import com.fitbud.feature.devicediscovery.AppThemePreference
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryStateHolder
import com.fitbud.feature.devicediscovery.DiscoveredDevice
import com.fitbud.feature.devicediscovery.GoogleAccountUiState
import com.fitbud.feature.devicediscovery.HealthDailyMetricsUiState
import com.fitbud.feature.devicediscovery.KnownDeviceUiItem
import com.fitbud.feature.devicediscovery.WeightUnit
import com.fitbud.feature.rowingworkout.RowingSessionCoordinator
import com.fitbud.feature.rowingworkout.RowingSplit
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.strengthworkout.PreviousSetRecord
import com.fitbud.feature.strengthworkout.StrengthSessionCoordinator
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import com.fitbud.feature.workouthistory.WorkoutHistoryCoordinator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class LaunchedPlanModality {
    ROWING,
    STRENGTH,
    HIIT,
}

/**
 * Central application runtime wiring real BLE (`BleScanner` / `FitnessMachineBleClient`),
 * wearable data (`WearOsDataLayerBridge`), encrypted Room persistence (`WorkoutPersistenceRepository`),
 * and `WorkoutForegroundService` to every feature coordinator.
 */
sealed interface WorkoutRecommendation {
    val title: String
    val subtitle: String
    val sourceLabel: String

    data class RowingCourseRec(
        val course: MachineCourse,
        override val title: String = course.title,
        override val subtitle: String = course.description,
        override val sourceLabel: String = "Plan sugerido",
    ) : WorkoutRecommendation

    data class GeneratedStrengthRec(
        val plan: SavedWorkoutPlan,
        override val title: String = plan.name,
        override val subtitle: String,
        override val sourceLabel: String = "Plan sugerido",
    ) : WorkoutRecommendation
}

@Singleton
@Suppress("LongParameterList", "LargeClass")
class FitBudLiveRuntime
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val bleScanner: BleScanner,
        private val bleClient: FitnessMachineBleClient,
        private val wearBridge: WearOsDataLayerBridge,
        private val repository: WorkoutPersistenceRepository,
        private val appPreferencesStore: AppPreferencesStore,
        private val qolPreferencesStore: QolPreferencesStore,
        private val knownDeviceDao: KnownDeviceDao,
        private val userProfileDao: UserProfileDao,
        private val googleAuthManager: GoogleAuthManager,
        private val healthConnectReader: HealthConnectReader,
        private val googleDriveSyncManager: GoogleDriveSyncManager,
        private val aiRecommendationEngine: AiRecommendationEngine,
        private val aiRowingCourseGenerator: AiRowingCourseGenerator,
        private val audioCueEngine: AudioCueEngine,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val json = Json { ignoreUnknownKeys = true }

        val deviceDiscovery = DeviceDiscoveryStateHolder()
        val rowing = RowingSessionCoordinator()
        val strength = StrengthSessionCoordinator(bodyWeightKg = DEFAULT_WEIGHT_KG)
        val history = WorkoutHistoryCoordinator()

        private val mutableSavedPlans = MutableStateFlow<List<SavedWorkoutPlan>>(emptyList())
        val savedPlans: StateFlow<List<SavedWorkoutPlan>> = mutableSavedPlans.asStateFlow()

        private val mutableAllStrengthSets = MutableStateFlow<List<StrengthSetLogEntity>>(emptyList())
        val allStrengthSets: StateFlow<List<StrengthSetLogEntity>> = mutableAllStrengthSets.asStateFlow()

        private val mutablePendingMixedRowingCourseId = MutableStateFlow<String?>(null)
        val pendingMixedRowingCourseId: StateFlow<String?> = mutablePendingMixedRowingCourseId.asStateFlow()

        private val mutableHybridWorkoutState = MutableStateFlow<HybridWorkoutState?>(null)
        val hybridWorkoutState: StateFlow<HybridWorkoutState?> = mutableHybridWorkoutState.asStateFlow()

        private val mutableQolPrefs = MutableStateFlow(QolUserPrefs())
        val qolPrefs: StateFlow<QolUserPrefs> = mutableQolPrefs.asStateFlow()

        private val mutableRecoverableDraft = MutableStateFlow<ActiveSessionDraft?>(null)
        val recoverableDraft: StateFlow<ActiveSessionDraft?> = mutableRecoverableDraft.asStateFlow()

        private val mutableLastCompletedSummary = MutableStateFlow<WorkoutSessionEntity?>(null)
        val lastCompletedSummarySession: StateFlow<WorkoutSessionEntity?> = mutableLastCompletedSummary.asStateFlow()

        private var hybridTargetMeters: Double = 500.0
        private var hybridRemainingBlocks: Int = 0

        fun completeOnboarding(
            goal: String,
            unit: WeightUnit,
        ) {
            qolPreferencesStore.markOnboardingComplete(goal)
            mutableQolPrefs.value = qolPreferencesStore.load()
            updatePreferences(
                weightUnit = unit,
                autoPauseEnabled = deviceDiscovery.uiState.value.autoPauseEnabled,
                themePreference = deviceDiscovery.uiState.value.themePreference,
            )
        }

        fun updateQolToggles(
            volumeButtonsEnabled: Boolean,
            autoDaylightEnabled: Boolean,
        ) {
            qolPreferencesStore.saveQolToggles(volumeButtonsEnabled, autoDaylightEnabled)
            mutableQolPrefs.value = qolPreferencesStore.load()
        }

        fun updateThumbRailSide(side: ThumbRailSide) {
            qolPreferencesStore.saveThumbRailSide(side)
            mutableQolPrefs.value = qolPreferencesStore.load()
        }

        fun rememberExerciseDefaults(
            exerciseId: String,
            restSeconds: Int?,
            barId: String?,
        ) {
            qolPreferencesStore.saveExercisePrefs(exerciseId, ExerciseRememberedPrefs(restSeconds, barId))
            mutableQolPrefs.value = qolPreferencesStore.load()
        }

        fun dismissRecoverableDraft() {
            qolPreferencesStore.clearSessionDraft()
            mutableRecoverableDraft.value = null
        }

        fun dismissWorkoutSummary() {
            mutableLastCompletedSummary.value = null
        }

        fun startHybridSession(
            targetMeters: Double,
            totalBlocks: Int,
        ) {
            hybridTargetMeters = targetMeters.coerceAtLeast(100.0)
            hybridRemainingBlocks = totalBlocks.coerceAtLeast(1)
            mutableHybridWorkoutState.value = HybridWorkoutState.ROWING_BLOCK
            emitAudioCue(AudioCueEvent(AudioCueType.WORK_START, "Arranca el bloque híbrido de remo."))
        }

        fun onHybridRowingTick(
            accumulatedMeters: Double,
            cadenceSpm: Double,
            zeroCadenceSeconds: Double,
        ): HybridWorkoutState? {
            val current = mutableHybridWorkoutState.value ?: return null
            val result =
                HybridWorkoutEngine.evaluate(
                    HybridBlockSnapshot(
                        currentState = current,
                        targetMeters = hybridTargetMeters,
                        accumulatedMeters = accumulatedMeters,
                        cadenceSpm = cadenceSpm,
                        zeroCadenceSeconds = zeroCadenceSeconds,
                        remainingBlocks = hybridRemainingBlocks,
                    ),
                )
            mutableHybridWorkoutState.value = result.nextState
            result.audioCueText?.let { cue ->
                emitAudioCue(AudioCueEvent(AudioCueType.WORK_START, cue))
            }
            return result.nextState
        }

        fun completeHybridStrengthBlock(): HybridWorkoutState? {
            if (mutableHybridWorkoutState.value == null) return null
            hybridRemainingBlocks = (hybridRemainingBlocks - 1).coerceAtLeast(0)
            val result = HybridWorkoutEngine.advanceAfterStrengthBlock(hybridRemainingBlocks)
            mutableHybridWorkoutState.value = result.nextState
            val cueType =
                if (result.nextState == HybridWorkoutState.COMPLETED) {
                    AudioCueType.SESSION_COMPLETE
                } else {
                    AudioCueType.WORK_START
                }
            result.audioCueText?.let { cue ->
                emitAudioCue(AudioCueEvent(cueType, cue))
            }
            return result.nextState
        }

        private val mutableHasActiveWorkout = MutableStateFlow(false)
        val hasActiveWorkout: StateFlow<Boolean> = mutableHasActiveWorkout.asStateFlow()

        private val mutableRecommendation = MutableStateFlow<WorkoutRecommendation?>(null)
        val recommendation: StateFlow<WorkoutRecommendation?> = mutableRecommendation.asStateFlow()

        private val mutableIsRefreshingRecommendation = MutableStateFlow(false)
        val isRefreshingRecommendation: StateFlow<Boolean> = mutableIsRefreshingRecommendation.asStateFlow()

        private val mutableIsGeneratingRowingCourse = MutableStateFlow(false)
        val isGeneratingRowingCourse: StateFlow<Boolean> = mutableIsGeneratingRowingCourse.asStateFlow()

        private val mutableBodyMeasurements = MutableStateFlow<List<BodyMeasurementEntry>>(emptyList())
        val bodyMeasurements: StateFlow<List<BodyMeasurementEntry>> = mutableBodyMeasurements.asStateFlow()

        private val mutableLastHevyImportSummary = MutableStateFlow<HevyImportSummary?>(null)
        val lastHevyImportSummary: StateFlow<HevyImportSummary?> = mutableLastHevyImportSummary.asStateFlow()

        private val mutableExternalImportProgress = MutableStateFlow<ExternalImportProgress?>(null)
        val externalImportProgress: StateFlow<ExternalImportProgress?> = mutableExternalImportProgress.asStateFlow()

        private val mutableActionFeedback = MutableStateFlow<ActionFeedbackNotice?>(null)
        val actionFeedback: StateFlow<ActionFeedbackNotice?> = mutableActionFeedback.asStateFlow()

        private val mutableAudioCoachPrefs = MutableStateFlow(AudioCoachPreferences())
        val audioCoachPrefs: StateFlow<AudioCoachPreferences> = mutableAudioCoachPrefs.asStateFlow()

        private val mutablePlateInventory =
            MutableStateFlow(PlateInventory(PlateCalculatorEngine.DEFAULT_METRIC_PLATES))
        val plateInventory: StateFlow<PlateInventory> = mutablePlateInventory.asStateFlow()

        private val mutableEquipmentInventory = MutableStateFlow(UserEquipmentInventory())
        val equipmentInventory: StateFlow<UserEquipmentInventory> = mutableEquipmentInventory.asStateFlow()

        private val mutablePinnedExerciseNotes = MutableStateFlow<Map<String, String>>(emptyMap())
        val pinnedExerciseNotes: StateFlow<Map<String, String>> = mutablePinnedExerciseNotes.asStateFlow()

        private val mutableActiveHiitPlan = MutableStateFlow<HiitIntervalPlan?>(null)
        val activeHiitPlan: StateFlow<HiitIntervalPlan?> = mutableActiveHiitPlan.asStateFlow()

        private val mutableReadinessSnapshot =
            MutableStateFlow(ReadinessEngine.calculate(ReadinessInputs(acuteLoad7d = 0.0, chronicLoad28d = 0.0)))
        val readinessSnapshot: StateFlow<ReadinessSnapshot> = mutableReadinessSnapshot.asStateFlow()

        private val recentRecommendationTitles = ArrayDeque<String>()
        private val recentRecommendationCourseIds = ArrayDeque<String>()
        private var recommendationCounter = 0
        private var recommendationJob: Job? = null

        private var currentGoogleProfile = GoogleAccountProfile()
        private var scanCooldownJob: Job? = null

        private val scannedBleEvents = mutableMapOf<DeviceId, BleScanEvent>()
        private var scanJob: Job? = null
        private var rowingTickerJob: Job? = null
        private var activeRowingSessionId: SessionId = SessionId("row-idle")
        private var activeRowingStartedAtUtcMillis: Long = 0L
        private var lastCommandedResistanceLevel: Int? = null
        private val rowingHrSamples = mutableListOf<Pair<Long, Int>>()
        private val rowingPowerSamples = mutableListOf<Pair<Long, Double>>()
        private val rowingSpeedSamples = mutableListOf<Pair<Long, Double>>()

        private var activeStrengthStartedAtUtcMillis: Long = 0L
        private var activeStrengthPlanId: String? = null
        private var strengthHrMin: Int? = null
        private var strengthHrMax: Int? = null
        private var strengthHrSum: Long = 0L
        private var strengthHrCount: Int = 0
        private var strengthLiveCaloriesKcal: Double = 0.0
        private val strengthHrSamples = mutableListOf<Pair<Long, Int>>()

        init {
            restorePersistedPreferencesAndCourses()
            startObservers()
        }

        private fun restorePersistedPreferencesAndCourses() {
            val savedPrefs = appPreferencesStore.loadPreferences()
            val savedQol = qolPreferencesStore.load()
            mutableQolPrefs.value = savedQol
            val draft = savedQol.activeDraft
            val isDraftValid =
                draft != null &&
                    SessionRecoveryEvaluator.isRecoverable(draft.savedAtUtcMillis, System.currentTimeMillis())
            if (isDraftValid) {
                mutableRecoverableDraft.value = draft
            } else if (draft != null) {
                qolPreferencesStore.clearSessionDraft()
            }
            val weightUnit = runCatching { WeightUnit.valueOf(savedPrefs.weightUnit) }.getOrDefault(WeightUnit.KG)
            val theme =
                when (savedPrefs.themePreference) {
                    "MERIDIAN_DARK" -> AppThemePreference.DARK
                    "SYSTEM" -> AppThemePreference.SYSTEM
                    else -> AppThemePreference.LIGHT
                }
            deviceDiscovery.updatePreferences(weightUnit, savedPrefs.autoPauseEnabled, theme)
            if (!savedPrefs.driveFolderUri.isNullOrBlank()) {
                currentGoogleProfile =
                    currentGoogleProfile.copy(
                        driveFolderUri = savedPrefs.driveFolderUri,
                        driveFolderName = savedPrefs.driveFolderName,
                    )
                applyGoogleAccount(currentGoogleProfile)
            }
            val savedCourses = appPreferencesStore.loadCustomRowingCourses()
            rowing.restoreCustomCourses(savedCourses)
            mutableAudioCoachPrefs.value = savedPrefs.audioCoach
            mutableEquipmentInventory.value = savedPrefs.equipmentInventory
            mutablePlateInventory.value = savedPrefs.equipmentInventory.toPlateInventory()
            mutablePinnedExerciseNotes.value = savedPrefs.pinnedExerciseNotes
        }

        fun emitAudioCue(event: AudioCueEvent) {
            audioCueEngine.emit(event, mutableAudioCoachPrefs.value)
        }

        fun previewAudioCoachVoice() {
            val prefs = mutableAudioCoachPrefs.value
            val preview = StrengthRestCueEngine.previewCue(prefs.voicePersona)
            audioCueEngine.emit(preview, prefs.copy(enableVoiceTts = true, enableBeeps = true))
        }

        fun updateAudioCoachPreferences(prefs: AudioCoachPreferences) {
            mutableAudioCoachPrefs.value = prefs
            appPreferencesStore.saveAudioCoachPreferences(prefs)
        }

        fun updatePlateInventory(inventory: PlateInventory) {
            mutablePlateInventory.value = inventory
            appPreferencesStore.savePlateInventoryAndNotes(inventory, mutablePinnedExerciseNotes.value)
        }

        fun updateEquipmentInventory(inventory: UserEquipmentInventory) {
            mutableEquipmentInventory.value = inventory
            appPreferencesStore.saveEquipmentInventory(inventory)
            updatePlateInventory(inventory.toPlateInventory())
        }

        fun saveExerciseNotes(
            entryId: String,
            exerciseId: String,
            sessionNote: String?,
            pinnedNote: String?,
        ) {
            strength.updateEntryNote(entryId, sessionNote)
            val nextNotes = mutablePinnedExerciseNotes.value.toMutableMap()
            if (pinnedNote.isNullOrBlank()) {
                nextNotes.remove(exerciseId)
            } else {
                nextNotes[exerciseId] = pinnedNote
            }
            mutablePinnedExerciseNotes.value = nextNotes
            appPreferencesStore.savePlateInventoryAndNotes(mutablePlateInventory.value, nextNotes)
        }

        fun updateStrengthSetRpe(
            entryId: String,
            setId: String,
            rpe: Double?,
        ) {
            strength.updateSetRpe(entryId, setId, rpe)
            persistSingleSetIfActive(entryId, setId, System.currentTimeMillis())
        }

        fun swapStrengthExercise(
            entryId: String,
            replacementId: String,
            updatePlan: Boolean,
        ) {
            val previousExerciseId =
                strength.uiState.value.entries
                    .find { it.entryId == entryId }
                    ?.exerciseId
            strength.swapExercise(entryId, replacementId)
            val targetPlanId = activeStrengthPlanId
            if (updatePlan && targetPlanId != null && previousExerciseId != null) {
                val plan = mutableSavedPlans.value.find { it.planId == targetPlanId } ?: return
                val updatedActs =
                    plan.activities.map { activity ->
                        if (activity is WorkoutPlanActivity.StrengthActivity &&
                            activity.exerciseId == previousExerciseId
                        ) {
                            activity.copy(exerciseId = replacementId)
                        } else {
                            activity
                        }
                    }
                saveWorkoutPlan(
                    plan.copy(activities = updatedActs, updatedAtUtcEpochMillis = System.currentTimeMillis()),
                )
            }
        }

        fun completeHiitSession(
            plan: HiitIntervalPlan,
            elapsedSeconds: Int,
        ) {
            mutableActiveHiitPlan.value = null
            emitAudioCue(AudioCueEvent(AudioCueType.SESSION_COMPLETE, "HIIT completado"))
            if (elapsedSeconds <= 0) return
            val now = System.currentTimeMillis()
            val entity =
                WorkoutSessionEntity(
                    sessionId = UUID.randomUUID().toString(),
                    modality = WorkoutModality.HIIT.name,
                    title = plan.name,
                    startedAtUtcMillis = now - elapsedSeconds * 1_000L,
                    endedAtUtcMillis = now,
                    activeDurationMillis = elapsedSeconds * 1_000L,
                    totalEnergyKcal = (elapsedSeconds / 60.0) * HIIT_KCAL_PER_MIN,
                    updatedAtUtcMillis = now,
                )
            scope.launch { repository.saveSession(entity) }
            showActionFeedback(title = "HIIT completado", message = "${plan.name} guardado en tu historial.")
        }

        fun dismissActionFeedback() {
            mutableActionFeedback.value = null
        }

        private fun showActionFeedback(
            title: String,
            message: String,
            isError: Boolean = false,
        ) {
            mutableActionFeedback.value =
                ActionFeedbackNotice(
                    id = System.nanoTime(),
                    title = title,
                    message = message,
                    isError = isError,
                )
        }

        fun persistStateOnExit() {
            val ui = deviceDiscovery.uiState.value
            appPreferencesStore.savePreferences(
                weightUnit = ui.weightUnit.name,
                autoPauseEnabled = ui.autoPauseEnabled,
                themePreference =
                    if (ui.themePreference == AppThemePreference.DARK) "MERIDIAN_DARK" else ui.themePreference.name,
            )
            appPreferencesStore.saveCustomRowingCourses(rowing.uiState.value.allCourses)
            appPreferencesStore.flushSync()
            scope.launch {
                repository.saveUserProfile(ui.profile, System.currentTimeMillis())
                repository.checkpointToDisk()
            }
        }

        fun refreshPermissionsAndAdapter(permanentlyDenied: Boolean = false) {
            val permissionStatus =
                when {
                    bleScanner.hasBlePermissions() -> BlePermissionStatus.GRANTED
                    permanentlyDenied -> BlePermissionStatus.PERMANENTLY_DENIED
                    else -> BlePermissionStatus.DENIED
                }
            deviceDiscovery.updateAdapterAndPermissionState(
                bluetoothEnabled = bleScanner.isBluetoothEnabled(),
                permissionStatus = permissionStatus,
            )
            scope.launch { wearBridge.refreshConnectedNodes() }
        }

        fun toggleBleScan() {
            val current = deviceDiscovery.uiState.value
            if (current.isScanning || current.scanCooldownSecondsRemaining > 0) {
                return
            }
            refreshPermissionsAndAdapter()
            deviceDiscovery.startScan()
            if (!deviceDiscovery.uiState.value.isScanning) return

            scanJob?.cancel()
            scanCooldownJob?.cancel()
            scanJob =
                scope.launch {
                    wearBridge.refreshConnectedNodes()
                    val collector =
                        launch {
                            bleScanner.scanMachines().collect { event ->
                                scannedBleEvents[event.deviceId] = event
                                deviceDiscovery.onDeviceDiscovered(
                                    DiscoveredDevice(
                                        deviceId = event.deviceId,
                                        displayName = event.displayName,
                                        category = event.category,
                                        rssiDbm = event.rssiDbm,
                                    ),
                                )
                            }
                        }
                    for (sec in SCAN_DURATION_SECONDS downTo 1) {
                        deviceDiscovery.updateScanCooldown(sec + SCAN_COOLDOWN_SECONDS)
                        delay(1000L)
                    }
                    collector.cancel()
                    deviceDiscovery.stopScan()
                    for (sec in SCAN_COOLDOWN_SECONDS downTo 1) {
                        deviceDiscovery.updateScanCooldown(sec)
                        delay(1000L)
                    }
                    deviceDiscovery.updateScanCooldown(0)
                }
        }

        fun connectDevice(deviceId: DeviceId) {
            if (deviceDiscovery.uiState.value.isScanning || scanJob != null) {
                scanJob?.cancel()
                scanJob = null
                deviceDiscovery.stopScan()
                deviceDiscovery.updateScanCooldown(0)
            }
            val scanEvent = scannedBleEvents[deviceId]
            if (scanEvent != null) {
                bleClient.connect(scanEvent.bluetoothDevice, scanEvent.protocol) { activeRowingSessionId }
                scope.launch {
                    knownDeviceDao.upsertDevice(
                        KnownDeviceEntity(
                            deviceKey = deviceId.value,
                            address = scanEvent.bluetoothDevice.address,
                            displayName = scanEvent.displayName,
                            category = scanEvent.category.name,
                            protocolId = scanEvent.protocol.name,
                            lastConnectedUtcMillis = System.currentTimeMillis(),
                        ),
                    )
                }
            } else {
                deviceDiscovery.uiState.value.discoveredDevices
                    .find { it.deviceId == deviceId }
                    ?.let { dev ->
                        scope.launch {
                            knownDeviceDao.upsertDevice(
                                KnownDeviceEntity(
                                    deviceKey = dev.deviceId.value,
                                    address = dev.deviceId.value,
                                    displayName = dev.displayName,
                                    category = dev.category.name,
                                    protocolId = dev.category.name,
                                    lastConnectedUtcMillis = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
            }
            deviceDiscovery.connectDevice(deviceId)
            scope.launch { wearBridge.refreshConnectedNodes() }
        }

        fun reconnectKnownDevice(known: KnownDeviceUiItem) {
            val id = DeviceId(known.deviceKey)
            if (scannedBleEvents.containsKey(id)) {
                connectDevice(id)
            } else {
                toggleBleScan()
            }
        }

        fun removeKnownDevice(deviceKey: String) {
            scope.launch { knownDeviceDao.deleteDevice(deviceKey) }
        }

        fun disconnectDevice(deviceId: DeviceId) {
            if (scannedBleEvents.containsKey(deviceId)) {
                bleClient.disconnect()
            }
            deviceDiscovery.disconnectDevice(deviceId)
        }

        fun toggleFavorite(deviceId: DeviceId) {
            deviceDiscovery.toggleFavorite(deviceId)
        }

        fun updatePhysiologyProfile(
            profile: UserPhysiologyProfile,
            currentYear: Int,
            notifyUser: Boolean = false,
        ) {
            val syncedWeightUnit =
                if (profile.unitSystem == MeasurementUnitSystem.IMPERIAL) WeightUnit.LB else WeightUnit.KG
            val currentPrefs = deviceDiscovery.uiState.value
            deviceDiscovery.updatePhysiologyProfile(profile, currentYear)
            deviceDiscovery.updatePreferences(
                syncedWeightUnit,
                currentPrefs.autoPauseEnabled,
                currentPrefs.themePreference,
            )
            appPreferencesStore.savePreferences(
                weightUnit = syncedWeightUnit.name,
                autoPauseEnabled = currentPrefs.autoPauseEnabled,
                themePreference =
                    if (currentPrefs.themePreference == AppThemePreference.DARK) {
                        "MERIDIAN_DARK"
                    } else {
                        currentPrefs.themePreference.name
                    },
            )
            scope.launch {
                val now = System.currentTimeMillis()
                repository.saveUserProfile(profile, now)
                healthConnectReader.writeUserVitals(
                    HealthUserVitalsWritePayload(
                        weightKg = profile.weightKg,
                        heightCm = profile.heightCm,
                        bodyFatPercent = profile.bodyMeasurements.bodyFatPercent,
                        restingHeartRateBpm = profile.restingHeartRateBpm,
                        recordedAtUtcMillis = now,
                    ),
                )
                if (notifyUser) {
                    showActionFeedback(
                        title = "Perfil guardado",
                        message = "Tus datos fisiológicos y medidas se han guardado en disco.",
                    )
                }
            }
        }

        fun updatePreferences(
            weightUnit: WeightUnit,
            autoPauseEnabled: Boolean,
            themePreference: AppThemePreference,
        ) {
            deviceDiscovery.updatePreferences(weightUnit, autoPauseEnabled, themePreference)
            appPreferencesStore.savePreferences(
                weightUnit = weightUnit.name,
                autoPauseEnabled = autoPauseEnabled,
                themePreference =
                    if (themePreference == AppThemePreference.DARK) "MERIDIAN_DARK" else themePreference.name,
            )
            val targetUnitSystem =
                if (weightUnit == WeightUnit.LB) MeasurementUnitSystem.IMPERIAL else MeasurementUnitSystem.METRIC
            val currentProfile = deviceDiscovery.uiState.value.profile
            if (currentProfile.unitSystem != targetUnitSystem) {
                val updated = currentProfile.copy(unitSystem = targetUnitSystem)
                deviceDiscovery.updatePhysiologyProfile(updated)
                scope.launch { repository.saveUserProfile(updated, System.currentTimeMillis()) }
            }
        }

        fun saveWorkoutPlan(plan: SavedWorkoutPlan) {
            scope.launch { repository.saveWorkoutPlan(plan) }
        }

        fun deleteWorkoutPlan(planId: String) {
            scope.launch { repository.softDeleteWorkoutPlan(planId) }
        }

        fun addExerciseToPlan(
            planId: String,
            exerciseId: String,
        ) {
            val plan = mutableSavedPlans.value.find { it.planId == planId } ?: return
            val activityId = UUID.randomUUID().toString()
            val newActivity =
                WorkoutPlanActivity.StrengthActivity(
                    activityId = activityId,
                    orderIndex = plan.activities.size,
                    exerciseId = exerciseId,
                    restBetweenSetsSeconds = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
                    restBetweenRepsSeconds = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_REPS_SECONDS,
                    sets = QuickStrengthDefaults.defaultSets(activityId),
                )
            saveWorkoutPlan(
                plan.copy(
                    activities = plan.activities + newActivity,
                    updatedAtUtcEpochMillis = System.currentTimeMillis(),
                ),
            )
        }

        fun addCourseToPlan(
            planId: String,
            courseId: String,
        ) {
            val plan = mutableSavedPlans.value.find { it.planId == planId } ?: return
            val newActivity =
                WorkoutPlanActivity.RowingCourseActivity(
                    activityId = UUID.randomUUID().toString(),
                    orderIndex = plan.activities.size,
                    courseId = courseId,
                )
            saveWorkoutPlan(
                plan.copy(
                    activities = plan.activities + newActivity,
                    updatedAtUtcEpochMillis = System.currentTimeMillis(),
                ),
            )
        }

        fun startWorkoutFromPlan(plan: SavedWorkoutPlan): LaunchedPlanModality? {
            val strengthActs =
                plan.activities
                    .filterIsInstance<WorkoutPlanActivity.StrengthActivity>()
                    .sortedBy { it.orderIndex }
            val rowingActs =
                plan.activities
                    .filterIsInstance<WorkoutPlanActivity.RowingCourseActivity>()
                    .sortedBy { it.orderIndex }
            val hiitActs =
                plan.activities
                    .filterIsInstance<WorkoutPlanActivity.HiitIntervalActivity>()
                    .sortedBy { it.orderIndex }

            return when {
                strengthActs.isNotEmpty() -> {
                    resetStrengthTracking()
                    activeStrengthPlanId = plan.planId
                    val sessionId = SessionId(UUID.randomUUID().toString())
                    strength.startFromPlan(sessionId, plan, buildPreviousFromHistory(), buildBestsFromHistory())
                    mutablePendingMixedRowingCourseId.value = rowingActs.firstOrNull()?.courseId
                    notifyStrengthStarted(sessionId, plan.name)
                    LaunchedPlanModality.STRENGTH
                }
                rowingActs.isNotEmpty() -> {
                    val course =
                        rowing.uiState.value.allCourses.find { it.courseId == rowingActs.first().courseId }
                    startRowingSession(course)
                    mutablePendingMixedRowingCourseId.value = null
                    LaunchedPlanModality.ROWING
                }
                hiitActs.isNotEmpty() -> {
                    mutableActiveHiitPlan.value = hiitActs.first().hiitPlan
                    LaunchedPlanModality.HIIT
                }
                else -> null
            }
        }

        fun consumePendingMixedRowingCourse(): MachineCourse? {
            val courseId = mutablePendingMixedRowingCourseId.value
            mutablePendingMixedRowingCourseId.value = null
            val course =
                courseId?.let { id -> rowing.uiState.value.allCourses.find { it.courseId == id } }
            if (course != null) {
                startRowingSession(course)
            }
            return course
        }

        fun dismissPendingMixedRowingCourse() {
            mutablePendingMixedRowingCourseId.value = null
        }

        fun startRowingSession(course: MachineCourse?) {
            activeRowingSessionId = SessionId(UUID.randomUUID().toString())
            activeRowingStartedAtUtcMillis = System.currentTimeMillis()
            lastCommandedResistanceLevel = null
            rowingHrSamples.clear()
            rowingPowerSamples.clear()
            rowingSpeedSamples.clear()
            mutableHasActiveWorkout.value = true
            rowing.startSession(course)
            qolPreferencesStore.saveSessionDraft(
                ActiveSessionDraft(
                    modality = WorkoutModality.ROWING.name,
                    title = course?.title ?: "Remo Libre",
                    savedAtUtcMillis = activeRowingStartedAtUtcMillis,
                ),
            )

            rowing.uiState.value.resistanceState?.effectiveLevel?.let { initialLevel ->
                lastCommandedResistanceLevel = initialLevel
                bleClient.setTargetResistance(initialLevel)
            }

            WorkoutForegroundService.startOrUpdate(
                context = context,
                title = course?.title ?: "Remo Libre",
                subtitle = "00:00 · 0 m",
            )
            scope.launch {
                wearBridge.sendControlCommand(
                    sessionId = activeRowingSessionId.value,
                    command = ControlCommandType.START,
                    modality = WorkoutModality.ROWING,
                )
            }
            startRowingTicker()
        }

        fun adjustRowingResistance(deltaSteps: Int) {
            val newLevel = rowing.adjustResistance(deltaSteps)
            lastCommandedResistanceLevel = newLevel
            bleClient.setTargetResistance(newLevel)
        }

        fun resetRowingSmartAdjust() {
            rowing.resetSmartAdjust()
            rowing.uiState.value.resistanceState?.effectiveLevel?.let { level ->
                lastCommandedResistanceLevel = level
                bleClient.setTargetResistance(level)
            }
        }

        fun toggleRowingPause() {
            val isPaused = rowing.uiState.value.sessionState is SessionState.Paused
            val cmd =
                if (isPaused) {
                    rowing.resumeSession()
                    ControlCommandType.RESUME
                } else {
                    rowing.pauseSession(PauseReason.MANUAL)
                    ControlCommandType.PAUSE
                }
            scope.launch {
                wearBridge.sendControlCommand(activeRowingSessionId.value, cmd, WorkoutModality.ROWING)
            }
        }

        fun finishRowingSession() {
            rowingTickerJob?.cancel()
            val snapshot = rowing.uiState.value
            rowing.pauseSession(PauseReason.MANUAL)
            mutableHasActiveWorkout.value = false
            WorkoutForegroundService.stop(context)
            persistRowingSnapshot(snapshot)
            rowing.cancelSession()
        }

        fun cancelRowingSession(saveToHistory: Boolean) {
            rowingTickerJob?.cancel()
            mutablePendingMixedRowingCourseId.value = null
            val snapshot = rowing.uiState.value
            rowing.cancelSession()
            mutableHasActiveWorkout.value = false
            WorkoutForegroundService.stop(context)
            if (saveToHistory) {
                persistRowingSnapshot(snapshot)
            } else {
                scope.launch {
                    wearBridge.sendControlCommand(
                        activeRowingSessionId.value,
                        ControlCommandType.STOP,
                        WorkoutModality.ROWING,
                    )
                    repository.flushTelemetry()
                }
            }
        }

        private fun persistRowingSnapshot(snapshot: RowingWorkoutUiState) {
            val finishedAt = System.currentTimeMillis()
            qolPreferencesStore.clearSessionDraft()
            mutableRecoverableDraft.value = null
            val avgHr = snapshot.averageHeartRateBpm ?: snapshot.heartRateBpm
            val entity =
                WorkoutSessionEntity(
                    sessionId = activeRowingSessionId.value,
                    modality = WorkoutModality.ROWING.name,
                    title = snapshot.activeCourse?.title ?: "Remo Libre",
                    courseId = snapshot.activeCourse?.courseId,
                    courseTitle = snapshot.activeCourse?.title,
                    startedAtUtcMillis = activeRowingStartedAtUtcMillis,
                    endedAtUtcMillis = finishedAt,
                    activeDurationMillis = snapshot.activeDurationMillis,
                    totalDistanceMeters = snapshot.distanceMeters,
                    totalEnergyKcal = snapshot.energyKcal,
                    minHeartRateBpm = snapshot.minHeartRateBpm,
                    averageHeartRateBpm = avgHr,
                    maxHeartRateBpm = snapshot.maxHeartRateBpm ?: snapshot.heartRateBpm,
                    updatedAtUtcMillis = finishedAt,
                )
            mutableLastCompletedSummary.value = entity
            val segments = snapshot.splits.toSegmentEntities(activeRowingSessionId, finishedAt)
            scope.launch {
                wearBridge.sendControlCommand(
                    activeRowingSessionId.value,
                    ControlCommandType.STOP,
                    WorkoutModality.ROWING,
                )
                repository.flushTelemetry()
                repository.saveSession(entity, segments)
                healthConnectReader.writeWorkoutSession(
                    HealthConnectReader.HealthWorkoutWritePayload(
                        title = entity.courseTitle ?: "Remo FitBud",
                        isRowing = true,
                        startUtcMillis = activeRowingStartedAtUtcMillis,
                        endUtcMillis = finishedAt,
                        distanceMeters = snapshot.distanceMeters,
                        caloriesKcal = snapshot.energyKcal,
                        notes = "Remo FitBud · ${snapshot.distanceMeters.roundToInt()} m",
                        segments =
                            listOf(
                                HealthExerciseSegmentPayload(
                                    startUtcMillis = activeRowingStartedAtUtcMillis,
                                    endUtcMillis = finishedAt,
                                    exerciseName = entity.courseTitle ?: "Remo",
                                ),
                            ),
                        heartRateSamples = rowingHrSamples.toList(),
                        powerSamplesWatts = rowingPowerSamples.toList(),
                        speedSamplesMps = rowingSpeedSamples.toList(),
                    ),
                )
                autoSyncDriveIfEnabled()
            }
        }

        fun startStrengthSession(routine: StrengthRoutine?) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startSession(sessionId, routine, buildPreviousFromHistory(), buildBestsFromHistory())
            mutablePendingMixedRowingCourseId.value = null
            mutableHasActiveWorkout.value = true
            notifyStrengthStarted(sessionId, routine?.name ?: "Entreno rápido")
            qolPreferencesStore.saveSessionDraft(
                ActiveSessionDraft(
                    modality = WorkoutModality.STRENGTH.name,
                    title = routine?.name ?: "Entreno rápido",
                    savedAtUtcMillis = activeStrengthStartedAtUtcMillis,
                ),
            )
        }

        fun addStrengthExerciseToActiveSession(
            exerciseId: String,
            restBetweenSetsSeconds: Int,
            restAfterExerciseSeconds: Int,
        ) {
            strength.addExercise(
                exerciseId = exerciseId,
                restTimerSeconds = restBetweenSetsSeconds,
                restAfterExerciseSeconds = restAfterExerciseSeconds,
            )
        }

        fun startQuickStrengthExercise(exerciseId: String) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startQuickExercise(sessionId, exerciseId, buildPreviousFromHistory(), buildBestsFromHistory())
            mutablePendingMixedRowingCourseId.value = null
            mutableHasActiveWorkout.value = true
            val title = strength.uiState.value.customSessionTitle ?: "Serie rápida"
            notifyStrengthStarted(sessionId, title)
        }

        private fun resetStrengthTracking() {
            activeStrengthStartedAtUtcMillis = System.currentTimeMillis()
            activeStrengthPlanId = null
            strengthHrMin = null
            strengthHrMax = null
            strengthHrSum = 0L
            strengthHrCount = 0
            strengthLiveCaloriesKcal = 0.0
            strengthHrSamples.clear()
        }

        private fun notifyStrengthStarted(
            sessionId: SessionId,
            title: String,
        ) {
            WorkoutForegroundService.startOrUpdate(
                context = context,
                title = title,
                subtitle = "Sesión de fuerza activa",
            )
            scope.launch {
                wearBridge.sendControlCommand(sessionId.value, ControlCommandType.START, WorkoutModality.STRENGTH)
            }
        }

        fun toggleStrengthSetCompleted(
            entryId: String,
            setId: String,
        ) {
            val now = System.currentTimeMillis()
            strength.toggleSetCompleted(entryId, setId, now)
            persistSingleSetIfActive(entryId, setId, now)
        }

        fun updateStrengthSetWeightAndReps(
            entryId: String,
            setId: String,
            weightKg: Double?,
            reps: Int?,
        ) {
            strength.updateSetWeightAndReps(entryId, setId, weightKg, reps)
            persistSingleSetIfActive(entryId, setId, System.currentTimeMillis())
        }

        fun cycleStrengthSetType(
            entryId: String,
            setId: String,
        ) {
            strength.cycleSetType(entryId, setId)
            persistSingleSetIfActive(entryId, setId, System.currentTimeMillis())
        }

        fun updateStrengthSetType(
            entryId: String,
            setId: String,
            setType: StrengthSetType,
        ) {
            strength.updateSetValues(entryId = entryId, setId = setId, setType = setType)
            persistSingleSetIfActive(entryId, setId, System.currentTimeMillis())
        }

        private fun persistSingleSetIfActive(
            entryId: String,
            setId: String,
            nowUtcMillis: Long,
        ) {
            val state = strength.uiState.value
            val sessionId = state.sessionId?.value
            val entry = state.entries.find { it.entryId == entryId }
            val set = entry?.sets?.find { it.setId == setId }
            if (sessionId != null && entry != null && set != null) {
                scope.launch {
                    repository.saveStrengthSet(sessionId, entry.exerciseId, set, nowUtcMillis)
                }
            }
        }

        fun finishStrengthSession() {
            strength.finishWorkout()
            val state = strength.uiState.value
            if (!state.pendingRoutineUpdatePrompt) {
                persistStrengthCompletion(state)
            }
        }

        fun confirmStrengthCompletion() {
            persistStrengthCompletion(strength.uiState.value)
        }

        fun cancelStrengthSession(saveToHistory: Boolean) {
            val snapshot = strength.uiState.value
            mutablePendingMixedRowingCourseId.value = null
            mutableHasActiveWorkout.value = false
            if (saveToHistory) {
                persistStrengthCompletion(snapshot)
                strength.cancelWorkout()
            } else {
                val sid = snapshot.sessionId?.value
                strength.cancelWorkout()
                WorkoutForegroundService.stop(context)
                if (sid != null) {
                    scope.launch {
                        wearBridge.sendControlCommand(sid, ControlCommandType.STOP, WorkoutModality.STRENGTH)
                        repository.flushTelemetry()
                    }
                }
            }
        }

        fun softDeleteHistorySession(sessionId: String) {
            val now = System.currentTimeMillis()
            history.softDeleteSession(sessionId, now, now)
            scope.launch { repository.softDeleteSession(sessionId, now) }
        }

        suspend fun exportHistoryJson(): String = repository.exportFullHistoryJson()

        fun beginExternalImport(
            sourceLabel: String = "Hevy",
            stageLabel: String = "Leyendo archivo externo...",
        ) {
            mutableExternalImportProgress.value =
                ExternalImportProgress(
                    sourceLabel = sourceLabel,
                    stageLabel = stageLabel,
                    fraction = null,
                )
        }

        fun dismissHevyImportSummary() {
            mutableLastHevyImportSummary.value = null
        }

        suspend fun importHevyCsv(csvText: String): HevyImportSummary {
            mutableExternalImportProgress.value =
                ExternalImportProgress(
                    sourceLabel = "Hevy",
                    stageLabel = "Analizando datos de Hevy...",
                    fraction = IMPORT_START_FRACTION,
                )
            val summary =
                try {
                    repository.importHevyCsv(
                        csvText = csvText,
                        onProgress = { progress -> mutableExternalImportProgress.value = progress },
                    )
                } finally {
                    mutableExternalImportProgress.value = null
                }
            val showAhaModal =
                summary.errorMessage == null &&
                    summary.type == HevyCsvType.WORKOUTS &&
                    summary.workoutsImported > 0
            if (showAhaModal) {
                mutableLastHevyImportSummary.value = summary
            } else {
                mutableLastHevyImportSummary.value = null
                if (summary.errorMessage == null && summary.type == HevyCsvType.MEASUREMENTS) {
                    syncLatestImportedMeasurementToHealth()
                }
                showActionFeedback(
                    title =
                        if (summary.errorMessage == null) {
                            "Importación de Hevy completada"
                        } else {
                            "Error en Hevy CSV"
                        },
                    message = summary.toUserMessage(),
                    isError = summary.errorMessage != null,
                )
            }
            return summary
        }

        fun notifyHevyReadError(message: String) {
            mutableExternalImportProgress.value = null
            showActionFeedback(title = "Importación de Hevy", message = message, isError = true)
        }

        private fun persistStrengthCompletion(state: StrengthWorkoutUiState) {
            val sessionId = state.sessionId?.value ?: return
            val finishedAt = System.currentTimeMillis()
            qolPreferencesStore.clearSessionDraft()
            mutableRecoverableDraft.value = null
            val activeDuration = (finishedAt - activeStrengthStartedAtUtcMillis).coerceAtLeast(0L)
            mutableHasActiveWorkout.value = false
            WorkoutForegroundService.stop(context)
            val estimatedKcal = (activeDuration / 60_000.0) * STRENGTH_KCAL_PER_MIN
            val actualKcal = if (strengthLiveCaloriesKcal > 0.0) strengthLiveCaloriesKcal else estimatedKcal
            val entity = buildCompletedStrengthEntity(state, sessionId, finishedAt, activeDuration, actualKcal)
            mutableLastCompletedSummary.value = entity
            val exerciseSegments =
                buildStrengthExerciseSegments(state, activeStrengthStartedAtUtcMillis, finishedAt)
            val summaryNotes =
                "${state.completedSetCount} series · ${state.totalRepsCount} reps" +
                    " · ${state.totalVolumeKg.roundToInt()} kg"
            scope.launch {
                state.entries.forEach { entry ->
                    entry.sets.filter { it.isCompleted }.forEach { set ->
                        repository.saveStrengthSet(sessionId, entry.exerciseId, set, finishedAt)
                    }
                }
                wearBridge.sendControlCommand(sessionId, ControlCommandType.STOP, WorkoutModality.STRENGTH)
                repository.flushTelemetry()
                repository.saveSession(entity)
                healthConnectReader.writeWorkoutSession(
                    HealthConnectReader.HealthWorkoutWritePayload(
                        title = state.customSessionTitle ?: state.activeRoutine?.name ?: "Fuerza FitBud",
                        isRowing = false,
                        startUtcMillis = activeStrengthStartedAtUtcMillis,
                        endUtcMillis = finishedAt,
                        caloriesKcal = actualKcal,
                        notes = summaryNotes,
                        segments = exerciseSegments,
                        heartRateSamples = strengthHrSamples.toList(),
                    ),
                )
                autoSyncDriveIfEnabled()
            }
        }

        private fun buildCompletedStrengthEntity(
            state: StrengthWorkoutUiState,
            sessionId: String,
            finishedAt: Long,
            activeDuration: Long,
            actualKcal: Double,
        ): WorkoutSessionEntity {
            val avgHr =
                if (strengthHrCount > 0) {
                    (strengthHrSum.toDouble() / strengthHrCount).roundToInt()
                } else {
                    state.liveHeartRateBpm
                }
            return WorkoutSessionEntity(
                sessionId = sessionId,
                modality = WorkoutModality.STRENGTH.name,
                title = state.customSessionTitle ?: state.activeRoutine?.name ?: "Entrenamiento libre",
                routineId = state.activeRoutine?.routineId,
                startedAtUtcMillis = activeStrengthStartedAtUtcMillis,
                endedAtUtcMillis = finishedAt,
                activeDurationMillis = activeDuration,
                totalVolumeKg = state.totalVolumeKg,
                totalSets = state.completedSetCount,
                totalReps = state.totalRepsCount,
                minHeartRateBpm = strengthHrMin ?: state.liveHeartRateBpm,
                averageHeartRateBpm = avgHr,
                maxHeartRateBpm = strengthHrMax ?: state.liveHeartRateBpm,
                totalEnergyKcal = actualKcal,
                updatedAtUtcMillis = finishedAt,
            )
        }

        private fun startObservers() {
            observePersistenceStreams()
            observeHardwareStreams()
        }

        private fun observePersistenceStreams() {
            scope.launch {
                repository.ensureCatalogSeeded()
                repository.ensureDefaultPlansSeeded(buildDefaultMixedPlans())
                refreshRecommendation()
            }
            scope.launch {
                repository.observeSavedWorkoutPlans().collectLatest { mutableSavedPlans.value = it }
            }
            scope.launch {
                repository.observeAllStrengthSets().collectLatest { sets ->
                    mutableAllStrengthSets.value = sets
                    history.updateMuscleHeatmapInputs(
                        sets = sets,
                        catalog = strength.uiState.value.catalog,
                        nowUtcMillis = System.currentTimeMillis(),
                    )
                }
            }
            scope.launch {
                repository.observeAllActiveSessions().collectLatest { sessions ->
                    history.loadSessions(sessions, System.currentTimeMillis())
                    recomputeReadinessSnapshot()
                    if (mutableRecommendation.value == null) {
                        refreshRecommendation()
                    }
                }
            }
            scope.launch {
                repository.observeUserProfile().collectLatest { stored ->
                    stored?.let { syncProfileUnitPreferences(it) }
                }
            }
            scope.launch {
                repository.observeBodyMeasurements().collectLatest { entries ->
                    mutableBodyMeasurements.value = entries
                    history.updateBodyMeasurements(entries, System.currentTimeMillis())
                }
            }
            scope.launch {
                repository.observeExercises().collectLatest { exercises ->
                    strength.syncCatalog(exercises)
                    history.updateMuscleHeatmapInputs(
                        sets = mutableAllStrengthSets.value,
                        catalog = exercises,
                        nowUtcMillis = System.currentTimeMillis(),
                    )
                }
            }
            observeGoogleProfileStream()
            observeKnownDevices()
        }

        private fun observeGoogleProfileStream() {
            scope.launch {
                userProfileDao.observeProfile().collectLatest { entity ->
                    val raw = entity?.googleAccountJson
                    if (!raw.isNullOrBlank()) {
                        runCatching { json.decodeFromString<GoogleAccountProfile>(raw) }
                            .getOrNull()
                            ?.let { stored ->
                                val savedPrefs = appPreferencesStore.loadPreferences()
                                val savedQol = qolPreferencesStore.load()
                                mutableQolPrefs.value = savedQol
                                val draft = savedQol.activeDraft
                                val isDraftValid =
                                    draft != null &&
                                        SessionRecoveryEvaluator.isRecoverable(
                                            draft.savedAtUtcMillis,
                                            System.currentTimeMillis(),
                                        )
                                if (isDraftValid) {
                                    mutableRecoverableDraft.value = draft
                                } else if (draft != null) {
                                    qolPreferencesStore.clearSessionDraft()
                                }
                                val needsFolder =
                                    stored.driveFolderUri.isNullOrBlank() &&
                                        !savedPrefs.driveFolderUri.isNullOrBlank()
                                val merged =
                                    if (needsFolder) {
                                        stored.copy(
                                            driveFolderUri = savedPrefs.driveFolderUri,
                                            driveFolderName = savedPrefs.driveFolderName,
                                        )
                                    } else {
                                        stored
                                    }
                                applyGoogleAccount(merged)
                            }
                    }
                }
            }
        }

        private fun observeKnownDevices() {
            scope.launch {
                knownDeviceDao.observeAllDevices().collectLatest { knownList ->
                    val connectedMachine = deviceDiscovery.uiState.value.connectedMachineId?.value
                    val connectedWearable = deviceDiscovery.uiState.value.connectedWearableId?.value
                    val items =
                        knownList.map { entity ->
                            val category =
                                runCatching { DeviceCategory.valueOf(entity.category) }
                                    .getOrDefault(DeviceCategory.FITNESS_MACHINE_ROWER)
                            KnownDeviceUiItem(
                                deviceKey = entity.deviceKey,
                                address = entity.address,
                                displayName = entity.displayName,
                                category = category,
                                protocolId = entity.protocolId,
                                isConnected =
                                    entity.deviceKey == connectedMachine ||
                                        entity.deviceKey == connectedWearable,
                            )
                        }
                    deviceDiscovery.updateKnownDevices(items)
                }
            }
        }

        fun signInWithGoogle(
            activity: Activity,
            onDriveResolutionNeeded: (IntentSender) -> Unit = {},
            onNeedSystemAccountPicker: (Intent) -> Unit = {},
        ) {
            scope.launch {
                when (
                    val outcome =
                        googleAuthManager.signInWithOutcome(
                            activityContext = activity,
                            serverClientId = BuildConfig.GOOGLE_OAUTH_CLIENT_ID,
                        )
                ) {
                    is GoogleSignInOutcome.Success -> {
                        applySignedInGoogleAccount(outcome.account, activity, onDriveResolutionNeeded)
                    }
                    is GoogleSignInOutcome.NeedsSystemAccountPicker -> {
                        withContext(Dispatchers.Main) {
                            onNeedSystemAccountPicker(outcome.pickerIntent)
                        }
                    }
                    is GoogleSignInOutcome.Cancelled -> {
                        showActionFeedback(
                            title = "Google Sign-In cancelado",
                            message = outcome.message,
                        )
                    }
                    is GoogleSignInOutcome.Failed -> {
                        showActionFeedback(
                            title = "No se pudo iniciar sesión",
                            message = outcome.message,
                            isError = true,
                        )
                    }
                }
            }
        }

        fun handlePickedGoogleAccount(
            activity: Activity,
            email: String,
            onDriveResolutionNeeded: (IntentSender) -> Unit = {},
        ) {
            scope.launch {
                val account = googleAuthManager.profileFromPickedAccount(email)
                applySignedInGoogleAccount(account, activity, onDriveResolutionNeeded)
            }
        }

        private suspend fun applySignedInGoogleAccount(
            account: GoogleAccountProfile,
            activity: Activity,
            onDriveResolutionNeeded: (IntentSender) -> Unit,
        ) {
            saveAndApplyGoogleAccount(account)
            val existing = deviceDiscovery.uiState.value.profile
            val shouldUpdateName =
                account.displayName.isNotBlank() &&
                    (existing.displayName.isBlank() || existing.displayName == existing.displayName.lowercase())
            if (shouldUpdateName) {
                updatePhysiologyProfile(
                    existing.copy(displayName = account.displayName),
                    com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR,
                )
            }
            showActionFeedback(
                title = "Sesión Google iniciada",
                message = "Bienvenido, ${account.displayName}.",
            )
            refreshLiveVitals(userInitiated = false)
            authorizeDriveAccess(activity, onDriveResolutionNeeded, syncAfter = false)
        }

        fun signOutGoogle() {
            scope.launch {
                googleAuthManager.signOut()
                googleDriveSyncManager.setOAuthAccessToken(null)
                saveAndApplyGoogleAccount(GoogleAccountProfile())
            }
        }

        fun isHealthConnectAvailable(): Boolean = healthConnectReader.isAvailable()

        fun healthConnectRequiredPermissions(): Set<String> = healthConnectReader.requiredPermissions

        fun refreshLiveVitals(userInitiated: Boolean = false) {
            scope.launch {
                wearBridge.refreshConnectedNodes()
                if (wearBridge.discoverySnapshot.value.readyWatchNodes.isNotEmpty()) {
                    wearBridge.sendControlCommand(
                        sessionId = activeRowingSessionId.value,
                        command = ControlCommandType.PING,
                    )
                }
                refreshHealthConnectInternal(userInitiated = userInitiated)
            }
        }

        fun refreshHealthConnect(userInitiated: Boolean = false) {
            scope.launch {
                refreshHealthConnectInternal(userInitiated = userInitiated)
            }
        }

        private suspend fun refreshHealthConnectInternal(userInitiated: Boolean) {
            val snap = healthConnectReader.readTodaySnapshot()
            val prevHealth = deviceDiscovery.uiState.value.healthMetrics
            val watchName = wearBridge.discoverySnapshot.value.pairedWatchName ?: prevHealth.connectedWatchName
            deviceDiscovery.updateHealthMetrics(
                HealthDailyMetricsUiState(
                    isAvailable = snap.isAvailable,
                    hasPermissions = snap.hasPermissions,
                    restingHeartRateBpm = snap.restingHeartRateBpm,
                    latestHeartRateBpm = snap.latestHeartRateBpm,
                    latestHeartRateAtUtcMillis = snap.latestHeartRateAtUtcMillis,
                    connectedWatchName = watchName,
                    hrvRmssdMillis = snap.hrvRmssdMillis,
                    sleepDurationMinutes = snap.sleepDurationMinutes,
                    sleepQualityLabel = snap.sleepQualityLabel,
                    weightKg = snap.weightKg,
                    heightCm = snap.heightCm,
                    bodyFatPercent = snap.bodyFatPercent,
                ),
            )
            if (snap.hasPermissions) {
                hydrateProfileFromHealthSnapshot(snap)
                val bioHistory = healthConnectReader.readBiomarkerHistory()
                history.updateHealthBiomarkers(bioHistory, System.currentTimeMillis())
            }
            recomputeReadinessSnapshot()
            if (userInitiated) {
                notifyVitalsUpdated(snap.hasPermissions, snap.latestHeartRateBpm, snap.sleepDurationMinutes)
            }
        }

        private suspend fun hydrateProfileFromHealthSnapshot(
            snap: com.fitbud.core.data.google.HealthConnectDailySnapshot,
        ) {
            val existing = deviceDiscovery.uiState.value.profile
            val hydrated =
                HealthProfileHydrator.mergeProfileWithHealthSnapshot(
                    profile = existing,
                    snapshot =
                        HealthSnapshotFields(
                            weightKg = snap.weightKg,
                            heightCm = snap.heightCm,
                            bodyFatPercent = snap.bodyFatPercent,
                            restingHeartRateBpm = snap.restingHeartRateBpm,
                        ),
                    overwriteExisting = false,
                )
            if (hydrated != existing) {
                deviceDiscovery.updatePhysiologyProfile(hydrated)
                repository.saveUserProfile(hydrated, System.currentTimeMillis())
            }
        }

        private fun notifyVitalsUpdated(
            hasPermissions: Boolean,
            hcLatestHrBpm: Int?,
            sleepMinutes: Int?,
        ) {
            val effectiveHr =
                HealthProfileHydrator.resolveEffectiveHeartRate(
                    liveWatchHrBpm = deviceDiscovery.uiState.value.healthMetrics.liveWatchHeartRateBpm,
                    liveWatchAtUtcMillis =
                        deviceDiscovery.uiState.value.healthMetrics.liveWatchHeartRateUtcMillis,
                    healthConnectHrBpm = hcLatestHrBpm,
                    nowUtcMillis = System.currentTimeMillis(),
                )
            val hrPart = effectiveHr.bpm?.let { "FC $it bpm" } ?: "FC actualizada"
            val sleepPart = sleepMinutes?.let { " · Sueño ${it / 60}h ${it % 60}m" }.orEmpty()
            val msg =
                if (hasPermissions || effectiveHr.isLiveFromWatch) {
                    "$hrPart$sleepPart sincronizados."
                } else {
                    "Permisos de Google Health Connect pendientes."
                }
            showActionFeedback(
                title = "Constantes vitales actualizadas",
                message = msg,
                isError = !hasPermissions && !effectiveHr.isLiveFromWatch,
            )
        }

        private fun recomputeReadinessSnapshot() {
            val now = System.currentTimeMillis()
            val sevenDaysMs = 7L * MILLIS_PER_DAY
            val twentyEightDaysMs = 28L * MILLIS_PER_DAY
            val activeSessions = history.uiState.value.allSessions.filter { it.deletedAtUtcMillis == null }
            val acute7d =
                activeSessions
                    .filter { now - it.startedAtUtcMillis <= sevenDaysMs }
                    .sumOf {
                        ReadinessEngine.computeSessionLoad(
                            it.activeDurationMillis,
                            it.totalVolumeKg,
                            it.totalEnergyKcal,
                        )
                    }
            val total28d =
                activeSessions
                    .filter { now - it.startedAtUtcMillis <= twentyEightDaysMs }
                    .sumOf {
                        ReadinessEngine.computeSessionLoad(
                            it.activeDurationMillis,
                            it.totalVolumeKg,
                            it.totalEnergyKcal,
                        )
                    }
            val health = deviceDiscovery.uiState.value.healthMetrics
            val profile = deviceDiscovery.uiState.value.profile
            mutableReadinessSnapshot.value =
                ReadinessEngine.calculate(
                    ReadinessInputs(
                        acuteLoad7d = acute7d,
                        chronicLoad28d = ReadinessEngine.weeklyChronicAverage(total28d),
                        restingHeartRateBpm = health.restingHeartRateBpm,
                        baselineRestingHrBpm = profile.restingHeartRateBpm,
                        hrvRmssdMillis = health.hrvRmssdMillis,
                        sleepDurationMinutes = health.sleepDurationMinutes,
                    ),
                )
        }

        fun toggleDriveAutoSync(enabled: Boolean) {
            if (enabled) {
                WeeklyAutoBackupWorker.schedule(context)
            } else {
                WeeklyAutoBackupWorker.cancel(context)
            }
            scope.launch {
                saveAndApplyGoogleAccount(currentGoogleProfile.copy(driveSyncEnabled = enabled))
            }
        }

        fun setSelectedDriveFolder(
            folderUri: Uri,
            folderName: String,
            syncNow: Boolean = false,
        ) {
            val uriStr = folderUri.toString()
            appPreferencesStore.saveDriveFolder(uriStr, folderName, null)
            scope.launch {
                saveAndApplyGoogleAccount(
                    currentGoogleProfile.copy(
                        driveFolderUri = uriStr,
                        driveFolderName = folderName,
                        driveSyncStatusMessage = "Carpeta Drive configurada: $folderName",
                    ),
                )
                if (syncNow) {
                    performDriveSync(userInitiated = true)
                } else {
                    showActionFeedback(
                        title = "Carpeta de Drive guardada",
                        message = "Los respaldos de AI Coach se subirán a «$folderName».",
                    )
                }
            }
        }

        fun syncHistoryToDrive(
            activity: Activity? = null,
            onDriveResolutionNeeded: (IntentSender) -> Unit = {},
            onNeedDriveFolderPicker: () -> Unit = {},
        ) {
            scope.launch {
                val hasFolder = !currentGoogleProfile.driveFolderUri.isNullOrBlank()
                if (hasFolder || googleDriveSyncManager.hasActiveToken()) {
                    performDriveSync(userInitiated = true)
                } else {
                    withContext(Dispatchers.Main) {
                        onNeedDriveFolderPicker()
                    }
                    if (activity != null && currentGoogleProfile.isSignedIn) {
                        authorizeDriveAccess(activity, onDriveResolutionNeeded, syncAfter = false)
                    }
                }
            }
        }

        fun handleDriveAuthIntentResult(
            activity: Activity,
            data: Intent?,
        ) {
            scope.launch {
                val token = googleAuthManager.extractDriveTokenFromIntent(activity, data)
                if (!token.isNullOrBlank()) {
                    googleDriveSyncManager.setOAuthAccessToken(token)
                    performDriveSync(userInitiated = true)
                }
            }
        }

        private suspend fun authorizeDriveAccess(
            activity: Activity,
            onDriveResolutionNeeded: (IntentSender) -> Unit,
            syncAfter: Boolean,
        ) {
            when (val auth = googleAuthManager.requestDriveAuthorization(activity)) {
                is DriveAuthResult.Authorized -> {
                    googleDriveSyncManager.setOAuthAccessToken(auth.accessToken)
                    if (syncAfter) performDriveSync(userInitiated = true)
                }
                is DriveAuthResult.NeedsResolution -> {
                    onDriveResolutionNeeded(auth.pendingIntent.intentSender)
                }
                is DriveAuthResult.Failed -> {
                    if (syncAfter) {
                        performDriveSync(userInitiated = true)
                    } else {
                        saveAndApplyGoogleAccount(
                            currentGoogleProfile.copy(driveSyncStatusMessage = auth.reason),
                        )
                    }
                }
            }
        }

        private suspend fun performDriveSync(userInitiated: Boolean = false) {
            val jsonExport = repository.exportFullHistoryJson()
            val sessionCount = history.uiState.value.allSessions.size
            val res =
                googleDriveSyncManager.syncWorkoutHistory(
                    account = currentGoogleProfile,
                    historyExportJson = jsonExport,
                    sessionCount = sessionCount,
                )
            val nextSyncTime =
                if (res.success) {
                    System.currentTimeMillis()
                } else {
                    currentGoogleProfile.lastDriveSyncUtcMillis
                }
            saveAndApplyGoogleAccount(
                currentGoogleProfile.copy(
                    lastDriveSyncUtcMillis = nextSyncTime,
                    driveSyncStatusMessage = res.message,
                ),
            )
            if (userInitiated) {
                showActionFeedback(
                    title = if (res.success) "Respaldo en Google Drive" else "Respaldo Drive pendiente",
                    message = res.message,
                    isError = !res.success,
                )
            }
        }

        private suspend fun autoSyncDriveIfEnabled() {
            val hasDestination =
                !currentGoogleProfile.driveFolderUri.isNullOrBlank() || googleDriveSyncManager.hasActiveToken()
            if (currentGoogleProfile.driveSyncEnabled && hasDestination) {
                performDriveSync(userInitiated = false)
            }
        }

        private suspend fun saveAndApplyGoogleAccount(account: GoogleAccountProfile) {
            applyGoogleAccount(account)
            val now = System.currentTimeMillis()
            val existing =
                userProfileDao.getProfile()
                    ?: UserPhysiologyProfileEntity(updatedAtUtcMillis = now)
            userProfileDao.upsertProfile(
                existing.copy(
                    googleAccountJson = json.encodeToString(account),
                    updatedAtUtcMillis = now,
                ),
            )
        }

        private fun applyGoogleAccount(account: GoogleAccountProfile) {
            currentGoogleProfile = account
            deviceDiscovery.updateGoogleAccount(
                GoogleAccountUiState(
                    isSignedIn = account.isSignedIn,
                    isLocalFallback = account.isLocalFallback,
                    displayName = account.displayName,
                    email = account.email,
                    photoUrl = account.photoUrl,
                    driveSyncEnabled = account.driveSyncEnabled,
                    lastDriveSyncUtcMillis = account.lastDriveSyncUtcMillis,
                    driveSyncStatusMessage = account.driveSyncStatusMessage,
                    driveFolderName = account.driveFolderName,
                    hasDriveFolderSelected = !account.driveFolderUri.isNullOrBlank(),
                ),
            )
        }

        fun generateAiRowingCourse(
            request: AiRowingCourseRequest,
            autoStart: Boolean,
            onCourseReady: (MachineCourse) -> Unit = {},
        ) {
            if (mutableIsGeneratingRowingCourse.value) return
            scope.launch {
                mutableIsGeneratingRowingCourse.value = true
                try {
                    val profile = deviceDiscovery.uiState.value.profile
                    val health = deviceDiscovery.uiState.value.healthMetrics
                    val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                    val maxHr =
                        com.fitbud.core.domain.model.HeartRateZoneCalculator
                            .effectiveMaxHeartRate(profile, currentYear)
                            .bpm
                    val restingHr = health.restingHeartRateBpm ?: profile.restingHeartRateBpm ?: 60
                    val recentSummary =
                        history.uiState.value.allSessions.take(4).map { session ->
                            val min = (session.activeDurationMillis / 60_000L).coerceAtLeast(1L)
                            "${session.modality}:${session.courseTitle ?: session.modality} ($min min)"
                        }
                    val enriched =
                        request.copy(
                            userMaxHrBpm = maxHr,
                            restingHrBpm = restingHr,
                            recentSessionsSummary = recentSummary,
                        )
                    val result =
                        aiRowingCourseGenerator.generateCourse(
                            request = enriched,
                            geminiApiKey = BuildConfig.GEMINI_API_KEY,
                        )
                    rowing.addGeneratedCourse(result.course)
                    appPreferencesStore.saveCustomRowingCourses(rowing.uiState.value.allCourses)
                    if (autoStart) {
                        startRowingSession(result.course)
                    }
                    withContext(Dispatchers.Main) {
                        onCourseReady(result.course)
                    }
                } finally {
                    mutableIsGeneratingRowingCourse.value = false
                }
            }
        }

        fun refreshRecommendation() {
            val courses = rowing.uiState.value.allCourses
            val catalog = strength.uiState.value.catalog
            if (courses.isEmpty() && catalog.isEmpty()) return

            recommendationJob?.cancel()
            recommendationJob =
                scope.launch {
                    mutableIsRefreshingRecommendation.value = true
                    try {
                        val seed = recommendationCounter++
                        val preferredModality =
                            if (seed == 0) {
                                null
                            } else if (seed % 2 == 1) {
                                "STRENGTH"
                            } else {
                                "ROWING"
                            }
                        val request =
                            buildAiRecommendationRequest(
                                courses = courses,
                                catalog = catalog,
                                preferredModality = preferredModality,
                                variationSeed = seed,
                            )
                        val decision =
                            aiRecommendationEngine.generateDailyRecommendation(
                                request = request,
                                geminiApiKey = BuildConfig.GEMINI_API_KEY,
                            )
                        applyAiRecommendationDecision(decision, courses, catalog)
                    } finally {
                        mutableIsRefreshingRecommendation.value = false
                    }
                }
        }

        private fun buildAiRecommendationRequest(
            courses: List<MachineCourse>,
            catalog: List<com.fitbud.core.domain.strength.ExerciseDefinition>,
            preferredModality: String?,
            variationSeed: Int,
        ): AiRecommendationRequest {
            val profile = deviceDiscovery.uiState.value.profile
            val health = deviceDiscovery.uiState.value.healthMetrics
            val sessions = history.uiState.value.allSessions
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val ageYears = profile.birthYear?.let { (currentYear - it).coerceIn(14, 95) }
            val recentSummary =
                sessions.take(5).map { session ->
                    val min = (session.activeDurationMillis / 60_000L).coerceAtLeast(1L)
                    "${session.modality}:${session.courseTitle ?: session.modality} ($min min)"
                }
            val maxHrBpm =
                com.fitbud.core.domain.model.HeartRateZoneCalculator
                    .effectiveMaxHeartRate(profile, currentYear)
                    .bpm
            return AiRecommendationRequest(
                ageYears = ageYears,
                weightKg = profile.weightKg,
                restingHrBpm = health.restingHeartRateBpm ?: profile.restingHeartRateBpm ?: 60,
                maxHrBpm = maxHrBpm,
                sleepMinutes = health.sleepDurationMinutes,
                sleepQualityLabel = health.sleepQualityLabel,
                hrvRmssdMillis = health.hrvRmssdMillis,
                recentSessionsSummary = recentSummary,
                availableCourses = courses.map { it.courseId to it.title },
                availableExercises =
                    catalog.map {
                        Triple(it.exerciseId, it.name, it.primaryMuscle.name)
                    },
                excludedCourseIds = recentRecommendationCourseIds.toSet(),
                excludedTitles = recentRecommendationTitles.toSet(),
                preferredModality = preferredModality,
                variationSeed = variationSeed,
                readinessScore = mutableReadinessSnapshot.value.score,
                acwr = mutableReadinessSnapshot.value.acwr,
            )
        }

        private fun applyAiRecommendationDecision(
            decision: com.fitbud.core.data.ai.AiRecommendationDecision,
            courses: List<MachineCourse>,
            catalog: List<com.fitbud.core.domain.strength.ExerciseDefinition>,
        ) {
            if (decision.title.isNotBlank()) {
                recentRecommendationTitles.addLast(decision.title)
                if (recentRecommendationTitles.size > 6) recentRecommendationTitles.removeFirst()
            }
            decision.courseId?.let { cid ->
                recentRecommendationCourseIds.addLast(cid)
                if (recentRecommendationCourseIds.size > 4) recentRecommendationCourseIds.removeFirst()
            }
            val matchedCourse = courses.firstOrNull { it.courseId == decision.courseId }
            if (decision.modality == "ROWING" && matchedCourse != null) {
                mutableRecommendation.value =
                    WorkoutRecommendation.RowingCourseRec(
                        course = matchedCourse,
                        title = decision.title,
                        subtitle = decision.reason,
                        sourceLabel = decision.sourceLabel,
                    )
            } else if (catalog.isNotEmpty()) {
                val chosenIds =
                    decision.exerciseIds.ifEmpty {
                        catalog.shuffled().take(4).map { it.exerciseId }
                    }
                val now = System.currentTimeMillis()
                val activities =
                    chosenIds.mapIndexed { idx, exId ->
                        val actId = "rec-$exId-$idx"
                        WorkoutPlanActivity.StrengthActivity(
                            activityId = actId,
                            orderIndex = idx,
                            exerciseId = exId,
                            sets = QuickStrengthDefaults.defaultSets(actId),
                        )
                    }
                val plan =
                    SavedWorkoutPlan(
                        planId = "rec_dynamic_$now",
                        name = decision.title,
                        activities = activities,
                        createdAtUtcEpochMillis = now,
                        updatedAtUtcEpochMillis = now,
                    )
                mutableRecommendation.value =
                    WorkoutRecommendation.GeneratedStrengthRec(
                        plan = plan,
                        subtitle = decision.reason,
                        sourceLabel = decision.sourceLabel,
                    )
            }
        }

        private fun buildPreviousFromHistory(): Map<String, List<PreviousSetRecord>> =
            mutableAllStrengthSets.value
                .filter { it.isCompleted }
                .groupBy { it.exerciseId }
                .mapValues { (_, sets) ->
                    sets
                        .sortedWith(
                            compareByDescending<StrengthSetLogEntity> {
                                it.completedAtUtcMillis ?: it.updatedAtUtcMillis
                            }.thenBy { it.orderIndex },
                        ).take(4)
                        .map { PreviousSetRecord(weightKg = it.weightKg ?: 0.0, reps = it.reps ?: 0) }
                }

        private fun buildBestsFromHistory(): Map<String, ExerciseHistoricalBest> =
            mutableAllStrengthSets.value
                .filter { it.isCompleted && it.setType != StrengthSetType.WARMUP.name }
                .groupBy { it.exerciseId }
                .mapValues { (_, sets) ->
                    val maxWeight = sets.mapNotNull { it.weightKg }.maxOrNull() ?: 0.0
                    val maxVol =
                        sets.maxOfOrNull { s -> (s.weightKg ?: 0.0) * (s.reps ?: 0) } ?: 0.0
                    val est1Rm =
                        sets.mapNotNull { s ->
                            val w = s.weightKg ?: return@mapNotNull null
                            val r = (s.reps ?: 1).coerceAtLeast(1)
                            w * (1.0 + r / 30.0)
                        }.maxOrNull() ?: maxWeight
                    ExerciseHistoricalBest(
                        maxWeightKg = maxWeight,
                        maxEstimated1RmKg = est1Rm,
                        maxSetVolumeKg = maxVol,
                    )
                }

        private fun syncProfileUnitPreferences(profile: UserPhysiologyProfile) {
            val unit =
                if (profile.unitSystem == MeasurementUnitSystem.IMPERIAL) WeightUnit.LB else WeightUnit.KG
            deviceDiscovery.updatePhysiologyProfile(profile)
            val prefs = deviceDiscovery.uiState.value
            deviceDiscovery.updatePreferences(unit, prefs.autoPauseEnabled, prefs.themePreference)
        }

        private fun observeHardwareStreams() {
            scope.launch { bleClient.telemetrySamples.collect { dispatchLiveTelemetrySample(it) } }
            scope.launch { wearBridge.incomingSamples.collect { dispatchLiveTelemetrySample(it) } }
            scope.launch {
                bleClient.consoleManualOverrideWarning.collect { rowing.setConsoleManualOverrideWarning(it) }
            }
            scope.launch {
                bleClient.connectionState.collect { connState ->
                    val machineId = deviceDiscovery.uiState.value.connectedMachineId ?: return@collect
                    rowing.updateDeviceConnection(machineId, isMachine = true, connectionState = connState)
                }
            }
            scope.launch {
                wearBridge.discoverySnapshot.collect { snap ->
                    deviceDiscovery.onPairedWatchWithoutAppDetected(snap.pairedWithoutApp)
                    deviceDiscovery.updateConnectedWatchName(snap.pairedWatchName)
                    snap.readyWatchNodes.forEach { watch ->
                        val watchId = DeviceId("wear_${watch.nodeId}")
                        deviceDiscovery.onDeviceDiscovered(
                            DiscoveredDevice(
                                deviceId = watchId,
                                displayName = watch.displayName,
                                category = DeviceCategory.WEARABLE_SMARTWATCH,
                                batteryPercent = watch.batteryPercent,
                            ),
                        )
                        if (deviceDiscovery.uiState.value.connectedWearableId == null) {
                            deviceDiscovery.connectDevice(watchId)
                        }
                    }
                }
            }
        }

        private suspend fun dispatchLiveTelemetrySample(sample: MetricSample) {
            if (sample.metricType == MetricType.HEART_RATE) {
                val bpm = sample.numericValue.roundToInt()
                val watchName = wearBridge.discoverySnapshot.value.pairedWatchName
                deviceDiscovery.updateLiveWatchHeartRate(
                    bpm = bpm,
                    atUtcMillis = sample.timestamp.wallClockUtcEpochMillis,
                    watchName = watchName,
                )
            }
            repository.recordTelemetrySample(sample)
            val rowingState = rowing.uiState.value
            val ts = sample.timestamp.wallClockUtcEpochMillis
            if (rowingState.sessionState == SessionState.Active || rowingState.sessionState is SessionState.Paused) {
                recordRowingHealthSample(sample, ts)
                rowing.onTelemetrySample(
                    sample = sample,
                    nowMonotonicNanos = sample.timestamp.monotonicNanos,
                    activeDurationMillis = rowingState.activeDurationMillis,
                )
            } else if (strength.uiState.value.sessionId != null && !strength.uiState.value.sessionFinished) {
                handleStrengthTelemetrySample(sample, ts)
            }
        }

        private fun startRowingTicker() {
            rowingTickerJob?.cancel()
            rowingTickerJob =
                scope.launch {
                    var activeMillis = 0L
                    var lastWarnedBlockIndex: Int? = null
                    while (isActive) {
                        delay(TICK_INTERVAL_MS)
                        val state = rowing.uiState.value
                        if (state.sessionState == SessionState.Active) {
                            activeMillis += TICK_INTERVAL_MS
                            val heartbeatSample =
                                MetricSample(
                                    sampleId = SampleId("tick-$activeMillis"),
                                    sessionId = activeRowingSessionId,
                                    sourceDeviceId = DeviceId("runtime-clock"),
                                    sourceCategory = DeviceCategory.FITNESS_MACHINE_ROWER,
                                    metricType = MetricType.SPEED,
                                    numericValue = state.speedMps,
                                    timestamp =
                                        SampleTimestamp(
                                            monotonicNanos = SystemClock.elapsedRealtimeNanos(),
                                            wallClockUtcEpochMillis = System.currentTimeMillis(),
                                        ),
                                )
                            rowing.onTelemetrySample(
                                sample = heartbeatSample,
                                nowMonotonicNanos = heartbeatSample.timestamp.monotonicNanos,
                                activeDurationMillis = activeMillis,
                            )
                            val updated = rowing.uiState.value
                            val upcoming = updated.resistanceState?.upcomingChange
                            if (upcoming != null && upcoming.nextBlockIndex != lastWarnedBlockIndex) {
                                lastWarnedBlockIndex = upcoming.nextBlockIndex
                                emitAudioCue(
                                    AudioCueEvent(
                                        type = AudioCueType.BLOCK_CHANGE_5S,
                                        spokenText = "Nivel ${upcoming.nextEffectiveLevel} en 5 segundos",
                                    ),
                                )
                            }
                            val targetLevel = updated.resistanceState?.effectiveLevel
                            if (targetLevel != null && targetLevel != lastCommandedResistanceLevel) {
                                lastCommandedResistanceLevel = targetLevel
                                bleClient.setTargetResistance(targetLevel)
                            }
                            val subtitle =
                                "${formatDurationSeconds(activeMillis / 1000L)} · " +
                                    "${updated.distanceMeters.roundToInt()} m · " +
                                    "${formatPaceSecondsPer500m(updated.paceSecondsPer500m)}/500m"
                            WorkoutForegroundService.startOrUpdate(
                                context = context,
                                title = updated.activeCourse?.title ?: "Remo Libre",
                                subtitle = subtitle,
                            )
                        }
                    }
                }
        }

        private fun recordRowingHealthSample(
            sample: MetricSample,
            tsMillis: Long,
        ) {
            when (sample.metricType) {
                MetricType.HEART_RATE ->
                    recordBoundedSample(rowingHrSamples, tsMillis to sample.numericValue.roundToInt())
                MetricType.POWER ->
                    recordBoundedSample(rowingPowerSamples, tsMillis to sample.numericValue)
                MetricType.SPEED ->
                    recordBoundedSample(rowingSpeedSamples, tsMillis to sample.numericValue)
                else -> Unit
            }
        }

        private fun handleStrengthTelemetrySample(
            sample: MetricSample,
            tsMillis: Long,
        ) {
            when (sample.metricType) {
                MetricType.HEART_RATE -> {
                    val bpm = sample.numericValue.roundToInt()
                    val maxHr = deviceDiscovery.uiState.value.effectiveMaxHeartRate.bpm
                    strength.onWearHeartRate(bpm, maxHr)
                    strengthHrMin = minOf(strengthHrMin ?: bpm, bpm)
                    strengthHrMax = maxOf(strengthHrMax ?: bpm, bpm)
                    strengthHrSum += bpm
                    strengthHrCount += 1
                    recordBoundedSample(strengthHrSamples, tsMillis to bpm)
                }
                MetricType.ENERGY_KCAL -> {
                    val kcal = sample.numericValue
                    if (kcal > 0.0) {
                        strengthLiveCaloriesKcal = maxOf(strengthLiveCaloriesKcal, kcal)
                        strength.onWearCalories(strengthLiveCaloriesKcal)
                    }
                }
                else -> Unit
            }
        }

        private fun buildStrengthExerciseSegments(
            state: StrengthWorkoutUiState,
            startUtcMillis: Long,
            endUtcMillis: Long,
        ): List<HealthExerciseSegmentPayload> {
            val completedEntries =
                state.entries.filter { entry -> entry.sets.any { it.isCompleted } }
            if (completedEntries.isEmpty() || endUtcMillis <= startUtcMillis) return emptyList()
            val totalDuration = endUtcMillis - startUtcMillis
            val catalogById = state.catalog.associateBy { it.exerciseId }
            val sliceMs = (totalDuration / completedEntries.size).coerceAtLeast(1L)
            return completedEntries.mapIndexed { idx, entry ->
                val segStart = startUtcMillis + idx * sliceMs
                val segEnd =
                    if (idx == completedEntries.lastIndex) {
                        endUtcMillis
                    } else {
                        (segStart + sliceMs).coerceAtMost(endUtcMillis)
                    }
                val name = catalogById[entry.exerciseId]?.name ?: entry.exerciseId
                val reps = entry.sets.filter { it.isCompleted }.sumOf { it.reps ?: 0 }
                HealthExerciseSegmentPayload(
                    startUtcMillis = segStart,
                    endUtcMillis = segEnd,
                    exerciseName = name,
                    repetitions = reps,
                )
            }
        }

        private fun syncLatestImportedMeasurementToHealth() {
            scope.launch {
                val latest = mutableBodyMeasurements.value.maxByOrNull { it.recordedAtUtcMillis } ?: return@launch
                healthConnectReader.writeUserVitals(
                    HealthUserVitalsWritePayload(
                        weightKg = latest.weightKg,
                        bodyFatPercent = latest.measurements.bodyFatPercent,
                        recordedAtUtcMillis = latest.recordedAtUtcMillis,
                    ),
                )
            }
        }

        private fun <T> recordBoundedSample(
            buffer: MutableList<T>,
            item: T,
        ) {
            if (buffer.size < MAX_HEALTH_SAMPLES) {
                buffer.add(item)
            }
        }

        companion object {
            private const val DEFAULT_WEIGHT_KG = 78.0
            private const val TICK_INTERVAL_MS = 1000L
            private const val STRENGTH_KCAL_PER_MIN = 5.5
            private const val HIIT_KCAL_PER_MIN = 9.0
            private const val SCAN_DURATION_SECONDS = 10
            private const val SCAN_COOLDOWN_SECONDS = 3
            private const val MILLIS_PER_DAY = 86_400_000L
            private const val IMPORT_START_FRACTION = 0.05f
            private const val MAX_HEALTH_SAMPLES = 3600
        }
    }

private fun List<RowingSplit>.toSegmentEntities(
    sessionId: SessionId,
    nowUtcMillis: Long,
): List<WorkoutSegmentEntity> =
    mapIndexed { idx, split ->
        WorkoutSegment(
            segmentId = SegmentId(UUID.randomUUID().toString()),
            sessionId = sessionId,
            index = idx,
            trigger = split.trigger,
            startTimestamp = SampleTimestamp(0L, nowUtcMillis - split.durationMillis),
            endTimestamp = SampleTimestamp(split.durationMillis * 1_000_000L, nowUtcMillis),
            activeDurationMillis = split.durationMillis,
            metrics =
                SegmentMetrics(
                    distanceMeters = split.distanceMeters,
                    averagePowerWatts = split.averagePowerWatts,
                    averageHeartRateBpm = split.averageHeartRateBpm,
                ),
        ).toEntity(nowUtcMillis)
    }

private fun buildDefaultMixedPlans(): List<SavedWorkoutPlan> {
    val now = System.currentTimeMillis()
    return listOf(defaultTorsoRowPlan(now), defaultLegsPlan(now))
}

private fun defaultTorsoRowPlan(now: Long): SavedWorkoutPlan =
    SavedWorkoutPlan(
        planId = "plan-torso-remo",
        name = "Torso + Remo 2K",
        activities =
            listOf(
                WorkoutPlanActivity.StrengthActivity(
                    activityId = "act-bench",
                    orderIndex = 0,
                    exerciseId = "ex_barbell_bench_press",
                    restBetweenSetsSeconds = 90,
                    restBetweenRepsSeconds = 0,
                    sets = QuickStrengthDefaults.defaultSets("act-bench"),
                ),
                WorkoutPlanActivity.StrengthActivity(
                    activityId = "act-curl",
                    orderIndex = 1,
                    exerciseId = "ex_db_hammer_curl",
                    restBetweenSetsSeconds = 60,
                    restBetweenRepsSeconds = 0,
                    sets = QuickStrengthDefaults.defaultSets("act-curl"),
                ),
                WorkoutPlanActivity.RowingCourseActivity(
                    activityId = "act-row-2k",
                    orderIndex = 2,
                    courseId = "course_rowing_nordic_2k",
                ),
            ),
        createdAtUtcEpochMillis = now,
        updatedAtUtcEpochMillis = now,
    )

private fun defaultLegsPlan(now: Long): SavedWorkoutPlan =
    SavedWorkoutPlan(
        planId = "plan-pierna-completa",
        name = "Pierna Completa",
        activities =
            listOf(
                WorkoutPlanActivity.StrengthActivity(
                    activityId = "act-squat",
                    orderIndex = 0,
                    exerciseId = "ex_barbell_back_squat",
                    restBetweenSetsSeconds = 120,
                    restBetweenRepsSeconds = 0,
                    sets = QuickStrengthDefaults.defaultSets("act-squat"),
                ),
                WorkoutPlanActivity.StrengthActivity(
                    activityId = "act-leg-ext",
                    orderIndex = 1,
                    exerciseId = "ex_leg_extension",
                    restBetweenSetsSeconds = 90,
                    restBetweenRepsSeconds = 0,
                    sets = QuickStrengthDefaults.defaultSets("act-leg-ext"),
                ),
            ),
        createdAtUtcEpochMillis = now,
        updatedAtUtcEpochMillis = now,
    )
