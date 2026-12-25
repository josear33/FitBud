package com.fitbud.core.wearable

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WearOsPathsV2 {
    const val WORKOUT_STATE = "/fitbud/v2/workout/state"
    const val WORKOUT_ACTION = "/fitbud/v2/workout/action"
    const val TIMER_EVENT = "/fitbud/v2/timer/event"
    const val ROWING_HUD = "/fitbud/v2/rowing/hud"
    const val MAX_PAYLOAD_BYTES = 100_000
}

@Serializable
enum class RestTimerEventStatus {
    RUNNING,
    FINISHED,
    SKIPPED,
}

@Serializable
enum class RestTimerAdjustActionType {
    ADD_15S,
    SUBTRACT_15S,
    SKIP,
}

@Serializable
data class ActiveExerciseState(
    val schemaVersion: Int = 2,
    val type: String = "ACTIVE_EXERCISE_STATE",
    val sessionId: String,
    val exerciseId: String,
    val exerciseName: String,
    val setIndex: Int,
    val totalSets: Int,
    val targetWeightKg: Double? = null,
    val targetReps: Int? = null,
    val restSecondsDefault: Int = 90,
)

@Serializable
data class CompleteSetAction(
    val schemaVersion: Int = 2,
    val type: String = "COMPLETE_SET_ACTION",
    val sessionId: String,
    val exerciseId: String,
    val setIndex: Int,
    val wallClockUtcEpochMillis: Long,
)

@Serializable
data class RestTimerEvent(
    val schemaVersion: Int = 2,
    val type: String = "REST_TIMER_EVENT",
    val sessionId: String,
    val status: RestTimerEventStatus,
    val remainingSeconds: Int,
)

@Serializable
data class AdjustRestTimerAction(
    val schemaVersion: Int = 2,
    val type: String = "ADJUST_REST_TIMER_ACTION",
    val sessionId: String,
    val action: RestTimerAdjustActionType,
)

@Serializable
data class BlockChangeAlert(
    val schemaVersion: Int = 2,
    val type: String = "BLOCK_CHANGE_ALERT",
    val sessionId: String,
    val label: String,
    val targetResistanceLevel: Int? = null,
    val secondsRemaining: Int,
)

@Serializable
data class RowingHudSummary(
    val schemaVersion: Int = 2,
    val type: String = "ROWING_HUD_SUMMARY",
    val sessionId: String,
    val elapsedSeconds: Int,
    val distanceMeters: Double,
    val paceSecondsPer500m: Double? = null,
    val cadenceSpm: Int? = null,
    val heartRateBpm: Int? = null,
    val heartRateZone: String? = null,
)

/**
 * JSON codec for Wear OS Data Layer interactive contract v2 (`CONT-WEAR-002`).
 * Strictly backwards-compatible with v1 paths and payloads.
 */
object WearDataLayerCodecV2 {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun encodeActiveExerciseState(msg: ActiveExerciseState): String = json.encodeToString(msg)

    fun decodeActiveExerciseState(raw: String): ActiveExerciseState = json.decodeFromString(raw)

    fun encodeCompleteSetAction(msg: CompleteSetAction): String = json.encodeToString(msg)

    fun decodeCompleteSetAction(raw: String): CompleteSetAction = json.decodeFromString(raw)

    fun encodeRestTimerEvent(msg: RestTimerEvent): String = json.encodeToString(msg)

    fun decodeRestTimerEvent(raw: String): RestTimerEvent = json.decodeFromString(raw)

    fun encodeBlockChangeAlert(msg: BlockChangeAlert): String = json.encodeToString(msg)

    fun decodeBlockChangeAlert(raw: String): BlockChangeAlert = json.decodeFromString(raw)

    fun encodeRowingHudSummary(msg: RowingHudSummary): String = json.encodeToString(msg)

    fun decodeRowingHudSummary(raw: String): RowingHudSummary = json.decodeFromString(raw)
}
