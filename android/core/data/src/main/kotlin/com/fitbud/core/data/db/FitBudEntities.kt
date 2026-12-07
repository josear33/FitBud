package com.fitbud.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Sync status for offline-first local-authoritative records ready for future cloud sync.
 */
enum class SyncState {
    PENDING,
    SYNCED,
    CONFLICT,
}

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["deleted_at_utc_millis", "started_at_utc_millis"]),
        Index(value = ["modality", "deleted_at_utc_millis", "started_at_utc_millis"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "modality")
    val modality: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "course_id")
    val courseId: String? = null,
    @ColumnInfo(name = "course_title")
    val courseTitle: String? = null,
    @ColumnInfo(name = "routine_id")
    val routineId: String? = null,
    @ColumnInfo(name = "started_at_utc_millis")
    val startedAtUtcMillis: Long,
    @ColumnInfo(name = "ended_at_utc_millis")
    val endedAtUtcMillis: Long? = null,
    @ColumnInfo(name = "active_duration_millis")
    val activeDurationMillis: Long = 0L,
    @ColumnInfo(name = "total_distance_meters")
    val totalDistanceMeters: Double = 0.0,
    @ColumnInfo(name = "total_energy_kcal")
    val totalEnergyKcal: Double = 0.0,
    @ColumnInfo(name = "total_volume_kg")
    val totalVolumeKg: Double = 0.0,
    @ColumnInfo(name = "total_sets")
    val totalSets: Int = 0,
    @ColumnInfo(name = "total_reps")
    val totalReps: Int = 0,
    @ColumnInfo(name = "min_heart_rate_bpm")
    val minHeartRateBpm: Int? = null,
    @ColumnInfo(name = "average_heart_rate_bpm")
    val averageHeartRateBpm: Int? = null,
    @ColumnInfo(name = "max_heart_rate_bpm")
    val maxHeartRateBpm: Int? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "metric_samples",
    indices = [
        Index(value = ["session_id", "metric_type", "monotonic_nanos"]),
        Index(value = ["session_id", "wall_clock_utc_millis"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class MetricSampleEntity(
    @PrimaryKey
    @ColumnInfo(name = "sample_id")
    val sampleId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "source_device_id")
    val sourceDeviceId: String,
    @ColumnInfo(name = "source_category")
    val sourceCategory: String,
    @ColumnInfo(name = "metric_type")
    val metricType: String,
    @ColumnInfo(name = "numeric_value")
    val numericValue: Double,
    @ColumnInfo(name = "monotonic_nanos")
    val monotonicNanos: Long,
    @ColumnInfo(name = "wall_clock_utc_millis")
    val wallClockUtcMillis: Long,
    @ColumnInfo(name = "quality")
    val quality: String,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "workout_segments",
    indices = [
        Index(value = ["session_id", "segment_index"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class WorkoutSegmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "segment_id")
    val segmentId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "segment_index")
    val segmentIndex: Int,
    @ColumnInfo(name = "trigger")
    val trigger: String,
    @ColumnInfo(name = "start_monotonic_nanos")
    val startMonotonicNanos: Long,
    @ColumnInfo(name = "start_wall_clock_utc_millis")
    val startWallClockUtcMillis: Long,
    @ColumnInfo(name = "end_monotonic_nanos")
    val endMonotonicNanos: Long? = null,
    @ColumnInfo(name = "end_wall_clock_utc_millis")
    val endWallClockUtcMillis: Long? = null,
    @ColumnInfo(name = "active_duration_millis")
    val activeDurationMillis: Long = 0L,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Double = 0.0,
    @ColumnInfo(name = "energy_kcal")
    val energyKcal: Double = 0.0,
    @ColumnInfo(name = "stroke_count")
    val strokeCount: Int = 0,
    @ColumnInfo(name = "average_power_watts")
    val averagePowerWatts: Double? = null,
    @ColumnInfo(name = "average_speed_mps")
    val averageSpeedMps: Double? = null,
    @ColumnInfo(name = "average_cadence")
    val averageCadence: Double? = null,
    @ColumnInfo(name = "average_heart_rate_bpm")
    val averageHeartRateBpm: Int? = null,
    @ColumnInfo(name = "max_heart_rate_bpm")
    val maxHeartRateBpm: Int? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "exercise_definitions",
    indices = [
        Index(value = ["deleted_at_utc_millis", "primary_muscle", "equipment"]),
        Index(value = ["deleted_at_utc_millis", "name"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class ExerciseDefinitionEntity(
    @PrimaryKey
    @ColumnInfo(name = "exercise_id")
    val exerciseId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "primary_muscle")
    val primaryMuscle: String,
    @ColumnInfo(name = "secondary_muscles_json")
    val secondaryMusclesJson: String,
    @ColumnInfo(name = "equipment")
    val equipment: String,
    @ColumnInfo(name = "tracking_type")
    val trackingType: String,
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean,
    @ColumnInfo(name = "instructions")
    val instructions: String? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "routine_folders",
    indices = [
        Index(value = ["deleted_at_utc_millis", "sort_order"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class RoutineFolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "folder_id")
    val folderId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "strength_routines",
    indices = [
        Index(value = ["deleted_at_utc_millis", "folder_id", "updated_at_utc_millis"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class StrengthRoutineEntity(
    @PrimaryKey
    @ColumnInfo(name = "routine_id")
    val routineId: String,
    @ColumnInfo(name = "folder_id")
    val folderId: String? = null,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "exercises_json")
    val exercisesJson: String,
    @ColumnInfo(name = "last_performed_utc_millis")
    val lastPerformedUtcMillis: Long? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "strength_set_logs",
    indices = [
        Index(
            value = [
                "exercise_id",
                "is_completed",
                "set_type",
                "deleted_at_utc_millis",
                "completed_at_utc_millis",
            ],
        ),
        Index(value = ["session_id", "exercise_id", "order_index"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class StrengthSetLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "set_id")
    val setId: String,
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "set_type")
    val setType: String,
    @ColumnInfo(name = "weight_kg")
    val weightKg: Double? = null,
    @ColumnInfo(name = "reps")
    val reps: Int? = null,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int? = null,
    @ColumnInfo(name = "rpe")
    val rpe: Double? = null,
    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean = false,
    @ColumnInfo(name = "completed_at_utc_millis")
    val completedAtUtcMillis: Long? = null,
    @ColumnInfo(name = "achieved_pr_types_json")
    val achievedPrTypesJson: String = "[]",
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(tableName = "user_physiology_profile")
data class UserPhysiologyProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "profile_id")
    val profileId: String = DEFAULT_PROFILE_ID,
    @ColumnInfo(name = "birth_year")
    val birthYear: Int? = null,
    @ColumnInfo(name = "weight_kg")
    val weightKg: Double? = null,
    @ColumnInfo(name = "custom_max_hr_bpm")
    val customMaxHeartRateBpm: Int? = null,
    @ColumnInfo(name = "resting_hr_bpm")
    val restingHeartRateBpm: Int? = null,
    @ColumnInfo(name = "custom_zones_json")
    val customZonesJson: String? = null,
    @ColumnInfo(name = "body_profile_json")
    val bodyProfileJson: String? = null,
    @ColumnInfo(name = "google_account_json")
    val googleAccountJson: String? = null,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
) {
    companion object {
        const val DEFAULT_PROFILE_ID = "local_primary_profile"
    }
}

@Entity(
    tableName = "saved_workout_plans",
    indices = [
        Index(value = ["deleted_at_utc_millis", "updated_at_utc_millis"]),
        Index(value = ["sync_state", "updated_at_utc_millis"]),
    ],
)
data class SavedWorkoutPlanEntity(
    @PrimaryKey
    @ColumnInfo(name = "plan_id")
    val planId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "activities_json")
    val activitiesJson: String,
    @ColumnInfo(name = "created_at_utc_millis")
    val createdAtUtcMillis: Long,
    @ColumnInfo(name = "sync_state")
    val syncState: String = SyncState.PENDING.name,
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
    @ColumnInfo(name = "deleted_at_utc_millis")
    val deletedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["dispatched_at_utc_millis", "created_at_utc_millis"]),
        Index(value = ["entity_type", "entity_id"]),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey
    @ColumnInfo(name = "outbox_id")
    val outboxId: String,
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "operation")
    val operation: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "created_at_utc_millis")
    val createdAtUtcMillis: Long,
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "dispatched_at_utc_millis")
    val dispatchedAtUtcMillis: Long? = null,
)

@Entity(
    tableName = "known_devices",
    indices = [
        Index(value = ["last_connected_utc_millis"]),
    ],
)
data class KnownDeviceEntity(
    @PrimaryKey
    @ColumnInfo(name = "device_key")
    val deviceKey: String,
    @ColumnInfo(name = "address")
    val address: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "protocol_id")
    val protocolId: String,
    @ColumnInfo(name = "last_connected_utc_millis")
    val lastConnectedUtcMillis: Long,
)

@Entity(
    tableName = "body_measurement_entries",
    indices = [
        Index(value = ["recorded_at_utc_millis"]),
    ],
)
data class BodyMeasurementEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "entry_id")
    val entryId: String,
    @ColumnInfo(name = "recorded_at_utc_millis")
    val recordedAtUtcMillis: Long,
    @ColumnInfo(name = "weight_kg")
    val weightKg: Double? = null,
    @ColumnInfo(name = "body_fat_percent")
    val bodyFatPercent: Double? = null,
    @ColumnInfo(name = "neck_cm")
    val neckCm: Double? = null,
    @ColumnInfo(name = "shoulder_cm")
    val shoulderCm: Double? = null,
    @ColumnInfo(name = "chest_cm")
    val chestCm: Double? = null,
    @ColumnInfo(name = "left_bicep_cm")
    val leftBicepCm: Double? = null,
    @ColumnInfo(name = "right_bicep_cm")
    val rightBicepCm: Double? = null,
    @ColumnInfo(name = "left_forearm_cm")
    val leftForearmCm: Double? = null,
    @ColumnInfo(name = "right_forearm_cm")
    val rightForearmCm: Double? = null,
    @ColumnInfo(name = "abdomen_cm")
    val abdomenCm: Double? = null,
    @ColumnInfo(name = "waist_cm")
    val waistCm: Double? = null,
    @ColumnInfo(name = "hips_cm")
    val hipsCm: Double? = null,
    @ColumnInfo(name = "left_thigh_cm")
    val leftThighCm: Double? = null,
    @ColumnInfo(name = "right_thigh_cm")
    val rightThighCm: Double? = null,
    @ColumnInfo(name = "left_calf_cm")
    val leftCalfCm: Double? = null,
    @ColumnInfo(name = "right_calf_cm")
    val rightCalfCm: Double? = null,
    @ColumnInfo(name = "source")
    val source: String = "manual",
    @ColumnInfo(name = "updated_at_utc_millis")
    val updatedAtUtcMillis: Long,
)
