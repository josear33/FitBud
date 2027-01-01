@file:Suppress("TooManyFunctions")

package com.fitbud.feature.strengthworkout

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.seed.OfflineExerciseCatalog
import com.fitbud.core.domain.model.HeartRateZoneCalculator
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseHistoricalBest
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.RestTimerKind
import com.fitbud.core.domain.strength.RestTimerReducer
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.RoutineDiffDetector
import com.fitbud.core.domain.strength.StrengthAnalyticsEngine
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthRoutine
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.domain.strength.WarmupSetGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

/**
 * Coordinates strength training sessions: offline/custom catalog search, live set logging,
 * Previous lookup, automatic rest timer, real-time PR detection, and 3-month stats.
 */
class StrengthSessionCoordinator(
    initialCatalog: List<ExerciseDefinition> = OfflineExerciseCatalog.defaultExercises(),
    private val bodyWeightKg: Double? = null,
) {
    private val initialSortedCatalog = initialCatalog.sortedBy { it.name.lowercase(Locale.ROOT) }
    private val mutableState =
        MutableStateFlow(
            StrengthWorkoutUiState(
                catalog = initialSortedCatalog,
                filteredCatalog = initialSortedCatalog,
            ),
        )
    val uiState: StateFlow<StrengthWorkoutUiState> = mutableState.asStateFlow()

    fun filterCatalog(
        query: String,
        muscle: MuscleGroup? = null,
        equipment: EquipmentType? = null,
    ) {
        mutableState.update { current ->
            current.copy(
                searchQuery = query,
                selectedMuscle = muscle,
                selectedEquipment = equipment,
                filteredCatalog = applyCatalogFilter(current.catalog, query, muscle, equipment),
            )
        }
    }

    fun createCustomExercise(exercise: ExerciseDefinition) {
        val custom = exercise.copy(isCustom = true)
        mutableState.update { current ->
            val updatedCatalog = (current.catalog + custom).sortedBy { it.name.lowercase(Locale.ROOT) }
            current.copy(
                catalog = updatedCatalog,
                filteredCatalog =
                    applyCatalogFilter(
                        updatedCatalog,
                        current.searchQuery,
                        current.selectedMuscle,
                        current.selectedEquipment,
                    ),
            )
        }
    }

    fun syncCatalog(exercises: List<ExerciseDefinition>) {
        if (exercises.isEmpty()) return
        val sorted = exercises.sortedBy { it.name.lowercase(Locale.ROOT) }
        mutableState.update { current ->
            current.copy(
                catalog = sorted,
                filteredCatalog =
                    applyCatalogFilter(
                        sorted,
                        current.searchQuery,
                        current.selectedMuscle,
                        current.selectedEquipment,
                    ),
            )
        }
    }

    fun startSession(
        sessionId: SessionId,
        routine: StrengthRoutine? = null,
        previousByExerciseId: Map<String, List<PreviousSetRecord>> = emptyMap(),
        historicalBestByExerciseId: Map<String, ExerciseHistoricalBest> = emptyMap(),
    ) {
        val initialEntries =
            routine?.exercises
                ?.sortedBy { it.orderIndex }
                ?.map { template ->
                    StrengthExerciseEntry(
                        entryId = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        exerciseId = template.exerciseId,
                        orderIndex = template.orderIndex,
                        supersetGroupId = template.supersetGroupId,
                        restTimerSeconds = template.defaultRestSeconds,
                        notes = template.notes,
                        sets =
                            template.targetSets.sortedBy { it.orderIndex }.map { spec ->
                                StrengthSetLog(
                                    setId = UUID.randomUUID().toString(),
                                    orderIndex = spec.orderIndex,
                                    setType = spec.setType,
                                    weightKg = spec.targetWeightKg,
                                    reps = spec.targetReps,
                                    durationSeconds = spec.targetDurationSeconds,
                                    isCompleted = false,
                                )
                            },
                    )
                }.orEmpty()

        mutableState.update { current ->
            recomputeSessionTotals(
                current.copy(
                    sessionId = sessionId,
                    customSessionTitle = null,
                    activeRoutine = routine,
                    entries = initialEntries,
                    restBetweenRepsByEntryId = emptyMap(),
                    previousByExerciseId = previousByExerciseId,
                    historicalBestByExerciseId = historicalBestByExerciseId,
                    restTimerState = RestTimerState.Idle,
                    pendingRoutineUpdatePrompt = false,
                    sessionFinished = false,
                    liveCaloriesKcal = 0.0,
                ),
                bodyWeightKg,
            )
        }
    }

    fun startQuickExercise(
        sessionId: SessionId,
        exerciseId: String,
        previousByExerciseId: Map<String, List<PreviousSetRecord>> = emptyMap(),
        historicalBestByExerciseId: Map<String, ExerciseHistoricalBest> = emptyMap(),
    ) {
        val entryId = UUID.randomUUID().toString()
        val quickEntry =
            StrengthExerciseEntry(
                entryId = entryId,
                sessionId = sessionId,
                exerciseId = exerciseId,
                orderIndex = 0,
                restTimerSeconds = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
                sets =
                    QuickStrengthDefaults.defaultSets(entryId).map { planned ->
                        StrengthSetLog(
                            setId = UUID.randomUUID().toString(),
                            orderIndex = planned.orderIndex,
                            setType = planned.setType,
                            weightKg = null,
                            reps = QuickStrengthDefaults.DEFAULT_REPS,
                        )
                    },
            )
        mutableState.update { current ->
            val name = current.catalog.find { it.exerciseId == exerciseId }?.name
            recomputeSessionTotals(
                current.copy(
                    sessionId = sessionId,
                    customSessionTitle = name,
                    activeRoutine = null,
                    entries = listOf(quickEntry),
                    restBetweenRepsByEntryId = emptyMap(),
                    previousByExerciseId = previousByExerciseId,
                    historicalBestByExerciseId = historicalBestByExerciseId,
                    restTimerState = RestTimerState.Idle,
                    pendingRoutineUpdatePrompt = false,
                    sessionFinished = false,
                    liveCaloriesKcal = 0.0,
                ),
                bodyWeightKg,
            )
        }
    }

    fun startFromPlan(
        sessionId: SessionId,
        plan: SavedWorkoutPlan,
        previousByExerciseId: Map<String, List<PreviousSetRecord>> = emptyMap(),
        historicalBestByExerciseId: Map<String, ExerciseHistoricalBest> = emptyMap(),
    ) {
        val strengthActs =
            plan.activities
                .filterIsInstance<WorkoutPlanActivity.StrengthActivity>()
                .sortedBy { it.orderIndex }
        val repRests = mutableMapOf<String, Int>()
        val afterExerciseRests = mutableMapOf<String, Int>()
        val planEntries =
            strengthActs.mapIndexed { idx, act ->
                val entryId = UUID.randomUUID().toString()
                if (act.restBetweenRepsSeconds > 0) {
                    repRests[entryId] = act.restBetweenRepsSeconds
                }
                if (act.restAfterExerciseSeconds > 0) {
                    afterExerciseRests[entryId] = act.restAfterExerciseSeconds
                }
                StrengthExerciseEntry(
                    entryId = entryId,
                    sessionId = sessionId,
                    exerciseId = act.exerciseId,
                    orderIndex = idx,
                    restTimerSeconds = act.restBetweenSetsSeconds,
                    sets =
                        act.sets.sortedBy { it.orderIndex }.map { spec ->
                            StrengthSetLog(
                                setId = UUID.randomUUID().toString(),
                                orderIndex = spec.orderIndex,
                                setType = spec.setType,
                                weightKg = spec.weightKg,
                                reps = spec.reps,
                            )
                        },
                )
            }
        mutableState.update { current ->
            recomputeSessionTotals(
                current.copy(
                    sessionId = sessionId,
                    customSessionTitle = plan.name,
                    activeRoutine = null,
                    entries = planEntries,
                    restBetweenRepsByEntryId = repRests,
                    restAfterExerciseByEntryId = afterExerciseRests,
                    previousByExerciseId = previousByExerciseId,
                    historicalBestByExerciseId = historicalBestByExerciseId,
                    restTimerState = RestTimerState.Idle,
                    pendingRoutineUpdatePrompt = false,
                    sessionFinished = false,
                    liveCaloriesKcal = 0.0,
                ),
                bodyWeightKg,
            )
        }
    }

    fun addExercise(
        exerciseId: String,
        restTimerSeconds: Int? = null,
        supersetGroupId: String? = null,
        restAfterExerciseSeconds: Int = 0,
    ): String {
        val entryId = UUID.randomUUID().toString()
        mutableState.update { current ->
            val sessionId = current.sessionId ?: SessionId(UUID.randomUUID().toString())
            val newEntry =
                StrengthExerciseEntry(
                    entryId = entryId,
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    orderIndex = current.entries.size,
                    supersetGroupId = supersetGroupId,
                    restTimerSeconds = restTimerSeconds,
                    sets =
                        listOf(
                            StrengthSetLog(
                                setId = UUID.randomUUID().toString(),
                                orderIndex = 0,
                                setType = StrengthSetType.NORMAL,
                            ),
                        ),
                )
            val nextAfterRests =
                if (restAfterExerciseSeconds > 0) {
                    current.restAfterExerciseByEntryId + (entryId to restAfterExerciseSeconds)
                } else {
                    current.restAfterExerciseByEntryId
                }
            current.copy(
                sessionId = sessionId,
                entries = current.entries + newEntry,
                restAfterExerciseByEntryId = nextAfterRests,
            )
        }
        return entryId
    }

    fun addSet(
        entryId: String,
        setType: StrengthSetType = StrengthSetType.NORMAL,
    ): String {
        val setId = UUID.randomUUID().toString()
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        val nextSet =
                            StrengthSetLog(
                                setId = setId,
                                orderIndex = entry.sets.size,
                                setType = setType,
                            )
                        entry.copy(sets = entry.sets + nextSet)
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
        return setId
    }

    @Suppress("LongParameterList")
    fun updateSetValues(
        entryId: String,
        setId: String,
        weightKg: Double? = null,
        reps: Int? = null,
        durationSeconds: Int? = null,
        rpe: Double? = null,
        setType: StrengthSetType? = null,
    ) {
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        updateEntrySet(
                            entry = entry,
                            setId = setId,
                            weightKg = weightKg,
                            reps = reps,
                            durationSeconds = durationSeconds,
                            rpe = rpe,
                            setType = setType,
                            state = current,
                            bodyWeightKg = bodyWeightKg,
                        )
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
    }

    fun updateSetWeightAndReps(
        entryId: String,
        setId: String,
        weightKg: Double?,
        reps: Int?,
    ) {
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        entry.copy(
                            sets =
                                entry.sets.map { set ->
                                    if (set.setId == setId) {
                                        val updated = set.copy(weightKg = weightKg, reps = reps)
                                        updated.copy(
                                            achievedPrTypes =
                                                evaluatePrsForSet(current, entry.exerciseId, updated, bodyWeightKg),
                                        )
                                    } else {
                                        set
                                    }
                                },
                        )
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
    }

    fun updateSetRpe(
        entryId: String,
        setId: String,
        rpe: Double?,
    ) {
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        entry.copy(
                            sets =
                                entry.sets.map { set ->
                                    if (set.setId == setId) set.copy(rpe = rpe) else set
                                },
                        )
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
    }

    fun addWarmupSets(
        entryId: String,
        workingWeightKg: Double,
        minStepKg: Double = DEFAULT_WARMUP_STEP_KG,
    ) {
        val warmups = WarmupSetGenerator.generate(workingWeightKg, minStepKg)
        if (warmups.isEmpty()) return
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        val warmupLogs =
                            warmups.mapIndexed { idx, spec ->
                                StrengthSetLog(
                                    setId = UUID.randomUUID().toString(),
                                    orderIndex = idx,
                                    setType = StrengthSetType.WARMUP,
                                    weightKg = spec.targetWeightKg,
                                    reps = spec.targetReps,
                                )
                            }
                        val nonWarmups =
                            entry.sets.filterNot { it.setType == StrengthSetType.WARMUP }.mapIndexed { idx, s ->
                                s.copy(orderIndex = warmupLogs.size + idx)
                            }
                        entry.copy(sets = warmupLogs + nonWarmups)
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
    }

    fun swapExercise(
        entryId: String,
        replacementExerciseId: String,
    ) {
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        entry.copy(exerciseId = replacementExerciseId)
                    } else {
                        entry
                    }
                }
            recomputeSessionTotals(current.copy(entries = updatedEntries), bodyWeightKg)
        }
    }

    fun updateEntryNote(
        entryId: String,
        note: String?,
    ) {
        mutableState.update { current ->
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) entry.copy(notes = note) else entry
                }
            current.copy(entries = updatedEntries)
        }
    }

    fun cycleSetType(
        entryId: String,
        setId: String,
    ) {
        val order =
            listOf(
                StrengthSetType.NORMAL,
                StrengthSetType.WARMUP,
                StrengthSetType.DROP_SET,
                StrengthSetType.FAILURE,
            )
        val entry = mutableState.value.entries.find { it.entryId == entryId } ?: return
        val currentType = entry.sets.find { it.setId == setId }?.setType ?: return
        val nextType = order[(order.indexOf(currentType) + 1) % order.size]
        updateSetValues(entryId = entryId, setId = setId, setType = nextType)
    }

    fun toggleSetCompleted(
        entryId: String,
        setId: String,
        completedAtUtcMillis: Long,
    ) {
        mutableState.update { current ->
            var completedEntryId: String? = null
            var completedExerciseId: String? = null
            var justCompletedSet = false
            val updatedEntries =
                current.entries.map { entry ->
                    if (entry.entryId == entryId) {
                        val updatedSets =
                            entry.sets.map { set ->
                                if (set.setId == setId) {
                                    val nowCompleted = !set.isCompleted
                                    if (nowCompleted) {
                                        justCompletedSet = true
                                        completedEntryId = entry.entryId
                                        completedExerciseId = entry.exerciseId
                                    }
                                    val candidate =
                                        set.copy(
                                            isCompleted = nowCompleted,
                                            completedAtUtcEpochMillis =
                                                if (nowCompleted) completedAtUtcMillis else null,
                                        )
                                    val prs = evaluatePrsForSet(current, entry.exerciseId, candidate, bodyWeightKg)
                                    candidate.copy(achievedPrTypes = prs)
                                } else {
                                    set
                                }
                            }
                        entry.copy(sets = updatedSets)
                    } else {
                        entry
                    }
                }
            val nextTimer =
                resolveNextRestTimer(
                    current = current,
                    updatedEntries = updatedEntries,
                    justCompletedSet = justCompletedSet,
                    completedEntryId = completedEntryId,
                    completedExerciseId = completedExerciseId,
                )
            recomputeSessionTotals(
                current.copy(entries = updatedEntries, restTimerState = nextTimer),
                bodyWeightKg,
            )
        }
    }

    fun tickRestTimer(elapsedSeconds: Int = 1) {
        mutableState.update { current ->
            current.copy(restTimerState = RestTimerReducer.tick(current.restTimerState, elapsedSeconds))
        }
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        mutableState.update { current ->
            current.copy(restTimerState = RestTimerReducer.adjust(current.restTimerState, deltaSeconds))
        }
    }

    fun skipRestTimer() {
        mutableState.update { it.copy(restTimerState = RestTimerReducer.skip()) }
    }

    fun deleteSet(
        entryId: String,
        setId: String,
    ): StrengthSetLog? {
        var removed: StrengthSetLog? = null
        mutableState.update { current ->
            val (entries, found) = removeSetFromEntries(current.entries, entryId, setId)
            removed = found
            recomputeSessionTotals(current.copy(entries = entries), bodyWeightKg)
        }
        return removed
    }

    fun restoreSet(
        entryId: String,
        set: StrengthSetLog,
    ) = mutableState.update { current ->
        recomputeSessionTotals(
            current.copy(entries = restoreSetInEntries(current.entries, entryId, set)),
            bodyWeightKg,
        )
    }

    fun toggleSupersetWithNext(entryId: String) =
        mutableState.update { current -> current.copy(entries = toggleSupersetLink(current.entries, entryId)) }

    fun completeNextPendingSet(completedAtUtcMillis: Long = System.currentTimeMillis()): Boolean {
        val target =
            mutableState.value.entries
                .asSequence()
                .mapNotNull { e -> e.sets.firstOrNull { !it.isCompleted }?.let { e.entryId to it.setId } }
                .firstOrNull()
        target?.let { (entryId, setId) -> toggleSetCompleted(entryId, setId, completedAtUtcMillis) }
        return target != null
    }

    fun onWearHeartRate(
        bpm: Int?,
        maxHeartRateBpm: Int = DEFAULT_MAX_HR_BPM,
    ) = mutableState.update { current ->
        current.copy(
            liveHeartRateBpm = bpm,
            liveHeartRateZone = bpm?.let { HeartRateZoneCalculator.zoneForHeartRate(it, maxHeartRateBpm) },
        )
    }

    fun onWearCalories(kcal: Double) =
        mutableState.update { current ->
            if (!kcal.isFinite() || kcal < 0.0) {
                current
            } else {
                current.copy(liveCaloriesKcal = maxOf(current.liveCaloriesKcal, kcal))
            }
        }

    fun finishWorkout() = mutableState.update(::markWorkoutFinished)

    fun cancelWorkout() = mutableState.update(::resetCancelledWorkout)

    fun computeExerciseThreeMonthStats(
        exerciseId: String,
        allSets: List<StrengthSetLogEntity>,
        nowUtcMillis: Long,
    ): ExerciseThreeMonthStats = computeThreeMonthStats(exerciseId, allSets, nowUtcMillis - THREE_MONTHS_MILLIS)

    companion object {
        private const val DEFAULT_MAX_HR_BPM = 190
        private const val THREE_MONTHS_MILLIS = 90L * 86_400_000L
        private const val DEFAULT_WARMUP_STEP_KG = 2.5
    }
}

