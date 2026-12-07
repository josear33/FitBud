package com.fitbud.core.data.hevy

import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.strength.StrengthSetType

enum class HevyCsvType {
    WORKOUTS,
    MEASUREMENTS,
    UNKNOWN,
}

data class ParsedHevyWorkoutRow(
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val description: String,
    val exerciseTitle: String,
    val setIndex: Int,
    val setType: StrengthSetType,
    val weightKg: Double?,
    val reps: Int?,
    val distanceKm: Double?,
    val durationSeconds: Int?,
    val rpe: Double?,
)

data class ParsedHevyWorkoutSession(
    val sessionId: String,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val notes: String?,
    val rows: List<ParsedHevyWorkoutRow>,
)

data class HevyImportSummary(
    val type: HevyCsvType,
    val workoutsImported: Int = 0,
    val setsImported: Int = 0,
    val exercisesCreated: Int = 0,
    val plansImported: Int = 0,
    val measurementsImported: Int = 0,
    val skippedDuplicates: Int = 0,
    val errorMessage: String? = null,
) {
    fun toUserMessage(): String =
        errorMessage ?: when (type) {
            HevyCsvType.WORKOUTS -> formatWorkoutsMessage()
            HevyCsvType.MEASUREMENTS ->
                if (measurementsImported == 0 && skippedDuplicates > 0) {
                    "Hevy: las $skippedDuplicates mediciones ya estaban importadas"
                } else {
                    "Hevy: $measurementsImported mediciones corporales importadas" +
                        dupSuffix(skippedDuplicates)
                }
            HevyCsvType.UNKNOWN -> "Formato CSV de Hevy no reconocido"
        }

    private fun formatWorkoutsMessage(): String {
        val plansPart = if (plansImported > 0) " y $plansImported rutinas añadidas a Explorar" else ""
        return if (workoutsImported == 0 && skippedDuplicates > 0 && plansImported > 0) {
            "Hevy: $plansImported rutinas añadidas a Explorar ($skippedDuplicates sesiones ya existían)"
        } else if (workoutsImported == 0 && skippedDuplicates > 0) {
            "Hevy: los $skippedDuplicates entrenamientos ya estaban importados"
        } else {
            "Hevy: $workoutsImported entrenamientos, $setsImported series$plansPart" +
                dupSuffix(skippedDuplicates)
        }
    }

    private fun dupSuffix(skipped: Int): String = if (skipped > 0) " ($skipped duplicados omitidos)" else ""
}

data class HevyParsedMeasurements(
    val entries: List<BodyMeasurementEntry>,
)
