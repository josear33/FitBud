package com.fitbud.core.domain.analytics

import kotlin.math.round

enum class ChallengeStatus {
    IN_PROGRESS,
    COMPLETED,
}

enum class ChallengeMetricKind {
    MONTHLY_ROW_METERS,
    MONTHLY_STRENGTH_TONNAGE_KG,
    MONTHLY_HYBRID_SESSIONS,
}

data class SeasonChallengeDefinition(
    val challengeId: String,
    val title: String,
    val subtitle: String,
    val metricKind: ChallengeMetricKind,
    val targetValue: Double,
    val unitLabel: String,
)

data class SeasonChallengeProgress(
    val definition: SeasonChallengeDefinition,
    val currentValue: Double,
    val progressRatio: Double,
    val status: ChallengeStatus,
)

/**
 * Pure JVM offline monthly challenges evaluator (`CHG-0027` / `TASK-0010`).
 * Requires no backend connection and computes clamped `0.0..1.0` completion progress.
 */
object SeasonChallengeEngine {
    private const val TARGET_ROW_METERS = 50_000.0
    private const val TARGET_STRENGTH_KG = 100_000.0
    private const val TARGET_HYBRID_SESSIONS = 12.0
    private const val RATIO_ROUND_SCALE = 1000.0

    val defaultMonthlyChallenges: List<SeasonChallengeDefinition> =
        listOf(
            SeasonChallengeDefinition(
                challengeId = "challenge_row_50k",
                title = "50.000 m en Cañón",
                subtitle = "Acumula 50 km remando este mes.",
                metricKind = ChallengeMetricKind.MONTHLY_ROW_METERS,
                targetValue = TARGET_ROW_METERS,
                unitLabel = "m",
            ),
            SeasonChallengeDefinition(
                challengeId = "challenge_strength_100t",
                title = "100 Toneladas de Fuerza",
                subtitle = "Levanta 100.000 kg de volumen mensual.",
                metricKind = ChallengeMetricKind.MONTHLY_STRENGTH_TONNAGE_KG,
                targetValue = TARGET_STRENGTH_KG,
                unitLabel = "kg",
            ),
            SeasonChallengeDefinition(
                challengeId = "challenge_hybrid_12",
                title = "12 Sesiones Híbridas",
                subtitle = "Combina remo y fuerza 12 veces en el mes.",
                metricKind = ChallengeMetricKind.MONTHLY_HYBRID_SESSIONS,
                targetValue = TARGET_HYBRID_SESSIONS,
                unitLabel = "sesiones",
            ),
        )

    fun evaluate(
        definition: SeasonChallengeDefinition,
        currentValue: Double,
    ): SeasonChallengeProgress {
        val safeCurrent = if (currentValue.isFinite() && currentValue > 0.0) currentValue else 0.0
        val safeTarget = definition.targetValue.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        val rawRatio = (safeCurrent / safeTarget).coerceIn(0.0, 1.0)
        val roundedRatio = round(rawRatio * RATIO_ROUND_SCALE) / RATIO_ROUND_SCALE
        val status = if (safeCurrent >= safeTarget) ChallengeStatus.COMPLETED else ChallengeStatus.IN_PROGRESS
        return SeasonChallengeProgress(
            definition = definition,
            currentValue = safeCurrent,
            progressRatio = roundedRatio,
            status = status,
        )
    }

    fun evaluateMonthlySet(
        monthlyRowMeters: Double,
        monthlyStrengthTonnageKg: Double,
        monthlyHybridSessions: Int,
    ): List<SeasonChallengeProgress> =
        defaultMonthlyChallenges.map { def ->
            val current =
                when (def.metricKind) {
                    ChallengeMetricKind.MONTHLY_ROW_METERS -> monthlyRowMeters
                    ChallengeMetricKind.MONTHLY_STRENGTH_TONNAGE_KG -> monthlyStrengthTonnageKg
                    ChallengeMetricKind.MONTHLY_HYBRID_SESSIONS -> monthlyHybridSessions.toDouble()
                }
            evaluate(def, current)
        }
}