private fun applyCatalogFilter(
    catalog: List<ExerciseDefinition>,
    query: String,
    muscle: MuscleGroup?,
    equipment: EquipmentType?,
): List<ExerciseDefinition> {
    val normalizedQuery = query.trim().lowercase()
    return catalog.filter { exercise ->
        val matchesMuscle = muscle == null || exercise.primaryMuscle == muscle
        val matchesEquipment = equipment == null || exercise.equipment == equipment
        val matchesQuery =
            normalizedQuery.isEmpty() || exercise.name.lowercase().contains(normalizedQuery)
        matchesMuscle && matchesEquipment && matchesQuery
    }
}

@Suppress("LongParameterList")
private fun updateEntrySet(
    entry: StrengthExerciseEntry,
    setId: String,
    weightKg: Double?,
    reps: Int?,
    durationSeconds: Int?,
    rpe: Double?,
    setType: StrengthSetType?,
    state: StrengthWorkoutUiState,
    bodyWeightKg: Double? = null,
): StrengthExerciseEntry =
    entry.copy(
        sets =
            entry.sets.map { set ->
                if (set.setId == setId) {
                    val updated =
                        set.copy(
                            weightKg = weightKg ?: set.weightKg,
                            reps = reps ?: set.reps,
                            durationSeconds = durationSeconds ?: set.durationSeconds,
                            rpe = rpe ?: set.rpe,
                            setType = setType ?: set.setType,
                        )
                    updated.copy(
                        achievedPrTypes = evaluatePrsForSet(state, entry.exerciseId, updated, bodyWeightKg),
                    )
                } else {
                    set
                }
            },
    )

