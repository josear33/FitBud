package com.fitbud.core.data.google

import kotlinx.serialization.Serializable

@Serializable
data class GoogleAccountProfile(
    val accountId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val isSignedIn: Boolean = false,
    val isLocalFallback: Boolean = false,
    val driveSyncEnabled: Boolean = true,
    val lastDriveSyncUtcMillis: Long? = null,
    val driveSyncStatusMessage: String? = null,
    val driveFolderUri: String? = null,
    val driveFolderName: String? = null,
)

data class HealthConnectDailySnapshot(
    val isAvailable: Boolean = false,
    val hasPermissions: Boolean = false,
    val restingHeartRateBpm: Int? = null,
    val latestHeartRateBpm: Int? = null,
    val latestHeartRateAtUtcMillis: Long? = null,
    val hrvRmssdMillis: Double? = null,
    val spo2Percent: Double? = null,
    val vo2Max: Double? = null,
    val sleepDurationMinutes: Int? = null,
    val sleepQualityLabel: String? = null,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val grantedPermissionCount: Int = 0,
    val lastUpdatedUtcMillis: Long? = null,
)

data class TimestampedBiomarkerPoint(
    val timestampUtcMillis: Long,
    val value: Double,
)

data class HealthBiomarkerHistory(
    val restingHeartRate: List<TimestampedBiomarkerPoint> = emptyList(),
    val hrvRmssdMillis: List<TimestampedBiomarkerPoint> = emptyList(),
    val spo2Percent: List<TimestampedBiomarkerPoint> = emptyList(),
    val sleepMinutes: List<TimestampedBiomarkerPoint> = emptyList(),
    val vo2Max: List<TimestampedBiomarkerPoint> = emptyList(),
    val activeCaloriesKcal: List<TimestampedBiomarkerPoint> = emptyList(),
) {
    val isEmpty: Boolean
        get() =
            restingHeartRate.isEmpty() &&
                hrvRmssdMillis.isEmpty() &&
                spo2Percent.isEmpty() &&
                sleepMinutes.isEmpty() &&
                vo2Max.isEmpty() &&
                activeCaloriesKcal.isEmpty()
}

data class HealthExerciseSegmentPayload(
    val startUtcMillis: Long,
    val endUtcMillis: Long,
    val exerciseName: String,
    val repetitions: Int = 0,
)

data class HealthUserVitalsWritePayload(
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val restingHeartRateBpm: Int? = null,
    val recordedAtUtcMillis: Long = System.currentTimeMillis(),
)

data class DriveSyncResult(
    val success: Boolean,
    val uploadedCount: Int = 0,
    val fileName: String? = null,
    val message: String,
)
