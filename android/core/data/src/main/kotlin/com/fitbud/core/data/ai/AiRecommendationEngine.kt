package com.fitbud.core.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class AiRecommendationRequest(
    val ageYears: Int?,
    val weightKg: Double?,
    val restingHrBpm: Int,
    val maxHrBpm: Int,
    val sleepMinutes: Int?,
    val sleepQualityLabel: String?,
    val hrvRmssdMillis: Double?,
    val recentSessionsSummary: List<String>,
    val availableCourses: List<Pair<String, String>>,
    val availableExercises: List<Triple<String, String, String>>,
    val excludedCourseIds: Set<String> = emptySet(),
    val excludedTitles: Set<String> = emptySet(),
    val preferredModality: String? = null,
    val variationSeed: Int = 0,
    val readinessScore: Int? = null,
    val acwr: Double? = null,
)

data class AiRecommendationDecision(
    val modality: String,
    val courseId: String?,
    val exerciseIds: List<String>,
    val title: String,
    val reason: String,
    val sourceLabel: String,
)

@Serializable
private data class GeminiRecommendationPayload(
    val modality: String = "STRENGTH",
    val courseId: String? = null,
    val exerciseIds: List<String> = emptyList(),
    val title: String = "",
    val reason: String = "",
)

private data class StrengthFocusTemplate(
    val title: String,
    val muscles: Set<String>,
)

