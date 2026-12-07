package com.fitbud.core.data.ai

import com.fitbud.core.domain.courses.CourseBlock
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.WorkoutModality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

enum class RowingAiGoal {
    INTERVALS_HIIT,
    AEROBIC_ENDURANCE,
    POWER_THRESHOLD,
    PYRAMID_FARTLEK,
    ACTIVE_RECOVERY,
}

data class AiRowingCourseRequest(
    val goal: RowingAiGoal,
    val progressionType: CourseProgressionType,
    val targetValue: Double,
    val difficulty: CourseDifficulty,
    val sceneryTheme: SceneryTheme,
    val userMaxHrBpm: Int = DEFAULT_MAX_HR_BPM,
    val restingHrBpm: Int = DEFAULT_RESTING_HR_BPM,
    val recentSessionsSummary: List<String> = emptyList(),
    val customNotes: String = "",
) {
    companion object {
        private const val DEFAULT_MAX_HR_BPM = 185
        private const val DEFAULT_RESTING_HR_BPM = 60
    }
}

data class GeneratedRowingCourseResult(
    val course: MachineCourse,
    val sourceLabel: String,
)

@Serializable
private data class GeminiCoursePayload(
    val title: String = "",
    val description: String = "",
    val blocks: List<GeminiBlockPayload> = emptyList(),
)

@Serializable
private data class GeminiBlockPayload(
    val label: String = "",
    val fraction: Double = DEFAULT_BLOCK_FRACTION,
    val normalizedIntensity: Double = DEFAULT_BLOCK_INTENSITY,
    val minCadenceSpm: Double = DEFAULT_MIN_CADENCE,
    val maxCadenceSpm: Double = DEFAULT_MAX_CADENCE,
    val cueText: String = "",
) {
    companion object {
        private const val DEFAULT_BLOCK_FRACTION = 0.25
        private const val DEFAULT_BLOCK_INTENSITY = 0.55
        private const val DEFAULT_MIN_CADENCE = 22.0
        private const val DEFAULT_MAX_CADENCE = 26.0
    }
}

private data class BlockBlueprint(
    val label: String,
    val fraction: Double,
    val intensity: Double,
    val cadenceRange: ClosedRange<Double>,
    val cueText: String,
)

/**
 * Generates adaptive multi-block rowing courses (`MachineCourse`) via Gemini when configured
 * or via a deterministic profile-aware local workout designer offline.
 */
