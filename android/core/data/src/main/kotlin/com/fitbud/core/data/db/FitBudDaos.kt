package com.fitbud.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: WorkoutSessionEntity)

    @Transaction
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSegments(segments: List<WorkoutSegmentEntity>)

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY started_at_utc_millis DESC
        LIMIT :limit
        """,
    )
    fun observeRecentSessions(limit: Int): Flow<List<WorkoutSessionEntity>>

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY started_at_utc_millis DESC
        """,
    )
    fun observeAllActiveSessions(): Flow<List<WorkoutSessionEntity>>

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE session_id = :sessionId AND deleted_at_utc_millis IS NULL
        LIMIT 1
        """,
    )
    suspend fun getSessionById(sessionId: String): WorkoutSessionEntity?

    @Query(
        """
        SELECT * FROM workout_segments
        WHERE session_id = :sessionId AND deleted_at_utc_millis IS NULL
        ORDER BY segment_index ASC
        """,
    )
    suspend fun getSegmentsForSession(sessionId: String): List<WorkoutSegmentEntity>

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY started_at_utc_millis DESC
        """,
    )
    suspend fun getAllActiveSessionsOnce(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_segments WHERE deleted_at_utc_millis IS NULL ORDER BY segment_index ASC")
    suspend fun getAllActiveSegmentsOnce(): List<WorkoutSegmentEntity>

    @Query("SELECT session_id FROM workout_sessions WHERE deleted_at_utc_millis IS NULL")
    suspend fun getAllActiveSessionIdsOnce(): List<String>

    @Query(
        """
        UPDATE workout_sessions
        SET deleted_at_utc_millis = :deletedAtUtcMillis,
            updated_at_utc_millis = :deletedAtUtcMillis,
            sync_state = :syncState
        WHERE session_id = :sessionId
        """,
    )
    suspend fun softDeleteSession(
        sessionId: String,
        deletedAtUtcMillis: Long,
        syncState: String = SyncState.PENDING.name,
    )
}

@Dao
interface MetricSampleDao {
    @Transaction
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(samples: List<MetricSampleEntity>)

    @Query(
        """
        SELECT * FROM metric_samples
        WHERE session_id = :sessionId
          AND metric_type = :metricType
          AND deleted_at_utc_millis IS NULL
        ORDER BY monotonic_nanos ASC
        """,
    )
    suspend fun getSeriesForSession(
        sessionId: String,
        metricType: String,
    ): List<MetricSampleEntity>

    @Query(
        """
        SELECT * FROM metric_samples
        WHERE session_id = :sessionId AND deleted_at_utc_millis IS NULL
        ORDER BY wall_clock_utc_millis ASC
        """,
    )
    suspend fun getAllForSession(sessionId: String): List<MetricSampleEntity>

    @Query("SELECT COUNT(*) FROM metric_samples WHERE session_id = :sessionId AND deleted_at_utc_millis IS NULL")
    suspend fun countForSession(sessionId: String): Int
}

@Dao
interface ExerciseCatalogDao {
    @Transaction
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(exercises: List<ExerciseDefinitionEntity>)

    @Query(
        """
        SELECT * FROM exercise_definitions
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY name ASC
        """,
    )
    fun observeAllActive(): Flow<List<ExerciseDefinitionEntity>>

    @Query(
        """
        SELECT * FROM exercise_definitions
        WHERE deleted_at_utc_millis IS NULL
          AND (:primaryMuscle IS NULL OR primary_muscle = :primaryMuscle)
          AND (:equipment IS NULL OR equipment = :equipment)
          AND (:query = '' OR name LIKE '%' || :query || '%')
        ORDER BY name ASC
        """,
    )
    suspend fun searchExercises(
        query: String,
        primaryMuscle: String?,
        equipment: String?,
    ): List<ExerciseDefinitionEntity>

    @Query("SELECT COUNT(*) FROM exercise_definitions WHERE deleted_at_utc_millis IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT * FROM exercise_definitions WHERE deleted_at_utc_millis IS NULL ORDER BY name ASC")
    suspend fun getAllActiveOnce(): List<ExerciseDefinitionEntity>
}

@Dao
interface StrengthRoutineDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: RoutineFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: StrengthRoutineEntity)

    @Query(
        """
        SELECT * FROM routine_folders
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY sort_order ASC
        """,
    )
    fun observeFolders(): Flow<List<RoutineFolderEntity>>

    @Query(
        """
        SELECT * FROM strength_routines
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY updated_at_utc_millis DESC
        """,
    )
    fun observeRoutines(): Flow<List<StrengthRoutineEntity>>

    @Query(
        """
        SELECT * FROM strength_routines
        WHERE routine_id = :routineId AND deleted_at_utc_millis IS NULL
        LIMIT 1
        """,
    )
    suspend fun getRoutineById(routineId: String): StrengthRoutineEntity?

    @Query(
        """
        UPDATE strength_routines
        SET deleted_at_utc_millis = :deletedAtUtcMillis,
            updated_at_utc_millis = :deletedAtUtcMillis,
            sync_state = :syncState
        WHERE routine_id = :routineId
        """,
    )
    suspend fun softDeleteRoutine(
        routineId: String,
        deletedAtUtcMillis: Long,
        syncState: String = SyncState.PENDING.name,
    )
}

