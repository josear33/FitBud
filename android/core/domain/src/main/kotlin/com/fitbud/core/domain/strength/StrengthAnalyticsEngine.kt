package com.fitbud.core.domain.strength

import kotlin.math.max

object StrengthAnalyticsEngine {
    const val KG_TO_LB_FACTOR = 2.2046226218
    private const val EPLEY_DIVISOR = 30.0
    private const val MAX_EPLEY_REPS = 30

    fun kgToLb(kg: Double): Double = kg * KG_TO_LB_FACTOR

    fun lbToKg(lb: Double): Double = lb / KG_TO_LB_FACTOR

    fun estimateOneRepMaxKg(
        weightKg: Double,
        reps: Int,
    ): Double? =
        when {
            !weightKg.isFinite() || weightKg <= 0.0 -> null
            reps == 1 -> weightKg
            reps in 2..MAX_EPLEY_REPS -> weightKg * (1.0 + reps / EPLEY_DIVISOR)
            else -> null
        }

    fun calculateSetVolumeKg(
        set: StrengthSetLog,
        trackingType: ExerciseTrackingType,
        bodyWeightKg: Double? = null,
    ): Double {
        if (!set.isCompleted || set.setType == StrengthSetType.WARMUP) {
            return 0.0
        }
        val reps = (set.reps ?: 0).coerceAtLeast(0)
        val weight = set.weightKg ?: 0.0
        val bw = bodyWeightKg ?: 0.0

        return when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> weight * reps
            ExerciseTrackingType.WEIGHTED_BODYWEIGHT -> (bw + weight) * reps
            ExerciseTrackingType.ASSISTED_BODYWEIGHT -> max(0.0, bw - weight) * reps
            ExerciseTrackingType.BODYWEIGHT_REPS -> bw * reps
            ExerciseTrackingType.DURATION, ExerciseTrackingType.WEIGHT_DURATION -> 0.0
        }
    }

    fun evaluateSetPersonalRecords(
        set: StrengthSetLog,
        trackingType: ExerciseTrackingType,
        historicalBest: ExerciseHistoricalBest?,
        bodyWeightKg: Double? = null,
    ): Set<PersonalRecordType> {
        if (!set.isCompleted || set.setType == StrengthSetType.WARMUP || historicalBest == null) {
            return emptySet()
        }

        return buildSet {
            if (isWeightPr(set.weightKg, historicalBest.maxWeightKg)) {
                add(PersonalRecordType.MAX_WEIGHT)
            }
            if (isEstimated1RmPr(set, trackingType, historicalBest.maxEstimated1RmKg)) {
                add(PersonalRecordType.MAX_ESTIMATED_1RM)
            }
            if (isVolumePr(set, trackingType, historicalBest.maxSetVolumeKg, bodyWeightKg)) {
                add(PersonalRecordType.MAX_SET_VOLUME)
            }
        }
    }

    fun calculateSessionVolumeKg(
        entries: List<StrengthExerciseEntry>,
        trackingTypes: Map<String, ExerciseTrackingType>,
        bodyWeightKg: Double? = null,
    ): Double =
        entries.sumOf { entry ->
            val trackingType = trackingTypes[entry.exerciseId] ?: ExerciseTrackingType.WEIGHT_REPS
            entry.sets.sumOf { set -> calculateSetVolumeKg(set, trackingType, bodyWeightKg) }
        }

    private fun isWeightPr(
        weightKg: Double?,
        previousBestKg: Double?,
    ): Boolean = weightKg != null && previousBestKg != null && weightKg > previousBestKg

    private fun isEstimated1RmPr(
        set: StrengthSetLog,
        trackingType: ExerciseTrackingType,
        previousBest1RmKg: Double?,
    ): Boolean {
        val weight = set.weightKg
        val reps = set.reps
        val canCompute = supports1Rm(trackingType) && previousBest1RmKg != null
        val estimated =
            if (canCompute && weight != null && reps != null) {
                estimateOneRepMaxKg(weight, reps)
            } else {
                null
            }
        return estimated != null && previousBest1RmKg != null && estimated > previousBest1RmKg
    }

    private fun isVolumePr(
        set: StrengthSetLog,
        trackingType: ExerciseTrackingType,
        previousBestVolumeKg: Double?,
        bodyWeightKg: Double?,
    ): Boolean {
        if (previousBestVolumeKg == null) {
            return false
        }
        val volume = calculateSetVolumeKg(set, trackingType, bodyWeightKg)
        return volume > 0.0 && volume > previousBestVolumeKg
    }

    private fun supports1Rm(trackingType: ExerciseTrackingType): Boolean =
        trackingType == ExerciseTrackingType.WEIGHT_REPS ||
            trackingType == ExerciseTrackingType.WEIGHTED_BODYWEIGHT
}