@Singleton
class AiRowingCourseGenerator
    @Inject
    constructor() {
        private val json =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }

        suspend fun generateCourse(
            request: AiRowingCourseRequest,
            geminiApiKey: String,
        ): GeneratedRowingCourseResult =
            withContext(Dispatchers.IO) {
                val cloudCourse =
                    if (geminiApiKey.isNotBlank()) {
                        tryGeminiCloud(request, geminiApiKey)
                    } else {
                        null
                    }
                if (cloudCourse != null) {
                    GeneratedRowingCourseResult(course = cloudCourse, sourceLabel = "IA Gemini")
                } else {
                    GeneratedRowingCourseResult(
                        course = buildLocalAiCourse(request),
                        sourceLabel = "IA FitBud Local",
                    )
                }
            }

        private fun tryGeminiCloud(
            request: AiRowingCourseRequest,
            apiKey: String,
        ): MachineCourse? =
            runCatching {
                val prompt = buildPrompt(request)
                val escapedPrompt =
                    prompt
                        .replace("\\", "\\\\")
                        .replace("\"", "\\\"")
                        .replace("\n", "\\n")
                val bodyJson =
                    """
                    {
                      "contents": [{"parts": [{"text": "$escapedPrompt"}]}],
                      "generationConfig": {
                        "responseMimeType": "application/json",
                        "temperature": 0.55
                      }
                    }
                    """.trimIndent()
                val endpoint = "$GEMINI_ENDPOINT?key=$apiKey"
                val conn =
                    (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = TIMEOUT_MS
                        readTimeout = TIMEOUT_MS
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in HTTP_OK_START..HTTP_OK_END) {
                    val raw = conn.inputStream.bufferedReader().use { it.readText() }
                    parseGeminiCourse(raw, request)
                } else {
                    null
                }
            }.getOrNull()

        private fun parseGeminiCourse(
            rawResponse: String,
            request: AiRowingCourseRequest,
        ): MachineCourse? {
            val root = json.parseToJsonElement(rawResponse).jsonObject
            val text =
                root["candidates"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("parts")
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.content
                    ?: return null
            val payload = json.decodeFromString<GeminiCoursePayload>(text)
            val blueprints =
                payload.blocks
                    .filter { it.fraction > MIN_VALID_FRACTION }
                    .take(MAX_COURSE_BLOCKS)
                    .map { block ->
                        val minSpm = block.minCadenceSpm.coerceIn(MIN_CADENCE_LIMIT, MAX_CADENCE_LIMIT)
                        val maxSpm = block.maxCadenceSpm.coerceIn(minSpm + 1.0, MAX_CADENCE_BOUND)
                        BlockBlueprint(
                            label = block.label.ifBlank { "Tramo IA" },
                            fraction = block.fraction,
                            intensity = block.normalizedIntensity.coerceIn(MIN_INTENSITY, MAX_INTENSITY),
                            cadenceRange = minSpm..maxSpm,
                            cueText = block.cueText.ifBlank { "Mantén técnica limpia y palada fluida." },
                        )
                    }
            return if (blueprints.size < MIN_COURSE_BLOCKS) {
                null
            } else {
                assembleCourse(
                    request = request,
                    title = payload.title.ifBlank { defaultCourseTitle(request) },
                    description = payload.description.ifBlank { defaultCourseDescription(request) },
                    blueprints = blueprints,
                )
            }
        }

        private fun buildLocalAiCourse(request: AiRowingCourseRequest): MachineCourse {
            val intensityBias =
                when (request.difficulty) {
                    CourseDifficulty.BEGINNER -> -DIFFICULTY_BIAS
                    CourseDifficulty.INTERMEDIATE -> 0.0
                    CourseDifficulty.ADVANCED -> DIFFICULTY_BIAS
                }
            val rawTemplates = GOAL_BLUEPRINTS[request.goal].orEmpty()
            val adjusted =
                rawTemplates.map { bp ->
                    bp.copy(intensity = (bp.intensity + intensityBias).coerceIn(MIN_INTENSITY, MAX_INTENSITY))
                }
            return assembleCourse(
                request = request,
                title = defaultCourseTitle(request),
                description = defaultCourseDescription(request),
                blueprints = adjusted,
            )
        }

        companion object {
            private const val GEMINI_ENDPOINT =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
            private const val TIMEOUT_MS = 10_000
            private const val HTTP_OK_START = 200
            private const val HTTP_OK_END = 299
            private const val MIN_COURSE_BLOCKS = 3
            private const val MAX_COURSE_BLOCKS = 7
            private const val MIN_VALID_FRACTION = 0.01
            private const val MIN_INTENSITY = 0.15
            private const val MAX_INTENSITY = 0.95
            private const val DIFFICULTY_BIAS = 0.10
            private const val MIN_CADENCE_LIMIT = 15.0
            private const val MAX_CADENCE_LIMIT = 36.0
            private const val MAX_CADENCE_BOUND = 40.0

            private val GOAL_BLUEPRINTS: Map<RowingAiGoal, List<BlockBlueprint>> =
                mapOf(
                    RowingAiGoal.INTERVALS_HIIT to
                        listOf(
                            BlockBlueprint("Calentamiento", 0.16, 0.28, 19.0..22.0, "Despierta piernas y cadencia."),
                            BlockBlueprint("Sprint 1", 0.12, 0.78, 28.0..32.0, "Empuje explosivo y retorno rápido."),
                            BlockBlueprint("Recuperación 1", 0.12, 0.30, 18.0..21.0, "Suelta hombros y regula pulso."),
                            BlockBlueprint("Sprint 2", 0.14, 0.85, 30.0..34.0, "Máxima potencia sostenida."),
                            BlockBlueprint("Recuperación 2", 0.12, 0.32, 18.0..21.0, "Respira y prepara el cierre."),
                            BlockBlueprint("Sprint Final", 0.18, 0.88, 30.0..35.0, "Cierre intenso con técnica firme."),
                            BlockBlueprint("Enfriamiento", 0.16, 0.22, 16.0..20.0, "Baja pulsaciones gradualmente."),
                        ),
                    RowingAiGoal.AEROBIC_ENDURANCE to
                        listOf(
                            BlockBlueprint("Inicio aeróbico", 0.20, 0.32, 19.0..22.0, "Encuentra ritmo constante."),
                            BlockBlueprint("Base Zona 2", 0.35, 0.48, 21.0..24.0, "Respiración nasal y empuje limpio."),
                            BlockBlueprint("Progresivo Zona 3", 0.30, 0.60, 23.0..26.0, "Sube carga sin romper forma."),
                            BlockBlueprint("Vuelta a la calma", 0.15, 0.24, 17.0..20.0, "Relaja agarre y espalda."),
                        ),
                    RowingAiGoal.POWER_THRESHOLD to
                        listOf(
                            BlockBlueprint("Activación", 0.15, 0.34, 20.0..22.0, "Conecta piernas antes de brazos."),
                            BlockBlueprint("Bloque Umbral 1", 0.30, 0.72, 25.0..28.0, "Alta carga y cadencia estable."),
                            BlockBlueprint("Transición media", 0.15, 0.45, 20.0..23.0, "Mantén watts constantes."),
                            BlockBlueprint("Bloque Umbral 2", 0.25, 0.78, 26.0..30.0, "Sostén la potencia objetivo."),
                            BlockBlueprint("Descompresión", 0.15, 0.25, 17.0..20.0, "Descarga tensión lumbar."),
                        ),
                    RowingAiGoal.PYRAMID_FARTLEK to
                        listOf(
                            BlockBlueprint("Base inicial", 0.15, 0.30, 19.0..22.0, "Ritmo suave de apertura."),
                            BlockBlueprint("Escalón medio", 0.18, 0.55, 23.0..26.0, "Acelera transición de manos."),
                            BlockBlueprint("Pico de pirámide", 0.24, 0.84, 28.0..33.0, "Máxima tracción en la cima."),
                            BlockBlueprint("Descenso", 0.25, 0.52, 22.0..25.0, "Controla el ritmo al bajar."),
                            BlockBlueprint("Enfriamiento", 0.18, 0.22, 17.0..20.0, "Cierre progresivo y relajado."),
                        ),
                    RowingAiGoal.ACTIVE_RECOVERY to
                        listOf(
                            BlockBlueprint("Movilidad", 0.25, 0.22, 17.0..20.0, "Amplitud completa sin tensión."),
                            BlockBlueprint("Flujo Z1", 0.50, 0.34, 19.0..22.0, "Oxigenación continua y fluida."),
                            BlockBlueprint("Cierre suave", 0.25, 0.20, 16.0..19.0, "Finaliza con pulsaciones bajas."),
                        ),
                )
        }
    }

