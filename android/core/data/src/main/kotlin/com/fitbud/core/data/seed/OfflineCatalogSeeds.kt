@file:Suppress("LongMethod", "MagicNumber")

package com.fitbud.core.data.seed

import com.fitbud.core.domain.courses.CourseBlock
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Bundled offline rowing courses available immediately without internet connectivity.
 */
class OfflineCourseCatalog private constructor() {
    private data class BlockSpec(
        val label: String,
        val startOffset: Double,
        val endOffset: Double,
        val normalizedIntensity: Double,
        val cadenceRange: ClosedRange<Double>,
        val cueText: String,
    )

    companion object {
        fun defaultRowingCourses(): List<MachineCourse> =
            listOf(
                buildAlpineStarter(),
                buildNordicRegatta(),
                buildCityRiverIntervals(),
                buildSunsetEndurance(),
            )

        private fun buildAlpineStarter(): MachineCourse =
            MachineCourse(
                courseId = "course_rowing_alpine_1k",
                title = "Alpine Lake Morning Row",
                description = "Progresión técnica fluida de 1.000 m para calentamiento y control de ritmo.",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.DISTANCE_BASED,
                totalTargetValue = 1000.0,
                difficulty = CourseDifficulty.BEGINNER,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.ALPINE_LAKE),
                blocks =
                    indexedBlocks(
                        BlockSpec("Salida suave", 0.0, 250.0, 0.25, 18.0..20.0, "Ataque relajado"),
                        BlockSpec("Crucero lago", 250.0, 750.0, 0.45, 20.0..24.0, "Empuje largo de piernas"),
                        BlockSpec("Llegada muelle", 750.0, 1000.0, 0.20, 18.0..20.0, "Palada ligera"),
                    ),
            )

        private fun buildNordicRegatta(): MachineCourse =
            MachineCourse(
                courseId = "course_rowing_nordic_2k",
                title = "Nordic Fjord 2K Classic",
                description = "Regata clásica de 2.000 m en pirámide con aumento progresivo de cadencia.",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.DISTANCE_BASED,
                totalTargetValue = 2000.0,
                difficulty = CourseDifficulty.INTERMEDIATE,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.NORDIC_FJORD),
                blocks =
                    indexedBlocks(
                        BlockSpec("Secuencia salida", 0.0, 250.0, 0.45, 22.0..24.0, "Estabiliza ritmo"),
                        BlockSpec("Tempo fiordo", 250.0, 1250.0, 0.65, 24.0..28.0, "Mantén parciales"),
                        BlockSpec("Sprint final", 1250.0, 1750.0, 0.85, 28.0..32.0, "Máxima entrega"),
                        BlockSpec("Vuelta a calma", 1750.0, 2000.0, 0.20, 18.0..20.0, "Recupera pulso"),
                    ),
            )

        private fun buildCityRiverIntervals(): MachineCourse =
            MachineCourse(
                courseId = "course_rowing_city_15min",
                title = "City River Threshold 15m",
                description = "Intervalos de 15 minutos con cambios intensos de umbral junto al río.",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.TIME_BASED,
                totalTargetValue = 900.0,
                difficulty = CourseDifficulty.ADVANCED,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.CITY_RIVER),
                blocks =
                    indexedBlocks(
                        BlockSpec("Calentamiento puente", 0.0, 180.0, 0.25, 18.0..22.0, "Alarga palada"),
                        BlockSpec("Serie umbral 1", 180.0, 360.0, 0.85, 26.0..30.0, "Empuje firme"),
                        BlockSpec("Recuperación activa", 360.0, 540.0, 0.45, 20.0..22.0, "Respira fluido"),
                        BlockSpec("Serie umbral 2", 540.0, 720.0, 0.95, 28.0..32.0, "Potencia máxima"),
                        BlockSpec("Enfriamiento río", 720.0, 900.0, 0.20, 18.0..20.0, "Suaviza tirón"),
                    ),
            )

        private fun buildSunsetEndurance(): MachineCourse =
            MachineCourse(
                courseId = "course_rowing_sunset_5k",
                title = "Sunset Bay Endurance 5K",
                description = "Travesía aeróbica de 5.000 m enfocada en mantener vatios estables.",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.DISTANCE_BASED,
                totalTargetValue = 5000.0,
                difficulty = CourseDifficulty.INTERMEDIATE,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.SUNSET_BAY),
                blocks =
                    indexedBlocks(
                        BlockSpec("Calentamiento bahía", 0.0, 500.0, 0.25, 18.0..20.0, "Busca fluidez"),
                        BlockSpec("Tramo abierto", 500.0, 2500.0, 0.45, 20.0..24.0, "Base aeróbica"),
                        BlockSpec("Viento en contra", 2500.0, 4000.0, 0.65, 22.0..26.0, "Mayor resistencia"),
                        BlockSpec("Regreso a puerto", 4000.0, 5000.0, 0.20, 18.0..22.0, "Cierre limpio"),
                    ),
            )

        private fun indexedBlocks(vararg specs: BlockSpec): List<CourseBlock> =
            specs.mapIndexed { index, spec ->
                CourseBlock(
                    blockIndex = index,
                    label = spec.label,
                    startOffset = spec.startOffset,
                    endOffset = spec.endOffset,
                    normalizedIntensity = spec.normalizedIntensity,
                    targetCadenceSpmRange = spec.cadenceRange,
                    cueText = spec.cueText,
                )
            }
    }
}

