package com.fitbud.core.domain.analytics

import kotlin.math.abs
import kotlin.math.roundToInt

enum class ReadinessLevel {
    OPTIMAL,
    MODERATE,
    LOW,
}

data class ReadinessInputs(
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val restingHeartRateBpm: Int? = null,
    val baselineRestingHrBpm: Int? = null,
    val hrvRmssdMillis: Double? = null,
    val sleepDurationMinutes: Int? = null,
)

data class ReadinessSnapshot(
    val score: Int,
    val recoveryLevel: ReadinessLevel,
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val acwr: Double,
    val hasHealthConnectInputs: Boolean,
    val summaryText: String,
)

/**
 * Pure JVM deterministic readiness (`0..100`) and Acute:Chronic Workload Ratio (`7 d / 28 d`) engine.
 * Works both with Health Connect vitals and purely local workout history without `NaN` values.
 */
object ReadinessEngine {
    private const val MIN_SCORE = 0
    private const val MAX_SCORE = 100
    private const val BASE_OPTIMAL_SCORE = 86.0
    private const val MIN_ACWR_SWEET_SPOT = 0.80
    private const val MAX_ACWR_SWEET_SPOT = 1.30
    private const val ACWR_SPIKE_PENALTY = 45.0
    private const val ACWR_UNDERLOAD_PENALTY = 12.0
    private const val ACWR_HIGH_THRESHOLD = 1.50
    private const val OPTIMAL_SCORE_THRESHOLD = 75
    private const val MODERATE_SCORE_THRESHOLD = 50
    private const val OPTIMAL_SLEEP_MINUTES = 450
    private const val LOW_SLEEP_MINUTES = 360
    private const val SLEEP_BONUS = 6.0
    private const val SLEEP_PENALTY = 14.0
    private const val HIGH_HRV_MS = 55.0
    private const val LOW_HRV_MS = 28.0
    private const val HRV_BONUS = 6.0
    private const val HRV_PENALTY = 12.0
    private const val RHR_ELEVATED_DELTA = 5
    private const val RHR_PENALTY = 10.0
    private const val MILLIS_PER_MINUTE = 60_000.0
    private const val VOLUME_LOAD_DIVISOR = 250.0
    private const val KCAL_LOAD_DIVISOR = 20.0
    private const val ACWR_ROUND_SCALE = 100.0
    private const val WEEKS_IN_CHRONIC_WINDOW = 4.0

    fun computeSessionLoad(
        activeDurationMillis: Long,
        totalVolumeKg: Double,
        totalEnergyKcal: Double,
    ): Double {
        val durationLoad = (activeDurationMillis / MILLIS_PER_MINUTE).coerceAtLeast(0.0)
        val volumeLoad = (totalVolumeKg / VOLUME_LOAD_DIVISOR).coerceAtLeast(0.0)
        val energyLoad = (totalEnergyKcal / KCAL_LOAD_DIVISOR).coerceAtLeast(0.0)
        val raw = durationLoad + volumeLoad + energyLoad
        return if (raw.isFinite()) raw else 0.0
    }

    fun calculate(inputs: ReadinessInputs): ReadinessSnapshot {
        val safeAcute = sanitizeLoad(inputs.acuteLoad7d)
        val safeChronic = sanitizeLoad(inputs.chronicLoad28d)
        val acwr = computeAcwr(safeAcute, safeChronic)
        val hasHc =
            inputs.restingHeartRateBpm != null ||
                inputs.hrvRmssdMillis != null ||
                inputs.sleepDurationMinutes != null

        var score = BASE_OPTIMAL_SCORE + acwrAdjustment(acwr)
        score += sleepAdjustment(inputs.sleepDurationMinutes)
        score += hrvAdjustment(inputs.hrvRmssdMillis)
        score += rhrAdjustment(inputs.restingHeartRateBpm, inputs.baselineRestingHrBpm)

        val clamped =
            score
                .takeIf { it.isFinite() }
                ?.roundToInt()
                ?.coerceIn(MIN_SCORE, MAX_SCORE)
                ?: OPTIMAL_SCORE_THRESHOLD
        val level =
            when {
                clamped >= OPTIMAL_SCORE_THRESHOLD -> ReadinessLevel.OPTIMAL
                clamped >= MODERATE_SCORE_THRESHOLD -> ReadinessLevel.MODERATE
                else -> ReadinessLevel.LOW
            }
        return ReadinessSnapshot(
            score = clamped,
            recoveryLevel = level,
            acuteLoad7d = safeAcute,
            chronicLoad28d = safeChronic,
            acwr = acwr,
            hasHealthConnectInputs = hasHc,
            summaryText = buildSummary(level, acwr, hasHc),
        )
    }

