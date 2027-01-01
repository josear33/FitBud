package com.fitbud.core.ui.components

import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.strength.EquipmentType
import java.util.Locale

private val EQUIPMENT_LABELS_ES: Map<EquipmentType, String> =
    mapOf(
        EquipmentType.BARBELL to "Barra",
        EquipmentType.DUMBBELL to "Mancuernas",
        EquipmentType.MACHINE to "Máquina",
        EquipmentType.CABLE to "Polea",
        EquipmentType.BODYWEIGHT to "Peso corporal",
        EquipmentType.KETTLEBELL to "Pesa rusa",
        EquipmentType.RESISTANCE_BAND to "Banda elástica",
        EquipmentType.SMITH_MACHINE to "Multipower",
        EquipmentType.EZ_BAR to "Barra Z",
        EquipmentType.PLATE to "Discos",
        EquipmentType.BENCH to "Banco",
        EquipmentType.OTHER to "Otro",
    )

private val MODALITY_LABELS_ES: Map<String, String> =
    mapOf(
        "STRENGTH" to "Fuerza",
        "ROWING" to "Remo",
        "HIIT" to "HIIT",
        "MIXED" to "Mixto",
        "HYBRID" to "Híbrido",
        "CYCLING" to "Ciclismo",
        "RUNNING" to "Carrera",
        "ELLIPTICAL" to "Elíptica",
    )

private val SCENERY_LABELS_ES: Map<String, String> =
    mapOf(
        "ALPINE_LAKE" to "Lago Alpino",
        "NORDIC_FJORD" to "Fiordo Nórdico",
        "CITY_RIVER" to "Río Urbano",
        "SUNSET_BAY" to "Bahía al Atardecer",
        "NIGHT_NEON" to "Río Nocturno",
    )

fun equipmentLabelEs(equipment: EquipmentType): String = EQUIPMENT_LABELS_ES[equipment] ?: "Otro"

fun modalityLabelEs(modality: String): String =
    MODALITY_LABELS_ES[modality.uppercase(Locale.ROOT)]
        ?: modality
            .lowercase(Locale.ROOT)
            .replace('_', ' ')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

fun courseDifficultyLabelEs(difficulty: CourseDifficulty): String =
    when (difficulty) {
        CourseDifficulty.BEGINNER -> "Principiante"
        CourseDifficulty.INTERMEDIATE -> "Intermedio"
        CourseDifficulty.ADVANCED -> "Avanzado"
    }

fun sceneryThemeLabelEs(rawThemeName: String): String =
    SCENERY_LABELS_ES[rawThemeName.uppercase(Locale.ROOT)]
        ?: rawThemeName
            .lowercase(Locale.ROOT)
            .replace('_', ' ')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

fun formatSetsEs(sets: Double): String {
    val isWhole = sets % 1.0 == 0.0
    return if (isWhole) {
        sets.toInt().toString()
    } else {
        String.format(Locale("es", "ES"), "%.1f", sets)
    }
}
