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
                        "temperature": 0.4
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
            val parsed = json.decodeFromString<GeminiRecommendationPayload>(text)
            val validCourses = request.availableCourses.map { it.first }.toSet()
            val validExercises = request.availableExercises.map { it.first }.toSet()
            val filteredIds = parsed.exerciseIds.filter { it in validExercises }.take(RECOMMENDED_EXERCISE_COUNT)
            return when {
                parsed.modality.equals("ROWING", ignoreCase = true) && parsed.courseId in validCourses ->
                    AiRecommendationDecision(
                        modality = "ROWING",
                        courseId = parsed.courseId,
                        exerciseIds = emptyList(),
                        title = parsed.title.ifBlank { "Sesión de remo recomendada" },
                        reason = parsed.reason.ifBlank { "Adaptada a tu perfil y recuperación diaria." },
                        sourceLabel = "IA Gemini",
                    )
                filteredIds.isNotEmpty() ->
                    AiRecommendationDecision(
                        modality = "STRENGTH",
                        courseId = null,
                        exerciseIds = filteredIds,
                        title = parsed.title.ifBlank { "Rutina IA personalizada" },
                        reason = parsed.reason.ifBlank { "Diseñada en tiempo real según tu perfil." },
                        sourceLabel = "IA Gemini",
                    )
                else -> null
            }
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
            return "Eres entrenador FitBud. Perfil: edad=$age, " +
                "pesoKg=$weight, fcReposo=${request.restingHrBpm}, " +
                "fcMax=${request.maxHrBpm}, suenoMin=${request.sleepMinutes ?: NO_DATA_VALUE}, " +
                "hrv=${request.hrvRmssdMillis ?: NO_DATA_VALUE.toDouble()}. Recientes: [$recent]. " +
                "Recorridos remo: [$coursesStr]. Ejercicios fuerza: [$exStr]. " +
                "Devuelve JSON estricto con campos: modality (ROWING o STRENGTH), " +
                "courseId (si ROWING), exerciseIds (4 ids si STRENGTH), title (corto en espanol), " +
                "reason (1 frase en espanol)."
        }

        private fun buildProfileAwareFallback(request: AiRecommendationRequest): AiRecommendationDecision {
            val lowRecovery =
                (request.sleepMinutes != null && request.sleepMinutes < LOW_SLEEP_MIN) ||
                    (request.hrvRmssdMillis != null && request.hrvRmssdMillis < LOW_HRV_MS)
            val lastWasRowing =
                request.recentSessionsSummary.firstOrNull()?.startsWith("ROWING") == true
            val recommendRowing =
                request.availableCourses.isNotEmpty() && (!lastWasRowing || lowRecovery)

            return if (recommendRowing) {
                val course =
                    if (lowRecovery) {
                        request.availableCourses.first()
                    } else {
                        request.availableCourses.random()
                    }
                val recoveryHint =
                    when {
                        lowRecovery -> "Recuperación ajustada hoy: remo aeróbico controlado."
                        request.sleepQualityLabel != null ->
                            "Sueño ${request.sleepQualityLabel.lowercase()} y FC reposo ${request.restingHrBpm} bpm."
                        else ->
                            "Ideal para tu perfil (FC máx ${request.maxHrBpm} bpm) tras tu última sesión."
                    }
                AiRecommendationDecision(
                    modality = "ROWING",
                    courseId = course.first,
                    exerciseIds = emptyList(),
                    title = course.second,
                    reason = recoveryHint,
                    sourceLabel = "Motor perfil local",
                )
            } else {
                val targetMuscles =
                    if (lastWasRowing) {
                        setOf("CHEST", "SHOULDERS", "TRICEPS", "CORE")
                    } else {
                        setOf("BACK", "LEGS", "BICEPS", "CORE")
                    }
                val pool =
                    request.availableExercises
                        .filter { it.third in targetMuscles }
                        .ifEmpty { request.availableExercises }
                val picked = pool.shuffled().take(RECOMMENDED_EXERCISE_COUNT).map { it.first }
                val title =
                    if (lastWasRowing) "Fuerza Empuje & Core" else "Fuerza Tirón & Pierna"
                val displayWeight = request.weightKg?.toInt() ?: DEFAULT_WEIGHT_KG
                val reason =
                    "Adaptada a $displayWeight kg y FC reposo ${request.restingHrBpm} bpm."
                AiRecommendationDecision(
                    modality = "STRENGTH",
                    courseId = null,
                    exerciseIds = picked,
                    title = title,
                    reason = reason,
                    sourceLabel = "Motor perfil local",
                )
            }
        }

        companion object {
            private const val GEMINI_ENDPOINT =
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
            private const val TIMEOUT_MS = 8_000
            private const val HTTP_OK_START = 200
            private const val HTTP_OK_END = 299
            private const val LOW_SLEEP_MIN = 360
            private const val LOW_HRV_MS = 28.0
            private const val DEFAULT_AGE_YEARS = 35
            private const val DEFAULT_WEIGHT_KG = 75
            private const val NO_DATA_VALUE = -1
            private const val MAX_EXERCISES_IN_PROMPT = 28
            private const val MAX_RECENT_SESSIONS = 5
            private const val RECOMMENDED_EXERCISE_COUNT = 4
        }
    }
