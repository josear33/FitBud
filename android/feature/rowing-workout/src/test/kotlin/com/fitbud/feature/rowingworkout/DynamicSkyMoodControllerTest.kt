package com.fitbud.feature.rowingworkout

import com.fitbud.feature.rowingworkout.engine3d.DynamicSkyMoodController
import com.fitbud.feature.rowingworkout.engine3d.WorkoutSkyPhase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DynamicSkyMoodControllerTest {
    @Test
    fun `sky mood smoothly interpolates across all four workout phases with bounded values`() {
        val controller = DynamicSkyMoodController(WorkoutSkyPhase.WARMUP)
        val initialHorizonRed = controller.horizonColor[0]

        controller.setTargetPhase(WorkoutSkyPhase.MAIN_WORK)
        assertEquals(WorkoutSkyPhase.MAIN_WORK, controller.currentPhase)
        controller.step(0.25f)
        assertTrue(controller.horizonColor[0] < initialHorizonRed)
        assertAllBounded(controller)

        controller.setTargetPhase(WorkoutSkyPhase.PEAK_INTERVAL)
        repeat(10) { controller.step(0.25f) }
        assertTrue(controller.urbanShimmer > 0.5f)
        assertAllBounded(controller)

        controller.setTargetPhase(WorkoutSkyPhase.COOLDOWN)
        repeat(20) { controller.step(0.25f) }
        assertTrue(controller.zenithColor[0] < 0.15f)
        assertAllBounded(controller)
    }

    private fun assertAllBounded(c: DynamicSkyMoodController) {
        val colorArrays =
            listOf(
                c.zenithColor,
                c.horizonColor,
                c.sunGlowColor,
                c.sunColor,
                c.cloudLightColor,
                c.cloudShadowColor,
                c.deepColor,
                c.shallowColor,
                c.foamColor,
            )
        colorArrays.forEach { rgb ->
            rgb.forEach { channel ->
                assertTrue(channel in 0f..1f && channel.isFinite())
            }
        }
        assertTrue(c.cloudCover in 0f..1f)
        assertTrue(c.urbanShimmer in 0f..1f)
    }
}
