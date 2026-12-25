package com.fitbud.core.domain.strength

enum class PlateauStatus {
    PROGRESSING,
    PLATEAU_DETECTED,
    DELOAD_RECOMMENDED,
}

data class PlateauEvaluation(
    val status: PlateauStatus,
    val volumeAdjustmentPct: Int,
    val loadAdjustmentPct: Int,
    val recommendationText: String,
)

/**
 * Pure JVM engine detecting strength plateaus (`>= 3` consecutive sessions without 1RM gain)
 * and fatigue-driven deload windows (`readiness < 50` for `>= 3` consecutive days) (`CHG-0026`).
 */
object PlateauDeloadEngine {
    private const val MIN_WINDOW_SIZE = 3
    private const val LOW_READINESS_LIMIT = 50
    private const val DELOAD_VOLUME_PCT = -20
    private const val DELOAD_LOAD_PCT = -10

    fun evaluate(
        recentEstimated1RmKg: List<Double>,
        recentReadinessScores: List<Int>,
    ): PlateauEvaluation {
        val tailReadiness = recentReadinessScores.takeLast(MIN_WINDOW_SIZE)
        val hasChronicFatigue =
            tailReadiness.size >= MIN_WINDOW_SIZE && tailReadiness.all { it < LOW_READINESS_LIMIT }
        if (hasChronicFatigue) {
            return PlateauEvaluation(
                status = PlateauStatus.DELOAD_RECOMMENDED,
                volumeAdjustmentPct = DELOAD_VOLUME_PCT,
                loadAdjustmentPct = DELOAD_LOAD_PCT,
                recommendationText = "Fatiga acumulada: aplica semana de descarga (-20% volumen, -10% carga).",
            )
        }

        val tail1Rm = recentEstimated1RmKg.takeLast(MIN_WINDOW_SIZE).filter { it.isFinite() && it > 0.0 }
        val isPlateau =
            tail1Rm.size >= MIN_WINDOW_SIZE && tail1Rm.zipWithNext().all { (prev, curr) -> curr <= prev }
        return if (isPlateau) {
            PlateauEvaluation(
                status = PlateauStatus.PLATEAU_DETECTED,
                volumeAdjustmentPct = 0,
                loadAdjustmentPct = 0,
                recommendationText = "Estancamiento detectado (3 sesiones sin mejora): varía rango o descarga.",
            )
        } else {
            PlateauEvaluation(
                status = PlateauStatus.PROGRESSING,
                volumeAdjustmentPct = 0,
                loadAdjustmentPct = 0,
                recommendationText = "Progresión estable: mantén el plan actual.",
            )
        }
    }
}
