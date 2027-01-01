package com.fitbud.core.data.google

import androidx.health.connect.client.records.ExerciseSegment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HealthExerciseSegmentMapperTest {
    @Test
    fun `maps rowing and common bilingual strength exercises to standard segments`() {
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_ROWING_MACHINE,
            HealthExerciseSegmentMapper.mapSegmentType("Remo libre", isRowing = true),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS,
            HealthExerciseSegmentMapper.mapSegmentType("Press de Banca con Barra"),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN,
            HealthExerciseSegmentMapper.mapSegmentType("Jalón al pecho agarre cerrado"),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT,
            HealthExerciseSegmentMapper.mapSegmentType("Barbell Back Squat"),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_DEADLIFT,
            HealthExerciseSegmentMapper.mapSegmentType("Peso muerto rumano"),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
            HealthExerciseSegmentMapper.mapSegmentType("Press Francés (Mancuerna)"),
        )
        assertEquals(
            ExerciseSegment.EXERCISE_SEGMENT_TYPE_WEIGHTLIFTING,
            HealthExerciseSegmentMapper.mapSegmentType("Ejercicio personalizado"),
        )
    }
}