private fun evaluatePrsForSet(
    state: StrengthWorkoutUiState,
    exerciseId: String,
    set: StrengthSetLog,
    bodyWeightKg: Double?,
) = if (!set.isCompleted) {
    emptySet()
} else {
    val trackingType =
        state.catalog.find { it.exerciseId == exerciseId }?.trackingType
            ?: com.fitbud.core.domain.strength.ExerciseTrackingType.WEIGHT_REPS
    val best = state.historicalBestByExerciseId[exerciseId]
    StrengthAnalyticsEngine.evaluateSetPersonalRecords(set, trackingType, best, bodyWeightKg)
}

private fun recomputeSessionTotals(
    state: StrengthWorkoutUiState,
    bodyWeightKg: Double?,
): StrengthWorkoutUiState {
    val trackingById = state.catalog.associate { it.exerciseId to it.trackingType }
    val totalVolume =
        StrengthAnalyticsEngine.calculateSessionVolumeKg(state.entries, trackingById, bodyWeightKg)
    val completedSets = state.entries.flatMap { entry -> entry.sets.filter { it.isCompleted } }
    return state.copy(
        totalVolumeKg = totalVolume,
        completedSetCount = completedSets.size,
        totalRepsCount = completedSets.sumOf { (it.reps ?: 0).coerceAtLeast(0) },
    )
}