/**
 * Bundled offline strength exercise catalog seeded into Room with FitBud curated items
 * merged with the exhaustive public-domain free-exercise-db dataset, sorted A-Z.
 */
@Serializable
private data class BundledExerciseDto(
    val id: String,
    val name: String,
    val primary: String,
    val secondary: List<String> = emptyList(),
    val equipment: String,
    val tracking: String,
    val instructions: String,
)

private val catalogJsonParser = Json { ignoreUnknownKeys = true }

private fun loadBundledDbExercises(): List<ExerciseDefinition> {
    val stream =
        OfflineExerciseCatalog::class.java.classLoader
            ?.getResourceAsStream("fitbud_exercises_catalog.json")
            ?: return emptyList()
    val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    val items = catalogJsonParser.decodeFromString<List<BundledExerciseDto>>(text)
    return items.mapNotNull { dto -> dto.toDomainOrNull() }
}

private fun BundledExerciseDto.toDomainOrNull(): ExerciseDefinition? {
    val primaryMuscle = parseEnumOrNull<MuscleGroup>(primary) ?: return null
    val equip = parseEnumOrNull<EquipmentType>(equipment) ?: EquipmentType.OTHER
    val track = parseEnumOrNull<ExerciseTrackingType>(tracking) ?: ExerciseTrackingType.WEIGHT_REPS
    val secMuscles = secondary.mapNotNull { parseEnumOrNull<MuscleGroup>(it) }.toSet()
    return ExerciseDefinition(
        exerciseId = id,
        name = name.trim(),
        primaryMuscle = primaryMuscle,
        secondaryMuscles = secMuscles,
        equipment = equip,
        trackingType = track,
        isCustom = false,
        instructions = instructions.ifBlank { "Mantén la técnica controlada en todo el recorrido." },
    )
}

private inline fun <reified T : Enum<T>> parseEnumOrNull(raw: String): T? =
    runCatching { enumValueOf<T>(raw) }.getOrNull()

