package com.fitbud.core.domain.model

enum class WorkoutModality {
    ROWING,
    TREADMILL,
    INDOOR_CYCLING,
    ELLIPTICAL,
    FREE_CARDIO,
    STRENGTH,
    HIIT,
}

enum class PauseReason {
    MANUAL,
    AUTO_INACTIVITY,
}

sealed interface SessionState {
    data object Preparing : SessionState

    data object Active : SessionState

    data class Paused(
        val reason: PauseReason,
    ) : SessionState

    data object Completed : SessionState

    data object Discarded : SessionState
}

enum class SegmentTrigger {
    SESSION_DEFAULT,
    MANUAL,
    AUTO_DISTANCE,
    AUTO_TIME,
}

data class SegmentMetrics(
    val distanceMeters: Double = 0.0,
    val energyKcal: Double = 0.0,
    val strokeCount: Int = 0,
    val averagePowerWatts: Double? = null,
    val averageSpeedMps: Double? = null,
    val averageCadence: Double? = null,
    val averageHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
)

data class WorkoutSegment(
    val segmentId: SegmentId,
    val sessionId: SessionId,
    val index: Int,
    val trigger: SegmentTrigger,
    val startTimestamp: SampleTimestamp,
    val endTimestamp: SampleTimestamp? = null,
    val activeDurationMillis: Long = 0L,
    val metrics: SegmentMetrics = SegmentMetrics(),
)

enum class MetricFreshness {
    FRESH,
    STALE,
    EXPIRED,
}

data class ResolvedMetric<T>(
    val value: T,
    val activeSourceId: DeviceId,
    val activeSourceCategory: DeviceCategory,
    val freshness: MetricFreshness,
    val updatedAtMonotonicNanos: Long,
)

data class VitalSnapshot(
    val heartRate: ResolvedMetric<Int>? = null,
    val spo2: ResolvedMetric<Double>? = null,
    val hrvRmssd: ResolvedMetric<Double>? = null,
    val currentHeartRateZone: HeartRateZone? = null,
)

data class MechanicalSnapshot(
    val speedMps: ResolvedMetric<Double>? = null,
    val derivedPace: Pace = Pace.Unavailable,
    val powerWatts: ResolvedMetric<Double>? = null,
    val cadence: ResolvedMetric<Double>? = null,
    val resistanceLevel: ResolvedMetric<Double>? = null,
    val inclinePercent: ResolvedMetric<Double>? = null,
)

data class CumulativeSnapshot(
    val totalDistanceMeters: Double = 0.0,
    val totalEnergyKcal: Double = 0.0,
    val totalStrokeCount: Int = 0,
)

data class LiveTelemetrySnapshot(
    val sessionId: SessionId,
    val sessionState: SessionState,
    val activeDurationMillis: Long,
    val elapsedDurationMillis: Long,
    val currentSegmentIndex: Int,
    val vitals: VitalSnapshot = VitalSnapshot(),
    val mechanical: MechanicalSnapshot = MechanicalSnapshot(),
    val cumulative: CumulativeSnapshot = CumulativeSnapshot(),
    val connectedSources: List<DeviceConnectionStatus> = emptyList(),
)

data class SessionAggregateMetrics(
    val totalDistanceMeters: Double = 0.0,
    val totalEnergyKcal: Double = 0.0,
    val totalStrokeCount: Int = 0,
    val averageSpeedMps: Double? = null,
    val maxSpeedMps: Double? = null,
    val averagePace: Pace = Pace.Unavailable,
    val averagePowerWatts: Double? = null,
    val maxPowerWatts: Double? = null,
    val averageCadence: Double? = null,
    val maxCadence: Double? = null,
    val averageHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val minHeartRateBpm: Int? = null,
)

data class SessionSummary(
    val sessionId: SessionId,
    val modality: WorkoutModality,
    val startedAtUtcEpochMillis: Long,
    val endedAtUtcEpochMillis: Long,
    val activeDurationMillis: Long,
    val elapsedDurationMillis: Long,
    val aggregates: SessionAggregateMetrics,
    val timeInZonesMillis: Map<HeartRateZone, Long>,
    val participatingSources: List<DeviceSource>,
    val segments: List<WorkoutSegment>,
)

sealed interface SessionAction {
    data object StartSession : SessionAction

    data class PauseSession(
        val reason: PauseReason,
    ) : SessionAction

    data object ResumeSession : SessionAction

    data object CompleteSession : SessionAction

    data object DiscardSession : SessionAction
}

object SessionStateMachine {
    fun transition(
        current: SessionState,
        action: SessionAction,
        autoPauseEnabled: Boolean = true,
    ): SessionState? =
        when (current) {
            SessionState.Preparing -> transitionFromPreparing(action)
            SessionState.Active -> transitionFromActive(action, autoPauseEnabled)
            is SessionState.Paused -> transitionFromPaused(action)
            SessionState.Completed, SessionState.Discarded -> null
        }

    private fun transitionFromPreparing(action: SessionAction): SessionState? =
        when (action) {
            SessionAction.StartSession -> SessionState.Active
            SessionAction.DiscardSession -> SessionState.Discarded
            else -> null
        }

    private fun transitionFromActive(
        action: SessionAction,
        autoPauseEnabled: Boolean,
    ): SessionState? =
        when (action) {
            is SessionAction.PauseSession ->
                if (action.reason == PauseReason.AUTO_INACTIVITY && !autoPauseEnabled) {
                    null
                } else {
                    SessionState.Paused(action.reason)
                }

            SessionAction.CompleteSession -> SessionState.Completed
            SessionAction.DiscardSession -> SessionState.Discarded
            else -> null
        }

    private fun transitionFromPaused(action: SessionAction): SessionState? =
        when (action) {
            SessionAction.ResumeSession -> SessionState.Active
            SessionAction.CompleteSession -> SessionState.Completed
            SessionAction.DiscardSession -> SessionState.Discarded
            else -> null
        }
}