private const val MAX_RECENT_SESSIONS = 4
private const val MIN_VALID_FRACTION_HELPER = 0.01
private const val MIN_INTENSITY_HELPER = 0.15
private const val MAX_INTENSITY_HELPER = 0.95
private const val MIN_SAFE_TARGET = 60.0
private const val MIN_OFFSET_STEP = 1.0
private const val ID_SUFFIX_LENGTH = 8
private const val SECONDS_PER_MINUTE = 60.0

private fun buildPrompt(request: AiRowingCourseRequest): String {
    val targetDesc = formatCourseTargetSummary(request)
    val recent =
        request.recentSessionsSummary
            .take(MAX_RECENT_SESSIONS)
            .joinToString("; ")
            .ifBlank { "Sin sesiones previas" }
    val notes = request.customNotes.trim().ifBlank { "Ninguna" }
    return "Eres entrenador experto de remo indoor. Genera un recorrido de resistencia automática. " +
        "Objetivo=${request.goal.name}, Modalidad=${request.progressionType.name}, " +
        "Meta=$targetDesc, Dificultad=${request.difficulty.name}, " +
        "FCMax=${request.userMaxHrBpm}, FCReposo=${request.restingHrBpm}, " +
        "Historial=[$recent], Notas='$notes'. " +
        "Devuelve JSON estricto con: title (corto en espanol), description (1 frase en espanol), " +
        "blocks (lista de 4 a 7 bloques con label, fraction > 0, " +
        "normalizedIntensity en 0.15..0.95, minCadenceSpm, maxCadenceSpm, cueText en espanol)."
}

