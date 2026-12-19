package com.fitbud.core.domain.analytics

import com.fitbud.core.domain.model.UserPhysiologyProfile

data class HealthSnapshotFields(
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val restingHeartRateBpm: Int? = null,
)

data class EffectiveHeartRateResult(
    val bpm: Int?,
    val isLiveFromWatch: Boolean,
)

/**
 * Pure JVM helper merging Health Connect body metrics into [UserPhysiologyProfile]
 * and prioritizing fresh live Wear OS heart rate samples over cached Health Connect reads.
 */
object HealthProfileHydrator {
    const val DEFAULT_LIVE_FRESHNESS_WINDOW_MILLIS = 120_000L

    fun mergeProfileWithHealthSnapshot(
        profile: UserPhysiologyProfile,
        snapshot: HealthSnapshotFields,
        overwriteExisting: Boolean = false,
    ): UserPhysiologyProfile {
        val nextWeight = pickDouble(profile.weightKg, snapshot.weightKg, overwriteExisting)
        val nextHeight = pickDouble(profile.heightCm, snapshot.heightCm, overwriteExisting)
        val nextBodyFat =
            pickDouble(profile.bodyMeasurements.bodyFatPercent, snapshot.bodyFatPercent, overwriteExisting)
        val nextRestingHr = pickInt(profile.restingHeartRateBpm, snapshot.restingHeartRateBpm, overwriteExisting)

        return profile.copy(
            weightKg = nextWeight,
            heightCm = nextHeight,
            restingHeartRateBpm = nextRestingHr,
            bodyMeasurements = profile.bodyMeasurements.copy(bodyFatPercent = nextBodyFat),
        )
    }

    fun resolveEffectiveHeartRate(
        liveWatchHrBpm: Int?,
        liveWatchAtUtcMillis: Long?,
        healthConnectHrBpm: Int?,
        nowUtcMillis: Long,
        freshnessWindowMillis: Long = DEFAULT_LIVE_FRESHNESS_WINDOW_MILLIS,
    ): EffectiveHeartRateResult {
        val isWatchFresh =
            liveWatchHrBpm != null &&
                liveWatchAtUtcMillis != null &&
                (nowUtcMillis - liveWatchAtUtcMillis) <= freshnessWindowMillis &&
                (nowUtcMillis - liveWatchAtUtcMillis) >= -freshnessWindowMillis
        return if (isWatchFresh) {
            EffectiveHeartRateResult(bpm = liveWatchHrBpm, isLiveFromWatch = true)
        } else {
            EffectiveHeartRateResult(bpm = healthConnectHrBpm, isLiveFromWatch = false)
        }
    }

    private fun pickDouble(
        existing: Double?,
        incoming: Double?,
        overwrite: Boolean,
    ): Double? {
        val validIncoming = incoming != null && incoming > 0.0
        val canReplace = overwrite || existing == null || existing <= 0.0
        return if (validIncoming && canReplace) incoming else existing
    }

    private fun pickInt(
        existing: Int?,
        incoming: Int?,
        overwrite: Boolean,
    ): Int? {
        val validIncoming = incoming != null && incoming > 0
        val canReplace = overwrite || existing == null || existing <= 0
        return if (validIncoming && canReplace) incoming else existing
    }
}
