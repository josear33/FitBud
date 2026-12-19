package com.fitbud.core.domain

import com.fitbud.core.domain.audio.AudioCueType
import com.fitbud.core.domain.hiit.HiitIntervalEngine
import com.fitbud.core.domain.hiit.HiitPhaseType
import com.fitbud.core.domain.hiit.HiitProtocolType
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseSwapEngine
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.ProgressiveOverloadAdvisor
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.domain.strength.WarmupSetGenerator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class StrengthProAndHiitTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val wave1Json =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "domain-waves/plate-calculator-and-overload-vectors.json").readText(),
            ).jsonObject

    @Test
    fun `plate calculator solves standard and limited home gym vectors from fixture`() {
        val cases = wave1Json["plateCalculatorCases"]!!.jsonArray
        for (element in cases) {
            val c = element.jsonObject
            val plates = c["availablePlatesKg"]!!.jsonArray.map { it.jsonPrimitive.double }
            val result =
                PlateCalculatorEngine.calculatePlatesPerSide(
                    targetWeightKg = c["targetWeightKg"]!!.jsonPrimitive.double,
                    barWeightKg = c["barWeightKg"]!!.jsonPrimitive.double,
                    availablePlatesKg = plates,
                )
            val expectedPerSide = c["expectedPerSidePlatesKg"]!!.jsonArray.map { it.jsonPrimitive.double }
            assertEquals(expectedPerSide, result.perSidePlatesKg)
            assertEquals(c["expectedAchievedTotalKg"]!!.jsonPrimitive.double, result.achievedTotalKg)
            assertEquals(c["expectedRemainderKg"]!!.jsonPrimitive.double, result.remainderKg)
        }
    }

    @Test
    fun `warmup generator matches fixture warmup vector`() {
        val c = wave1Json["warmupSetCases"]!!.jsonArray.first().jsonObject
        val sets =
            WarmupSetGenerator.generate(
                workingWeightKg = c["workingWeightKg"]!!.jsonPrimitive.double,
                minStepKg = c["minStepKg"]!!.jsonPrimitive.double,
            )
        val expected = c["expectedSets"]!!.jsonArray
        assertEquals(expected.size, sets.size)
        assertTrue(sets.all { it.setType == StrengthSetType.WARMUP })
        expected.forEachIndexed { idx, el ->
            val obj = el.jsonObject
            assertEquals(obj["weightKg"]!!.jsonPrimitive.double, sets[idx].targetWeightKg)
            assertEquals(obj["reps"]!!.jsonPrimitive.int, sets[idx].targetReps)
        }
    }

    @Test
    fun `progressive overload advisor matches fixture cases`() {
        val cases = wave1Json["progressiveOverloadCases"]!!.jsonArray
        for (element in cases) {
            val c = element.jsonObject
            val suggestion =
                ProgressiveOverloadAdvisor.suggestNextTarget(
                    targetRepRange =
                        c["targetRepRangeMin"]!!.jsonPrimitive.int..c["targetRepRangeMax"]!!.jsonPrimitive.int,
                    lastWorkingWeightKg = c["lastWorkingWeightKg"]!!.jsonPrimitive.double,
                    lastCompletedReps = c["lastCompletedReps"]!!.jsonPrimitive.int,
                    lastRpe = c["lastRpe"]!!.jsonPrimitive.double,
                )
            assertNotNull(suggestion)
            assertEquals(c["expectedSuggestedWeightKg"]!!.jsonPrimitive.double, suggestion!!.suggestedWeightKg)
            assertEquals(c["expectedSuggestedReps"]!!.jsonPrimitive.int, suggestion.suggestedReps)
        }
    }

    @Test
    fun `exercise swap engine prioritizes same primary muscle and matching equipment`() {
        val squat =
            ExerciseDefinition(
                exerciseId = "barbell_squat",
                name = "Back Squat",
                primaryMuscle = MuscleGroup.QUADRICEPS,
                secondaryMuscles = setOf(MuscleGroup.GLUTES),
                equipment = EquipmentType.BARBELL,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val frontSquat = squat.copy(exerciseId = "front_squat", name = "Front Squat")
        val legPress =
            squat.copy(
                exerciseId = "leg_press",
                name = "Leg Press",
                equipment = EquipmentType.MACHINE,
            )
        val bench =
            squat.copy(
                exerciseId = "bench",
                name = "Bench Press",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscles = setOf(MuscleGroup.TRICEPS),
            )

        val ranked = ExerciseSwapEngine.rankAlternatives(squat, listOf(squat, bench, legPress, frontSquat))
        assertEquals(listOf("front_squat", "leg_press"), ranked.map { it.exerciseId })
    }

    @Test
    fun `hiit engine evaluates fixture durations phases and audio cues`() {
        val cases = wave1Json["hiitPhaseCases"]!!.jsonArray
        val tabataCase = cases[0].jsonObject
        val emomCase = cases[1].jsonObject

        val tabata = HiitIntervalEngine.presetTabata()
        assertEquals(
            tabataCase["expectedTotalDurationSeconds"]!!.jsonPrimitive.int,
            HiitIntervalEngine.totalDurationSeconds(tabata),
        )

        val prev = HiitIntervalEngine.evaluateAt(tabata, 9)
        val workStart = HiitIntervalEngine.evaluateAt(tabata, 10)
        assertEquals(HiitPhaseType.WORK, workStart.phase)
        assertEquals(AudioCueType.WORK_START, HiitIntervalEngine.cueForTransition(prev, workStart)?.type)

        val countdown3 = HiitIntervalEngine.evaluateAt(tabata, 27)
        assertEquals(
            AudioCueType.COUNTDOWN_3_2_1,
            HiitIntervalEngine.cueForTransition(HiitIntervalEngine.evaluateAt(tabata, 26), countdown3)?.type,
        )

        val emom = HiitIntervalEngine.presetEmom(rounds = emomCase["rounds"]!!.jsonPrimitive.int)
        assertEquals(HiitProtocolType.EMOM, emom.protocol)
        assertEquals(
            emomCase["expectedTotalDurationSeconds"]!!.jsonPrimitive.int,
            HiitIntervalEngine.totalDurationSeconds(emom),
        )
        assertEquals(HiitPhaseType.COMPLETED, HiitIntervalEngine.evaluateAt(emom, 600).phase)
    }
}
