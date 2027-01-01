package com.fitbud.feature.strengthworkout

import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StrengthStageHighlightsTest {
    private val skullCrusher =
        ExerciseDefinition(
            exerciseId = "ex_skull_crusher",
            name = "Press Francés (Mancuerna)",
            primaryMuscle = MuscleGroup.TRICEPS,
            secondaryMuscles = setOf(MuscleGroup.SHOULDERS),
            equipment = EquipmentType.DUMBBELL,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            isCustom = false,
            instructions = "Controla la flexión de codos.",
        )

    @Test
    fun `stage highlights preserve accumulated session fatigue and add subtle preview for active exercise`() {
        val fatigue =
            mapOf(
                MuscleGroup.CORE to 1.0f,
                MuscleGroup.CHEST to 0.62f,
            )

        val highlights = computeStageMuscleHighlights(fatigue, skullCrusher)

        assertEquals(0.16f, highlights[MuscleGroup.TRICEPS])
        assertEquals(0.09f, highlights[MuscleGroup.SHOULDERS])
        assertEquals(1.0f, highlights[MuscleGroup.CORE])
        assertEquals(0.62f, highlights[MuscleGroup.CHEST])
    }

    @Test
    fun `stage highlights keep full accumulated fatigue when no active exercise is selected`() {
        val highlights = computeStageMuscleHighlights(mapOf(MuscleGroup.LATS to 0.81f), null)
        assertEquals(0.81f, highlights[MuscleGroup.LATS])
    }

    @Test
    fun `live muscle intensities ramp monotonically across working sets and exclude warmup`() {
        val catalog = mapOf(skullCrusher.exerciseId to skullCrusher)

        fun buildEntry(completedWorking: Int): List<StrengthExerciseEntry> {
            val sets =
                listOf(
                    StrengthSetLog("w1", 0, StrengthSetType.WARMUP, 10.0, 12, isCompleted = true),
                ) +
                    (1..4).map { idx ->
                        StrengthSetLog(
                            setId = "s$idx",
                            orderIndex = idx,
                            setType = StrengthSetType.NORMAL,
                            weightKg = 20.0,
                            reps = 10,
                            isCompleted = idx <= completedWorking,
                        )
                    }
            return listOf(
                StrengthExerciseEntry(
                    entryId = "e1",
                    sessionId = SessionId("sess-1"),
                    exerciseId = skullCrusher.exerciseId,
                    orderIndex = 0,
                    restTimerSeconds = 90,
                    sets = sets,
                ),
            )
        }

        val zero = computeLiveMuscleIntensities(buildEntry(0), catalog)
        assertNull(zero[MuscleGroup.TRICEPS])

        val values =
            (1..4).map { count ->
                computeLiveMuscleIntensities(buildEntry(count), catalog)[MuscleGroup.TRICEPS] ?: 0f
            }
        assertTrue(values[0] < values[1] && values[1] < values[2] && values[2] < values[3])
        assertEquals(1.0f, values[3], 0.0001f)
    }

    @Test
    fun `onWearCalories tracks positive monotonic values and resets on cancel`() {
        val coordinator = StrengthSessionCoordinator()
        coordinator.startQuickExercise(SessionId("sess-cal"), "ex_skull_crusher")
        coordinator.onWearCalories(Double.NaN)
        coordinator.onWearCalories(-5.0)
        assertEquals(0.0, coordinator.uiState.value.liveCaloriesKcal)

        coordinator.onWearCalories(145.5)
        coordinator.onWearCalories(120.0)
        assertEquals(145.5, coordinator.uiState.value.liveCaloriesKcal)

        coordinator.cancelWorkout()
        assertEquals(0.0, coordinator.uiState.value.liveCaloriesKcal)
    }
}
