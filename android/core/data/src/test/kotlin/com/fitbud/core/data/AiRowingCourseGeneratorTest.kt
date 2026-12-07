package com.fitbud.core.data

import com.fitbud.core.data.ai.AiRowingCourseGenerator
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.ai.RowingAiGoal
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.CourseResistanceController
import com.fitbud.core.domain.courses.SceneryTheme
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AiRowingCourseGeneratorTest {
    @Test
    fun `all goals difficulties and progression modes produce valid contiguous rowing courses`() =
        runTest {
            val generator = AiRowingCourseGenerator()
            for (goal in RowingAiGoal.entries) {
                for (progression in CourseProgressionType.entries) {
                    val target =
                        if (progression == CourseProgressionType.DISTANCE_BASED) 2000.0 else 900.0
                    val result =
                        generator.generateCourse(
                            request =
                                AiRowingCourseRequest(
                                    goal = goal,
                                    progressionType = progression,
                                    targetValue = target,
                                    difficulty = CourseDifficulty.INTERMEDIATE,
                                    sceneryTheme = SceneryTheme.ALPINE_LAKE,
                                ),
                            geminiApiKey = "",
                        )
                    val course = result.course
                    assertTrue(course.courseId.startsWith("course_ai_"))
                    assertTrue(course.blocks.size >= 3)
                    assertEquals(0.0, course.blocks.first().startOffset)
                    assertEquals(target, course.blocks.last().endOffset)
                    assertTrue(course.blocks.all { it.normalizedIntensity in 0.15..0.95 })
                }
            }
        }

    @Test
    fun `generated hiit course drives automatic resistance changes across blocks`() =
        runTest {
            val generator = AiRowingCourseGenerator()
            val course =
                generator.generateCourse(
                    request =
                        AiRowingCourseRequest(
                            goal = RowingAiGoal.INTERVALS_HIIT,
                            progressionType = CourseProgressionType.DISTANCE_BASED,
                            targetValue = 2000.0,
                            difficulty = CourseDifficulty.ADVANCED,
                            sceneryTheme = SceneryTheme.NORDIC_FJORD,
                        ),
                    geminiApiKey = "",
                ).course

            val controller = CourseResistanceController(minLevel = 1, maxLevel = 16)
            val levelsAcrossBlocks =
                course.blocks.map { block ->
                    val midpoint = (block.startOffset + block.endOffset) / 2.0
                    controller.evaluate(course, midpoint, currentSpeedMps = 3.0).effectiveLevel
                }
            assertTrue(levelsAcrossBlocks.toSet().size >= 3) {
                "Expected AI HIIT course to adjust resistance across blocks, got $levelsAcrossBlocks"
            }
        }
}
