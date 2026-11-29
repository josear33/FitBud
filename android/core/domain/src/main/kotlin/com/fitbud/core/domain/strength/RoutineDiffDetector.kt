package com.fitbud.core.domain.strength

object RoutineDiffDetector {
    private const val WEIGHT_EPSILON = 1e-6

    fun detectDiff(
        routine: StrengthRoutine,
        completedEntries: List<StrengthExerciseEntry>,
    ): RoutineDiffResult {
        val sortedTemplate = routine.exercises.sortedBy { it.orderIndex }
        val sortedEntries = completedEntries.sortedBy { it.orderIndex }

        if (sortedTemplate.size != sortedEntries.size) {
            return RoutineDiffResult(hasStructuralChanges = true, hasValueChanges = false)
        }

        var structuralChanged = false
        var valueChanged = false

        for (i in sortedTemplate.indices) {
            val templateEx = sortedTemplate[i]
            val entryEx = sortedEntries[i]
            val completedSets = entryEx.sets.filter { it.isCompleted }.sortedBy { it.orderIndex }

            if (templateEx.exerciseId != entryEx.exerciseId ||
                templateEx.supersetGroupId != entryEx.supersetGroupId ||
                templateEx.targetSets.size != completedSets.size
            ) {
                structuralChanged = true
            } else if (hasSetDifferences(templateEx.targetSets, completedSets)) {
                valueChanged = true
            }
        }

        return RoutineDiffResult(
            hasStructuralChanges = structuralChanged,
            hasValueChanges = valueChanged,
        )
    }

    private fun hasSetDifferences(
        templateSets: List<TemplateSetSpec>,
        completedSets: List<StrengthSetLog>,
    ): Boolean {
        val sortedSpecs = templateSets.sortedBy { it.orderIndex }
        return sortedSpecs.indices.any { idx ->
            val spec = sortedSpecs[idx]
            val actual = completedSets[idx]
            spec.setType != actual.setType ||
                !weightsEqual(spec.targetWeightKg, actual.weightKg) ||
                spec.targetReps != actual.reps ||
                spec.targetDurationSeconds != actual.durationSeconds
        }
    }

    private fun weightsEqual(
        expected: Double?,
        actual: Double?,
    ): Boolean =
        when {
            expected == null && actual == null -> true
            expected == null || actual == null -> false
            else -> kotlin.math.abs(expected - actual) <= WEIGHT_EPSILON
        }
}
