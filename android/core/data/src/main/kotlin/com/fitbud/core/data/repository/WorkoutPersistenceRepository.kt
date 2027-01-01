package com.fitbud.core.data.repository

import com.fitbud.core.data.db.BodyMeasurementDao
import com.fitbud.core.data.db.ExerciseCatalogDao
import com.fitbud.core.data.db.FitBudDatabase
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
import com.fitbud.core.data.hevy.ExternalImportProgress
import com.fitbud.core.data.hevy.HevyCsvImporter
import com.fitbud.core.data.hevy.HevyImportSummary
import com.fitbud.core.data.performance.MetricSampleBatchBuffer
import com.fitbud.core.data.seed.OfflineExerciseCatalog
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.StrengthSetLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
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
        private val bodyMeasurementDao: BodyMeasurementDao,
        private val hevyCsvImporter: HevyCsvImporter,
        private val database: FitBudDatabase,
    ) {
        private val sampleBatchBuffer =
            MetricSampleBatchBuffer(batchSize = MetricSampleBatchBuffer.DEFAULT_BATCH_SIZE) { batch ->
                val nowUtcMillis = System.currentTimeMillis()
                metricSampleDao.insertBatch(batch.map { it.toEntity(nowUtcMillis) })
            }

        suspend fun ensureCatalogSeeded() {
            val bundled = OfflineExerciseCatalog.defaultExercises()
            if (exerciseCatalogDao.countActive() < bundled.size) {
                val nowUtcMillis = System.currentTimeMillis()
                exerciseCatalogDao.upsertAll(bundled.map { it.toEntity(nowUtcMillis) })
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

        suspend fun checkpointToDisk() {
            sampleBatchBuffer.flush()
            withContext(Dispatchers.IO) {
                runCatching {
                    database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                        cursor.moveToFirst()
                    }
                }
            }
        }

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
            val existing = userProfileDao.getProfile()
            val entity =
                profile.toEntity(updatedAtUtcMillis).copy(
                    googleAccountJson = existing?.googleAccountJson,
                )
            userProfileDao.upsertProfile(entity)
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

        fun observeAllActiveSessions(): Flow<List<WorkoutSessionEntity>> = workoutSessionDao.observeAllActiveSessions()

        fun observeAllStrengthSets(): Flow<List<StrengthSetLogEntity>> = strengthLogDao.observeAllActiveSets()

        fun observeUserProfile(): Flow<UserPhysiologyProfile?> =
            userProfileDao.observeProfile().map { entity -> entity?.toDomain() }

        fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntry>> =
            bodyMeasurementDao.observeAllEntries().map { list -> list.map { it.toDomain() } }

        fun observeExercises(): Flow<List<ExerciseDefinition>> =
            exerciseCatalogDao.observeAllActive().map { list -> list.map { it.toDomain() } }

        suspend fun importHevyCsv(
            csvText: String,
            onProgress: (ExternalImportProgress) -> Unit = {},
        ): HevyImportSummary =
            withContext(Dispatchers.IO) {
                hevyCsvImporter.importCsv(csvText, onProgress = onProgress)
            }

        companion object {
            const val DEFAULT_HISTORY_LIMIT = 500
        }
    }
