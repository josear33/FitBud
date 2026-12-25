package com.fitbud.core.domain.strength

import kotlin.math.round

enum class ExerciseNoteScope {
    EXERCISE_PINNED,
    ROUTINE_PINNED,
    SESSION_ONLY,
}

data class OverloadSuggestion(
    val suggestedWeightKg: Double?,
    val suggestedReps: Int?,
    val rationale: String,
)

data class OneTapOverloadResult(
    val weightKg: Double,
    val reps: Int,
    val shouldProgress: Boolean,
    val rationale: String,
)

object WarmupSetGenerator {
    private const val PCT_FIRST = 0.50
    private const val PCT_SECOND = 0.70
    private const val PCT_THIRD = 0.85
    private const val REPS_FIRST = 8
    private const val REPS_SECOND = 5
    private const val REPS_THIRD = 3
    private const val DEFAULT_STEP_KG = 2.5

    fun generate(
        workingWeightKg: Double,
        minStepKg: Double = DEFAULT_STEP_KG,
    ): List<TemplateSetSpec> {
        if (!workingWeightKg.isFinite() || workingWeightKg <= 0.0) {
            return emptyList()
        }
        val step = if (minStepKg.isFinite() && minStepKg > 0.0) minStepKg else DEFAULT_STEP_KG
        val stages =
            listOf(
                PCT_FIRST to REPS_FIRST,
                PCT_SECOND to REPS_SECOND,
                PCT_THIRD to REPS_THIRD,
            )
        return stages.mapIndexed { idx, (pct, reps) ->
            val roundedWeight = round((workingWeightKg * pct) / step) * step
            TemplateSetSpec(
                orderIndex = idx,
                setType = StrengthSetType.WARMUP,
                targetWeightKg = roundedWeight.coerceAtLeast(step),
                targetReps = reps,
            )
        }
    }
}

object ExerciseSwapEngine {
    private const val DEFAULT_LIMIT = 8
    private const val SCORE_SAME_EQUIPMENT = 4
    private const val SCORE_OVERLAPPING_SECONDARY = 2
    private const val SCORE_SAME_TRACKING = 1

    fun rankAlternatives(
        current: ExerciseDefinition,
        catalog: List<ExerciseDefinition>,
        limit: Int = DEFAULT_LIMIT,
    ): List<ExerciseDefinition> =
        catalog
            .asSequence()
            .filter { candidate ->
                candidate.exerciseId != current.exerciseId &&
                    candidate.primaryMuscle == current.primaryMuscle
            }
            .sortedWith(
                compareByDescending<ExerciseDefinition> { scoreCandidate(current, it) }
                    .thenBy { it.name },
            )
            .take(limit.coerceAtLeast(1))
            .toList()

    private fun scoreCandidate(
        current: ExerciseDefinition,
        candidate: ExerciseDefinition,
    ): Int {
        var score = 0
        if (candidate.equipment == current.equipment) score += SCORE_SAME_EQUIPMENT
        if (candidate.trackingType == current.trackingType) score += SCORE_SAME_TRACKING
        if (candidate.secondaryMuscles.any { it in current.secondaryMuscles }) {
            score += SCORE_OVERLAPPING_SECONDARY
        }
        return score
    }
}

object ProgressiveOverloadAdvisor {
    private const val MAX_RPE_FOR_PROGRESSION = 8.5
    private const val DEFAULT_WEIGHT_INCREMENT_KG = 2.5

    fun suggestNextTarget(
        targetRepRange: IntRange,
        lastWorkingWeightKg: Double?,
        lastCompletedReps: Int?,
        lastRpe: Double?,
        weightIncrementKg: Double = DEFAULT_WEIGHT_INCREMENT_KG,
    ): OverloadSuggestion? {
        if (lastWorkingWeightKg == null || lastCompletedReps == null) {
            return null
        }
        val canProgressWeight =
            lastCompletedReps >= targetRepRange.last &&
                (lastRpe == null || lastRpe <= MAX_RPE_FOR_PROGRESSION)
        return if (canProgressWeight) {
            OverloadSuggestion(
                suggestedWeightKg = lastWorkingWeightKg + weightIncrementKg,
                suggestedReps = targetRepRange.first,
                rationale = "Superaste ${targetRepRange.last} reps con margen: sube +$weightIncrementKg kg.",
            )
        } else {
            OverloadSuggestion(
                suggestedWeightKg = lastWorkingWeightKg,
                suggestedReps = lastCompletedReps,
                rationale = "Consolida peso actual antes de subir carga.",
            )
        }
    }

    fun computeOneTapOverload(
        targetRepRange: IntRange,
        lastWeightKg: Double,
        lastReps: Int,
        lastRpe: Double?,
        weightIncrementKg: Double = DEFAULT_WEIGHT_INCREMENT_KG,
    ): OneTapOverloadResult {
        val suggestion =
            suggestNextTarget(
                targetRepRange = targetRepRange,
                lastWorkingWeightKg = lastWeightKg,
                lastCompletedReps = lastReps,
                lastRpe = lastRpe,
                weightIncrementKg = weightIncrementKg,
            )
        val nextWeight = suggestion?.suggestedWeightKg ?: lastWeightKg
        val nextReps = suggestion?.suggestedReps ?: lastReps
        return OneTapOverloadResult(
            weightKg = nextWeight,
            reps = nextReps,
            shouldProgress = nextWeight > lastWeightKg,
            rationale = suggestion?.rationale.orEmpty(),
        )
    }
}
