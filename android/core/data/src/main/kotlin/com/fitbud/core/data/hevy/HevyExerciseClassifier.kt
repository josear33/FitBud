package com.fitbud.core.data.hevy

import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import java.text.Normalizer
import java.util.Locale

/**
 * Matches Hevy Spanish/English exercise names against the local FitBud catalog or synthesizes
 * deterministic custom [ExerciseDefinition] items when no catalog match exists.
 */
object HevyExerciseClassifier {
    private const val HEX_RADIX = 16
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonSlugRegex = Regex("[^a-z0-9]+")

    private val aliasMap: Map<String, String> =
        mapOf(
            "preacher curl barbell" to "Preacher Curl (Barbell)",
            "curl predicador barra" to "Preacher Curl (Barbell)",
            "press de banca barra" to "Barbell Bench Press",
            "press de banca mancuerna" to "Dumbbell Bench Press",
            "press de banca inclinado barra" to "Incline Barbell Bench Press",
            "press de banca inclinado mancuerna" to "Incline Dumbbell Bench Press",
            "press de hombros barra" to "Barbell Overhead Press",
            "press de hombros mancuerna" to "Dumbbell Shoulder Press",
            "plancha" to "Plank",
            "plancha lateral" to "Side Plank",
            "rueda abdominal" to "Ab Wheel Rollout",
            "extension de pierna" to "Leg Extension",
            "curl de piernas acostado maquina" to "Lying Leg Curl",
            "fondos en banco" to "Bench Dip",
            "jalon al pecho cable" to "Lat Pulldown (Cable)",
            "jalon al pecho agarre cerrado cable" to "Close-Grip Lat Pulldown",
            "curl de biceps mancuerna" to "Dumbbell Bicep Curl",
            "curl martillo mancuerna" to "Hammer Curl",
        )

    private val equipmentRules: List<Pair<String, EquipmentType>> =
        listOf(
            "mancuerna" to EquipmentType.DUMBBELL,
            "macuerna" to EquipmentType.DUMBBELL,
            "dumbbell" to EquipmentType.DUMBBELL,
            "barra z" to EquipmentType.EZ_BAR,
            "barra" to EquipmentType.BARBELL,
            "barbell" to EquipmentType.BARBELL,
            "cable" to EquipmentType.CABLE,
            "polea" to EquipmentType.CABLE,
            "maquina" to EquipmentType.MACHINE,
            "machine" to EquipmentType.MACHINE,
            "banda" to EquipmentType.RESISTANCE_BAND,
            "smith" to EquipmentType.SMITH_MACHINE,
            "kettlebell" to EquipmentType.KETTLEBELL,
            "pesa rusa" to EquipmentType.KETTLEBELL,
            "banco" to EquipmentType.BENCH,
        )

