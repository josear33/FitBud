package com.fitbud.core.domain.analytics

import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.StrengthSetType
import kotlin.math.roundToInt

enum class MuscleFatigueLevel {
    FRESH,
    RECOVERING,
    FATIGUED,
}

data class CompletedSetMuscleSample(
    val exerciseId: String,
    val setType: StrengthSetType,
    val isCompleted: Boolean,
    val completedAtUtcMillis: Long,
)

data class MuscleGroupVolumeStat(
    val muscle: MuscleGroup,
    val weightedSets: Double,
    val normalizedIntensity: Float,
    val fatigueLevel: MuscleFatigueLevel,
    val lastTrainedAtUtcMillis: Long?,
)

data class MuscleHeatmapSnapshot(
    val statsByMuscle: Map<MuscleGroup, MuscleGroupVolumeStat> = emptyMap(),
    val weightedSetsByMuscle: Map<MuscleGroup, Double> = emptyMap(),
    val normalizedIntensityByMuscle: Map<MuscleGroup, Float> = emptyMap(),
    val fatigueByMuscle: Map<MuscleGroup, MuscleFatigueLevel> = emptyMap(),
    val pushSets: Double = 0.0,
    val pullSets: Double = 0.0,
    val pushPullRatio: Double = 1.0,
    val imbalanceMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = weightedSetsByMuscle.values.all { it <= 0.0 }
}

/**
 * Pure JVM engine computing weighted muscle volume (`1.0` primary, `0.5` secondary,
 * excluding `WARMUP`), 24–48 h fatigue recovery levels, and push/pull balance.
 */
object MuscleHeatmapEngine {
    private const val PRIMARY_WEIGHT = 1.0
    private const val SECONDARY_WEIGHT = 0.5
    private const val MILLIS_PER_HOUR = 3_600_000L
    private const val FATIGUED_HOURS = 24L
    private const val RECOVERING_HOURS = 48L
    private const val IMBALANCE_HIGH_RATIO = 1.35
    private const val IMBALANCE_LOW_RATIO = 0.74
    private const val MIN_SETS_FOR_BALANCE = 2.0
    private const val PERCENT_SCALE = 100.0

    private val pushMuscles = setOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)
    private val pullMuscles =
        setOf(MuscleGroup.UPPER_BACK, MuscleGroup.LATS, MuscleGroup.BICEPS, MuscleGroup.FOREARMS)

    fun compute(
        samples: List<CompletedSetMuscleSample>,
        catalogById: Map<String, ExerciseDefinition>,
        nowUtcMillis: Long,
        minFullScaleSets: Double = 0.0,
    ): MuscleHeatmapSnapshot {
        val weighted = mutableMapOf<MuscleGroup, Double>()
        val lastTrained = mutableMapOf<MuscleGroup, Long>()

        samples
            .filter { it.isCompleted && it.setType != StrengthSetType.WARMUP }
            .forEach { sample ->
                val def = catalogById[sample.exerciseId] ?: return@forEach
                accumulateMuscle(weighted, lastTrained, def.primaryMuscle, PRIMARY_WEIGHT, sample.completedAtUtcMillis)
                def.secondaryMuscles
                    .filterNot { it == def.primaryMuscle }
                    .forEach { sec ->
                        accumulateMuscle(weighted, lastTrained, sec, SECONDARY_WEIGHT, sample.completedAtUtcMillis)
                    }
            }

        val maxVolume = weighted.values.maxOrNull()?.takeIf { it > 0.0 } ?: 0.0
        val scaleDenom = maxOf(maxVolume, minFullScaleSets).takeIf { it > 0.0 } ?: 1.0
        val normalized = weighted.mapValues { (_, v) -> (v / scaleDenom).toFloat().coerceIn(0f, 1f) }
        val fatigue =
            MuscleGroup.entries.associateWith { muscle ->
                fatigueLevelFor(lastTrained[muscle], nowUtcMillis)
            }
        val stats =
            weighted.keys.associateWith { muscle ->
                MuscleGroupVolumeStat(
                    muscle = muscle,
                    weightedSets = weighted[muscle] ?: 0.0,
                    normalizedIntensity = normalized[muscle] ?: 0f,
                    fatigueLevel = fatigue[muscle] ?: MuscleFatigueLevel.FRESH,
                    lastTrainedAtUtcMillis = lastTrained[muscle],
                )
            }
        val pushSets = pushMuscles.sumOf { weighted[it] ?: 0.0 }
        val pullSets = pullMuscles.sumOf { weighted[it] ?: 0.0 }
        val ratio = computePushPullRatio(pushSets, pullSets)
        return MuscleHeatmapSnapshot(
            statsByMuscle = stats,
            weightedSetsByMuscle = weighted.toMap(),
            normalizedIntensityByMuscle = normalized,
            fatigueByMuscle = fatigue,
            pushSets = roundOneDecimal(pushSets),
            pullSets = roundOneDecimal(pullSets),
            pushPullRatio = ratio,
            imbalanceMessage = buildImbalanceMessage(pushSets, pullSets, ratio),
        )
    }

    private fun accumulateMuscle(
        weighted: MutableMap<MuscleGroup, Double>,
        lastTrained: MutableMap<MuscleGroup, Long>,
        muscle: MuscleGroup,
        delta: Double,
        timestampMillis: Long,
    ) {
        weighted[muscle] = (weighted[muscle] ?: 0.0) + delta
        val prev = lastTrained[muscle]
        if (prev == null || timestampMillis > prev) {
            lastTrained[muscle] = timestampMillis
        }
    }

    private fun fatigueLevelFor(
        lastTimestampMillis: Long?,
        nowUtcMillis: Long,
    ): MuscleFatigueLevel {
        if (lastTimestampMillis == null || lastTimestampMillis <= 0L) return MuscleFatigueLevel.FRESH
        val ageHours = (nowUtcMillis - lastTimestampMillis).coerceAtLeast(0L) / MILLIS_PER_HOUR
        return when {
            ageHours <= FATIGUED_HOURS -> MuscleFatigueLevel.FATIGUED
            ageHours <= RECOVERING_HOURS -> MuscleFatigueLevel.RECOVERING
            else -> MuscleFatigueLevel.FRESH
        }
    }

    private fun computePushPullRatio(
        pushSets: Double,
        pullSets: Double,
    ): Double =
        when {
            pushSets <= 0.0 && pullSets <= 0.0 -> 1.0
            pullSets <= 0.0 -> IMBALANCE_HIGH_RATIO
            else -> (pushSets / pullSets * PERCENT_SCALE).roundToInt() / PERCENT_SCALE
        }

    private fun buildImbalanceMessage(
        pushSets: Double,
        pullSets: Double,
        ratio: Double,
    ): String? =
        when {
            pushSets + pullSets < MIN_SETS_FOR_BALANCE -> null
            ratio > IMBALANCE_HIGH_RATIO -> "Predomina empuje sobre tracción (${formatRatio(ratio)}:1)."
            ratio < IMBALANCE_LOW_RATIO -> "Predomina tracción sobre empuje (${formatRatio(ratio)}:1)."
            else -> "Balance empuje/tracción equilibrado (${formatRatio(ratio)}:1)."
        }

    private fun roundOneDecimal(value: Double): Double = (value * TEN).roundToInt() / TEN

    private fun formatRatio(ratio: Double): String = "${(ratio * TEN).roundToInt() / TEN}"

    private const val TEN = 10.0
}