    /**
     * Convenience helper converting raw 28-day total load into weekly chronic baseline automatically.
     */
    fun weeklyChronicAverage(totalLoad28d: Double): Double =
        (sanitizeLoad(totalLoad28d) / WEEKS_IN_CHRONIC_WINDOW).coerceAtLeast(0.0)

    private fun computeAcwr(
        acute: Double,
        chronic: Double,
    ): Double {
        val raw =
            when {
                chronic > 0.0 -> acute / chronic
                acute > 0.0 -> 1.0
                else -> 0.0
            }
        return if (raw.isFinite()) (raw * ACWR_ROUND_SCALE).roundToInt() / ACWR_ROUND_SCALE else 1.0
    }

    private fun acwrAdjustment(acwr: Double): Double =
        when {
            acwr == 0.0 -> 0.0
            acwr in MIN_ACWR_SWEET_SPOT..MAX_ACWR_SWEET_SPOT -> 0.0
            acwr > MAX_ACWR_SWEET_SPOT -> -((acwr - MAX_ACWR_SWEET_SPOT) * ACWR_SPIKE_PENALTY)
            else -> -((MIN_ACWR_SWEET_SPOT - acwr) * ACWR_UNDERLOAD_PENALTY)
        }

    private fun sleepAdjustment(sleepMinutes: Int?): Double =
        when {
            sleepMinutes == null -> 0.0
            sleepMinutes >= OPTIMAL_SLEEP_MINUTES -> SLEEP_BONUS
            sleepMinutes < LOW_SLEEP_MINUTES -> -SLEEP_PENALTY
            else -> 0.0
        }

    private fun hrvAdjustment(hrvMs: Double?): Double =
        when {
            hrvMs == null || !hrvMs.isFinite() -> 0.0
            hrvMs >= HIGH_HRV_MS -> HRV_BONUS
            hrvMs < LOW_HRV_MS -> -HRV_PENALTY
            else -> 0.0
        }

    private fun rhrAdjustment(
        restingHr: Int?,
        baselineHr: Int?,
    ): Double {
        if (restingHr == null || baselineHr == null) return 0.0
        val delta = restingHr - baselineHr
        return if (delta >= RHR_ELEVATED_DELTA) -RHR_PENALTY else abs(0.0)
    }

    private fun buildSummary(
        level: ReadinessLevel,
        acwr: Double,
        hasHc: Boolean,
    ): String {
        val sourceNote = if (hasHc) "Biometría + carga" else "Carga local 7d/28d"
        return when (level) {
            ReadinessLevel.OPTIMAL -> "Preparado para empujar hoy · $sourceNote"
            ReadinessLevel.MODERATE -> "Carga moderada: ritmo controlado · $sourceNote"
            ReadinessLevel.LOW ->
                if (acwr >= ACWR_HIGH_THRESHOLD) {
                    "Pico de carga detectado: prioriza recuperación"
                } else {
                    "Recuperación baja: entreno suave recomendado"
                }
        }
    }

    private fun sanitizeLoad(value: Double): Double = if (value.isFinite() && value > 0.0) value else 0.0
}
