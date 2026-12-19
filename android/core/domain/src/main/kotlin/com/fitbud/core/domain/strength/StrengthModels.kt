package com.fitbud.core.domain.strength

import com.fitbud.core.domain.model.SessionId

enum class MuscleGroup {
    CHEST,
    UPPER_BACK,
    LATS,
    LOWER_BACK,
    SHOULDERS,
    BICEPS,
    TRICEPS,
    FOREARMS,
    QUADRICEPS,
    HAMSTRINGS,
    GLUTES,
    CALVES,
    ADDUCTORS,
    ABDUCTORS,
    CORE,
    FULL_BODY,
    CARDIO,
}

enum class EquipmentType {
    BARBELL,
    DUMBBELL,
    MACHINE,
    CABLE,
    BODYWEIGHT,
    KETTLEBELL,
    RESISTANCE_BAND,
    SMITH_MACHINE,
    EZ_BAR,
    PLATE,
    BENCH,
    OTHER,
}

enum class ExerciseTrackingType {
    WEIGHT_REPS,
    BODYWEIGHT_REPS,
    WEIGHTED_BODYWEIGHT,
    ASSISTED_BODYWEIGHT,
    DURATION,
    WEIGHT_DURATION,
}

data class ExerciseDefinition(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: Set<MuscleGroup>,
    val equipment: EquipmentType,
    val trackingType: ExerciseTrackingType,
    val isCustom: Boolean,
    val instructions: String? = null,
)

data class RoutineFolder(
    val folderId: String,
    val name: String,
    val sortOrder: Int,
)

enum class StrengthSetType {
    WARMUP,
    NORMAL,
    DROP_SET,
    FAILURE,
}

enum class PersonalRecordType {
    MAX_WEIGHT,
    MAX_ESTIMATED_1RM,
    MAX_SET_VOLUME,
}

data class TemplateSetSpec(
    val orderIndex: Int,
    val setType: StrengthSetType,
    val targetWeightKg: Double? = null,
    val targetReps: Int? = null,
    val targetRepRange: IntRange? = null,
    val targetDurationSeconds: Int? = null,
)

data class RoutineExerciseTemplate(
    val templateItemId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val defaultRestSeconds: Int? = null,
    val targetSets: List<TemplateSetSpec>,
    val notes: String? = null,
)

data class StrengthRoutine(
    val routineId: String,
    val folderId: String? = null,
    val name: String,
    val notes: String? = null,
    val exercises: List<RoutineExerciseTemplate>,
    val createdAtUtcEpochMillis: Long,
    val updatedAtUtcEpochMillis: Long,
)

data class StrengthSetLog(
    val setId: String,
    val orderIndex: Int,
    val setType: StrengthSetType,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val rpe: Double? = null,
    val isCompleted: Boolean = false,
    val completedAtUtcEpochMillis: Long? = null,
    val achievedPrTypes: Set<PersonalRecordType> = emptySet(),
) {
    init {
        require(weightKg == null || (weightKg.isFinite() && weightKg >= 0.0)) {
            "weightKg must be >= 0.0."
        }
        require(reps == null || reps >= 0) { "reps must be >= 0." }
        require(durationSeconds == null || durationSeconds >= 0) { "durationSeconds must be >= 0." }
        if (rpe != null) {
            require(rpe in MIN_RPE..MAX_RPE && (rpe * RPE_STEP_MULTIPLIER) % 1.0 == 0.0) {
                "rpe must be in [6.0, 10.0] in 0.5 increments."
            }
        }
    }

    companion object {
        private const val MIN_RPE = 6.0
        private const val MAX_RPE = 10.0
        private const val RPE_STEP_MULTIPLIER = 2.0
    }
}

data class StrengthExerciseEntry(
    val entryId: String,
    val sessionId: SessionId,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val restTimerSeconds: Int? = null,
    val notes: String? = null,
    val sets: List<StrengthSetLog>,
)

data class ExerciseHistoricalBest(
    val maxWeightKg: Double? = null,
    val maxEstimated1RmKg: Double? = null,
    val maxSetVolumeKg: Double? = null,
)

data class RoutineDiffResult(
    val hasStructuralChanges: Boolean,
    val hasValueChanges: Boolean,
) {
    val shouldPromptUpdate: Boolean
        get() = hasStructuralChanges || hasValueChanges
}

enum class RestTimerKind {
    BETWEEN_SETS,
    BETWEEN_EXERCISES,
}

sealed interface RestTimerState {
    data object Idle : RestTimerState

    data class Running(
        val exerciseId: String,
        val totalSeconds: Int,
        val remainingSeconds: Int,
        val restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS,
    ) : RestTimerState

    data class Finished(
        val exerciseId: String,
        val restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS,
    ) : RestTimerState
}
