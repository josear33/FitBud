package com.fitbud.feature.rowingworkout

import com.fitbud.feature.rowingworkout.engine3d.DynamicSkyMoodController
import com.fitbud.feature.rowingworkout.engine3d.WorkoutSkyPhase
import com.fitbud.feature.rowingworkout.engine3d.filamentBiomeConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class DynamicSkyMoodControllerTest {
    @Test
    fun `sky mood preserves distinct canonical biome palette in MAIN_WORK and varies subtly across phases`() {
        val alpine = DynamicSkyMoodController(WorkoutSkyPhase.MAIN_WORK, Rowing3DBiome.ALPINE_LAKE)
        val fjord = DynamicSkyMoodController(WorkoutSkyPhase.MAIN_WORK, Rowing3DBiome.NORDIC_FJORD)
        val canyon = DynamicSkyMoodController(WorkoutSkyPhase.MAIN_WORK, Rowing3DBiome.CANYON_RIVER)
        val urban = DynamicSkyMoodController(WorkoutSkyPhase.MAIN_WORK, Rowing3DBiome.URBAN_WATERFRONT)

        val alpineCfg = filamentBiomeConfig(Rowing3DBiome.ALPINE_LAKE)
        assertEquals(alpineCfg.zenithColor.r, alpine.zenithColor[0], 1e-4f)
        assertEquals(alpineCfg.deepWaterColor.g, alpine.deepColor[1], 1e-4f)

        // All 4 biomes must retain visually distinct palettes in MAIN_WORK
        val distinctZenithBlue =
            setOf(alpine, fjord, canyon, urban).map { (it.zenithColor[2] * 100f).toInt() }.toSet()
        val distinctWaterGreen =
            setOf(alpine, fjord, canyon, urban).map { (it.deepColor[1] * 100f).toInt() }.toSet()
        assertTrue(distinctZenithBlue.size >= 3, "Expected distinct zenith palettes across 4 biomes")
        assertTrue(distinctWaterGreen.size >= 3, "Expected distinct water palettes across 4 biomes")

        val baseZenithR = alpine.zenithColor[0]
        val baseHorizonR = alpine.horizonColor[0]
        val baseDeepG = alpine.deepColor[1]

        for (phase in listOf(WorkoutSkyPhase.WARMUP, WorkoutSkyPhase.PEAK_INTERVAL, WorkoutSkyPhase.COOLDOWN)) {
            alpine.setTargetPhase(phase)
            assertEquals(phase, alpine.currentPhase)
            repeat(20) { alpine.step(0.25f) }
            assertAllBounded(alpine)
            assertTrue(
                abs(alpine.zenithColor[0] - baseZenithR) <= 0.18f,
                "Zenith shift too large in phase $phase",
            )
            assertTrue(
                abs(alpine.horizonColor[0] - baseHorizonR) <= 0.18f,
                "Horizon shift too large in phase $phase",
            )
            assertTrue(
                abs(alpine.deepColor[1] - baseDeepG) <= 0.18f,
                "Water shift too large in phase $phase",
            )
        }
    }

    @Test
    fun `setBiome resets sky fog and water targets cleanly to the new biome`() {
        val controller = DynamicSkyMoodController(WorkoutSkyPhase.MAIN_WORK, Rowing3DBiome.ALPINE_LAKE)
        controller.setBiome(Rowing3DBiome.CANYON_RIVER)
        val canyonCfg = filamentBiomeConfig(Rowing3DBiome.CANYON_RIVER)
        assertEquals(canyonCfg.horizonColor.r, controller.horizonColor[0], 1e-4f)
        assertEquals(canyonCfg.fogColor.g, controller.fogColor[1], 1e-4f)
        assertEquals(canyonCfg.deepWaterColor.b, controller.deepColor[2], 1e-4f)
        assertAllBounded(controller)
    }

    private fun assertAllBounded(c: DynamicSkyMoodController) {
        val colorArrays =
            listOf(
                c.zenithColor,
                c.horizonColor,
                c.fogColor,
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