@Singleton
class AiRecommendationEngine
    @Inject
    constructor() {
        private val json =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }

        suspend fun generateDailyRecommendation(
            request: AiRecommendationRequest,
            geminiApiKey: String,
        ): AiRecommendationDecision =
            withContext(Dispatchers.IO) {
                if (geminiApiKey.isNotBlank()) {
                    val cloudDecision = tryGeminiCloud(request, geminiApiKey)
                    if (cloudDecision != null) {
                        return@withContext cloudDecision
                    }
                }
                buildProfileAwareFallback(request)
            }

        private fun tryGeminiCloud(
            request: AiRecommendationRequest,
            apiKey: String,
        ): AiRecommendationDecision? =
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
                        "temperature": 0.75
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
                if (conn.responseCode !in HTTP_OK_START..HTTP_OK_END) return@runCatching null
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                parseGeminiResponse(raw, request)
            }.getOrNull()

        private fun parseGeminiResponse(
            rawResponse: String,
            request: AiRecommendationRequest,
        ): AiRecommendationDecision? {
            val root = json.parseToJsonElement(rawResponse).jsonObject
            val rawText =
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
            val cleanedJson = rawText?.let(::stripMarkdownFences)
            return cleanedJson?.let {
                mapGeminiPayload(
                    json.decodeFromString<GeminiRecommendationPayload>(it),
                    request,
                )
            }
        }

        private fun mapGeminiPayload(
            parsed: GeminiRecommendationPayload,
            request: AiRecommendationRequest,
        ): AiRecommendationDecision? {
            val validCourses = request.availableCourses.map { it.first }.toSet()
            val validExercises = request.availableExercises.map { it.first }.toSet()
            val filteredIds = parsed.exerciseIds.filter { it in validExercises }.take(RECOMMENDED_EXERCISE_COUNT)
            val titleRepeated = parsed.title.isNotBlank() && parsed.title in request.excludedTitles
            return when {
                titleRepeated -> null
                parsed.modality.equals("ROWING", ignoreCase = true) &&
                    parsed.courseId in validCourses &&
                    parsed.courseId !in request.excludedCourseIds ->
                    AiRecommendationDecision(
                        modality = "ROWING",
                        courseId = parsed.courseId,
                        exerciseIds = emptyList(),
                        title = parsed.title.ifBlank { "Sesión de remo recomendada" },
                        reason = parsed.reason.ifBlank { "Adaptada a tu perfil y recuperación diaria." },
                        sourceLabel = "FitBud IA",
                    )
                filteredIds.isNotEmpty() ->
                    AiRecommendationDecision(
                        modality = "STRENGTH",
                        courseId = null,
                        exerciseIds = filteredIds,
                        title = parsed.title.ifBlank { "Rutina personalizada" },
                        reason = parsed.reason.ifBlank { "Diseñada en tiempo real según tu perfil." },
                        sourceLabel = "FitBud IA",
                    )
                else -> null
            }
        }

        private fun stripMarkdownFences(text: String): String? {
            val trimmed = text.trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            return if (start in 0..<end) trimmed.substring(start, end + 1) else null
        }

        private fun buildPrompt(request: AiRecommendationRequest): String {
            val coursesStr = request.availableCourses.joinToString(", ") { "${it.first}:${it.second}" }
            val exStr =
                request.availableExercises
                    .take(MAX_EXERCISES_IN_PROMPT)
                    .joinToString(", ") { "${it.first}:${it.second}(${it.third})" }
            val recent =
                request.recentSessionsSummary
                    .take(MAX_RECENT_SESSIONS)
                    .joinToString("; ")
                    .ifBlank { "Sin historial" }
            val age = request.ageYears ?: DEFAULT_AGE_YEARS
            val weight = request.weightKg ?: DEFAULT_WEIGHT_KG.toDouble()
            val excludedNote =
                if (request.excludedTitles.isNotEmpty()) {
                    " Evita repetir estos títulos: [${request.excludedTitles.joinToString(", ")}]."
                } else {
                    ""
                }
            val modHint = request.preferredModality?.let { " Prioriza modalidad=$it." }.orEmpty()
            val readinessHint =
                request.readinessScore?.let { score ->
                    val acwrText = request.acwr?.let { ", acwr=%.2f".format(it) }.orEmpty()
                    " Readiness=$score/100$acwrText."
                }.orEmpty()
            return "Eres entrenador FitBud. Perfil: edad=$age, " +
                "pesoKg=$weight, fcReposo=${request.restingHrBpm}, " +
                "fcMax=${request.maxHrBpm}, suenoMin=${request.sleepMinutes ?: NO_DATA_VALUE}, " +
                "hrv=${request.hrvRmssdMillis ?: NO_DATA_VALUE.toDouble()}.$readinessHint Recientes: [$recent]. " +
                "Recorridos remo: [$coursesStr]. Ejercicios fuerza: [$exStr].$excludedNote$modHint " +
                "Devuelve JSON estricto con campos: modality (ROWING o STRENGTH), " +
                "courseId (si ROWING), exerciseIds (4 ids si STRENGTH), title (corto en espanol), " +
                "reason (1 frase en espanol)."
        }

        private fun buildProfileAwareFallback(request: AiRecommendationRequest): AiRecommendationDecision {
            val lowRecovery =
                (request.sleepMinutes != null && request.sleepMinutes < LOW_SLEEP_MIN) ||
                    (request.hrvRmssdMillis != null && request.hrvRmssdMillis < LOW_HRV_MS) ||
                    (request.readinessScore != null && request.readinessScore < LOW_READINESS_SCORE) ||
                    (request.acwr != null && request.acwr > HIGH_ACWR_THRESHOLD)
            val lastWasRowing =
                request.recentSessionsSummary.firstOrNull()?.startsWith("ROWING") == true
            val recommendRowing =
                when {
                    request.availableCourses.isEmpty() -> false
                    request.preferredModality == "ROWING" -> true
                    request.preferredModality == "STRENGTH" -> request.availableExercises.isEmpty()
                    else -> !lastWasRowing || lowRecovery
                }

            return if (recommendRowing) {
                buildRowingDecision(request, lowRecovery)
            } else {
                buildStrengthDecision(request)
            }
        }

        private fun buildRowingDecision(
            request: AiRecommendationRequest,
            lowRecovery: Boolean,
        ): AiRecommendationDecision {
            val novelCourses =
                request.availableCourses.filter { (id, title) ->
                    id !in request.excludedCourseIds && title !in request.excludedTitles
                }
            val candidates = novelCourses.ifEmpty { request.availableCourses }
            val safeIndex = request.variationSeed.mod(candidates.size.coerceAtLeast(1))
            val course =
                if (lowRecovery && novelCourses.isNotEmpty()) {
                    candidates.first()
                } else {
                    candidates[safeIndex]
                }
            val recoveryHint =
                when {
                    lowRecovery && request.readinessScore != null ->
                        "Preparación ${request.readinessScore}/100: remo aeróbico controlado."
                    lowRecovery -> "Recuperación ajustada hoy: remo aeróbico controlado."
                    request.readinessScore != null ->
                        "Preparación ${request.readinessScore}/100 y FC reposo ${request.restingHrBpm} bpm."
                    request.sleepQualityLabel != null ->
                        "Sueño ${request.sleepQualityLabel.lowercase()} y FC reposo ${request.restingHrBpm} bpm."
                    else ->
                        "Sesión aeróbica optimizada para tu zona cardíaca (FC máx ${request.maxHrBpm} bpm)."
                }
            return AiRecommendationDecision(
                modality = "ROWING",
                courseId = course.first,
                exerciseIds = emptyList(),
                title = course.second,
                reason = recoveryHint,
                sourceLabel = "Plan sugerido",
            )
        }

        private fun buildStrengthDecision(request: AiRecommendationRequest): AiRecommendationDecision {
            val templates = STRENGTH_TEMPLATES
            val freshTemplates = templates.filterNot { it.title in request.excludedTitles }.ifEmpty { templates }
            val chosenTemplate = freshTemplates[request.variationSeed.mod(freshTemplates.size)]
            val pool =
                request.availableExercises
                    .filter { it.third in chosenTemplate.muscles }
                    .ifEmpty { request.availableExercises }
            val step = ((request.variationSeed * STRENGTH_POOL_STEP) % pool.size.coerceAtLeast(1)).coerceAtLeast(0)
            val rotated = pool.drop(step) + pool.take(step)
            val picked = rotated.shuffled().take(RECOMMENDED_EXERCISE_COUNT).map { it.first }
            val displayWeight = request.weightKg?.toInt() ?: DEFAULT_WEIGHT_KG
            return AiRecommendationDecision(
                modality = "STRENGTH",
                courseId = null,
                exerciseIds = picked,
                title = chosenTemplate.title,
                reason = "Adaptada a $displayWeight kg y FC reposo ${request.restingHrBpm} bpm.",
                sourceLabel = "Plan sugerido",
            )
        }

        companion object {
            private const val GEMINI_ENDPOINT =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
            private const val TIMEOUT_MS = 8_000
            private const val HTTP_OK_START = 200
            private const val HTTP_OK_END = 299
            private const val LOW_SLEEP_MIN = 360
            private const val LOW_HRV_MS = 28.0
            private const val LOW_READINESS_SCORE = 50
            private const val HIGH_ACWR_THRESHOLD = 1.4
            private const val DEFAULT_AGE_YEARS = 35
            private const val DEFAULT_WEIGHT_KG = 75
            private const val NO_DATA_VALUE = -1
            private const val MAX_EXERCISES_IN_PROMPT = 28
            private const val MAX_RECENT_SESSIONS = 5
            private const val RECOMMENDED_EXERCISE_COUNT = 4
            private const val STRENGTH_POOL_STEP = 3

            private val STRENGTH_TEMPLATES =
                listOf(
                    StrengthFocusTemplate("Fuerza Empuje & Core", setOf("CHEST", "SHOULDERS", "TRICEPS", "CORE")),
                    StrengthFocusTemplate("Fuerza Tirón & Espalda", setOf("BACK", "BICEPS", "FOREARMS", "CORE")),
                    StrengthFocusTemplate("Pierna & Potencia", setOf("LEGS", "GLUTES", "CALVES", "CORE")),
                    StrengthFocusTemplate("Tren Superior Completo", setOf("CHEST", "BACK", "SHOULDERS")),
                    StrengthFocusTemplate("Full Body Metabólico", setOf("LEGS", "CHEST", "BACK", "CORE")),
                    StrengthFocusTemplate("Core & Estabilidad", setOf("CORE", "SHOULDERS", "GLUTES", "BACK")),
                )
        }
    }
