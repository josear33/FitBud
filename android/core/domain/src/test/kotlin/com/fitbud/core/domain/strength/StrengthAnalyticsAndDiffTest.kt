package com.fitbud.core.domain.strength

import com.fitbud.core.domain.model.SessionId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

class StrengthAnalyticsAndDiffTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val vectorsJson =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "domain-strength-and-courses/strength-and-courses-vectors.json").readText(),
            ).jsonObject

    @Test
    fun `strength analytics vectors from verification fixtures pass deterministically`() {
        val vectors = vectorsJson.getValue("strengthAnalyticsVectors").jsonArray
        vectors.forEach { element ->
            val obj = element.jsonObject
            when (obj.getValue("id").jsonPrimitive.content) {
                "STR-EPLEY-01" -> verifyEpley(obj)
                "STR-VOL-PR-01" -> verifyVolumeAndPrs(obj)
                "STR-UNIT-01" -> {
                    val kg = obj.getValue("kg").jsonPrimitive.double
                    val expectedLb = obj.getValue("expectedLbApprox").jsonPrimitive.double
                    assertEquals(expectedLb, StrengthAnalyticsEngine.kgToLb(kg), 1e-6)
                    assertEquals(kg, StrengthAnalyticsEngine.lbToKg(expectedLb), 1e-6)
                }

                "STR-DIFF-01" -> verifyRoutineDiff(obj)
            }
        }
    }

    @Test
    fun `rest timer reducer supports start tick adjust and skip`() {
        val started = RestTimerReducer.start("bench_press", 90)
        assertEquals(RestTimerState.Running("bench_press", 90, 90), started)

        val afterTick = RestTimerReducer.tick(started, elapsedSeconds = 30)
        assertEquals(RestTimerState.Running("bench_press", 90, 60), afterTick)

        val plus15 = RestTimerReducer.adjust(afterTick, deltaSeconds = 15)
        assertEquals(RestTimerState.Running("bench_press", 90, 75), plus15)

        val finished = RestTimerReducer.tick(plus15, elapsedSeconds = 75)
        assertEquals(RestTimerState.Finished("bench_press"), finished)

        assertEquals(RestTimerState.Idle, RestTimerReducer.skip())
    }

    private fun verifyEpley(obj: JsonObject) {
        obj.getValue("cases").jsonArray.forEach { caseEl ->
            val c = caseEl.jsonObject
            val weight = c.getValue("weightKg").jsonPrimitive.double
            val reps = c.getValue("reps").jsonPrimitive.int
            val expectedEl = c.getValue("expected1RmKg")
            val actual = StrengthAnalyticsEngine.estimateOneRepMaxKg(weight, reps)
            if (expectedEl is JsonNull) {
                assertNull(actual)
            } else {
                assertEquals(expectedEl.jsonPrimitive.double, actual!!, 1e-9)
            }
        }
    }

    private fun verifyVolumeAndPrs(obj: JsonObject) {
        val trackingType = ExerciseTrackingType.valueOf(obj.getValue("trackingType").jsonPrimitive.content)
        val bestObj = obj.getValue("historicalBest").jsonObject
        val historicalBest =
            ExerciseHistoricalBest(
                maxWeightKg = bestObj.getValue("maxWeightKg").jsonPrimitive.double,
                maxEstimated1RmKg = bestObj.getValue("maxEstimated1RmKg").jsonPrimitive.double,
                maxSetVolumeKg = bestObj.getValue("maxSetVolumeKg").jsonPrimitive.double,
            )

        var totalSessionVolume = 0.0
        obj.getValue("sets").jsonArray.forEachIndexed { idx, setEl ->
            val s = setEl.jsonObject
            val setLog =
                StrengthSetLog(
                    setId = "set-$idx",
                    orderIndex = idx,
                    setType = StrengthSetType.valueOf(s.getValue("setType").jsonPrimitive.content),
                    weightKg = s.getValue("weightKg").jsonPrimitive.double,
                    reps = s.getValue("reps").jsonPrimitive.int,
                    isCompleted = s.getValue("isCompleted").jsonPrimitive.boolean,
                )
            val vol = StrengthAnalyticsEngine.calculateSetVolumeKg(setLog, trackingType)
            totalSessionVolume += vol
            assertEquals(s.getValue("expectedVolumeKg").jsonPrimitive.double, vol, 1e-6)

            val expectedPrs =
                s.getValue("expectedPrs").jsonArray
                    .map { PersonalRecordType.valueOf(it.jsonPrimitive.content) }
                    .toSet()
            val actualPrs =
                StrengthAnalyticsEngine.evaluateSetPersonalRecords(setLog, trackingType, historicalBest)
            assertEquals(expectedPrs, actualPrs)
        }
        assertEquals(obj.getValue("expectedSessionVolumeKg").jsonPrimitive.double, totalSessionVolume, 1e-6)
    }

    private fun verifyRoutineDiff(obj: JsonObject) {
        val routine = sampleUpperARoutine()
        obj.getValue("cases").jsonArray.forEach { caseEl ->
            val c = caseEl.jsonObject
            val entry =
                buildEntryForDiff(
                    addedSet = c.getValue("addedOrRemovedSet").jsonPrimitive.boolean,
                    changedValue = c.getValue("changedWeightOrReps").jsonPrimitive.boolean,
                )
            val expectedPrompt = c.getValue("expectedShouldPromptUpdate").jsonPrimitive.boolean
            assertEquals(expectedPrompt, RoutineDiffDetector.detectDiff(routine, listOf(entry)).shouldPromptUpdate)
        }
    }

    private fun sampleUpperARoutine(): StrengthRoutine =
        StrengthRoutine(
            routineId = "r-1",
            name = "Upper A",
            exercises =
                listOf(
                    RoutineExerciseTemplate(
                        templateItemId = "t-1",
                        exerciseId = "bench_press",
                        orderIndex = 0,
                        targetSets =
                            listOf(TemplateSetSpec(0, StrengthSetType.NORMAL, targetWeightKg = 80.0, targetReps = 8)),
                    ),
                ),
            createdAtUtcEpochMillis = 0L,
            updatedAtUtcEpochMillis = 0L,
        )

    private fun buildEntryForDiff(
        addedSet: Boolean,
        changedValue: Boolean,
    ): StrengthExerciseEntry {
        val sets =
            mutableListOf(
                StrengthSetLog(
                    setId = "s-0",
                    orderIndex = 0,
                    setType = StrengthSetType.NORMAL,
                    weightKg = if (changedValue) 85.0 else 80.0,
                    reps = 8,
                    isCompleted = true,
                ),
            )
        if (addedSet) {
            sets.add(
                StrengthSetLog(
                    setId = "s-1",
                    orderIndex = 1,
                    setType = StrengthSetType.NORMAL,
                    weightKg = 80.0,
                    reps = 8,
                    isCompleted = true,
                ),
            )
        }
        return StrengthExerciseEntry(
            entryId = "e-1",
            sessionId = SessionId("sess-1"),
            exerciseId = "bench_press",
            orderIndex = 0,
            sets = sets,
        )
    }
}