class OfflineExerciseCatalog private constructor() {
    companion object {
        private val cachedExercises: List<ExerciseDefinition> by lazy { loadMergedSortedExercises() }

        fun defaultExercises(): List<ExerciseDefinition> = cachedExercises

        private fun loadMergedSortedExercises(): List<ExerciseDefinition> {
            val curated =
                chestExercises() +
                    backExercises() +
                    lowerBackAndCoreExercises() +
                    shoulderAndArmExercises() +
                    quadAndHamstringExercises() +
                    gluteCalfAndFunctionalExercises()
            val seenNames = curated.map { it.name.trim().lowercase(Locale.ROOT) }.toMutableSet()
            val seenIds = curated.map { it.exerciseId }.toMutableSet()
            val extra =
                loadBundledDbExercises().filter { exercise ->
                    val normalizedName = exercise.name.trim().lowercase(Locale.ROOT)
                    normalizedName.isNotEmpty() &&
                        seenNames.add(normalizedName) &&
                        seenIds.add(exercise.exerciseId)
                }
            return (curated + extra).sortedBy { it.name.lowercase(Locale.ROOT) }
        }

        private fun chestExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_barbell_bench_press",
                    name = "Barbell Bench Press",
                    primary = MuscleGroup.CHEST,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Retrae escápulas, apoya pies firmes y baja la barra controlada al pecho medio.",
                    secondary = setOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
                ),
                ex(
                    id = "ex_incline_db_press",
                    name = "Incline Dumbbell Press",
                    primary = MuscleGroup.CHEST,
                    equipment = EquipmentType.DUMBBELL,
                    instructions = "Banco a 30°, codos a 45° del torso y empuja las mancuernas sin chocar arriba.",
                    secondary = setOf(MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS),
                ),
                ex(
                    id = "ex_cable_chest_fly",
                    name = "Cable Chest Fly",
                    primary = MuscleGroup.CHEST,
                    equipment = EquipmentType.CABLE,
                    instructions = "Mantén una ligera flexión de codos y junta las manos al frente apretando pectoral.",
                    secondary = setOf(MuscleGroup.SHOULDERS),
                ),
                ex(
                    id = "ex_push_up",
                    name = "Push-Up",
                    primary = MuscleGroup.CHEST,
                    equipment = EquipmentType.BODYWEIGHT,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Cuerpo en línea recta con core activo; baja hasta rozar el suelo y empuja fuerte.",
                    secondary = setOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
                ),
                ex(
                    id = "ex_machine_chest_press",
                    name = "Machine Chest Press",
                    primary = MuscleGroup.CHEST,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Ajusta el asiento a la altura media del pecho y empuja con hombros atrás.",
                    secondary = setOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
                ),
            )

        private fun backExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_pull_up",
                    name = "Pull-Up",
                    primary = MuscleGroup.LATS,
                    equipment = EquipmentType.BODYWEIGHT,
                    tracking = ExerciseTrackingType.WEIGHTED_BODYWEIGHT,
                    instructions = "Inicia deprimiendo escápulas y lleva el pecho hacia la barra sin balanceo.",
                    secondary = setOf(MuscleGroup.BICEPS, MuscleGroup.UPPER_BACK),
                ),
                ex(
                    id = "ex_assisted_pull_up",
                    name = "Assisted Pull-Up",
                    primary = MuscleGroup.LATS,
                    equipment = EquipmentType.MACHINE,
                    tracking = ExerciseTrackingType.ASSISTED_BODYWEIGHT,
                    instructions = "Regula la asistencia justa y controla toda la fase de descenso vertical.",
                    secondary = setOf(MuscleGroup.BICEPS),
                ),
                ex(
                    id = "ex_lat_pulldown",
                    name = "Lat Pulldown",
                    primary = MuscleGroup.LATS,
                    equipment = EquipmentType.CABLE,
                    instructions = "Agarre prono amplio, inclina ligeramente el torso y lleva la barra a la clavícula.",
                    secondary = setOf(MuscleGroup.BICEPS, MuscleGroup.UPPER_BACK),
                ),
                ex(
                    id = "ex_barbell_row",
                    name = "Barbell Bent-Over Row",
                    primary = MuscleGroup.UPPER_BACK,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Espalda neutra a 45°; tracciona la barra hacia el ombligo pegando codos atrás.",
                    secondary = setOf(MuscleGroup.LATS, MuscleGroup.LOWER_BACK, MuscleGroup.BICEPS),
                ),
                ex(
                    id = "ex_seated_cable_row",
                    name = "Seated Cable Row",
                    primary = MuscleGroup.UPPER_BACK,
                    equipment = EquipmentType.CABLE,
                    instructions = "Pecho erguido y tira del agarre hacia el abdomen juntando escápulas al final.",
                    secondary = setOf(MuscleGroup.LATS, MuscleGroup.BICEPS),
                ),
                ex(
                    id = "ex_db_chest_supported_row",
                    name = "Bench Chest-Supported Row",
                    primary = MuscleGroup.UPPER_BACK,
                    equipment = EquipmentType.BENCH,
                    instructions =
                        "Apoya el pecho en banco inclinado y rema con mancuernas llevando codos a la cadera.",
                    secondary = setOf(MuscleGroup.LATS, MuscleGroup.BICEPS),
                ),
                ex(
                    id = "ex_single_arm_db_row",
                    name = "Single-Arm Dumbbell Row",
                    primary = MuscleGroup.LATS,
                    equipment = EquipmentType.DUMBBELL,
                    instructions =
                        "Apoya mano y rodilla en banco; tracciona la mancuerna hacia la cadera sin rotar torso.",
                    secondary = setOf(MuscleGroup.UPPER_BACK, MuscleGroup.BICEPS),
                ),
                ex(
                    id = "ex_band_pull_apart",
                    name = "Band Pull-Apart",
                    primary = MuscleGroup.UPPER_BACK,
                    equipment = EquipmentType.RESISTANCE_BAND,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions =
                        "Brazos extendidos al frente; abre la banda hasta tocar el pecho juntando escápulas.",
                    secondary = setOf(MuscleGroup.SHOULDERS),
                ),
            )

        private fun lowerBackAndCoreExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_back_extension_bench",
                    name = "Weighted Back Extension",
                    primary = MuscleGroup.LOWER_BACK,
                    equipment = EquipmentType.BENCH,
                    instructions = "Sujeta un disco al pecho en banco lumbar y extiende hasta alinear torso y cadera.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS),
                ),
                ex(
                    id = "ex_barbell_good_morning",
                    name = "Barbell Good Morning",
                    primary = MuscleGroup.LOWER_BACK,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Barra en trapecio, rodillas semiflexionadas y bisagra de cadera controlada.",
                    secondary = setOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES),
                ),
                ex(
                    id = "ex_superman_hold",
                    name = "Superman Hold",
                    primary = MuscleGroup.LOWER_BACK,
                    equipment = EquipmentType.BODYWEIGHT,
                    tracking = ExerciseTrackingType.DURATION,
                    instructions = "Tumbado boca abajo, eleva pecho y piernas suavemente manteniendo cuello neutro.",
                    secondary = setOf(MuscleGroup.GLUTES),
                ),
                ex(
                    id = "ex_kb_deadlift",
                    name = "Kettlebell Deadlift",
                    primary = MuscleGroup.LOWER_BACK,
                    equipment = EquipmentType.KETTLEBELL,
                    instructions = "Pesa entre pies, espalda neutra y empuja el suelo extendiendo cadera arriba.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS),
                ),
                ex(
                    id = "ex_plank",
                    name = "Plank",
                    primary = MuscleGroup.CORE,
                    equipment = EquipmentType.BODYWEIGHT,
                    tracking = ExerciseTrackingType.DURATION,
                    instructions = "Antebrazos bajo hombros, glúteos y abdomen apretados sin arquear lumbar.",
                ),
                ex(
                    id = "ex_weighted_plank",
                    name = "Weighted Plank",
                    primary = MuscleGroup.CORE,
                    equipment = EquipmentType.PLATE,
                    tracking = ExerciseTrackingType.WEIGHT_DURATION,
                    instructions = "Mantén columna neutra con disco estable sobre zona alta de espalda y glúteos.",
                ),
                ex(
                    id = "ex_cable_woodchopper",
                    name = "Cable Woodchopper",
                    primary = MuscleGroup.CORE,
                    equipment = EquipmentType.CABLE,
                    instructions = "Rota el torso desde caderas con brazos firmes manteniendo abdomen en tensión.",
                ),
                ex(
                    id = "ex_ab_wheel_rollout",
                    name = "Ab Wheel Rollout",
                    primary = MuscleGroup.CORE,
                    equipment = EquipmentType.OTHER,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Rueda hacia adelante manteniendo pelvis neutra y regresa contrayendo el core.",
                ),
            )

        private fun shoulderAndArmExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_overhead_press",
                    name = "Barbell Overhead Press",
                    primary = MuscleGroup.SHOULDERS,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Glúteos y abdomen firmes; empuja la barra en vertical pasando cerca del rostro.",
                    secondary = setOf(MuscleGroup.TRICEPS),
                ),
                ex(
                    id = "ex_db_lateral_raise",
                    name = "Dumbbell Lateral Raise",
                    primary = MuscleGroup.SHOULDERS,
                    equipment = EquipmentType.DUMBBELL,
                    instructions =
                        "Eleva los brazos hacia los lados hasta la altura de los hombros sin encoger trapecio.",
                ),
                ex(
                    id = "ex_cable_face_pull",
                    name = "Cable Face Pull",
                    primary = MuscleGroup.SHOULDERS,
                    equipment = EquipmentType.CABLE,
                    instructions = "Polea a altura facial; tira de la cuerda hacia las orejas con codos altos.",
                    secondary = setOf(MuscleGroup.UPPER_BACK),
                ),
                ex(
                    id = "ex_band_shoulder_press",
                    name = "Resistance Band Overhead Press",
                    primary = MuscleGroup.SHOULDERS,
                    equipment = EquipmentType.RESISTANCE_BAND,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Pisa la banda y empuja ambos brazos arriba manteniendo costillas cerradas.",
                    secondary = setOf(MuscleGroup.TRICEPS),
                ),
                ex(
                    id = "ex_machine_shoulder_press",
                    name = "Machine Shoulder Press",
                    primary = MuscleGroup.SHOULDERS,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Espalda apoyada en el respaldo; empuja verticalmente sin bloquear codos.",
                    secondary = setOf(MuscleGroup.TRICEPS),
                ),
                ex(
                    id = "ex_ez_bar_curl",
                    name = "EZ-Bar Bicep Curl",
                    primary = MuscleGroup.BICEPS,
                    equipment = EquipmentType.EZ_BAR,
                    instructions = "Codos fijos a los costados, sube con control evitando impulso lumbar.",
                    secondary = setOf(MuscleGroup.FOREARMS),
                ),
                ex(
                    id = "ex_db_hammer_curl",
                    name = "Dumbbell Hammer Curl",
                    primary = MuscleGroup.BICEPS,
                    equipment = EquipmentType.DUMBBELL,
                    instructions = "Agarre neutro durante todo el recorrido manteniendo muñecas alineadas.",
                    secondary = setOf(MuscleGroup.FOREARMS),
                ),
                ex(
                    id = "ex_cable_bicep_curl",
                    name = "Cable Rope Bicep Curl",
                    primary = MuscleGroup.BICEPS,
                    equipment = EquipmentType.CABLE,
                    instructions = "Tensión continua en polea baja; flexiona codos y aprieta arriba 1 segundo.",
                    secondary = setOf(MuscleGroup.FOREARMS),
                ),
                ex(
                    id = "ex_band_bicep_curl",
                    name = "Resistance Band Bicep Curl",
                    primary = MuscleGroup.BICEPS,
                    equipment = EquipmentType.RESISTANCE_BAND,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Pisa la banda elástica y flexiona codos controlando la fase excéntrica.",
                    secondary = setOf(MuscleGroup.FOREARMS),
                ),
                ex(
                    id = "ex_cable_tricep_pushdown",
                    name = "Cable Tricep Pushdown",
                    primary = MuscleGroup.TRICEPS,
                    equipment = EquipmentType.CABLE,
                    instructions = "Codos pegados al cuerpo; extiende el antebrazo por completo sin mover hombros.",
                ),
                ex(
                    id = "ex_dip",
                    name = "Parallel Bar Dip",
                    primary = MuscleGroup.TRICEPS,
                    equipment = EquipmentType.BODYWEIGHT,
                    tracking = ExerciseTrackingType.WEIGHTED_BODYWEIGHT,
                    instructions = "Baja hasta 90° en codos con hombros estables hacia atrás y extiende arriba.",
                    secondary = setOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS),
                ),
                ex(
                    id = "ex_bench_tricep_dip",
                    name = "Bench Tricep Dip",
                    primary = MuscleGroup.TRICEPS,
                    equipment = EquipmentType.BENCH,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Manos en el borde del banco, baja verticalmente rozando el apoyo y extiende.",
                    secondary = setOf(MuscleGroup.SHOULDERS),
                ),
                ex(
                    id = "ex_db_overhead_tricep",
                    name = "Dumbbell Overhead Tricep Extension",
                    primary = MuscleGroup.TRICEPS,
                    equipment = EquipmentType.DUMBBELL,
                    instructions = "Codos apuntando al frente sobre la cabeza; baja tras nuca y extiende.",
                ),
            )

        private fun quadAndHamstringExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_barbell_back_squat",
                    name = "Barbell Back Squat",
                    primary = MuscleGroup.QUADRICEPS,
                    equipment = EquipmentType.BARBELL,
                    instructions =
                        "Rodillas alineadas con punteras; desciende rompiendo el paralelo y empuja el suelo.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.CORE),
                ),
                ex(
                    id = "ex_smith_squat",
                    name = "Smith Machine Squat",
                    primary = MuscleGroup.QUADRICEPS,
                    equipment = EquipmentType.SMITH_MACHINE,
                    instructions = "Adelanta ligeramente los pies y mantén el torso erguido durante el descenso.",
                    secondary = setOf(MuscleGroup.GLUTES),
                ),
                ex(
                    id = "ex_leg_extension",
                    name = "Leg Extension (Machine)",
                    primary = MuscleGroup.QUADRICEPS,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Alinea el eje con la rodilla, extiende completo arriba y baja lento en 2 segundos.",
                ),
                ex(
                    id = "ex_romanian_deadlift",
                    name = "Romanian Deadlift",
                    primary = MuscleGroup.HAMSTRINGS,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Bisagra de cadera llevando glúteos atrás con espalda recta y barra pegada.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.LOWER_BACK),
                ),
                ex(
                    id = "ex_seated_leg_curl",
                    name = "Seated Leg Curl (Machine)",
                    primary = MuscleGroup.HAMSTRINGS,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Fija el soporte sobre los muslos y flexiona talones hacia atrás con control.",
                ),
                ex(
                    id = "ex_kb_goblet_squat",
                    name = "Kettlebell Goblet Squat",
                    primary = MuscleGroup.QUADRICEPS,
                    equipment = EquipmentType.KETTLEBELL,
                    instructions = "Sostén la pesa junto al pecho con codos abajo y desciende profundo con torso alto.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.CORE),
                ),
                ex(
                    id = "ex_bulgarian_split_squat",
                    name = "Bulgarian Split Squat",
                    primary = MuscleGroup.QUADRICEPS,
                    equipment = EquipmentType.BENCH,
                    instructions = "Empeine trasero en banco; desciende verticalmente cargando la pierna delantera.",
                    secondary = setOf(MuscleGroup.GLUTES),
                ),
                ex(
                    id = "ex_kb_single_leg_rdl",
                    name = "Kettlebell Single-Leg RDL",
                    primary = MuscleGroup.HAMSTRINGS,
                    equipment = EquipmentType.KETTLEBELL,
                    instructions = "Bisagra a una pierna manteniendo cadera cuadrada y espalda neutra.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.CORE),
                ),
                ex(
                    id = "ex_band_leg_curl",
                    name = "Resistance Band Leg Curl",
                    primary = MuscleGroup.HAMSTRINGS,
                    equipment = EquipmentType.RESISTANCE_BAND,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Ancla la banda baja y flexiona rodilla llevando talón hacia el glúteo.",
                ),
            )

        private fun gluteCalfAndFunctionalExercises(): List<ExerciseDefinition> =
            listOf(
                ex(
                    id = "ex_hip_thrust",
                    name = "Barbell Hip Thrust",
                    primary = MuscleGroup.GLUTES,
                    equipment = EquipmentType.BARBELL,
                    instructions = "Escápulas en banco; empuja desde talones logrando retroversión pélvica arriba.",
                    secondary = setOf(MuscleGroup.HAMSTRINGS),
                ),
                ex(
                    id = "ex_band_glute_bridge",
                    name = "Resistance Band Glute Bridge",
                    primary = MuscleGroup.GLUTES,
                    equipment = EquipmentType.RESISTANCE_BAND,
                    tracking = ExerciseTrackingType.BODYWEIGHT_REPS,
                    instructions = "Banda sobre rodillas; eleva cadera apretando glúteos sin hiperextender lumbar.",
                    secondary = setOf(MuscleGroup.HAMSTRINGS),
                ),
                ex(
                    id = "ex_plate_step_up",
                    name = "Weighted Bench Step-Up",
                    primary = MuscleGroup.GLUTES,
                    equipment = EquipmentType.PLATE,
                    instructions = "Sube al banco impulsando con el talón de la pierna apoyada sujetando disco.",
                    secondary = setOf(MuscleGroup.QUADRICEPS),
                ),
                ex(
                    id = "ex_standing_calf_raise",
                    name = "Standing Calf Raise (Machine)",
                    primary = MuscleGroup.CALVES,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Pausa 1 segundo abajo en estiramiento completo y sube en puntillas al máximo.",
                ),
                ex(
                    id = "ex_hip_adduction",
                    name = "Hip Adduction (Machine)",
                    primary = MuscleGroup.ADDUCTORS,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Cierra las almohadillas de forma controlada evitando rebotes en apertura.",
                ),
                ex(
                    id = "ex_hip_abduction",
                    name = "Hip Abduction (Machine)",
                    primary = MuscleGroup.ABDUCTORS,
                    equipment = EquipmentType.MACHINE,
                    instructions = "Separa rodillas hacia afuera manteniendo la pelvis estable contra el respaldo.",
                ),
                ex(
                    id = "ex_kb_swing",
                    name = "Kettlebell Swing",
                    primary = MuscleGroup.FULL_BODY,
                    equipment = EquipmentType.KETTLEBELL,
                    instructions = "Impulsa con extensión explosiva de cadera; los brazos solo guían la pesa.",
                    secondary = setOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS),
                ),
                ex(
                    id = "ex_farmers_walk",
                    name = "Farmer's Walk",
                    primary = MuscleGroup.FOREARMS,
                    equipment = EquipmentType.DUMBBELL,
                    tracking = ExerciseTrackingType.WEIGHT_DURATION,
                    instructions = "Camina a paso firme con hombros atrás, cuello largo y agarre fuerte.",
                    secondary = setOf(MuscleGroup.CORE, MuscleGroup.UPPER_BACK),
                ),
            )

        private fun ex(
            id: String,
            name: String,
            primary: MuscleGroup,
            equipment: EquipmentType,
            instructions: String,
            tracking: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            secondary: Set<MuscleGroup> = emptySet(),
        ): ExerciseDefinition =
            ExerciseDefinition(
                exerciseId = id,
                name = name,
                primaryMuscle = primary,
                secondaryMuscles = secondary,
                equipment = equipment,
                trackingType = tracking,
                isCustom = false,
                instructions = instructions,
            )
    }
}
