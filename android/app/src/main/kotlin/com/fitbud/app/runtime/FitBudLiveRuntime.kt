@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app.runtime

import android.content.Context
import android.os.SystemClock
import com.fitbud.app.service.WorkoutForegroundService
import com.fitbud.core.ble.BleScanEvent
import com.fitbud.core.ble.BleScanner
import com.fitbud.core.ble.FitnessMachineBleClient
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSegmentEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.db.toEntity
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
@Singleton
class FitBudLiveRuntime
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val bleScanner: BleScanner,
        private val bleClient: FitnessMachineBleClient,
        private val wearBridge: WearOsDataLayerBridge,
        private val repository: WorkoutPersistenceRepository,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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
            if (deviceDiscovery.uiState.value.isScanning) {
                scanJob?.cancel()
                deviceDiscovery.stopScan()
                return
            }
            refreshPermissionsAndAdapter()
            deviceDiscovery.startScan()
            if (!deviceDiscovery.uiState.value.isScanning) return

            scanJob?.cancel()
            scanJob =
                scope.launch {
                    wearBridge.refreshConnectedNodes()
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
                    deviceDiscovery.stopScan()
                }
        }

        fun connectDevice(deviceId: DeviceId) {
            val scanEvent = scannedBleEvents[deviceId]
            if (scanEvent != null) {
                bleClient.connect(scanEvent.bluetoothDevice, scanEvent.protocol) { activeRowingSessionId }
            }
            deviceDiscovery.connectDevice(deviceId)
            scope.launch { wearBridge.refreshConnectedNodes() }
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
            WorkoutForegroundService.stop(context)
            persistRowingSnapshot(snapshot)
            rowing.cancelSession()
        }

        fun cancelRowingSession(saveToHistory: Boolean) {
            rowingTickerJob?.cancel()
            mutablePendingMixedRowingCourseId.value = null
            val snapshot = rowing.uiState.value
            rowing.cancelSession()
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
            }
        }

        fun startStrengthSession(routine: StrengthRoutine?) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startSession(sessionId, routine, samplePrevious, sampleBests)
            if (routine == null) {
                strength.addExercise("ex_barbell_bench_press", restTimerSeconds = 90)
            }
            mutablePendingMixedRowingCourseId.value = null
            notifyStrengthStarted(sessionId, routine?.name ?: "Fuerza Libre")
        }

        fun startQuickStrengthExercise(exerciseId: String) {
            resetStrengthTracking()
            val sessionId = SessionId(UUID.randomUUID().toString())
            strength.startQuickExercise(sessionId, exerciseId, samplePrevious, sampleBests)
            mutablePendingMixedRowingCourseId.value = null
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

        private fun persistStrengthCompletion(state: StrengthWorkoutUiState) {
            val sessionId = state.sessionId?.value ?: return
            val finishedAt = System.currentTimeMillis()
            val activeDuration = (finishedAt - activeStrengthStartedAtUtcMillis).coerceAtLeast(0L)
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
                }
            }
            scope.launch {
                repository.observeUserProfile().collectLatest { stored ->
                    stored?.let { syncProfileUnitPreferences(it) }
                }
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
