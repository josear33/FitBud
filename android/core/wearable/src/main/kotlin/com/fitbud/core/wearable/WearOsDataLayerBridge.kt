package com.fitbud.core.wearable

import android.content.Context
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.WorkoutModality
import com.google.android.gms.tasks.Task
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class WearWatchNode(
    val nodeId: String,
    val displayName: String,
    val isNearby: Boolean,
    val batteryPercent: Int? = null,
)

data class WearDiscoverySnapshot(
    val readyWatchNodes: List<WearWatchNode> = emptyList(),
    val pairedWithoutApp: Boolean = false,
    val pairedWatchName: String? = null,
)

/**
 * Bridges Google Play Services Wearable Data Layer (`CapabilityClient`, `NodeClient`, `MessageClient`)
 * to [WearOsTelemetryReceiver] for live and batch Pixel Watch heart rate/calorie sync.
 */
@Singleton
class WearOsDataLayerBridge
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val receiver = WearOsTelemetryReceiver()
        private val capabilityClient by lazy { Wearable.getCapabilityClient(context) }
        private val nodeClient by lazy { Wearable.getNodeClient(context) }
        private val messageClient by lazy { Wearable.getMessageClient(context) }

        private val mutableDiscoverySnapshot = MutableStateFlow(WearDiscoverySnapshot())
        val discoverySnapshot: StateFlow<WearDiscoverySnapshot> = mutableDiscoverySnapshot.asStateFlow()

        private val mutableIncomingSamples =
            MutableSharedFlow<MetricSample>(extraBufferCapacity = SAMPLE_BUFFER_CAPACITY)
        val incomingSamples: SharedFlow<MetricSample> = mutableIncomingSamples.asSharedFlow()

        private val mutableWatchStatus = MutableStateFlow<WatchStatusMessage?>(null)
        val watchStatus: StateFlow<WatchStatusMessage?> = mutableWatchStatus.asStateFlow()

        suspend fun refreshConnectedNodes() {
            val snapshot =
                runCatching {
                    val capInfo =
                        capabilityClient
                            .getCapability(
                                WearOsPaths.CAPABILITY_WATCH_TELEMETRY,
                                CapabilityClient.FILTER_REACHABLE,
                            ).awaitResult()
                    val readyNodes =
                        capInfo.nodes.map { node ->
                            val existingBattery =
                                mutableDiscoverySnapshot.value.readyWatchNodes
                                    .find { it.nodeId == node.id }
                                    ?.batteryPercent
                            WearWatchNode(
                                nodeId = node.id,
                                displayName = node.displayName,
                                isNearby = node.isNearby,
                                batteryPercent = existingBattery,
                            )
                        }
                    val allConnectedNodes = nodeClient.connectedNodes.awaitResult()
                    val missingApp = readyNodes.isEmpty() && allConnectedNodes.isNotEmpty()
                    val watchName =
                        readyNodes.firstOrNull()?.displayName
                            ?: allConnectedNodes.firstOrNull()?.displayName
                    WearDiscoverySnapshot(
                        readyWatchNodes = readyNodes,
                        pairedWithoutApp = missingApp,
                        pairedWatchName = watchName,
                    )
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    mutableDiscoverySnapshot.value
                }
            mutableDiscoverySnapshot.value = snapshot
        }

        suspend fun sendControlCommand(
            sessionId: String,
            command: ControlCommandType,
            modality: WorkoutModality? = null,
        ) {
            val payload =
                WearOsMessageCodec
                    .encodeCommand(
                        ControlCommandMessage(
                            sessionId = sessionId,
                            command = command,
                            modality = modality,
                            sentAtUtcEpochMillis = System.currentTimeMillis(),
                        ),
                    ).toByteArray(Charsets.UTF_8)

            val path =
                when (command) {
                    ControlCommandType.START -> WearOsPaths.CONTROL_START
                    ControlCommandType.PAUSE -> WearOsPaths.CONTROL_PAUSE
                    ControlCommandType.RESUME -> WearOsPaths.CONTROL_RESUME
                    ControlCommandType.STOP -> WearOsPaths.CONTROL_STOP
                    ControlCommandType.PING -> WearOsPaths.CONTROL_PING
                }

            val targets = mutableDiscoverySnapshot.value.readyWatchNodes
            targets.forEach { watch ->
                runCatching {
                    messageClient.sendMessage(watch.nodeId, path, payload).awaitResult()
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }
            }
        }

        fun onMessageReceived(
            sourceNodeId: String,
            path: String,
            data: ByteArray,
            nowMonotonicNanos: Long,
            nowUtcMillis: Long,
        ) {
            val text = data.toString(Charsets.UTF_8)
            val deviceId = DeviceId("wear_$sourceNodeId")
            when (path) {
                WearOsPaths.TELEMETRY_LIVE ->
                    runCatching { WearOsMessageCodec.decodeLive(text) }.onSuccess { live ->
                        receiver
                            .processLive(live, deviceId, nowMonotonicNanos)
                            .acceptedSamples
                            .forEach { mutableIncomingSamples.tryEmit(it) }
                    }

                WearOsPaths.TELEMETRY_BATCH ->
                    runCatching { WearOsMessageCodec.decodeBatch(text) }.onSuccess { batch ->
                        receiver
                            .processBatch(batch, deviceId, nowMonotonicNanos, nowUtcMillis)
                            .acceptedSamples
                            .forEach { mutableIncomingSamples.tryEmit(it) }
                    }

                WearOsPaths.STATUS_STATE ->
                    runCatching { WearOsMessageCodec.decodeStatus(text) }.onSuccess { status ->
                        mutableWatchStatus.value = status
                        mutableDiscoverySnapshot.update { snap ->
                            snap.copy(
                                readyWatchNodes =
                                    snap.readyWatchNodes.map { node ->
                                        if (node.nodeId == sourceNodeId) {
                                            node.copy(batteryPercent = status.batteryPercent)
                                        } else {
                                            node
                                        }
                                    },
                            )
                        }
                    }
            }
        }

        companion object {
            private const val SAMPLE_BUFFER_CAPACITY = 128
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
