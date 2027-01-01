package com.fitbud.wear

import android.content.Context
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import androidx.health.services.client.ExerciseClient
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
import androidx.health.services.client.data.DeltaDataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import androidx.health.services.client.data.SampleDataPoint
import com.fitbud.core.wearable.BatchSamplePayload
import com.fitbud.core.wearable.ControlCommandMessage
import com.fitbud.core.wearable.ControlCommandType
import com.fitbud.core.wearable.SensorAvailability
import com.fitbud.core.wearable.TelemetryBatchMessage
import com.fitbud.core.wearable.TelemetryLiveMessage
import com.fitbud.core.wearable.WatchStatusMessage
import com.fitbud.core.wearable.WearOsMessageCodec
import com.fitbud.core.wearable.WearOsPaths
import com.fitbud.core.wearable.WearRingBuffer
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

data class WearUiState(
    val activeSessionId: String? = null,
    val heartRateBpm: Int? = null,
    val caloriesKcal: Double = 0.0,
    val bufferedCount: Int = 0,
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val sensorAvailability: SensorAvailability = SensorAvailability.ACQUIRING,
)

/**
 * Singleton Wear OS Health Services workout telemetry engine with [WearRingBuffer] fallback
 * when the paired phone is temporarily unreachable (`PROTO-0003` / `ADR-0003`).
 */
