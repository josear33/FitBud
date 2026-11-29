package com.fitbud.core.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DomainModelTest {
    @Test
    fun `pace derives rowing and running metrics and returns unavailable at rest`() {
        val pace = Pace.fromSpeed(3.333333)
        assertTrue(pace is Pace.Available)
        val available = pace as Pace.Available
        assertEquals(150.0, available.secondsPer500m, 0.01)
        assertEquals(300.0, available.secondsPerKm, 0.01)
        assertEquals(12.0, available.kmPerHour, 0.01)

        assertEquals(Pace.Unavailable, Pace.fromSpeed(0.0))
        assertEquals(Pace.Unavailable, Pace.fromSpeed(0.04))
        assertEquals(Pace.Unavailable, Pace.fromSpeed(null))
        assertEquals(Pace.Unavailable, Pace.fromSpeed(Double.NaN))
    }

    @Test
    fun `metric sanitizer rejects non-finite and out-of-range values without throwing`() {
        assertEquals(SampleValidationError.OUT_OF_RANGE, MetricSanitizer.validate(MetricType.HEART_RATE, 410.0))
        assertEquals(SampleValidationError.OUT_OF_RANGE, MetricSanitizer.validate(MetricType.HEART_RATE, 20.0))
        assertEquals(SampleValidationError.NON_FINITE, MetricSanitizer.validate(MetricType.SPEED, Double.NaN))
        assertEquals(
            SampleValidationError.NON_FINITE,
            MetricSanitizer.validate(MetricType.POWER, Double.POSITIVE_INFINITY),
        )
        assertNull(MetricSanitizer.validate(MetricType.HEART_RATE, 146.0))
        assertNull(MetricSanitizer.validate(MetricType.INCLINE_PERCENT, -5.0))
    }

    @Test
    fun `tanaka formula and heart rate zones match DOM-0001 CA-DOM-04`() {
        val profile = UserPhysiologyProfile(birthYear = 1990)
        val maxHr = HeartRateZoneCalculator.effectiveMaxHeartRate(profile, currentYear = 2026)
        assertEquals(183, maxHr.bpm)
        assertTrue(maxHr.isEstimated)

        assertEquals(HeartRateZone.BELOW_Z1, HeartRateZoneCalculator.zoneForHeartRate(90, maxHr.bpm))
        assertEquals(HeartRateZone.Z3, HeartRateZoneCalculator.zoneForHeartRate(146, maxHr.bpm))
        assertEquals(HeartRateZone.Z5, HeartRateZoneCalculator.zoneForHeartRate(170, maxHr.bpm))

        val customProfile = UserPhysiologyProfile(birthYear = 1990, customMaxHeartRateBpm = 195)
        val customMax = HeartRateZoneCalculator.effectiveMaxHeartRate(customProfile, currentYear = 2026)
        assertEquals(195, customMax.bpm)
        assertEquals(false, customMax.isEstimated)
    }

    @Test
    fun `session state machine enforces valid transitions and terminal immutability`() {
        val active = SessionStateMachine.transition(SessionState.Preparing, SessionAction.StartSession)
        assertEquals(SessionState.Active, active)

        assertNull(
            SessionStateMachine.transition(
                SessionState.Active,
                SessionAction.PauseSession(PauseReason.AUTO_INACTIVITY),
                autoPauseEnabled = false,
            ),
        )

        val paused =
            SessionStateMachine.transition(
                SessionState.Active,
                SessionAction.PauseSession(PauseReason.MANUAL),
            )
        assertEquals(SessionState.Paused(PauseReason.MANUAL), paused)

        val resumed = SessionStateMachine.transition(paused!!, SessionAction.ResumeSession)
        assertEquals(SessionState.Active, resumed)

        val completed = SessionStateMachine.transition(resumed!!, SessionAction.CompleteSession)
        assertEquals(SessionState.Completed, completed)
        assertNull(SessionStateMachine.transition(completed!!, SessionAction.ResumeSession))
    }
}
