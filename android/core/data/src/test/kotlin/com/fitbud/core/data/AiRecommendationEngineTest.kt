package com.fitbud.core.data

import com.fitbud.core.data.ai.AiRecommendationEngine
import com.fitbud.core.data.ai.AiRecommendationRequest
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AiRecommendationEngineTest {
    private val engine = AiRecommendationEngine()

    private fun baseRequest(
        excludedCourses: Set<String> = emptySet(),
        excludedTitles: Set<String> = emptySet(),
        preferredModality: String? = null,
        seed: Int = 0,
    ): AiRecommendationRequest =
        AiRecommendationRequest(
            ageYears = 34,
            weightKg = 78.0,
            restingHrBpm = 56,
            maxHrBpm = 186,
            sleepMinutes = 450,
            sleepQualityLabel = "Óptimo",
            hrvRmssdMillis = 48.0,
            recentSessionsSummary = emptyList(),
            availableCourses =
                listOf(
                    "course_1" to "Lago Alpino 5K",
                    "course_2" to "Fiordo Nórdico 2K",
                    "course_3" to "Intervalos Bahía",
                ),
            availableExercises =
                listOf(
                    Triple("ex_bench", "Bench Press", "CHEST"),
                    Triple("ex_ohp", "Overhead Press", "SHOULDERS"),
                    Triple("ex_row", "Barbell Row", "BACK"),
                    Triple("ex_squat", "Back Squat", "LEGS"),
                    Triple("ex_plank", "Plank", "CORE"),
                ),
            excludedCourseIds = excludedCourses,
            excludedTitles = excludedTitles,
            preferredModality = preferredModality,
            variationSeed = seed,
        )

    @Test
    fun `consecutive local recommendations rotate modalities and never repeat recent titles`() =
        runTest {
            val seenTitles = mutableSetOf<String>()
            val excludedCourses = mutableSetOf<String>()
            val excludedTitles = mutableSetOf<String>()

            repeat(5) { step ->
                val mod = if (step % 2 == 0) "ROWING" else "STRENGTH"
                val decision =
                    engine.generateDailyRecommendation(
                        request =
                            baseRequest(
                                excludedCourses = excludedCourses,
                                excludedTitles = excludedTitles,
                                preferredModality = mod,
                                seed = step,
                            ),
                        geminiApiKey = "",
                    )
                assertNotEquals("", decision.title)
                assertTrue(decision.title !in excludedTitles, "Repeated title '${decision.title}' at step $step")
                seenTitles.add(decision.title)
                excludedTitles.add(decision.title)
                decision.courseId?.let { excludedCourses.add(it) }
            }
            assertEquals(5, seenTitles.size)
        }
}
