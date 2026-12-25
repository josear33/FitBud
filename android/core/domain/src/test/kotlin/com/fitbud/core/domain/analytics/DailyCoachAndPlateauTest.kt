package com.fitbud.core.domain.analytics

import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PlateauDeloadEngine
import com.fitbud.core.domain.strength.PlateauStatus
import com.fitbud.core.domain.strength.ProgressiveOverloadAdvisor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class DailyCoachAndPlateauTest {
    @Test
    fun `daily coach matches wave5 fixture vectors`() {
        val coldStart =
            DailyCoachEngine.evaluate(
                DailyCoachInput(hasHistory = false, readinessScore = null, fatiguedMuscles = emptySet()),
            )
        assertEquals(DailyCoachAction.ONBOARDING_OR_IMPORT_HEVY, coldStart.action)

        val fatiguedLegs =
            DailyCoachEngine.evaluate(
                DailyCoachInput(
                    hasHistory = true,
                    readinessScore = 68,
                    fatiguedMuscles = setOf("QUADRICEPS", "HAMSTRINGS"),
                ),
            )
        assertEquals(DailyCoachAction.UPPER_BODY_OR_ZONE2_ROW, fatiguedLegs.action)
        assertTrue(fatiguedLegs.excludesHeavyLegs)

        val lowReadiness =
            DailyCoachEngine.evaluate(
                DailyCoachInput(
                    hasHistory = true,
                    readinessScore = 38,
                    fatiguedMuscles = setOf("CHEST", "BACK", "QUADRICEPS"),
                ),
            )
        assertEquals(DailyCoachAction.ACTIVE_RECOVERY, lowReadiness.action)
        assertTrue(lowReadiness.excludesHeavyLegs)

        val optimal =
            DailyCoachEngine.evaluate(
                DailyCoachInput(hasHistory = true, readinessScore = 88, fatiguedMuscles = emptySet()),
            )
        assertEquals(DailyCoachAction.PROGRESSIVE_STRENGTH_OR_INTERVAL_ROW, optimal.action)
        assertFalse(optimal.excludesHeavyLegs)
    }

    @Test
    fun `daily coach builds input from readiness and heatmap snapshots`() {
        val readiness =
            ReadinessSnapshot(
                score = 68,
                recoveryLevel = ReadinessLevel.MODERATE,
                acuteLoad7d = 100.0,
                chronicLoad28d = 100.0,
                acwr = 1.0,
                hasHealthConnectInputs = false,
                summaryText = "Moderate",
            )
        val heatmap =
            MuscleHeatmapSnapshot(
                fatigueByMuscle =
                    mapOf(
                        MuscleGroup.QUADRICEPS to MuscleFatigueLevel.FATIGUED,
                        MuscleGroup.CHEST to MuscleFatigueLevel.FRESH,
                    ),
            )
        val rec = DailyCoachEngine.fromSnapshots(hasHistory = true, readiness = readiness, heatmap = heatmap)
        assertEquals(DailyCoachAction.UPPER_BODY_OR_ZONE2_ROW, rec.action)
    }

    @Test
    fun `one tap overload matches wave5 fixture vectors`() {
        val progress =
            ProgressiveOverloadAdvisor.computeOneTapOverload(
                targetRepRange = 6..8,
                lastWeightKg = 80.0,
                lastReps = 8,
                lastRpe = 7.5,
                weightIncrementKg = 2.5,
            )
        assertEquals(82.5, progress.weightKg, 1e-6)
        assertEquals(6, progress.reps)
        assertTrue(progress.shouldProgress)

        val highRpe =
            ProgressiveOverloadAdvisor.computeOneTapOverload(
                targetRepRange = 6..8,
                lastWeightKg = 80.0,
                lastReps = 8,
                lastRpe = 9.5,
                weightIncrementKg = 2.5,
            )
        assertEquals(80.0, highRpe.weightKg, 1e-6)
        assertEquals(8, highRpe.reps)
        assertFalse(highRpe.shouldProgress)

        val consolidateReps =
            ProgressiveOverloadAdvisor.computeOneTapOverload(
                targetRepRange = 8..12,
                lastWeightKg = 60.0,
                lastReps = 9,
                lastRpe = 8.0,
                weightIncrementKg = 2.5,
            )
        assertEquals(60.0, consolidateReps.weightKg, 1e-6)
        assertEquals(9, consolidateReps.reps)
        assertFalse(consolidateReps.shouldProgress)
    }

    @Test
    fun `plateau and deload detection matches wave5 fixture vectors`() {
        val plateau =
            PlateauDeloadEngine.evaluate(
                recentEstimated1RmKg = listOf(100.0, 100.0, 99.5),
                recentReadinessScores = listOf(72, 70, 68),
            )
        assertEquals(PlateauStatus.PLATEAU_DETECTED, plateau.status)

        val progressing =
            PlateauDeloadEngine.evaluate(
                recentEstimated1RmKg = listOf(100.0, 102.5, 105.0),
                recentReadinessScores = listOf(75, 78, 80),
            )
        assertEquals(PlateauStatus.PROGRESSING, progressing.status)

        val deload =
            PlateauDeloadEngine.evaluate(
                recentEstimated1RmKg = listOf(102.5, 102.5, 100.0),
                recentReadinessScores = listOf(48, 44, 41),
            )
        assertEquals(PlateauStatus.DELOAD_RECOMMENDED, deload.status)
        assertEquals(-20, deload.volumeAdjustmentPct)
        assertEquals(-10, deload.loadAdjustmentPct)
    }

    @Test
    fun `wave5 fixture file contains expected wave5a case identifiers`() {
        val fixture =
            listOf(
                File("../../verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
                File("../../../verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
                File("verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
            ).firstOrNull { it.exists() }
        assertTrue(fixture != null && fixture.exists(), "Wave 5 fixture file must exist")
        val content = fixture!!.readText()
        assertTrue(content.contains("COACH-COLD-START-01"))
        assertTrue(content.contains("ONETAP-PROGRESS-01"))
        assertTrue(content.contains("PLATEAU-3-FLAT-01"))
        assertTrue(content.contains("DELOAD-FATIGUE-03"))
    }
}