    private val muscleRules: List<Pair<String, MuscleGroup>> =
        listOf(
            "jalon al pecho" to MuscleGroup.LATS,
            "curl de piernas" to MuscleGroup.HAMSTRINGS,
            "vuelos posteriores" to MuscleGroup.SHOULDERS,
            "elevacion en y" to MuscleGroup.SHOULDERS,
            "peso muerto" to MuscleGroup.HAMSTRINGS,
            "hip thrust" to MuscleGroup.GLUTES,
            "frog pump" to MuscleGroup.GLUTES,
            "pull up" to MuscleGroup.LATS,
            "dominada" to MuscleGroup.LATS,
            "dorsal" to MuscleGroup.LATS,
            "espalda" to MuscleGroup.UPPER_BACK,
            "trapecio" to MuscleGroup.UPPER_BACK,
            "remo" to MuscleGroup.UPPER_BACK,
            "lumbar" to MuscleGroup.LOWER_BACK,
            "pecho" to MuscleGroup.CHEST,
            "banca" to MuscleGroup.CHEST,
            "aperturas" to MuscleGroup.CHEST,
            "bicep" to MuscleGroup.BICEPS,
            "martillo" to MuscleGroup.BICEPS,
            "predicador" to MuscleGroup.BICEPS,
            "preacher" to MuscleGroup.BICEPS,
            "antebrazo" to MuscleGroup.FOREARMS,
            "tricep" to MuscleGroup.TRICEPS,
            "frances" to MuscleGroup.TRICEPS,
            "fondos" to MuscleGroup.TRICEPS,
            "hombro" to MuscleGroup.SHOULDERS,
            "lateral" to MuscleGroup.SHOULDERS,
            "glute" to MuscleGroup.GLUTES,
            "isquio" to MuscleGroup.HAMSTRINGS,
            "femoral" to MuscleGroup.HAMSTRINGS,
            "sentadilla" to MuscleGroup.QUADRICEPS,
            "squat" to MuscleGroup.QUADRICEPS,
            "prensa" to MuscleGroup.QUADRICEPS,
            "zancada" to MuscleGroup.QUADRICEPS,
            "cuadriceps" to MuscleGroup.QUADRICEPS,
            "gemelo" to MuscleGroup.CALVES,
            "abductor" to MuscleGroup.ABDUCTORS,
            "aductor" to MuscleGroup.ADDUCTORS,
            "pierna" to MuscleGroup.QUADRICEPS,
            "crunch" to MuscleGroup.CORE,
            "abdominal" to MuscleGroup.CORE,
            "plancha" to MuscleGroup.CORE,
            "bicicleta" to MuscleGroup.CARDIO,
        )

    fun resolveOrCreateExercise(
        rawTitle: String,
        sampleRows: List<ParsedHevyWorkoutRow>,
        existingCatalog: List<ExerciseDefinition>,
    ): ExerciseDefinition {
        val cleanName = rawTitle.trim()
        val key = normalizeKey(cleanName)
        val byNormalized = existingCatalog.associateBy { normalizeKey(it.name) }
        val aliasKey = aliasMap[key]?.let(::normalizeKey)
        val existingMatch = byNormalized[key] ?: aliasKey?.let(byNormalized::get)
        if (existingMatch != null) return existingMatch

        val slug =
            nonSlugRegex
                .replace(key, "_")
                .trim('_')
                .ifEmpty { cleanName.hashCode().toUInt().toString(HEX_RADIX) }
        return ExerciseDefinition(
            exerciseId = "hevy-ex-$slug",
            name = cleanName,
            primaryMuscle = inferMuscleGroup(key),
            secondaryMuscles = emptySet(),
            equipment = inferEquipment(key),
            trackingType = inferTrackingType(sampleRows),
            isCustom = true,
            instructions = "Ejercicio importado desde historial de Hevy.",
        )
    }

    fun normalizeKey(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        val ascii = diacriticsRegex.replace(decomposed, "").lowercase(Locale.ROOT)
        return nonSlugRegex.replace(ascii, " ").trim()
    }

    private fun inferEquipment(normalized: String): EquipmentType =
        equipmentRules.firstOrNull { (token, _) -> normalized.contains(token) }?.second
            ?: EquipmentType.BODYWEIGHT

    private fun inferMuscleGroup(normalized: String): MuscleGroup =
        muscleRules.firstOrNull { (token, _) -> normalized.contains(token) }?.second
            ?: MuscleGroup.FULL_BODY

    private fun inferTrackingType(rows: List<ParsedHevyWorkoutRow>): ExerciseTrackingType {
        val hasWeight = rows.any { (it.weightKg ?: 0.0) > 0.0 }
        val hasReps = rows.any { (it.reps ?: 0) > 0 }
        val hasDuration = rows.any { (it.durationSeconds ?: 0) > 0 }
        return when {
            hasDuration && !hasReps && hasWeight -> ExerciseTrackingType.WEIGHT_DURATION
            hasDuration && !hasReps -> ExerciseTrackingType.DURATION
            !hasWeight && hasReps -> ExerciseTrackingType.BODYWEIGHT_REPS
            else -> ExerciseTrackingType.WEIGHT_REPS
        }
    }
}
