package com.fitbud.core.data.google

import androidx.health.connect.client.records.ExerciseSegment
import java.util.Locale

/**
 * Pure mapper from FitBud exercise names to standard Health Connect `ExerciseSegment` types (`CHG-0039`).
 */
object HealthExerciseSegmentMapper {
    private val segmentRules: List<Pair<String, Int>> =
        listOf(
            "jalón al pecho" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN,
            "jalon al pecho" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN,
            "lat pull" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN,
            "press de banca" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS,
            "bench press" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS,
            "press militar" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_BARBELL_SHOULDER_PRESS,
            "press de hombros" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS,
            "shoulder press" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS,
            "overhead press" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_BARBELL_SHOULDER_PRESS,
            "peso muerto" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DEADLIFT,
            "deadlift" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DEADLIFT,
            "sentadilla" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT,
            "squat" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT,
            "dominada" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_PULL_UP,
            "pull up" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_PULL_UP,
            "pull-up" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_PULL_UP,
            "remo" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DUMBBELL_ROW,
            "row" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DUMBBELL_ROW,
            "curl de piernas" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_CURL,
            "leg curl" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_CURL,
            "extensión de pierna" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION,
            "extension de pierna" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION,
            "leg extension" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION,
            "prensa" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_PRESS,
            "leg press" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_PRESS,
            "hip thrust" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_HIP_THRUST,
            "zancada" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LUNGE,
            "lunge" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_LUNGE,
            "plancha" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_PLANK,
            "plank" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_PLANK,
            "crunch" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_CRUNCH,
            "abdominal" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_CRUNCH,
            "tríceps" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
            "triceps" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
            "francés" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
            "frances" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
            "curl" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_ARM_CURL,
            "kettlebell swing" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_KETTLEBELL_SWING,
            "burpee" to ExerciseSegment.EXERCISE_SEGMENT_TYPE_BURPEE,
        )

    fun mapSegmentType(
        exerciseName: String,
        isRowing: Boolean = false,
    ): Int {
        if (isRowing) return ExerciseSegment.EXERCISE_SEGMENT_TYPE_ROWING_MACHINE
        val norm = exerciseName.trim().lowercase(Locale.ROOT)
        return segmentRules.firstOrNull { (token, _) -> norm.contains(token) }?.second
            ?: ExerciseSegment.EXERCISE_SEGMENT_TYPE_WEIGHTLIFTING
    }
}