private fun assembleCourse(
    request: AiRowingCourseRequest,
    title: String,
    description: String,
    blueprints: List<BlockBlueprint>,
): MachineCourse {
    val safeTarget = request.targetValue.coerceAtLeast(MIN_SAFE_TARGET)
    val blocks = buildContiguousBlocks(blueprints, safeTarget)
    val shortId = UUID.randomUUID().toString().replace("-", "").take(ID_SUFFIX_LENGTH)
    return MachineCourse(
        courseId = "course_ai_$shortId",
        title = title,
        description = description,
        modality = WorkoutModality.ROWING,
        progressionType = request.progressionType,
        totalTargetValue = safeTarget,
        difficulty = request.difficulty,
        mediaSource = SceneryMediaSource.Procedural2D(request.sceneryTheme),
        blocks = blocks,
    )
}

private fun buildContiguousBlocks(
    blueprints: List<BlockBlueprint>,
    totalTarget: Double,
): List<CourseBlock> {
    val sumFractions = blueprints.sumOf { it.fraction.coerceAtLeast(MIN_VALID_FRACTION_HELPER) }
    val result = ArrayList<CourseBlock>(blueprints.size)
    var cursor = 0.0
    val lastIndex = blueprints.lastIndex
    blueprints.forEachIndexed { idx, bp ->
        val remainingBeforeLast = (lastIndex - idx) * MIN_OFFSET_STEP
        val rawEnd =
            if (idx == lastIndex) {
                totalTarget
            } else {
                cursor + (bp.fraction.coerceAtLeast(MIN_VALID_FRACTION_HELPER) / sumFractions) * totalTarget
            }
        val endOffset =
            if (idx == lastIndex) {
                totalTarget
            } else {
                rawEnd.coerceIn(cursor + MIN_OFFSET_STEP, totalTarget - remainingBeforeLast)
            }
        result.add(
            CourseBlock(
                blockIndex = idx,
                label = bp.label,
                startOffset = cursor,
                endOffset = endOffset,
                normalizedIntensity = bp.intensity.coerceIn(MIN_INTENSITY_HELPER, MAX_INTENSITY_HELPER),
                targetCadenceSpmRange = bp.cadenceRange,
                cueText = bp.cueText,
            ),
        )
        cursor = endOffset
    }
    return result
}

private fun defaultCourseTitle(request: AiRowingCourseRequest): String {
    val goalTag =
        when (request.goal) {
            RowingAiGoal.INTERVALS_HIIT -> "HIIT IA"
            RowingAiGoal.AEROBIC_ENDURANCE -> "Fondo IA"
            RowingAiGoal.POWER_THRESHOLD -> "Umbral IA"
            RowingAiGoal.PYRAMID_FARTLEK -> "Pirámide IA"
            RowingAiGoal.ACTIVE_RECOVERY -> "Regenerativo IA"
        }
    return "$goalTag · ${formatCourseTargetSummary(request)}"
}

private fun defaultCourseDescription(request: AiRowingCourseRequest): String {
    val noteSuffix =
        request.customNotes
            .trim()
            .takeIf { it.isNotEmpty() }
            ?.let { " Enfoque: $it." }
            .orEmpty()
    return "Recorrido automático generado con IA adaptado a tu FC máx " +
        "${request.userMaxHrBpm} bpm y nivel ${request.difficulty.name.lowercase()}.$noteSuffix"
}

private fun formatCourseTargetSummary(request: AiRowingCourseRequest): String =
    if (request.progressionType == CourseProgressionType.DISTANCE_BASED) {
        "${request.targetValue.roundToInt()} m"
    } else {
        val mins = (request.targetValue / SECONDS_PER_MINUTE).roundToInt().coerceAtLeast(1)
        "$mins min"
    }
