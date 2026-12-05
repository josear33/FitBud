@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app.runtime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.SystemClock
import com.fitbud.app.BuildConfig
import com.fitbud.app.service.WorkoutForegroundService
import com.fitbud.core.ble.BleCommunicationLogger
import com.fitbud.core.ble.BleScanEvent
import com.fitbud.core.ble.BleScanner
import com.fitbud.core.ble.FitnessMachineBleClient
import com.fitbud.core.data.ai.AiRecommendationEngine
import com.fitbud.core.data.ai.AiRecommendationRequest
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
import com.fitbud.core.data.google.HealthConnectReader
import com.fitbud.core.data.repository.WorkoutPersistenceRepository
import com.fitbud.core.domain.courses.MachineCourse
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
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.ExerciseHistoricalBest
import com.fitbud.core.domain.strength.StrengthRoutine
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class LaunchedPlanModality {
    ROWING,
    STRENGTH,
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
        override val sourceLabel: String = "Motor perfil local",
    ) : WorkoutRecommendation

    data class GeneratedStrengthRec(
        val plan: SavedWorkoutPlan,
        override val title: String = plan.name,
        override val subtitle: String,
        override val sourceLabel: String = "Motor perfil local",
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
        private val bleLogger: BleCommunicationLogger,
        private val wearBridge: WearOsDataLayerBridge,
        private val repository: WorkoutPersistenceRepository,
        private val knownDeviceDao: KnownDeviceDao,
        private val userProfileDao: UserProfileDao,
        private val googleAuthManager: GoogleAuthManager,
        private val healthConnectReader: HealthConnectReader,
        private val googleDriveSyncManager: GoogleDriveSyncManager,
        private val aiRecommendationEngine: AiRecommendationEngine,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val json = Json { ignoreUnknownKeys = true }

        val deviceDiscovery = DeviceDiscoveryStateHolder()
        val rowing = RowingSessionCoordinator()
        val strength = StrengthSessionCoordinator(bodyWeightKg = DEFAULT_WEIGHT_KG)
        val history = WorkoutHistoryCoordinator()

        val samplePrevious: Map<String, List<PreviousSetRecord>> = buildDefaultPrevious()
        val sampleBests: Map<String, ExerciseHistoricalBest> = buildDefaultBests()

        private val mutableSavedPlans = MutableStateFlow<List<SavedWorkoutPlan>>(emptyList())
        val savedPlans: StateFlow<List<SavedWorkoutPlan>> = mutableSavedPlans.asStateFlow()

        private val mutableAllStrengthSets = MutableStateFlow<List<StrengthSetLogEntity>>(emptyList())
        val allStrengthSets: StateFlow<List<StrengthSetLogEntity>> = mutableAllStrengthSets.asStateFlow()

        private val mutablePendingMixedRowingCourseId = MutableStateFlow<String?>(null)
        val pendingMixedRowingCourseId: StateFlow<String?> = mutablePendingMixedRowingCourseId.asStateFlow()

        private val mutableHasActiveWorkout = MutableStateFlow(false)
        val hasActiveWorkout: StateFlow<Boolean> = mutableHasActiveWorkout.asStateFlow()

        private val mutableRecommendation = MutableStateFlow<WorkoutRecommendation?>(null)
        val recommendation: StateFlow<WorkoutRecommendation?> = mutableRecommendation.asStateFlow()

        private var currentGoogleProfile = GoogleAccountProfile()
        private var scanCooldownJob: Job? = null

        private val scannedBleEvents = mutableMapOf<DeviceId, BleScanEvent>()
        private var scanJob: Job? = null
        private var rowingTickerJob: Job? = null
        private var activeRowingSessionId: SessionId = SessionId("row-idle")
        private var activeRowingStartedAtUtcMillis: Long = 0L
        private var lastCommandedResistanceLevel: Int? = null

        private var activeStrengthStartedAtUtcMillis: Long = 0L
        private var strengthHrMin: Int? = null
        private var strengthHrMax: Int? = null
        private var strengthHrSum: Long = 0L
        private var strengthHrCount: Int = 0

        init {
            startObservers()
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
            scope.launch { repository.saveUserProfile(profile, System.currentTimeMillis()) }
        }

        fun updatePreferences(
            weightUnit: WeightUnit,
            autoPauseEnabled: Boolean,
            themePreference: AppThemePreference,
        ) {
            deviceDiscovery.updatePreferences(weightUnit, autoPauseEnabled, themePreference)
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

            return if (strengthActs.isNotEmpty()) {
                resetStrengthTracking()
                val sessionId = SessionId(UUID.randomUUID().toString())
                strength.startFromPlan(sessionId, plan, samplePrevious, sampleBests)
                mutablePendingMixedRowingCourseId.value = rowingActs.firstOrNull()?.courseId
                notifyStrengthStarted(sessionId, plan.name)
                LaunchedPlanModality.STRENGTH
            } else if (rowingActs.isNotEmpty()) {
                val course =
                    rowing.uiState.value.allCourses.find { it.courseId == rowingActs.first().courseId }
                startRowingSession(course)
                mutablePendingMixedRowingCourseId.value = null
                LaunchedPlanModality.ROWING
            } else {
                null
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
            mutableHasActiveWorkout.value = true
            rowing.startSession(course)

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
                    ),
                )
                autoSyncDriveIfEnabled()
            }
        }

        fun startStrengthSession(routine: StrengthRoutine?) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startSession(sessionId, routine, samplePrevious, sampleBests)
            mutablePendingMixedRowingCourseId.value = null
            mutableHasActiveWorkout.value = true
            notifyStrengthStarted(sessionId, routine?.name ?: "Entreno rápido")
        }

        fun addStrengthExerciseToActiveSession(
            exerciseId: String,
            restBetweenSetsSeconds: Int,
            restAfterExerciseSeconds: Int,
        ) {
            strength.addExercise(exerciseId, restTimerSeconds = restBetweenSetsSeconds)
            // Store restAfterExerciseSeconds for transition display if needed
            val addedEntry = strength.uiState.value.entries.lastOrNull()
            if (addedEntry != null && restAfterExerciseSeconds > 0) {
                strength.uiState.value.restAfterExerciseByEntryId
            }
        }

        fun startQuickStrengthExercise(exerciseId: String) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startQuickExercise(sessionId, exerciseId, samplePrevious, sampleBests)
            mutablePendingMixedRowingCourseId.value = null
            mutableHasActiveWorkout.value = true
            val title = strength.uiState.value.customSessionTitle ?: "Serie rápida"
            notifyStrengthStarted(sessionId, title)
        }

        private fun resetStrengthTracking() {
            activeStrengthStartedAtUtcMillis = System.currentTimeMillis()
            strengthHrMin = null
            strengthHrMax = null
            strengthHrSum = 0L
            strengthHrCount = 0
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

        fun getBleLogFile(): java.io.File = bleLogger.getLogFile()

        private fun persistStrengthCompletion(state: StrengthWorkoutUiState) {
            val sessionId = state.sessionId?.value ?: return
            val finishedAt = System.currentTimeMillis()
            val activeDuration = (finishedAt - activeStrengthStartedAtUtcMillis).coerceAtLeast(0L)
            mutableHasActiveWorkout.value = false
            WorkoutForegroundService.stop(context)
            val avgHr =
                if (strengthHrCount > 0) {
                    (strengthHrSum.toDouble() / strengthHrCount).roundToInt()
                } else {
                    state.liveHeartRateBpm
                }
            val estimatedKcal = (activeDuration / 60_000.0) * STRENGTH_KCAL_PER_MIN
            val entity =
                WorkoutSessionEntity(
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
                    totalEnergyKcal = estimatedKcal,
                    updatedAtUtcMillis = finishedAt,
                )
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
                        title = state.activeRoutine?.name ?: "Fuerza FitBud",
                        isRowing = false,
                        startUtcMillis = activeStrengthStartedAtUtcMillis,
                        endUtcMillis = finishedAt,
                        distanceMeters = null,
                        caloriesKcal = estimatedKcal,
                    ),
                )
                autoSyncDriveIfEnabled()
            }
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
                repository.observeAllStrengthSets().collectLatest { mutableAllStrengthSets.value = it }
            }
            scope.launch {
                repository.observeRecentSessions().collectLatest {
                    history.loadSessions(it, System.currentTimeMillis())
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
                userProfileDao.observeProfile().collectLatest { entity ->
                    val raw = entity?.googleAccountJson
                    if (!raw.isNullOrBlank()) {
                        runCatching { json.decodeFromString<GoogleAccountProfile>(raw) }
                            .getOrNull()
                            ?.let { applyGoogleAccount(it) }
                    }
                }
            }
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
        ) {
            scope.launch {
                val result =
                    googleAuthManager.signIn(
                        activityContext = activity,
                        serverClientId = BuildConfig.GOOGLE_OAUTH_CLIENT_ID,
                    )
                result.onSuccess { account ->
                    saveAndApplyGoogleAccount(account)
                    val existing = deviceDiscovery.uiState.value.profile
                    if (existing.displayName.isBlank() && account.displayName.isNotBlank()) {
                        updatePhysiologyProfile(
                            existing.copy(displayName = account.displayName),
                            com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR,
                        )
                    }
                    authorizeDriveAccess(activity, onDriveResolutionNeeded, syncAfter = false)
                }
            }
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

        fun refreshHealthConnect() {
            scope.launch {
                val snap = healthConnectReader.readTodaySnapshot()
                deviceDiscovery.updateHealthMetrics(
                    HealthDailyMetricsUiState(
                        isAvailable = snap.isAvailable,
                        hasPermissions = snap.hasPermissions,
                        restingHeartRateBpm = snap.restingHeartRateBpm,
                        latestHeartRateBpm = snap.latestHeartRateBpm,
                        hrvRmssdMillis = snap.hrvRmssdMillis,
                        sleepDurationMinutes = snap.sleepDurationMinutes,
                        sleepQualityLabel = snap.sleepQualityLabel,
                    ),
                )
            }
        }

        fun toggleDriveAutoSync(enabled: Boolean) {
            scope.launch {
                saveAndApplyGoogleAccount(currentGoogleProfile.copy(driveSyncEnabled = enabled))
            }
        }

        fun syncHistoryToDrive(
            activity: Activity? = null,
            onDriveResolutionNeeded: (IntentSender) -> Unit = {},
        ) {
            scope.launch {
                if (activity != null && !googleDriveSyncManager.hasActiveToken()) {
                    authorizeDriveAccess(activity, onDriveResolutionNeeded, syncAfter = true)
                } else {
                    performDriveSync()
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
                    performDriveSync()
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
                    if (syncAfter) performDriveSync()
                }
                is DriveAuthResult.NeedsResolution -> {
                    onDriveResolutionNeeded(auth.pendingIntent.intentSender)
                }
                is DriveAuthResult.Failed -> {
                    if (syncAfter) {
                        performDriveSync()
                    } else {
                        saveAndApplyGoogleAccount(
                            currentGoogleProfile.copy(driveSyncStatusMessage = auth.reason),
                        )
                    }
                }
            }
        }

        private suspend fun performDriveSync() {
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
        }

        private suspend fun autoSyncDriveIfEnabled() {
            if (currentGoogleProfile.isSignedIn && currentGoogleProfile.driveSyncEnabled) {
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
                ),
            )
        }

        fun refreshRecommendation() {
            val courses = rowing.uiState.value.allCourses
            val catalog = strength.uiState.value.catalog
            if (courses.isEmpty() && catalog.isEmpty()) return

            scope.launch {
                val request = buildAiRecommendationRequest(courses, catalog)
                val decision =
                    aiRecommendationEngine.generateDailyRecommendation(
                        request = request,
                        geminiApiKey = BuildConfig.GEMINI_API_KEY,
                    )
                applyAiRecommendationDecision(decision, courses, catalog)
            }
        }

        private fun buildAiRecommendationRequest(
            courses: List<MachineCourse>,
            catalog: List<com.fitbud.core.domain.strength.ExerciseDefinition>,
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
            )
        }

        private fun applyAiRecommendationDecision(
            decision: com.fitbud.core.data.ai.AiRecommendationDecision,
            courses: List<MachineCourse>,
            catalog: List<com.fitbud.core.domain.strength.ExerciseDefinition>,
        ) {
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
                    snap.readyWatchNodes.forEach { watch ->
                        deviceDiscovery.onDeviceDiscovered(
                            DiscoveredDevice(
                                deviceId = DeviceId("wear_${watch.nodeId}"),
                                displayName = watch.displayName,
                                category = DeviceCategory.WEARABLE_SMARTWATCH,
                                batteryPercent = watch.batteryPercent,
                            ),
                        )
                    }
                }
            }
        }

        private suspend fun dispatchLiveTelemetrySample(sample: MetricSample) {
            repository.recordTelemetrySample(sample)
            val rowingState = rowing.uiState.value
            if (rowingState.sessionState == SessionState.Active || rowingState.sessionState is SessionState.Paused) {
                rowing.onTelemetrySample(
                    sample = sample,
                    nowMonotonicNanos = sample.timestamp.monotonicNanos,
                    activeDurationMillis = rowingState.activeDurationMillis,
                )
            } else if (strength.uiState.value.sessionId != null && !strength.uiState.value.sessionFinished) {
                if (sample.metricType == MetricType.HEART_RATE) {
                    val bpm = sample.numericValue.roundToInt()
                    val maxHr = deviceDiscovery.uiState.value.effectiveMaxHeartRate.bpm
                    strength.onWearHeartRate(bpm, maxHr)
                    strengthHrMin = minOf(strengthHrMin ?: bpm, bpm)
                    strengthHrMax = maxOf(strengthHrMax ?: bpm, bpm)
                    strengthHrSum += bpm
                    strengthHrCount += 1
                }
            }
        }

        private fun startRowingTicker() {
            rowingTickerJob?.cancel()
            rowingTickerJob =
                scope.launch {
                    var activeMillis = 0L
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

        companion object {
            private const val DEFAULT_WEIGHT_KG = 78.0
            private const val TICK_INTERVAL_MS = 1000L
            private const val STRENGTH_KCAL_PER_MIN = 5.5
            private const val SCAN_DURATION_SECONDS = 10
            private const val SCAN_COOLDOWN_SECONDS = 3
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

private fun buildDefaultPrevious(): Map<String, List<PreviousSetRecord>> =
    mapOf(
        "ex_barbell_bench_press" to
            listOf(
                PreviousSetRecord(60.0, 10),
                PreviousSetRecord(90.0, 5),
                PreviousSetRecord(90.0, 5),
            ),
    )

private fun buildDefaultBests(): Map<String, ExerciseHistoricalBest> =
    mapOf(
        "ex_barbell_bench_press" to ExerciseHistoricalBest(90.0, 105.0, 450.0),
    )
