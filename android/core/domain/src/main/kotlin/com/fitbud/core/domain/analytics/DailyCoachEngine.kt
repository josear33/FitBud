package com.fitbud.core.domain.analytics

import com.fitbud.core.domain.strength.MuscleGroup

enum class DailyCoachAction {
    ONBOARDING_OR_IMPORT_HEVY,
    UPPER_BODY_OR_ZONE2_ROW,
    ACTIVE_RECOVERY,
    PROGRESSIVE_STRENGTH_OR_INTERVAL_ROW,
}

data class DailyCoachInput(
    val hasHistory: Boolean,
    val readinessScore: Int?,
    val fatiguedMuscles: Set<String> = emptySet(),
    val recentSessionsCount7d: Int = 0,
)

data class DailyCoachRecommendation(
    val action: DailyCoachAction,
    val title: String,
    val rationale: String,
    val ctaLabel: String,
    val readinessScore: Int?,
    val excludesHeavyLegs: Boolean,
)

/**
 * Pure JVM deterministic daily coach engine (`CHG-0026` / `TASK-0008`).
 * Combines readiness score, muscle fatigue, and history availability into one actionable daily card.
 */
object DailyCoachEngine {
    private const val LOW_READINESS_THRESHOLD = 50
    private const val OPTIMAL_READINESS_THRESHOLD = 75

    private val lowerBodyKeys =
        setOf(
            MuscleGroup.QUADRICEPS.name,
            MuscleGroup.HAMSTRINGS.name,
            MuscleGroup.GLUTES.name,
            MuscleGroup.CALVES.name,
            "LEGS",
        )

    private val upperBodyKeys =
        setOf(
            MuscleGroup.CHEST.name,
            MuscleGroup.UPPER_BACK.name,
            MuscleGroup.LATS.name,
            MuscleGroup.LOWER_BACK.name,
            MuscleGroup.SHOULDERS.name,
            MuscleGroup.BICEPS.name,
            MuscleGroup.TRICEPS.name,
            "BACK",
        )

    fun evaluate(input: DailyCoachInput): DailyCoachRecommendation {
        val normalizedFatigue = input.fatiguedMuscles.map { it.trim().uppercase() }.toSet()
        val hasLowerFatigue = normalizedFatigue.any { it in lowerBodyKeys }
        val hasUpperFatigue = normalizedFatigue.any { it in upperBodyKeys }
        val readiness = input.readinessScore

        return when {
            !input.hasHistory -> onboardingRecommendation()
            readiness != null && readiness < LOW_READINESS_THRESHOLD -> activeRecoveryRecommendation(readiness)
            hasLowerFatigue -> upperOrZone2Recommendation(readiness)
            hasUpperFatigue && (readiness == null || readiness < OPTIMAL_READINESS_THRESHOLD) ->
                upperOrZone2Recommendation(readiness)
            else -> optimalRecommendation(readiness)
        }
    }

    fun fromSnapshots(
        hasHistory: Boolean,
        readiness: ReadinessSnapshot?,
        heatmap: MuscleHeatmapSnapshot,
        recentSessionsCount7d: Int = 0,
    ): DailyCoachRecommendation {
        val fatiguedNames =
            heatmap.fatigueByMuscle
                .filterValues { it == MuscleFatigueLevel.FATIGUED }
                .keys
                .map { it.name }
                .toSet()
        return evaluate(
            DailyCoachInput(
                hasHistory = hasHistory,
                readinessScore = readiness?.score,
                fatiguedMuscles = fatiguedNames,
                recentSessionsCount7d = recentSessionsCount7d,
            ),
        )
    }

    private fun onboardingRecommendation() =
        DailyCoachRecommendation(
            action = DailyCoachAction.ONBOARDING_OR_IMPORT_HEVY,
            title = "Arranca tu historial",
            rationale = "Importa tu CSV de Hevy o completa tu primera sesión para calibrar al coach.",
            ctaLabel = "Importar o empezar",
            readinessScore = null,
            excludesHeavyLegs = false,
        )

    private fun activeRecoveryRecommendation(readiness: Int) =
        DailyCoachRecommendation(
            action = DailyCoachAction.ACTIVE_RECOVERY,
            title = "Recuperación activa",
            rationale = "Readiness bajo ($readiness/100): prioriza movilidad suave o remo muy ligero.",
            ctaLabel = "Remo regenerativo",
            readinessScore = readiness,
            excludesHeavyLegs = true,
        )

    private fun upperOrZone2Recommendation(readiness: Int?) =
        DailyCoachRecommendation(
            action = DailyCoachAction.UPPER_BODY_OR_ZONE2_ROW,
            title = "Tren superior o Zona 2",
            rationale = "Fatiga muscular detectada en piernas: evita carga pesada de tren inferior hoy.",
            ctaLabel = "Entrenar tren superior",
            readinessScore = readiness,
            excludesHeavyLegs = true,
        )

    private fun optimalRecommendation(readiness: Int?) =
        DailyCoachRecommendation(
            action = DailyCoachAction.PROGRESSIVE_STRENGTH_OR_INTERVAL_ROW,
            title = "Día para progresar",
            rationale = "Buena recuperación disponible: busca sobrecarga progresiva o intervalos de remo.",
            ctaLabel = "Empezar sesión",
            readinessScore = readiness,
            excludesHeavyLegs = false,
        )
}
