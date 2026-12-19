package com.fitbud.feature.strengthworkout

import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseHistoricalBest
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PersonalRecordType
import com.fitbud.core.domain.strength.RestTimerKind
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.RoutineExerciseTemplate
import com.fitbud.core.domain.strength.StrengthRoutine
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.domain.strength.TemplateSetSpec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StrengthWorkoutTest {
    @Test
    fun `ca01 catalog filter and custom exercise creation make new exercise searchable`() {
        val coordinator = StrengthSessionCoordinator()

        coordinator.filterCatalog(
            query = "Leg Extension",
            muscle = MuscleGroup.QUADRICEPS,
            equipment = EquipmentType.MACHINE,
        )
        assertTrue(coordinator.uiState.value.filteredCatalog.any { it.exerciseId == "ex_leg_extension" })

        coordinator.createCustomExercise(
            ExerciseDefinition(
                exerciseId = "custom_unilateral_press",
                name = "Single-Leg Machine Press",
                primaryMuscle = MuscleGroup.QUADRICEPS,
                secondaryMuscles = setOf(MuscleGroup.GLUTES),
                equipment = EquipmentType.MACHINE,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            ),
        )
        coordinator.filterCatalog(
            query = "Single-Leg",
            muscle = MuscleGroup.QUADRICEPS,
            equipment = EquipmentType.MACHINE,
        )

        val matches = coordinator.uiState.value.filteredCatalog
        val created = matches.firstOrNull { it.exerciseId == "custom_unilateral_press" }
        assertTrue(created != null)
        assertTrue(created?.isCustom == true)
    }

    @Test
    fun `ca02 warmup excluded from volume normal set earns prs starts timer and uncheck clears`() {
        val (coordinator, entryId) = startBenchWithPreviousBest()
        val warmupSetId = coordinator.uiState.value.entries.first().sets.first().setId
        coordinator.updateSetValues(entryId, warmupSetId, weightKg = 60.0, reps = 10, setType = StrengthSetType.WARMUP)
        coordinator.toggleSetCompleted(entryId, warmupSetId, completedAtUtcMillis = 1_000L)
        assertEquals(0.0, coordinator.uiState.value.totalVolumeKg)
        assertTrue(coordinator.uiState.value.entries.first().sets.first().achievedPrTypes.isEmpty())

        val workingSetId = coordinator.addSet(entryId, StrengthSetType.NORMAL)
        coordinator.updateSetValues(entryId = entryId, setId = workingSetId, weightKg = 95.0, reps = 5)
        coordinator.toggleSetCompleted(entryId, workingSetId, completedAtUtcMillis = 2_000L)

        val workingSet = coordinator.uiState.value.entries.first().sets.last()
        assertEquals(475.0, coordinator.uiState.value.totalVolumeKg)
        assertEquals(
            setOf(
                PersonalRecordType.MAX_WEIGHT,
                PersonalRecordType.MAX_ESTIMATED_1RM,
                PersonalRecordType.MAX_SET_VOLUME,
            ),
            workingSet.achievedPrTypes,
        )
        assertEquals(
            RestTimerState.Running("ex_barbell_bench_press", totalSeconds = 90, remainingSeconds = 90),
            coordinator.uiState.value.restTimerState,
        )

        coordinator.toggleSetCompleted(entryId, workingSetId, completedAtUtcMillis = 3_000L)
        val uncheckedSet = coordinator.uiState.value.entries.first().sets.last()
        assertEquals(0.0, coordinator.uiState.value.totalVolumeKg)
        assertFalse(uncheckedSet.isCompleted)
        assertTrue(uncheckedSet.achievedPrTypes.isEmpty())
    }

    private fun startBenchWithPreviousBest(): Pair<StrengthSessionCoordinator, String> {
        val coordinator = StrengthSessionCoordinator()
        coordinator.startSession(
            sessionId = SessionId("strength-1"),
            historicalBestByExerciseId =
                mapOf(
                    "ex_barbell_bench_press" to
                        ExerciseHistoricalBest(
                            maxWeightKg = 90.0,
                            maxEstimated1RmKg = 105.0,
                            maxSetVolumeKg = 450.0,
                        ),
                ),
        )
        val entryId = coordinator.addExercise("ex_barbell_bench_press", restTimerSeconds = 90)
        return coordinator to entryId
    }

    @Test
    fun `ca03 adding extra completed set triggers routine update prompt on finish`() {
        val routine =
            StrengthRoutine(
                routineId = "torso-a",
                name = "Upper A",
                exercises =
                    listOf(
                        RoutineExerciseTemplate(
                            templateItemId = "t-1",
                            exerciseId = "ex_db_hammer_curl",
                            orderIndex = 0,
                            defaultRestSeconds = 60,
                            targetSets =
                                listOf(
                                    TemplateSetSpec(
                                        orderIndex = 0,
                                        setType = StrengthSetType.NORMAL,
                                        targetWeightKg = 14.0,
                                        targetReps = 10,
                                    ),
                                ),
                        ),
                    ),
                createdAtUtcEpochMillis = 100L,
                updatedAtUtcEpochMillis = 100L,
            )

        val coordinator = StrengthSessionCoordinator()
        coordinator.startSession(SessionId("strength-2"), routine = routine)
        val entry = coordinator.uiState.value.entries.first()
        coordinator.toggleSetCompleted(entry.entryId, entry.sets.first().setId, completedAtUtcMillis = 500L)

        val extraSetId = coordinator.addSet(entry.entryId, StrengthSetType.NORMAL)
        coordinator.updateSetValues(entry.entryId, extraSetId, weightKg = 14.0, reps = 10)
        coordinator.toggleSetCompleted(entry.entryId, extraSetId, completedAtUtcMillis = 600L)

        coordinator.finishWorkout()

        assertTrue(coordinator.uiState.value.sessionFinished)
        assertTrue(coordinator.uiState.value.pendingRoutineUpdatePrompt)
    }

    @Test
    fun `wave1 warmup generator swap exercise and rpe update work cleanly in session`() {
        val (coordinator, entryId) = startBenchWithPreviousBest()
        coordinator.addWarmupSets(entryId, workingWeightKg = 100.0)
        val afterWarmup = coordinator.uiState.value.entries.first()
        assertEquals(4, afterWarmup.sets.size)
        assertEquals(
            listOf(StrengthSetType.WARMUP, StrengthSetType.WARMUP, StrengthSetType.WARMUP, StrengthSetType.NORMAL),
            afterWarmup.sets.map { it.setType },
        )
        assertEquals(listOf(50.0, 70.0, 85.0), afterWarmup.sets.take(3).map { it.weightKg })

        val workingId = afterWarmup.sets.last().setId
        coordinator.updateSetRpe(entryId, workingId, rpe = 8.0)
        assertEquals(8.0, coordinator.uiState.value.entries.first().sets.last().rpe)

        coordinator.swapExercise(entryId, "ex_db_hammer_curl")
        coordinator.updateEntryNote(entryId, "Mancuernas bloqueadas hoy")
        val updated = coordinator.uiState.value.entries.first()
        assertEquals("ex_db_hammer_curl", updated.exerciseId)
        assertEquals("Mancuernas bloqueadas hoy", updated.notes)
    }

    @Test
    fun `completing last set of an exercise triggers between exercises rest timer`() {
        val coordinator = StrengthSessionCoordinator()
        coordinator.startSession(SessionId("strength-rest-kinds"))
        val firstEntryId =
            coordinator.addExercise(
                exerciseId = "ex_barbell_bench_press",
                restTimerSeconds = 60,
                restAfterExerciseSeconds = 120,
            )
        val firstExtraSetId = coordinator.addSet(firstEntryId, StrengthSetType.NORMAL)
        coordinator.addExercise(exerciseId = "ex_db_hammer_curl", restTimerSeconds = 45)

        val firstEntry = coordinator.uiState.value.entries.first()
        coordinator.toggleSetCompleted(firstEntryId, firstEntry.sets.first().setId, completedAtUtcMillis = 1_000L)
        assertEquals(
            RestTimerState.Running("ex_barbell_bench_press", 60, 60, RestTimerKind.BETWEEN_SETS),
            coordinator.uiState.value.restTimerState,
        )

        coordinator.toggleSetCompleted(firstEntryId, firstExtraSetId, completedAtUtcMillis = 2_000L)
        assertEquals(
            RestTimerState.Running("ex_barbell_bench_press", 120, 120, RestTimerKind.BETWEEN_EXERCISES),
            coordinator.uiState.value.restTimerState,
        )
    }
}