@Dao
interface StrengthLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSet(set: StrengthSetLogEntity)

    @Transaction
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSets(sets: List<StrengthSetLogEntity>)

    @Query(
        """
        SELECT * FROM strength_set_logs
        WHERE session_id = :sessionId AND deleted_at_utc_millis IS NULL
        ORDER BY exercise_id ASC, order_index ASC
        """,
    )
    suspend fun getSetsForSession(sessionId: String): List<StrengthSetLogEntity>

    @Query(
        """
        SELECT * FROM strength_set_logs
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY completed_at_utc_millis DESC
        """,
    )
    fun observeAllActiveSets(): Flow<List<StrengthSetLogEntity>>

    @Query("SELECT * FROM strength_set_logs WHERE deleted_at_utc_millis IS NULL")
    suspend fun getAllActiveSets(): List<StrengthSetLogEntity>

    @Query(
        """
        SELECT * FROM strength_set_logs
        WHERE exercise_id = :exerciseId
          AND is_completed = 1
          AND set_type != 'WARMUP'
          AND deleted_at_utc_millis IS NULL
        ORDER BY completed_at_utc_millis DESC
        LIMIT :limit
        """,
    )
    suspend fun getRecentWorkingSetsForExercise(
        exerciseId: String,
        limit: Int,
    ): List<StrengthSetLogEntity>
}

@Dao
interface SavedWorkoutPlanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: SavedWorkoutPlanEntity)

    @Query(
        """
        SELECT * FROM saved_workout_plans
        WHERE deleted_at_utc_millis IS NULL
        ORDER BY updated_at_utc_millis DESC
        """,
    )
    fun observeActivePlans(): Flow<List<SavedWorkoutPlanEntity>>

    @Query("SELECT COUNT(*) FROM saved_workout_plans WHERE deleted_at_utc_millis IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT plan_id FROM saved_workout_plans WHERE deleted_at_utc_millis IS NULL")
    suspend fun getAllActivePlanIdsOnce(): List<String>

    @Query(
        """
        UPDATE saved_workout_plans
        SET deleted_at_utc_millis = :deletedAtUtcMillis,
            updated_at_utc_millis = :deletedAtUtcMillis,
            sync_state = :syncState
        WHERE plan_id = :planId
        """,
    )
    suspend fun softDeletePlan(
        planId: String,
        deletedAtUtcMillis: Long,
        syncState: String = SyncState.PENDING.name,
    )
}

@Dao
interface UserProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserPhysiologyProfileEntity)

    @Query("SELECT * FROM user_physiology_profile WHERE profile_id = :profileId LIMIT 1")
    fun observeProfile(
        profileId: String = UserPhysiologyProfileEntity.DEFAULT_PROFILE_ID,
    ): Flow<UserPhysiologyProfileEntity?>

    @Query("SELECT * FROM user_physiology_profile WHERE profile_id = :profileId LIMIT 1")
    suspend fun getProfile(
        profileId: String = UserPhysiologyProfileEntity.DEFAULT_PROFILE_ID,
    ): UserPhysiologyProfileEntity?
}

@Dao
interface SyncOutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(entry: SyncOutboxEntity)

    @Query(
        """
        SELECT * FROM sync_outbox
        WHERE dispatched_at_utc_millis IS NULL
        ORDER BY created_at_utc_millis ASC
        LIMIT :limit
        """,
    )
    suspend fun getPendingBatch(limit: Int): List<SyncOutboxEntity>

    @Query(
        """
        UPDATE sync_outbox
        SET dispatched_at_utc_millis = :dispatchedAtUtcMillis
        WHERE outbox_id = :outboxId
        """,
    )
    suspend fun markDispatched(
        outboxId: String,
        dispatchedAtUtcMillis: Long,
    )
}

@Dao
interface KnownDeviceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: KnownDeviceEntity)

    @Query("SELECT * FROM known_devices ORDER BY last_connected_utc_millis DESC")
    fun observeAllDevices(): Flow<List<KnownDeviceEntity>>

    @Query("DELETE FROM known_devices WHERE device_key = :deviceKey")
    suspend fun deleteDevice(deviceKey: String)
}

@Dao
interface BodyMeasurementDao {
    @Transaction
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<BodyMeasurementEntryEntity>)

    @Query("SELECT * FROM body_measurement_entries ORDER BY recorded_at_utc_millis DESC")
    fun observeAllEntries(): Flow<List<BodyMeasurementEntryEntity>>

    @Query("SELECT * FROM body_measurement_entries ORDER BY recorded_at_utc_millis DESC")
    suspend fun getAllEntriesOnce(): List<BodyMeasurementEntryEntity>

    @Query("SELECT entry_id FROM body_measurement_entries")
    suspend fun getExistingEntryIds(): List<String>
}
