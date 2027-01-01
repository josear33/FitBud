package com.fitbud.app

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Counts how many active (non-deleted) workout sessions match the given saved routine plan
 * by `routineId` or normalized case-insensitive title.
 */
internal fun countPlanCompletions(
    plan: SavedWorkoutPlan,
    sessions: List<WorkoutSessionEntity>,
): Int {
    val normalizedName = plan.name.trim().lowercase(Locale.ROOT)
    return sessions.count { session ->
        session.deletedAtUtcMillis == null &&
            (
                session.routineId == plan.planId ||
                    (normalizedName.isNotEmpty() && session.title.trim().lowercase(Locale.ROOT) == normalizedName)
            )
    }
}

/**
 * Formats the completion counter metric cell shown on routine cards (`ENTRENAR`).
 */
internal fun formatPlanCompletionsCell(count: Int): Pair<String, String> =
    when {
        count <= 0 -> "Nueva" to "Historial"
        count == 1 -> "1 vez" to "Realizada"
        else -> "$count veces" to "Realizada"
    }

/**
 * Resolves a clean human-readable name for a workout plan activity, avoiding raw internal
 * identifiers (`ex_...`, `hevy-ex-...`) in user-facing UI cards.
 */
internal fun resolveActivityDisplayName(
    activity: WorkoutPlanActivity,
    exerciseNamesById: Map<String, String>,
): String =
    when (activity) {
        is WorkoutPlanActivity.StrengthActivity ->
            exerciseNamesById[activity.exerciseId] ?: cleanRawExerciseId(activity.exerciseId)
        is WorkoutPlanActivity.RowingCourseActivity -> "Remo"
        is WorkoutPlanActivity.HiitIntervalActivity -> "Intervalos HIIT"
    }

internal fun cleanRawExerciseId(rawId: String): String {
    val stripped =
        rawId
            .trim()
            .removePrefix("hevy-ex-")
            .removePrefix("hevy_ex_")
            .removePrefix("ex_")
            .removePrefix("ex-")
            .removePrefix("ex ")
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
    if (stripped.isEmpty()) return "Ejercicio"
    return stripped
        .split(Regex("\\s+"))
        .joinToString(" ") { word ->
            word.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        }
}

private const val DEFAULT_COURSE_METERS = 1000.0
private const val SECONDS_PER_MINUTE = 60.0
private const val MIN_DISTANCE_METERS = 500
private const val METERS_PER_KM = 1000

internal fun formatCourseTargetLabel(course: MachineCourse?): String {
    val target = course?.totalTargetValue ?: DEFAULT_COURSE_METERS
    return if (course?.progressionType == CourseProgressionType.TIME_BASED) {
        "${(target / SECONDS_PER_MINUTE).roundToInt()} MIN"
    } else {
        val meters = target.roundToInt().coerceAtLeast(MIN_DISTANCE_METERS)
        if (meters >= METERS_PER_KM && meters % METERS_PER_KM == 0) {
            "${meters / METERS_PER_KM} KM"
        } else {
            "$meters M"
        }
    }
}

internal fun courseBiomeLabelEs(course: MachineCourse?): String =
    when ((course?.mediaSource as? SceneryMediaSource.Procedural2D)?.theme) {
        SceneryTheme.NORDIC_FJORD -> "FIORDO"
        SceneryTheme.CITY_RIVER -> "URBANO"
        SceneryTheme.SUNSET_BAY -> "CAÑÓN"
        SceneryTheme.ALPINE_LAKE, null -> "LAGO ALPINO"
    }

internal fun courseDifficultyLabelEs(difficulty: CourseDifficulty?): String =
    when (difficulty) {
        CourseDifficulty.BEGINNER -> "Iniciación"
        CourseDifficulty.INTERMEDIATE -> "Intermedio"
        CourseDifficulty.ADVANCED -> "Avanzado"
        null -> "Fluido"
    }
