package com.fitbud.core.wearable

import com.fitbud.core.domain.model.WorkoutModality
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object WearOsPaths {
    const val CAPABILITY_WATCH_TELEMETRY = "fitbud_watch_telemetry"
    const val CAPABILITY_PHONE_RECEIVER = "fitbud_phone_receiver"

    const val CONTROL_START = "/fitbud/v1/control/start"
    const val CONTROL_PAUSE = "/fitbud/v1/control/pause"
    const val CONTROL_RESUME = "/fitbud/v1/control/resume"
    const val CONTROL_STOP = "/fitbud/v1/control/stop"
    const val CONTROL_PING = "/fitbud/v1/control/ping"
    const val CONTROL_ACK = "/fitbud/v1/control/ack"

    const val TELEMETRY_LIVE = "/fitbud/v1/telemetry/live"
    const val TELEMETRY_BATCH = "/fitbud/v1/telemetry/batch"
    const val STATUS_STATE = "/fitbud/v1/status/state"

    const val SCHEMA_VERSION = 1
}

@Serializable
enum class SensorAvailability {
    ACQUIRING,
    AVAILABLE,
    UNAVAILABLE,
}

@Serializable
enum class ControlCommandType {
    START,
    PAUSE,
    RESUME,
    STOP,
    PING,
}

@Serializable
data class BatchSamplePayload(
    val sequenceNumber: Long,
    val wallClockUtcEpochMillis: Long,
    val heartRateBpm: Int? = null,
    val totalCaloriesKcal: Double? = null,
)

@Serializable
data class ControlCommandMessage(
    val schemaVersion: Int = WearOsPaths.SCHEMA_VERSION,
    val type: String = "CONTROL_COMMAND",
    val sessionId: String,
    val command: ControlCommandType,
    val modality: WorkoutModality? = null,
    val sentAtUtcEpochMillis: Long,
)

@Serializable
data class ControlAckMessage(
    val schemaVersion: Int = WearOsPaths.SCHEMA_VERSION,
    val type: String = "CONTROL_ACK",
    val sessionId: String,
    val command: ControlCommandType,
    val accepted: Boolean,
    val errorCode: String? = null,
    val respondedAtUtcEpochMillis: Long,
)

@Serializable
data class TelemetryLiveMessage(
    val schemaVersion: Int = WearOsPaths.SCHEMA_VERSION,
    val type: String = "TELEMETRY_LIVE",
    val sessionId: String,
    val sequenceNumber: Long,
    val wallClockUtcEpochMillis: Long,
    val heartRateBpm: Int? = null,
    val totalCaloriesKcal: Double? = null,
    val sensorAvailability: SensorAvailability,
)

@Serializable
data class TelemetryBatchMessage(
    val schemaVersion: Int = WearOsPaths.SCHEMA_VERSION,
    val type: String = "TELEMETRY_BATCH",
    val sessionId: String,
    val samples: List<BatchSamplePayload>,
)

@Serializable
data class WatchStatusMessage(
    val schemaVersion: Int = WearOsPaths.SCHEMA_VERSION,
    val type: String = "WATCH_STATUS",
    val sessionId: String? = null,
    val sensorAvailability: SensorAvailability,
    val batteryPercent: Int,
    val bufferedSamplesCount: Int,
    val sentAtUtcEpochMillis: Long,
)

object WearOsMessageCodec {
    private val json =
        Json {
            ignoreUnknownKeys = false
            encodeDefaults = true
        }

    fun decodeLive(payload: String): TelemetryLiveMessage = json.decodeFromString(payload)

    fun decodeBatch(payload: String): TelemetryBatchMessage = json.decodeFromString(payload)

    fun decodeStatus(payload: String): WatchStatusMessage = json.decodeFromString(payload)

    fun decodeCommand(payload: String): ControlCommandMessage = json.decodeFromString(payload)

    fun encodeCommand(command: ControlCommandMessage): String =
        json.encodeToString(ControlCommandMessage.serializer(), command)

    fun encodeLive(message: TelemetryLiveMessage): String =
        json.encodeToString(TelemetryLiveMessage.serializer(), message)

    fun encodeBatch(message: TelemetryBatchMessage): String =
        json.encodeToString(TelemetryBatchMessage.serializer(), message)

    fun encodeStatus(message: WatchStatusMessage): String =
        json.encodeToString(WatchStatusMessage.serializer(), message)
}
