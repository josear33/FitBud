package com.fitbud.core.data.hevy

import com.fitbud.core.data.db.BodyMeasurementDao
import com.fitbud.core.data.db.ExerciseCatalogDao
import com.fitbud.core.data.db.SavedWorkoutPlanDao
import com.fitbud.core.data.db.StrengthLogDao
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.SyncState
import com.fitbud.core.data.db.UserProfileDao
import com.fitbud.core.data.db.WorkoutSessionDao
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.db.toDomain
import com.fitbud.core.data.db.toEntity
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.PlannedStrengthSet
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.StrengthSetType
import java.security.MessageDigest
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure + Room-backed importer for Hevy `workout_data.csv` and `measurement_data.csv` exports.
 */
@Singleton
@Suppress("TooManyFunctions")
class HevyCsvImporter
    @Inject
    constructor(
        private val workoutSessionDao: WorkoutSessionDao,
        private val strengthLogDao: StrengthLogDao,
        private val exerciseCatalogDao: ExerciseCatalogDao,
        private val savedWorkoutPlanDao: SavedWorkoutPlanDao,
        private val userProfileDao: UserProfileDao,
        private val bodyMeasurementDao: BodyMeasurementDao,
    ) {
        suspend fun importCsv(
            csvText: String,
            nowUtcMillis: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault(),
            onProgress: (ExternalImportProgress) -> Unit = {},
        ): HevyImportSummary {
            onProgress(ExternalImportProgress(stageLabel = "Analizando archivo CSV...", fraction = STAGE_PARSE_FRAC))
            val records = HevyCsvReader.parseRecords(csvText)
            if (records.size < 2) {
                return HevyImportSummary(
                    type = HevyCsvType.UNKNOWN,
                    errorMessage = "El archivo CSV no contiene filas de datos.",
                )
            }
            return when (HevyCsvReader.detectCsvType(records.first())) {
                HevyCsvType.WORKOUTS -> importWorkoutsRecords(records, nowUtcMillis, zoneId, onProgress)
                HevyCsvType.MEASUREMENTS -> importMeasurementRecords(records, nowUtcMillis, zoneId, onProgress)
                HevyCsvType.UNKNOWN ->
                    HevyImportSummary(
                        type = HevyCsvType.UNKNOWN,
                        errorMessage = "Formato CSV no compatible con exportaciones de Hevy.",
                    )
            }
        }

        private suspend fun importWorkoutsRecords(
            records: List<List<String>>,
            nowUtcMillis: Long,
            zoneId: ZoneId,
            onProgress: (ExternalImportProgress) -> Unit,
        ): HevyImportSummary {
            val sessions = parseWorkoutSessionsFromRecords(records, zoneId)
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Procesando entrenamientos...",
                    totalItems = sessions.size,
                    fraction = STAGE_WORKOUT_PARSED_FRAC,
                ),
            )
            val existingIds = workoutSessionDao.getAllActiveSessionIdsOnce().toSet()
            val catalog = exerciseCatalogDao.getAllActiveOnce().map { it.toDomain() }.toMutableList()
            val newExercises = mutableListOf<com.fitbud.core.data.db.ExerciseDefinitionEntity>()
            val resolvedExerciseIdByTitle = mutableMapOf<String, String>()
            val counts =
                persistWorkoutSessions(
                    sessions = sessions,
                    existingIds = existingIds,
                    catalog = catalog,
                    newExercises = newExercises,
                    resolvedExerciseIdByTitle = resolvedExerciseIdByTitle,
                    nowUtcMillis = nowUtcMillis,
                    onProgress = onProgress,
                )
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Guardando ejercicios y rutinas...",
                    processedItems = sessions.size,
                    totalItems = sessions.size,
                    fraction = STAGE_PLANS_FRAC,
                ),
            )
            if (newExercises.isNotEmpty()) {
                exerciseCatalogDao.upsertAll(newExercises)
            }
            val existingPlanIds = savedWorkoutPlanDao.getAllActivePlanIdsOnce().toSet()
            val extractedPlans = extractWorkoutPlans(sessions, resolvedExerciseIdByTitle, nowUtcMillis)
            val newPlans = extractedPlans.filter { it.planId !in existingPlanIds }
            newPlans.forEach { plan -> savedWorkoutPlanDao.upsertPlan(plan.toEntity(nowUtcMillis)) }
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Importación finalizada",
                    processedItems = sessions.size,
                    totalItems = sessions.size,
                    fraction = 1.0f,
                ),
            )
            return HevyImportSummary(
                type = HevyCsvType.WORKOUTS,
                workoutsImported = counts.importedWorkouts,
                setsImported = counts.importedSets,
                exercisesCreated = newExercises.size,
                plansImported = newPlans.size,
                skippedDuplicates = counts.skipped,
            )
        }

        private data class WorkoutImportCounts(
            val importedWorkouts: Int,
            val importedSets: Int,
            val skipped: Int,
        )

        @Suppress("LongParameterList")
        private suspend fun persistWorkoutSessions(
            sessions: List<ParsedHevyWorkoutSession>,
            existingIds: Set<String>,
            catalog: MutableList<ExerciseDefinition>,
            newExercises: MutableList<com.fitbud.core.data.db.ExerciseDefinitionEntity>,
            resolvedExerciseIdByTitle: MutableMap<String, String>,
            nowUtcMillis: Long,
            onProgress: (ExternalImportProgress) -> Unit,
        ): WorkoutImportCounts {
            var importedWorkouts = 0
            var importedSets = 0
            var skipped = 0
            sessions.forEachIndexed { idx, session ->
                val (entities, createdExercises, sessionExerciseMap) =
                    buildSessionSets(session, catalog, nowUtcMillis)
                newExercises.addAll(createdExercises)
                resolvedExerciseIdByTitle.putAll(sessionExerciseMap)
                if (session.sessionId in existingIds) {
                    skipped += 1
                } else {
                    workoutSessionDao.upsertSession(toSessionEntity(session, nowUtcMillis))
                    strengthLogDao.upsertSets(entities)
                    importedWorkouts += 1
                    importedSets += entities.size
                }
                val step = idx + 1
                onProgress(
                    ExternalImportProgress(
                        stageLabel = "Importando entrenamientos ($step/${sessions.size})...",
                        processedItems = step,
                        totalItems = sessions.size,
                        fraction =
                            computeImportStageFraction(step, sessions.size, STAGE_LOOP_START_FRAC, STAGE_LOOP_END_FRAC),
                    ),
                )
            }
            return WorkoutImportCounts(importedWorkouts, importedSets, skipped)
        }

        private suspend fun importMeasurementRecords(
            records: List<List<String>>,
            nowUtcMillis: Long,
            zoneId: ZoneId,
            onProgress: (ExternalImportProgress) -> Unit,
        ): HevyImportSummary {
            val parsed = parseMeasurementsFromRecords(records, zoneId)
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Procesando mediciones corporales...",
                    totalItems = parsed.entries.size,
                    fraction = STAGE_MEAS_PARSED_FRAC,
                ),
            )
            val existingIds = bodyMeasurementDao.getExistingEntryIds().toSet()
            val toInsert = parsed.entries.filter { it.entryId !in existingIds }
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Guardando mediciones (${toInsert.size})...",
                    processedItems = toInsert.size,
                    totalItems = parsed.entries.size,
                    fraction = STAGE_MEAS_SAVE_FRAC,
                ),
            )
            if (toInsert.isNotEmpty()) {
                bodyMeasurementDao.upsertEntries(toInsert.map { it.toEntity(nowUtcMillis) })
            }
            val allEntries = bodyMeasurementDao.getAllEntriesOnce().map { it.toDomain() }
            if (allEntries.isNotEmpty()) {
                mergeLatestMeasurementsIntoProfile(allEntries, nowUtcMillis)
            }
            onProgress(
                ExternalImportProgress(
                    stageLabel = "Importación finalizada",
                    processedItems = parsed.entries.size,
                    totalItems = parsed.entries.size,
                    fraction = 1.0f,
                ),
            )
            return HevyImportSummary(
                type = HevyCsvType.MEASUREMENTS,
                measurementsImported = toInsert.size,
                skippedDuplicates = parsed.entries.size - toInsert.size,
            )
        }

        private suspend fun mergeLatestMeasurementsIntoProfile(
            entriesDescending: List<BodyMeasurementEntry>,
            nowUtcMillis: Long,
        ) {
            val existingEntity = userProfileDao.getProfile()
            val currentProfile = existingEntity?.toDomain() ?: UserPhysiologyProfile()
            val merged = mergeLatestIntoProfile(currentProfile, entriesDescending)
            val nextEntity =
                merged.toEntity(nowUtcMillis).copy(
                    googleAccountJson = existingEntity?.googleAccountJson,
                )
            userProfileDao.upsertProfile(nextEntity)
        }

        private data class ResolvedSessionSets(
            val entities: List<StrengthSetLogEntity>,
            val createdExercises: List<com.fitbud.core.data.db.ExerciseDefinitionEntity>,
            val exerciseIdByTitle: Map<String, String>,
        )

        private fun buildSessionSets(
            session: ParsedHevyWorkoutSession,
            catalog: MutableList<ExerciseDefinition>,
            nowUtcMillis: Long,
        ): ResolvedSessionSets {
            val created = mutableListOf<com.fitbud.core.data.db.ExerciseDefinitionEntity>()
            val existingIds = catalog.map { it.exerciseId }.toHashSet()
            val rowsByExercise = session.rows.groupBy { it.exerciseTitle }
            val resolvedMap =
                rowsByExercise.mapValues { (title, exRows) ->
                    val def = HevyExerciseClassifier.resolveOrCreateExercise(title, exRows, catalog)
                    if (def.exerciseId !in existingIds) {
                        existingIds.add(def.exerciseId)
                        catalog.add(def)
                        created.add(def.toEntity(nowUtcMillis))
                    }
                    def.exerciseId
                }
            val setEntities =
                session.rows.mapIndexed { rowIdx, row ->
                    val exId = resolvedMap[row.exerciseTitle] ?: "hevy-ex-unknown"
                    StrengthSetLogEntity(
                        setId = "hevy-s-${session.sessionId}-${rowIdx}_${row.setIndex}",
                        sessionId = session.sessionId,
                        exerciseId = exId,
                        orderIndex = row.setIndex.coerceAtLeast(0),
                        setType = row.setType.name,
                        weightKg = row.weightKg,
                        reps = row.reps,
                        durationSeconds = row.durationSeconds,
                        rpe = row.rpe,
                        isCompleted = true,
                        completedAtUtcMillis = session.endTimeMillis,
                        syncState = SyncState.PENDING.name,
                        updatedAtUtcMillis = nowUtcMillis,
                    )
                }
            return ResolvedSessionSets(setEntities, created, resolvedMap)
        }

        private fun toSessionEntity(
            session: ParsedHevyWorkoutSession,
            nowUtcMillis: Long,
        ): WorkoutSessionEntity {
            val workingRows = session.rows.filter { it.setType != StrengthSetType.WARMUP }
            val totalVolumeKg = workingRows.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) }
            val totalReps = session.rows.sumOf { it.reps ?: 0 }
            val durationMillis = (session.endTimeMillis - session.startTimeMillis).coerceAtLeast(0L)
            return WorkoutSessionEntity(
                sessionId = session.sessionId,
                modality = WorkoutModality.STRENGTH.name,
                title = session.title.ifBlank { "Entreno Hevy" },
                startedAtUtcMillis = session.startTimeMillis,
                endedAtUtcMillis = session.endTimeMillis,
                activeDurationMillis = durationMillis,
                totalVolumeKg = totalVolumeKg,
                totalSets = session.rows.size,
                totalReps = totalReps,
                notes = session.notes,
                syncState = SyncState.PENDING.name,
                updatedAtUtcMillis = nowUtcMillis,
            )
        }

        companion object {
            private const val HASH_HEX_LEN = 16
            private const val BYTE_MASK = 0xFF
            private const val HEX_RADIX = 16
            private const val HEX_PAD = 2
            private const val STAGE_PARSE_FRAC = 0.05f
            private const val STAGE_WORKOUT_PARSED_FRAC = 0.12f
            private const val STAGE_LOOP_START_FRAC = 0.15f
            private const val STAGE_LOOP_END_FRAC = 0.82f
            private const val STAGE_PLANS_FRAC = 0.90f
            private const val STAGE_MEAS_PARSED_FRAC = 0.30f
            private const val STAGE_MEAS_SAVE_FRAC = 0.70f

            fun parseWorkouts(
                csvText: String,
                zoneId: ZoneId = ZoneId.systemDefault(),
            ): List<ParsedHevyWorkoutSession> =
                parseWorkoutSessionsFromRecords(HevyCsvReader.parseRecords(csvText), zoneId)

            fun parseMeasurements(
                csvText: String,
                zoneId: ZoneId = ZoneId.systemDefault(),
            ): HevyParsedMeasurements = parseMeasurementsFromRecords(HevyCsvReader.parseRecords(csvText), zoneId)

            fun extractWorkoutPlans(
                sessions: List<ParsedHevyWorkoutSession>,
                resolvedExerciseIdByTitle: Map<String, String>,
                nowUtcMillis: Long,
            ): List<SavedWorkoutPlan> {
                val latestByRoutine = linkedMapOf<String, ParsedHevyWorkoutSession>()
                sessions
                    .sortedByDescending { it.startTimeMillis }
                    .forEach { session ->
                        val cleanedTitle = session.title.trim()
                        if (cleanedTitle.isNotEmpty()) {
                            val key = cleanedTitle.lowercase(Locale.ROOT)
                            if (!latestByRoutine.containsKey(key)) {
                                latestByRoutine[key] = session
                            }
                        }
                    }
                return latestByRoutine.entries.mapNotNull { (normalizedKey, latest) ->
                    val planId = "hevy-plan-${shortSha256(normalizedKey)}"
                    val groupedExercises = linkedMapOf<String, MutableList<ParsedHevyWorkoutRow>>()
                    latest.rows.forEach { row ->
                        groupedExercises.getOrPut(row.exerciseTitle) { mutableListOf() }.add(row)
                    }
                    val activities =
                        groupedExercises.entries.mapIndexedNotNull { idx, (rawTitle, rows) ->
                            val exId = resolvedExerciseIdByTitle[rawTitle] ?: return@mapIndexedNotNull null
                            val actId = "$planId-act-$idx"
                            val sets =
                                rows.mapIndexed { setIdx, r ->
                                    PlannedStrengthSet(
                                        setId = "$actId-set-$setIdx",
                                        orderIndex = setIdx,
                                        setType = r.setType,
                                        weightKg = r.weightKg,
                                        reps = r.reps ?: QuickStrengthDefaults.DEFAULT_REPS,
                                    )
                                }
                            WorkoutPlanActivity.StrengthActivity(
                                activityId = actId,
                                orderIndex = idx,
                                exerciseId = exId,
                                sets = sets,
                            )
                        }
                    if (activities.isEmpty()) {
                        null
                    } else {
                        SavedWorkoutPlan(
                            planId = planId,
                            name = latest.title.trim(),
                            activities = activities,
                            createdAtUtcEpochMillis = latest.startTimeMillis,
                            updatedAtUtcEpochMillis = nowUtcMillis,
                        )
                    }
                }
            }

            fun mergeLatestIntoProfile(
                profile: UserPhysiologyProfile,
                entriesDescending: List<BodyMeasurementEntry>,
            ): UserPhysiologyProfile {
                val sorted = entriesDescending.sortedByDescending { it.recordedAtUtcMillis }
                val latestWeight = sorted.latestOr(profile.weightKg) { it.weightKg }
                val m = profile.bodyMeasurements
                val nextMeasurements =
                    BodyMeasurements(
                        waistCm = sorted.latestOr(m.waistCm) { it.measurements.waistCm },
                        bodyFatPercent = sorted.latestOr(m.bodyFatPercent) { it.measurements.bodyFatPercent },
                        leftBicepCm = sorted.latestOr(m.leftBicepCm) { it.measurements.leftBicepCm },
                        rightBicepCm = sorted.latestOr(m.rightBicepCm) { it.measurements.rightBicepCm },
                        chestCm = sorted.latestOr(m.chestCm) { it.measurements.chestCm },
                        forearmCm = sorted.latestOr(m.forearmCm) { it.measurements.forearmCm },
                        leftForearmCm = sorted.latestOr(m.leftForearmCm) { it.measurements.leftForearmCm },
                        rightForearmCm = sorted.latestOr(m.rightForearmCm) { it.measurements.rightForearmCm },
                        shoulderCm = sorted.latestOr(m.shoulderCm) { it.measurements.shoulderCm },
                        neckCm = sorted.latestOr(m.neckCm) { it.measurements.neckCm },
                        abdomenCm = sorted.latestOr(m.abdomenCm) { it.measurements.abdomenCm },
                        hipsCm = sorted.latestOr(m.hipsCm) { it.measurements.hipsCm },
                        thighCm = sorted.latestOr(m.thighCm) { it.measurements.thighCm },
                        leftThighCm = sorted.latestOr(m.leftThighCm) { it.measurements.leftThighCm },
                        rightThighCm = sorted.latestOr(m.rightThighCm) { it.measurements.rightThighCm },
                        calfCm = sorted.latestOr(m.calfCm) { it.measurements.calfCm },
                        leftCalfCm = sorted.latestOr(m.leftCalfCm) { it.measurements.leftCalfCm },
                        rightCalfCm = sorted.latestOr(m.rightCalfCm) { it.measurements.rightCalfCm },
                    )
                return profile.copy(weightKg = latestWeight, bodyMeasurements = nextMeasurements)
            }

            private fun List<BodyMeasurementEntry>.latestOr(
                fallback: Double?,
                selector: (BodyMeasurementEntry) -> Double?,
            ): Double? = firstNotNullOfOrNull(selector) ?: fallback

            private fun parseWorkoutSessionsFromRecords(
                records: List<List<String>>,
                zoneId: ZoneId,
            ): List<ParsedHevyWorkoutSession> {
                if (records.size < 2) return emptyList()
                val headerIndex =
                    records.first().mapIndexed { idx, name ->
                        name.trim().lowercase(Locale.ROOT) to idx
                    }.toMap()
                val rows = records.drop(1).mapNotNull { record -> toWorkoutRow(record, headerIndex, zoneId) }
                val grouped = rows.groupBy { "${it.startTimeMillis}|${it.endTimeMillis}|${it.title}" }
                return grouped.entries.map { (_, groupRows) ->
                    val first = groupRows.first()
                    val notes = groupRows.firstOrNull { it.description.isNotBlank() }?.description
                    val key = "${first.startTimeMillis}|${first.endTimeMillis}|${first.title}"
                    ParsedHevyWorkoutSession(
                        sessionId = "hevy-w-${shortSha256(key)}",
                        title = first.title,
                        startTimeMillis = first.startTimeMillis,
                        endTimeMillis = first.endTimeMillis,
                        notes = notes,
                        rows = groupRows,
                    )
                }.sortedByDescending { it.startTimeMillis }
            }

            private fun toWorkoutRow(
                record: List<String>,
                cols: Map<String, Int>,
                zoneId: ZoneId,
            ): ParsedHevyWorkoutRow? {
                fun col(name: String): String = cols[name]?.let { record.getOrNull(it) }.orEmpty()
                val startMillis = HevyCsvReader.parseHevyTimestampMillis(col("start_time"), zoneId)
                val exerciseTitle = col("exercise_title").trim()
                return if (startMillis == null || exerciseTitle.isEmpty()) {
                    null
                } else {
                    val endMillis =
                        HevyCsvReader.parseHevyTimestampMillis(col("end_time"), zoneId) ?: startMillis
                    ParsedHevyWorkoutRow(
                        title = col("title").trim(),
                        startTimeMillis = startMillis,
                        endTimeMillis = maxOf(endMillis, startMillis),
                        description = col("description").trim(),
                        exerciseTitle = exerciseTitle,
                        setIndex = HevyCsvReader.parseIntOrNull(col("set_index")) ?: 0,
                        setType = HevyCsvReader.parseSetType(col("set_type")),
                        weightKg = HevyCsvReader.parseDoubleOrNull(col("weight_kg")),
                        reps = HevyCsvReader.parseIntOrNull(col("reps")),
                        distanceKm = HevyCsvReader.parseDoubleOrNull(col("distance_km")),
                        durationSeconds = HevyCsvReader.parseIntOrNull(col("duration_seconds")),
                        rpe = HevyCsvReader.parseDoubleOrNull(col("rpe")),
                    )
                }
            }

            private fun parseMeasurementsFromRecords(
                records: List<List<String>>,
                zoneId: ZoneId,
            ): HevyParsedMeasurements {
                if (records.size < 2) return HevyParsedMeasurements(emptyList())
                val cols =
                    records.first().mapIndexed { idx, name ->
                        name.trim().lowercase(Locale.ROOT) to idx
                    }.toMap()
                val entries =
                    records
                        .drop(1)
                        .mapNotNull { record -> toMeasurementEntry(record, cols, zoneId) }
                        .sortedByDescending { it.recordedAtUtcMillis }
                return HevyParsedMeasurements(entries)
            }

            private fun toMeasurementEntry(
                record: List<String>,
                cols: Map<String, Int>,
                zoneId: ZoneId,
            ): BodyMeasurementEntry? {
                fun dbl(name: String): Double? =
                    HevyCsvReader.parseDoubleOrNull(cols[name]?.let { record.getOrNull(it) })
                val dateMillis =
                    HevyCsvReader.parseHevyTimestampMillis(
                        cols["date"]?.let { record.getOrNull(it) }.orEmpty(),
                        zoneId,
                    ) ?: return null
                val leftForearm = dbl("left_forearm_cm")
                val rightForearm = dbl("right_forearm_cm")
                val leftThigh = dbl("left_thigh_cm")
                val rightThigh = dbl("right_thigh_cm")
                val leftCalf = dbl("left_calf_cm")
                val rightCalf = dbl("right_calf_cm")
                return BodyMeasurementEntry(
                    entryId = "hevy-m-$dateMillis",
                    recordedAtUtcMillis = dateMillis,
                    weightKg = dbl("weight_kg"),
                    source = "hevy",
                    measurements =
                        BodyMeasurements(
                            waistCm = dbl("waist_cm"),
                            bodyFatPercent = dbl("fat_percent"),
                            leftBicepCm = dbl("left_bicep_cm"),
                            rightBicepCm = dbl("right_bicep_cm"),
                            chestCm = dbl("chest_cm"),
                            forearmCm = leftForearm ?: rightForearm,
                            leftForearmCm = leftForearm,
                            rightForearmCm = rightForearm,
                            shoulderCm = dbl("shoulder_cm"),
                            neckCm = dbl("neck_cm"),
                            abdomenCm = dbl("abdomen_cm"),
                            hipsCm = dbl("hips_cm"),
                            thighCm = leftThigh ?: rightThigh,
                            leftThighCm = leftThigh,
                            rightThighCm = rightThigh,
                            calfCm = leftCalf ?: rightCalf,
                            leftCalfCm = leftCalf,
                            rightCalfCm = rightCalf,
                        ),
                )
            }

            private fun shortSha256(value: String): String {
                val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
                return digest
                    .joinToString("") { (it.toInt() and BYTE_MASK).toString(HEX_RADIX).padStart(HEX_PAD, '0') }
                    .take(HASH_HEX_LEN)
            }
        }
    }