private const val DEFAULT_BETWEEN_EXERCISE_REST_SECONDS = 90

private fun resolveNextRestTimer(
    current: StrengthWorkoutUiState,
    updatedEntries: List<StrengthExerciseEntry>,
    justCompletedSet: Boolean,
    completedEntryId: String?,
    completedExerciseId: String?,
): RestTimerState {
    val activeCompletion = justCompletedSet && completedEntryId != null && completedExerciseId != null
    val entry = if (activeCompletion) updatedEntries.find { it.entryId == completedEntryId } else null
    return if (entry == null) {
        current.restTimerState
    } else {
        startRestForCompletedEntry(current, updatedEntries, entry)
    }
}

private fun startRestForCompletedEntry(
    current: StrengthWorkoutUiState,
    updatedEntries: List<StrengthExerciseEntry>,
    entry: StrengthExerciseEntry,
): RestTimerState {
    val allSetsDone = entry.sets.isNotEmpty() && entry.sets.all { it.isCompleted }
    val hasPendingNext = updatedEntries.any { it.entryId != entry.entryId && it.sets.any { s -> !s.isCompleted } }
    val setRest = entry.restTimerSeconds ?: 0
    return when {
        allSetsDone && hasPendingNext -> {
            val afterRest = current.restAfterExerciseByEntryId[entry.entryId] ?: 0
            val seconds = listOf(afterRest, setRest, DEFAULT_BETWEEN_EXERCISE_REST_SECONDS).first { it > 0 }
            RestTimerReducer.start(entry.exerciseId, seconds, RestTimerKind.BETWEEN_EXERCISES)
        }
        setRest > 0 -> RestTimerReducer.start(entry.exerciseId, setRest, RestTimerKind.BETWEEN_SETS)
        else -> current.restTimerState
    }
}

