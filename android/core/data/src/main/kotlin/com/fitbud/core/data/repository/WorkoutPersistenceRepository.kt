package com.fitbud.core.data.repository

import com.fitbud.core.data.db.ExerciseCatalogDao
import com.fitbud.core.data.db.MetricSampleDao
import com.fitbud.core.data.db.SavedWorkoutPlanDao
import com.fitbud.core.data.db.StrengthLogDao
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.UserProfileDao
import com.fitbud.core.data.db.WorkoutSegmentEntity
import com.fitbud.core.data.db.WorkoutSessionDao
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.db.toDomain
import com.fitbud.core.data.db.toEntity
import com.fitbud.core.data.export.HistoryJsonExporter
import com.fitbud.core.data.performance.MetricSampleBatchBuffer
import com.fitbud.core.data.seed.OfflineExerciseCatalog
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.strength.StrengthSetLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-first encrypted Room persistence coordinator supporting mixed workout plans,
 * batched telemetry writes, body profile persistence, and full JSON export.
 */
@Singleton
@Suppress("LongParameterList", "TooManyFunctions")
class WorkoutPersistenceRepository
    @Inject
    constructor(
        private val workoutSessionDao: WorkoutSessionDao,
        private val metricSampleDao: MetricSampleDao,
        private val exerciseCatalogDao: ExerciseCatalogDao,
        private val strengthLogDao: StrengthLogDao,
        private val userProfileDao: UserProfileDao,
        private val savedWorkoutPlanDao: SavedWorkoutPlanDao,
    ) {
        private val sampleBatchBuffer =
            MetricSampleBatchBuffer(batchSize = MetricSampleBatchBuffer.DEFAULT_BATCH_SIZE) { batch ->
                val nowUtcMillis = System.currentTimeMillis()
                metricSampleDao.insertBatch(batch.map { it.toEntity(nowUtcMillis) })
            }

        suspend fun ensureCatalogSeeded() {
            if (exerciseCatalogDao.countActive() == 0) {
                val nowUtcMillis = System.currentTimeMillis()
                exerciseCatalogDao.upsertAll(
                    OfflineExerciseCatalog.defaultExercises().map { it.toEntity(nowUtcMillis) },
                )
            }
        }

        suspend fun ensureDefaultPlansSeeded(defaultPlans: List<SavedWorkoutPlan>) {
            if (savedWorkoutPlanDao.countActive() == 0) {
                val now = System.currentTimeMillis()
                defaultPlans.forEach { plan ->
                    savedWorkoutPlanDao.upsertPlan(plan.toEntity(now))
                }
            }
        }

        suspend fun saveWorkoutPlan(plan: SavedWorkoutPlan) {
            savedWorkoutPlanDao.upsertPlan(plan.toEntity(System.currentTimeMillis()))
        }

        suspend fun softDeleteWorkoutPlan(planId: String) {
            savedWorkoutPlanDao.softDeletePlan(planId, System.currentTimeMillis())
        }

        fun observeSavedWorkoutPlans(): Flow<List<SavedWorkoutPlan>> =
            savedWorkoutPlanDao.observeActivePlans().map { entities -> entities.map { it.toDomain() } }

        suspend fun recordTelemetrySample(sample: MetricSample) {
            sampleBatchBuffer.append(sample)
        }

        suspend fun flushTelemetry(): Int = sampleBatchBuffer.flush()

        suspend fun saveSession(
            session: WorkoutSessionEntity,
            segments: List<WorkoutSegmentEntity> = emptyList(),
        ) {
            workoutSessionDao.upsertSession(session)
            if (segments.isNotEmpty()) {
                workoutSessionDao.upsertSegments(segments)
            }
        }

        suspend fun saveStrengthSet(
            sessionId: String,
            exerciseId: String,
            set: StrengthSetLog,
            updatedAtUtcMillis: Long,
        ) {
            strengthLogDao.upsertSet(set.toEntity(sessionId, exerciseId, updatedAtUtcMillis))
        }

        suspend fun saveUserProfile(
            profile: UserPhysiologyProfile,
            updatedAtUtcMillis: Long,
        ) {
            userProfileDao.upsertProfile(profile.toEntity(updatedAtUtcMillis))
        }

        suspend fun softDeleteSession(
            sessionId: String,
            deletedAtUtcMillis: Long,
        ) {
            workoutSessionDao.softDeleteSession(sessionId, deletedAtUtcMillis)
        }

        suspend fun exportFullHistoryJson(): String {
            val profile = userProfileDao.getProfile()?.toDomain()
            val sessions = workoutSessionDao.getAllActiveSessionsOnce()
            val segments = workoutSessionDao.getAllActiveSegmentsOnce().groupBy { it.sessionId }
            val sets = strengthLogDao.getAllActiveSets().groupBy { it.sessionId }
            return HistoryJsonExporter.exportToJson(
                exportedAtUtcMillis = System.currentTimeMillis(),
                profile = profile,
                sessions = sessions,
                segmentsBySessionId = segments,
                setsBySessionId = sets,
            )
        }

        fun observeRecentSessions(limit: Int = DEFAULT_HISTORY_LIMIT): Flow<List<WorkoutSessionEntity>> =
            workoutSessionDao.observeRecentSessions(limit)

        fun observeAllStrengthSets(): Flow<List<StrengthSetLogEntity>> = strengthLogDao.observeAllActiveSets()

        fun observeUserProfile(): Flow<UserPhysiologyProfile?> =
            userProfileDao.observeProfile().map { entity -> entity?.toDomain() }

        companion object {
            const val DEFAULT_HISTORY_LIMIT = 500
        }
    }
