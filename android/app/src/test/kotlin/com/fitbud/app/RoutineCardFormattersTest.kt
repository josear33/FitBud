package com.fitbud.app

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RoutineCardFormattersTest {
    @Test
    fun `countPlanCompletions matches active sessions by routineId or normalized title and ignores deleted`() {
        val plan =
            SavedWorkoutPlan(
                planId = "plan-lunes",
                name = "Lunes!",
                activities = emptyList(),
                createdAtUtcEpochMillis = 1L,
                updatedAtUtcEpochMillis = 1L,
            )
        val sessions =
            listOf(
                session(id = "s1", title = "Lunes!", routineId = "plan-lunes"),
                session(id = "s2", title = "  lunes! ", routineId = null),
                session(id = "s3", title = "Lunes!", routineId = "plan-lunes", deletedAt = 999L),
                session(id = "s4", title = "Miércoles!", routineId = "plan-miercoles"),
            )

        assertEquals(2, countPlanCompletions(plan, sessions))
        assertEquals("Nueva" to "Historial", formatPlanCompletionsCell(0))
        assertEquals("1 vez" to "Realizada", formatPlanCompletionsCell(1))
        assertEquals("2 veces" to "Realizada", formatPlanCompletionsCell(2))
    }

    @Test
    fun `resolveActivityDisplayName prefers catalog name and cleans raw internal exercise ids`() {
        val catalog = mapOf("ex_ab_wheel_rollout" to "Ab Wheel Rollout")
        val known =
            WorkoutPlanActivity.StrengthActivity(
                activityId = "a1",
                orderIndex = 0,
                exerciseId = "ex_ab_wheel_rollout",
                sets = emptyList(),
            )
        val rawHevy =
            WorkoutPlanActivity.StrengthActivity(
                activityId = "a2",
                orderIndex = 1,
                exerciseId = "hevy-ex-jalon_al_pecho",
                sets = emptyList(),
            )
        val rowing =
            WorkoutPlanActivity.RowingCourseActivity(
                activityId = "a3",
                orderIndex = 2,
                courseId = "c1",
            )

        assertEquals("Ab Wheel Rollout", resolveActivityDisplayName(known, catalog))
        assertEquals("Jalon Al Pecho", resolveActivityDisplayName(rawHevy, catalog))
        assertEquals("Remo", resolveActivityDisplayName(rowing, catalog))
    }

    private fun session(
        id: String,
        title: String,
        routineId: String?,
        deletedAt: Long? = null,
    ): WorkoutSessionEntity =
        WorkoutSessionEntity(
            sessionId = id,
            modality = WorkoutModality.STRENGTH.name,
            title = title,
            routineId = routineId,
            startedAtUtcMillis = 1000L,
            updatedAtUtcMillis = 1000L,
            deletedAtUtcMillis = deletedAt,
        )
}