private const val SUPERSET_ID_PREFIX_LEN = 8

private fun removeSetFromEntries(
    entries: List<StrengthExerciseEntry>,
    entryId: String,
    setId: String,
): Pair<List<StrengthExerciseEntry>, StrengthSetLog?> {
    var removed: StrengthSetLog? = null
    val updated =
        entries.map { entry ->
            if (entry.entryId != entryId) {
                entry
            } else {
                removed = entry.sets.find { it.setId == setId }
                val kept = entry.sets.filterNot { it.setId == setId }.mapIndexed { idx, s -> s.copy(orderIndex = idx) }
                entry.copy(sets = kept)
            }
        }
    return updated to removed
}

private fun restoreSetInEntries(
    entries: List<StrengthExerciseEntry>,
    entryId: String,
    set: StrengthSetLog,
): List<StrengthExerciseEntry> =
    entries.map { entry ->
        if (entry.entryId != entryId) {
            entry
        } else {
            val merged = (entry.sets + set).sortedBy { it.orderIndex }.mapIndexed { idx, s -> s.copy(orderIndex = idx) }
            entry.copy(sets = merged)
        }
    }

private fun toggleSupersetLink(
    entries: List<StrengthExerciseEntry>,
    entryId: String,
): List<StrengthExerciseEntry> {
    val idx = entries.indexOfFirst { it.entryId == entryId }
    if (idx < 0 || idx >= entries.lastIndex) return entries
    val first = entries[idx]
    val second = entries[idx + 1]
    val linked = first.supersetGroupId != null && first.supersetGroupId == second.supersetGroupId
    val nextGroup = if (linked) null else (first.supersetGroupId ?: "ss_${first.entryId.take(SUPERSET_ID_PREFIX_LEN)}")
    return entries.toMutableList().apply {
        this[idx] = first.copy(supersetGroupId = nextGroup)
        this[idx + 1] = second.copy(supersetGroupId = nextGroup)
    }
}

