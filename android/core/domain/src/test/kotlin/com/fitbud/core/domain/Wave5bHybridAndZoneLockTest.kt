package com.fitbud.core.domain

import com.fitbud.core.domain.analytics.ChallengeStatus
import com.fitbud.core.domain.analytics.SeasonChallengeEngine
import com.fitbud.core.domain.courses.ErgZoneLockConfig
import com.fitbud.core.domain.courses.ErgZoneLockController
import com.fitbud.core.domain.courses.ErgZoneLockInput
import com.fitbud.core.domain.courses.ErgZoneLockState
import com.fitbud.core.domain.courses.TimedHrSample
import com.fitbud.core.domain.programs.HybridBlockSnapshot
import com.fitbud.core.domain.programs.HybridWorkoutEngine
import com.fitbud.core.domain.programs.HybridWorkoutState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class Wave5bHybridAndZoneLockTest {
    private val defaultZoneLockConfig =
        ErgZoneLockConfig(
            minBpm = 135,
            maxBpm = 145,
            hysteresisBpm = 3,
            cooldownSeconds = 15,
            minLevel = 1,
            maxLevel = 24,
        )

    @Test
    fun `erg zone lock steps down and holds cooldown per wave5 vectors`() {
        val stepDown =
            ErgZoneLockController.evaluate(
                defaultZoneLockConfig,
                ErgZoneLockInput(8, 20, 149.0, 1),
            )
        assertEquals(7, stepDown.nextResistance)
        assertEquals(-1, stepDown.deltaSteps)
        assertEquals(ErgZoneLockState.LOCKED, stepDown.state)

        val cooldownHold =
            ErgZoneLockController.evaluate(
                defaultZoneLockConfig,
                ErgZoneLockInput(8, 8, 151.0, 1),
            )
        assertEquals(8, cooldownHold.nextResistance)
        assertEquals(0, cooldownHold.deltaSteps)
        assertEquals(ErgZoneLockState.COOLDOWN, cooldownHold.state)
    }

    @Test
    fun `erg zone lock holds in band and freezes on signal loss`() {
        val inBand =
            ErgZoneLockController.evaluate(
                defaultZoneLockConfig,
                ErgZoneLockInput(8, 25, 147.0, 1),
            )
        assertEquals(8, inBand.nextResistance)
        assertEquals(0, inBand.deltaSteps)
        assertEquals(ErgZoneLockState.LOCKED, inBand.state)

        val signalLost =
            ErgZoneLockController.evaluate(
                defaultZoneLockConfig,
                ErgZoneLockInput(8, 30, 140.0, 12),
            )
        assertEquals(8, signalLost.nextResistance)
        assertEquals(0, signalLost.deltaSteps)
        assertEquals(ErgZoneLockState.HR_SIGNAL_LOST, signalLost.state)
    }

    @Test
    fun `erg zone lock moving average averages only last 10 seconds`() {
        val samples =
            listOf(
                TimedHrSample(timestampSeconds = 85L, bpm = 120),
                TimedHrSample(timestampSeconds = 92L, bpm = 140),
                TimedHrSample(timestampSeconds = 98L, bpm = 150),
                TimedHrSample(timestampSeconds = 100L, bpm = 145),
            )
        assertEquals(145.0, ErgZoneLockController.movingAverage10s(samples, nowSeconds = 100L)!!, 1e-6)
    }

    @Test
    fun `hybrid workout transitions match wave5 fixture vectors`() {
        val advance =
            HybridWorkoutEngine.evaluate(
                HybridBlockSnapshot(
                    currentState = HybridWorkoutState.ROWING_BLOCK,
                    targetMeters = 500.0,
                    accumulatedMeters = 502.0,
                    cadenceSpm = 0.0,
                    zeroCadenceSeconds = 5.0,
                ),
            )
        assertEquals(HybridWorkoutState.STRENGTH_BLOCK, advance.nextState)
        assertTrue(advance.autoTransitioned)

        val holdWaterBreak =
            HybridWorkoutEngine.evaluate(
                HybridBlockSnapshot(
                    currentState = HybridWorkoutState.ROWING_BLOCK,
                    targetMeters = 500.0,
                    accumulatedMeters = 200.0,
                    cadenceSpm = 0.0,
                    zeroCadenceSeconds = 6.0,
                ),
            )
        assertEquals(HybridWorkoutState.ROWING_BLOCK, holdWaterBreak.nextState)
        assertFalse(holdWaterBreak.autoTransitioned)

        val resumeRow =
            HybridWorkoutEngine.evaluate(
                HybridBlockSnapshot(
                    currentState = HybridWorkoutState.TRANSITION_READY,
                    targetMeters = 500.0,
                    accumulatedMeters = 0.0,
                    cadenceSpm = 14.0,
                    zeroCadenceSeconds = 0.0,
                ),
            )
        assertEquals(HybridWorkoutState.ROWING_BLOCK, resumeRow.nextState)
        assertTrue(resumeRow.autoTransitioned)
    }

    @Test
    fun `season challenges match wave5 fixture vectors`() {
        val rowChallenge = SeasonChallengeEngine.defaultMonthlyChallenges.first()
        val completed = SeasonChallengeEngine.evaluate(rowChallenge, currentValue = 51_200.0)
        assertEquals(ChallengeStatus.COMPLETED, completed.status)
        assertEquals(1.0, completed.progressRatio, 1e-6)

        val inProgress = SeasonChallengeEngine.evaluate(rowChallenge, currentValue = 32_000.0)
        assertEquals(ChallengeStatus.IN_PROGRESS, inProgress.status)
        assertEquals(0.64, inProgress.progressRatio, 1e-6)
    }

    @Test
    fun `wave5 fixture file contains expected wave5b case identifiers`() {
        val fixture =
            listOf(
                File("../../verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
                File("../../../verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
                File("verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json"),
            ).firstOrNull { it.exists() }
        assertTrue(fixture != null && fixture.exists(), "Wave 5 fixture file must exist")
        val content = fixture!!.readText()
        assertTrue(content.contains("ZLOCK-STEP-DOWN-01"))
        assertTrue(content.contains("ZLOCK-SIGNAL-LOST-04"))
        assertTrue(content.contains("HYBRID-ADVANCE-01"))
        assertTrue(content.contains("CHALLENGE-COMPLETED-01"))
    }
}