@Suppress("TooManyFunctions")
class WearTelemetryEngine private constructor(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ringBuffer = WearRingBuffer(maxCapacity = RING_BUFFER_CAPACITY)
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val exerciseClient: ExerciseClient by lazy {
        HealthServices.getClient(appContext).exerciseClient
    }
    private val measureClient by lazy {
        HealthServices.getClient(appContext).measureClient
    }
    private val capabilityClient by lazy { Wearable.getCapabilityClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }

    private var sequenceCounter = 0L
    private var latestCaloriesKcal: Double = 0.0
    private var latestAvailability = SensorAvailability.ACQUIRING

    private val mutableUiState = MutableStateFlow(WearUiState())
    val uiState: StateFlow<WearUiState> = mutableUiState.asStateFlow()

    private val updateCallback =
        object : ExerciseUpdateCallback {
            override fun onRegistered() = Unit

            override fun onRegistrationFailed(throwable: Throwable) {
                latestAvailability = SensorAvailability.UNAVAILABLE
                mutableUiState.update { it.copy(sensorAvailability = latestAvailability) }
            }

            override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
                val hrPoint = update.latestMetrics.getData(DataType.HEART_RATE_BPM).lastOrNull()
                val kcalPoint = update.latestMetrics.getData(DataType.CALORIES_TOTAL)
                val bpm = hrPoint?.value?.roundToInt() ?: mutableUiState.value.heartRateBpm
                val kcal = kcalPoint?.total ?: latestCaloriesKcal
                val caloriesIncreased = kcal > latestCaloriesKcal + CALORIE_DELTA_EPSILON
                latestCaloriesKcal = maxOf(latestCaloriesKcal, kcal)
                if (hrPoint != null) {
                    latestAvailability = SensorAvailability.AVAILABLE
                }
                if (hrPoint != null || caloriesIncreased) {
                    onNewTelemetrySample(bpm, latestCaloriesKcal)
                }
            }

            override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) = Unit

            override fun onAvailabilityChanged(
                dataType: DataType<*, *>,
                availability: Availability,
            ) {
                if (dataType == DataType.HEART_RATE_BPM) {
                    latestAvailability = mapAvailability(availability)
                    mutableUiState.update { it.copy(sensorAvailability = latestAvailability) }
                }
            }
        }

    fun handleControlCommand(command: ControlCommandMessage) {
        when (command.command) {
            ControlCommandType.START -> startTracking(command.sessionId, command.modality?.name)
            ControlCommandType.PAUSE -> pauseTracking()
            ControlCommandType.RESUME -> resumeTracking()
            ControlCommandType.STOP -> stopTracking()
            ControlCommandType.PING ->
                scope.launch {
                    sendStatusToPhone()
                    val lastBpm = mutableUiState.value.heartRateBpm
                    if (lastBpm != null) {
                        sendOneShotHeartRate(lastBpm)
                    } else if (!mutableUiState.value.isTracking) {
                        requestPassiveHeartRateSample()
                    }
                }
        }
    }

    fun startTracking(
        sessionId: String,
        modality: String? = null,
    ) {
        sequenceCounter = 0L
        latestCaloriesKcal = 0.0
        latestAvailability = SensorAvailability.ACQUIRING
        mutableUiState.value =
            WearUiState(
                activeSessionId = sessionId,
                isTracking = true,
                isPaused = false,
                bufferedCount = ringBuffer.size(),
                sensorAvailability = latestAvailability,
            )
        WearTelemetryForegroundService.start(appContext, sessionId)
        val exerciseType =
            when (modality?.uppercase()) {
                "ROWING" -> ExerciseType.ROWING_MACHINE
                "STRENGTH" -> ExerciseType.STRENGTH_TRAINING
                else -> ExerciseType.WORKOUT
            }
        val config =
            ExerciseConfig(
                exerciseType = exerciseType,
                dataTypes = setOf(DataType.HEART_RATE_BPM, DataType.CALORIES_TOTAL),
                isAutoPauseAndResumeEnabled = false,
                isGpsEnabled = false,
            )
        exerciseClient.setUpdateCallback(updateCallback)
        exerciseClient.startExerciseAsync(config).addListener({ }, mainExecutor)
        scope.launch { sendStatusToPhone() }
    }

    fun pauseTracking() {
        mutableUiState.update { it.copy(isPaused = true) }
        exerciseClient.pauseExerciseAsync().addListener({ }, mainExecutor)
    }

    fun resumeTracking() {
        mutableUiState.update { it.copy(isPaused = false) }
        exerciseClient.resumeExerciseAsync().addListener({ }, mainExecutor)
    }

    fun stopTracking() {
        val currentSession = mutableUiState.value.activeSessionId
        mutableUiState.update { it.copy(isTracking = false, isPaused = false) }
        exerciseClient.clearUpdateCallbackAsync(updateCallback).addListener({ }, mainExecutor)
        exerciseClient.endExerciseAsync().addListener({ }, mainExecutor)
        WearTelemetryForegroundService.stop(appContext)
        if (currentSession != null) {
            scope.launch { flushBufferedSamples(currentSession) }
        }
    }

    private fun onNewTelemetrySample(
        bpm: Int?,
        kcal: Double,
    ) {
        val sessionId = mutableUiState.value.activeSessionId ?: return
        val seq = ++sequenceCounter
        val nowMillis = System.currentTimeMillis()
        mutableUiState.update {
            it.copy(
                heartRateBpm = bpm,
                caloriesKcal = kcal,
                sensorAvailability = latestAvailability,
            )
        }
        scope.launch {
            val liveMsg =
                TelemetryLiveMessage(
                    sessionId = sessionId,
                    sequenceNumber = seq,
                    wallClockUtcEpochMillis = nowMillis,
                    heartRateBpm = bpm,
                    totalCaloriesKcal = kcal,
                    sensorAvailability = latestAvailability,
                )
            val bytes = WearOsMessageCodec.encodeLive(liveMsg).toByteArray(Charsets.UTF_8)
            val sent = sendToPhone(WearOsPaths.TELEMETRY_LIVE, bytes)
            if (sent) {
                flushBufferedSamples(sessionId)
            } else {
                ringBuffer.enqueue(
                    BatchSamplePayload(
                        sequenceNumber = seq,
                        wallClockUtcEpochMillis = nowMillis,
                        heartRateBpm = bpm,
                        totalCaloriesKcal = kcal,
                    ),
                )
                mutableUiState.update { it.copy(bufferedCount = ringBuffer.size()) }
            }
        }
    }

    private suspend fun flushBufferedSamples(sessionId: String) {
        if (ringBuffer.size() == 0) return
        val batch = ringBuffer.peekBatch()
        val batchMsg = TelemetryBatchMessage(sessionId = sessionId, samples = batch)
        val payload = WearOsMessageCodec.encodeBatch(batchMsg).toByteArray(Charsets.UTF_8)
        if (sendToPhone(WearOsPaths.TELEMETRY_BATCH, payload)) {
            ringBuffer.acknowledgeSent(batch.size)
            mutableUiState.update { it.copy(bufferedCount = ringBuffer.size()) }
        }
    }

    private suspend fun sendStatusToPhone() {
        val bm = appContext.getSystemService(BatteryManager::class.java)
        val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: DEFAULT_BATTERY
        val statusMsg =
            WatchStatusMessage(
                sessionId = mutableUiState.value.activeSessionId,
                sensorAvailability = latestAvailability,
                batteryPercent = battery.coerceIn(0, MAX_BATTERY),
                bufferedSamplesCount = ringBuffer.size(),
                sentAtUtcEpochMillis = System.currentTimeMillis(),
            )
        val bytes = WearOsMessageCodec.encodeStatus(statusMsg).toByteArray(Charsets.UTF_8)
        sendToPhone(WearOsPaths.STATUS_STATE, bytes)
    }

    private suspend fun sendToPhone(
        path: String,
        payload: ByteArray,
    ): Boolean =
        runCatching {
            val capInfo =
                capabilityClient
                    .getCapability(WearOsPaths.CAPABILITY_PHONE_RECEIVER, CapabilityClient.FILTER_REACHABLE)
                    .awaitResult()
            val targetNode = capInfo.nodes.firstOrNull { it.isNearby } ?: capInfo.nodes.firstOrNull()
            if (targetNode == null) {
                false
            } else {
                messageClient.sendMessage(targetNode.id, path, payload).awaitResult()
                true
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            false
        }

    private suspend fun sendOneShotHeartRate(bpm: Int) {
        val nowMillis = System.currentTimeMillis()
        val liveMsg =
            TelemetryLiveMessage(
                sessionId = mutableUiState.value.activeSessionId ?: PASSIVE_SESSION_ID,
                sequenceNumber = ++sequenceCounter,
                wallClockUtcEpochMillis = nowMillis,
                heartRateBpm = bpm,
                totalCaloriesKcal = latestCaloriesKcal,
                sensorAvailability = SensorAvailability.AVAILABLE,
            )
        val bytes = WearOsMessageCodec.encodeLive(liveMsg).toByteArray(Charsets.UTF_8)
        sendToPhone(WearOsPaths.TELEMETRY_LIVE, bytes)
    }

    private suspend fun requestPassiveHeartRateSample() {
        var delivered = false
        val callback =
            object : MeasureCallback {
                override fun onAvailabilityChanged(
                    dataType: DeltaDataType<*, *>,
                    availability: Availability,
                ) = Unit

                override fun onDataReceived(data: DataPointContainer) {
                    val sample: SampleDataPoint<Double>? = data.getData(DataType.HEART_RATE_BPM).lastOrNull()
                    val bpm = sample?.value?.roundToInt() ?: return
                    if (!delivered && bpm in MIN_VALID_BPM..MAX_VALID_BPM) {
                        delivered = true
                        mutableUiState.update { it.copy(heartRateBpm = bpm) }
                        scope.launch { sendOneShotHeartRate(bpm) }
                    }
                }
            }
        runCatching {
            measureClient.registerMeasureCallback(DataType.HEART_RATE_BPM, mainExecutor, callback)
            val deadline = System.currentTimeMillis() + PASSIVE_HR_TIMEOUT_MS
            while (!delivered && System.currentTimeMillis() < deadline) {
                delay(PASSIVE_POLL_MS)
            }
            measureClient.unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, callback)
        }
    }

    private fun mapAvailability(availability: Availability): SensorAvailability =
        when (availability) {
            DataTypeAvailability.AVAILABLE -> SensorAvailability.AVAILABLE
            DataTypeAvailability.ACQUIRING -> SensorAvailability.ACQUIRING
            else -> SensorAvailability.UNAVAILABLE
        }

    companion object {
        private const val RING_BUFFER_CAPACITY = 3600
        private const val DEFAULT_BATTERY = 100
        private const val MAX_BATTERY = 100
        private const val PASSIVE_SESSION_ID = "passive-vitals"
        private const val PASSIVE_HR_TIMEOUT_MS = 8_000L
        private const val PASSIVE_POLL_MS = 400L
        private const val MIN_VALID_BPM = 25
        private const val MAX_VALID_BPM = 240
        private const val CALORIE_DELTA_EPSILON = 0.1

        @Volatile
        private var instance: WearTelemetryEngine? = null

        fun getInstance(context: Context): WearTelemetryEngine =
            instance ?: synchronized(this) {
                instance ?: WearTelemetryEngine(context).also { instance = it }
            }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
