package com.fitbud.core.domain.courses

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

class CourseResistanceControllerTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val vectors =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "domain-strength-and-courses/strength-and-courses-vectors.json").readText(),
            ).jsonObject
            .getValue("courseResistanceVectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    @Test
    fun `intensity mapping vectors pass for ProForm and FTMS ranges`() {
        listOf("CRS-MAP-01", "CRS-MAP-02").forEach { id ->
            val obj = vectors.getValue(id).jsonObject
            val controller =
                CourseResistanceController(
                    minLevel = obj.getValue("minLevel").jsonPrimitive.int,
                    maxLevel = obj.getValue("maxLevel").jsonPrimitive.int,
                )
            obj.getValue("cases").jsonArray.forEach { caseEl ->
                val caseObj = caseEl.jsonObject
                val intensity = caseObj.getValue("normalizedIntensity").jsonPrimitive.double
                val expectedBase = caseObj.getValue("expectedBaseLevel").jsonPrimitive.int
                assertEquals(expectedBase, controller.mapNormalizedIntensity(intensity), id)
            }
        }
    }

    @Test
    fun `smart adjust persists across blocks clamps at limits and resets`() {
        val obj = vectors.getValue("CRS-SMART-01").jsonObject
        val controller =
            CourseResistanceController(
                minLevel = obj.getValue("minLevel").jsonPrimitive.int,
                maxLevel = obj.getValue("maxLevel").jsonPrimitive.int,
            )
        var currentIntensity = 0.0
        obj.getValue("steps").jsonArray.forEach { stepEl ->
            val step = stepEl.jsonObject
            when (step.getValue("action").jsonPrimitive.content) {
                "ENTER_BLOCK" -> currentIntensity = step.getValue("normalizedIntensity").jsonPrimitive.double
                "ADJUST" -> controller.adjustOffset(step.getValue("delta").jsonPrimitive.int)
                "RESET_OFFSET" -> controller.resetOffset()
            }
            val base = controller.mapNormalizedIntensity(currentIntensity)
            val effective = (base + controller.currentOffsetSteps()).coerceIn(1, 24)
            assertEquals(step.getValue("expectedBase").jsonPrimitive.int, base)
            assertEquals(step.getValue("expectedOffset").jsonPrimitive.int, controller.currentOffsetSteps())
            assertEquals(step.getValue("expectedEffective").jsonPrimitive.int, effective)
        }
    }

    @Test
    fun `countdown vectors trigger at 5s and stay silent when stopped`() {
        val obj = vectors.getValue("CRS-COUNTDOWN-01").jsonObject
        val controller = CourseResistanceController(minLevel = 1, maxLevel = 24)
        obj.getValue("cases").jsonArray.forEach { caseEl ->
            verifyCountdownCase(controller, caseEl.jsonObject)
        }
    }

    private fun verifyCountdownCase(
        controller: CourseResistanceController,
        c: JsonObject,
    ) {
        val progression = CourseProgressionType.valueOf(c.getValue("progressionType").jsonPrimitive.content)
        val progress =
            if (progression == CourseProgressionType.TIME_BASED) {
                c.getValue("currentActiveSeconds").jsonPrimitive.double
            } else {
                c.getValue("currentDistanceMeters").jsonPrimitive.double
            }
        val result =
            controller.evaluateCountdown(
                CountdownInput(
                    progressionType = progression,
                    blockEndOffset = c.getValue("blockEndOffset").jsonPrimitive.double,
                    currentProgress = progress,
                    currentSpeedMps = c["currentSpeedMps"]?.jsonPrimitive?.double,
                    currentEffectiveLevel = c.getValue("currentEffectiveLevel").jsonPrimitive.int,
                    nextBlockIndex = 1,
                    nextBaseLevel = c.getValue("nextEffectiveLevel").jsonPrimitive.int,
                    nextEffectiveLevel = c.getValue("nextEffectiveLevel").jsonPrimitive.int,
                ),
            )
        if (c.getValue("expectedShouldNotify").jsonPrimitive.boolean) {
            assertNotNull(result)
            assertEquals(c.getValue("expectedSecondsRemaining").jsonPrimitive.double, result!!.secondsRemaining, 1e-6)
        } else {
            assertNull(result)
        }
    }
}