private fun markWorkoutFinished(current: StrengthWorkoutUiState): StrengthWorkoutUiState {
    val diffPrompt =
        current.activeRoutine?.let { routine ->
            RoutineDiffDetector.detectDiff(routine, current.entries).shouldPromptUpdate
        } ?: false
    return current.copy(
        pendingRoutineUpdatePrompt = diffPrompt,
        sessionFinished = true,
        restTimerState = RestTimerState.Idle,
    )
}

private fun resetCancelledWorkout(current: StrengthWorkoutUiState): StrengthWorkoutUiState =
    current.copy(
        sessionId = null,
        customSessionTitle = null,
        activeRoutine = null,
        entries = emptyList(),
        restBetweenRepsByEntryId = emptyMap(),
        totalVolumeKg = 0.0,
        completedSetCount = 0,
        totalRepsCount = 0,
        restTimerState = RestTimerState.Idle,
        pendingRoutineUpdatePrompt = false,
        sessionFinished = true,
        liveCaloriesKcal = 0.0,
    )

private fun computeThreeMonthStats(
    exerciseId: String,
    allSets: List<StrengthSetLogEntity>,
    cutoffMillis: Long,
): ExerciseThreeMonthStats {
    val filtered =
        allSets.filter { row ->
            row.exerciseId == exerciseId &&
                row.deletedAtUtcMillis == null &&
                row.isCompleted &&
                (row.completedAtUtcMillis ?: row.updatedAtUtcMillis) >= cutoffMillis
        }
    val workingSets = filtered.filter { it.setType != StrengthSetType.WARMUP.name }
    return ExerciseThreeMonthStats(
        totalVolumeKg = workingSets.sumOf { row -> (row.weightKg ?: 0.0) * (row.reps ?: 0).coerceAtLeast(0) },
        totalReps = filtered.sumOf { (it.reps ?: 0).coerceAtLeast(0) },
        completedSets = filtered.size,
        sessionCount = filtered.map { it.sessionId }.toSet().size,
        bestWeightKg = workingSets.mapNotNull { it.weightKg }.maxOrNull(),
    )
}
