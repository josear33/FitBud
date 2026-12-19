package com.fitbud.core.domain.programs

import com.fitbud.core.domain.hiit.HiitIntervalPlan
import com.fitbud.core.domain.strength.StrengthSetType

data class PlannedStrengthSet(
    val setId: String,
    val orderIndex: Int,
    val setType: StrengthSetType = StrengthSetType.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = QuickStrengthDefaults.DEFAULT_REPS,
)

sealed interface WorkoutPlanActivity {
    val activityId: String
    val orderIndex: Int

    data class StrengthActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val exerciseId: String,
        val restBetweenSetsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
        val restBetweenRepsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_REPS_SECONDS,
        val restAfterExerciseSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_AFTER_EXERCISE_SECONDS,
        val sets: List<PlannedStrengthSet>,
    ) : WorkoutPlanActivity

    data class RowingCourseActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val courseId: String,
    ) : WorkoutPlanActivity

    data class HiitIntervalActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val hiitPlan: HiitIntervalPlan,
    ) : WorkoutPlanActivity
}

data class SavedWorkoutPlan(
    val planId: String,
    val name: String,
    val activities: List<WorkoutPlanActivity>,
    val createdAtUtcEpochMillis: Long,
    val updatedAtUtcEpochMillis: Long,
)

object QuickStrengthDefaults {
    const val DEFAULT_SETS = 4
    const val DEFAULT_REPS = 12
    const val DEFAULT_REST_BETWEEN_SETS_SECONDS = 90
    const val DEFAULT_REST_BETWEEN_REPS_SECONDS = 0
    const val DEFAULT_REST_AFTER_EXERCISE_SECONDS = 120

    fun defaultSets(idPrefix: String): List<PlannedStrengthSet> =
        (0 until DEFAULT_SETS).map { index ->
            PlannedStrengthSet(
                setId = "$idPrefix-set-$index",
                orderIndex = index,
                setType = StrengthSetType.NORMAL,
                weightKg = null,
                reps = DEFAULT_REPS,
            )
        }
}
