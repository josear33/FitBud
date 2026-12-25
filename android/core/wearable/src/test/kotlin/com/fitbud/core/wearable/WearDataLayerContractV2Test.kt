package com.fitbud.core.wearable

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WearDataLayerContractV2Test {
    @Test
    fun `round trips interactive v2 payloads matching CONT-WEAR-002 under 100 KB`() {
        val state =
            ActiveExerciseState(
                sessionId = "sess-str-2026-01",
                exerciseId = "barbell_squat",
                exerciseName = "Sentadilla trasera",
                setIndex = 2,
                totalSets = 4,
                targetWeightKg = 100.0,
                targetReps = 8,
                restSecondsDefault = 90,
            )
        val stateJson = WearDataLayerCodecV2.encodeActiveExerciseState(state)
        assertEquals(state, WearDataLayerCodecV2.decodeActiveExerciseState(stateJson))
        assertTrue(stateJson.toByteArray(Charsets.UTF_8).size < WearOsPathsV2.MAX_PAYLOAD_BYTES)

        val action =
            CompleteSetAction(
                sessionId = "sess-str-2026-01",
                exerciseId = "barbell_squat",
                setIndex = 2,
                wallClockUtcEpochMillis = 1_765_152_000_000L,
            )
        val actionJson = WearDataLayerCodecV2.encodeCompleteSetAction(action)
        assertEquals(action, WearDataLayerCodecV2.decodeCompleteSetAction(actionJson))

        val alert =
            BlockChangeAlert(
                sessionId = "sess-row-2026-01",
                label = "Intervalo Fuerte",
                targetResistanceLevel = 15,
                secondsRemaining = 5,
            )
        val alertJson = WearDataLayerCodecV2.encodeBlockChangeAlert(alert)
        assertEquals(alert, WearDataLayerCodecV2.decodeBlockChangeAlert(alertJson))

        val hud =
            RowingHudSummary(
                sessionId = "sess-row-2026-01",
                elapsedSeconds = 420,
                distanceMeters = 1750.0,
                paceSecondsPer500m = 118.0,
                cadenceSpm = 26,
                heartRateBpm = 154,
                heartRateZone = "Z4",
            )
        val hudJson = WearDataLayerCodecV2.encodeRowingHudSummary(hud)
        assertEquals(hud, WearDataLayerCodecV2.decodeRowingHudSummary(hudJson))
    }
}
