@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import android.util.Log
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import io.github.sceneview.environment.Environment
import io.github.sceneview.loaders.EnvironmentLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val SKY_CUBEMAP_SIZE = 128

/**
 * Manages stylized GI environment lighting (4-biome KTX IBL + procedural 3-band SH fallback),
 * `2048 px` directional sunlight shadows, multi-layer aerial valley fog, `ToneMapper.Agx()`
 * pastel color grading, FXAA, subtle bloom, and dynamic resolution (`UI-0005 v5.0.0`).
 */
class BiomeEnvironmentManager(
    private val engine: Engine,
    private val scene: Scene,
    private val view: View,
    private val environmentLoader: EnvironmentLoader,
) {
    private var sunEntity: Int = 0
    private var activeEnvironment: Environment? = null
    private var proceduralSkyTexture: Texture? = null
    private var ownsProceduralEnv: Boolean = false
    private var activeColorGrading: ColorGrading? = null
    private var currentBiome: Rowing3DBiome? = null
    private val fogOptions = View.FogOptions()
    private val fogColorBuf = FloatArray(3)

    fun applyBiome(biome: Rowing3DBiome): Environment {
        val existingEnv = activeEnvironment
        if (currentBiome == biome && existingEnv != null) {
            return existingEnv
        }
        val cfg = filamentBiomeConfig(biome)
        val env = loadOrBuildEnvironment(cfg)
        applyViewPipeline(cfg)
        applyDirectionalSun(cfg)
        currentBiome = biome
        return env
    }

    fun syncDynamicFogColor(fogRgb: FloatArray) {
        if (!fogOptions.enabled) return
        fogColorBuf[0] = fogRgb[0]
        fogColorBuf[1] = fogRgb[1]
        fogColorBuf[2] = fogRgb[2]
        fogOptions.color = fogColorBuf
        view.fogOptions = fogOptions
    }

    fun destroy() {
        clearPreviousEnvironment()
        activeColorGrading?.let { grading ->
            view.colorGrading = null
            engine.destroyColorGrading(grading)
            activeColorGrading = null
        }
        if (sunEntity != 0) {
            scene.removeEntity(sunEntity)
            engine.destroyEntity(sunEntity)
            EntityManager.get().destroy(sunEntity)
            sunEntity = 0
        }
        currentBiome = null
    }

    private fun loadOrBuildEnvironment(cfg: FilamentBiomeConfig): Environment {
        clearPreviousEnvironment()
        val slug = biomeSlug(cfg.biome)
        val ktxEnv =
            runCatching<Environment?> {
                environmentLoader.createKTX1Environment(
                    iblAssetFile = "environments/${slug}_ibl.ktx",
                    skyboxAssetFile = "environments/${slug}_skybox.ktx",
                )
            }.onSuccess { env ->
                if (env != null) {
                    fitbud3dInfo("Loaded KTX IBL/skybox for biome=$slug")
                } else {
                    fitbud3dError("KTX environment returned null for biome=$slug")
                }
            }.onFailure { err ->
                fitbud3dError("Failed to load KTX environment for biome=$slug", err)
            }.getOrNull()
        if (ktxEnv != null) {
            ktxEnv.indirectLight?.setIntensity(cfg.iblIntensity)
            activeEnvironment = ktxEnv
            ownsProceduralEnv = false
            return ktxEnv
        }
        val sh = buildProceduralSphericalHarmonics(cfg)
        val ibl =
            IndirectLight
                .Builder()
                .irradiance(3, sh)
                .intensity(cfg.iblIntensity)
                .build(engine)
        val skyTex = buildProceduralSkyboxTexture(cfg)
        proceduralSkyTexture = skyTex
        val sky =
            Skybox
                .Builder()
                .environment(skyTex)
                .intensity(cfg.iblIntensity)
                .showSun(true)
                .build(engine)
        val env = Environment(indirectLight = ibl, skybox = sky)
        activeEnvironment = env
        ownsProceduralEnv = true
        return env
    }

    private fun buildProceduralSkyboxTexture(cfg: FilamentBiomeConfig): Texture {
        val pixels = buildProceduralSkyboxFacePixels(cfg, SKY_CUBEMAP_SIZE)
        val tex =
            Texture
                .Builder()
                .width(SKY_CUBEMAP_SIZE)
                .height(SKY_CUBEMAP_SIZE)
                .levels(1)
                .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
                .format(Texture.InternalFormat.SRGB8_A8)
                .build(engine)
        val directBuf = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder())
        directBuf.put(pixels)
        directBuf.flip()
        val faceBytes = SKY_CUBEMAP_SIZE * SKY_CUBEMAP_SIZE * 4
        val faceOffsets = IntArray(6) { it * faceBytes }
        tex.setImage(
            engine,
            0,
            Texture.PixelBufferDescriptor(directBuf, Texture.Format.RGBA, Texture.Type.UBYTE),
            faceOffsets,
        )
        return tex
    }

    private fun applyViewPipeline(cfg: FilamentBiomeConfig) {
        view.isPostProcessingEnabled = true
        view.setShadowingEnabled(true)
        view.setShadowType(View.ShadowType.PCF)
        view.antiAliasing = View.AntiAliasing.FXAA
        view.dithering = View.Dithering.TEMPORAL

        val oldGrading = activeColorGrading
        val newGrading =
            ColorGrading
                .Builder()
                .quality(ColorGrading.QualityLevel.MEDIUM)
                .toneMapper(ToneMapper.Agx())
                .contrast(cfg.contrast)
                .saturation(cfg.saturation)
                .build(engine)
        view.colorGrading = newGrading
        activeColorGrading = newGrading
        oldGrading?.let { engine.destroyColorGrading(it) }

        fogColorBuf[0] = cfg.fogColor.r
        fogColorBuf[1] = cfg.fogColor.g
        fogColorBuf[2] = cfg.fogColor.b
        fogOptions.apply {
            enabled = true
            distance = cfg.fogDistance
            cutOffDistance = 980f
            maximumOpacity = cfg.fogMaxOpacity
            height = 14.0f
            heightFalloff = cfg.fogHeightFalloff
            color = fogColorBuf
            density = cfg.fogDensity
            inScatteringStart = 24.0f
            inScatteringSize = 0.35f
            fogColorFromIbl = false
        }
        view.fogOptions = fogOptions

        view.bloomOptions =
            View.BloomOptions().apply {
                enabled = true
                strength = cfg.bloomStrength
                quality = View.QualityLevel.MEDIUM
                blendMode = View.BloomOptions.BlendMode.ADD
            }

        view.dynamicResolutionOptions =
            View.DynamicResolutionOptions().apply {
                enabled = true
                minScale = 0.75f
                maxScale = 1.0f
                quality = View.QualityLevel.MEDIUM
            }
    }

    private fun applyDirectionalSun(cfg: FilamentBiomeConfig) {
        if (sunEntity != 0) {
            scene.removeEntity(sunEntity)
            engine.destroyEntity(sunEntity)
            EntityManager.get().destroy(sunEntity)
        }
        val entity = EntityManager.get().create()
        val shadowOptions =
            LightManager.ShadowOptions().apply {
                mapSize = 2048
                shadowCascades = 2
                cascadeSplitPositions = floatArrayOf(0.24f)
                shadowFar = cfg.shadowFar
                constantBias = cfg.shadowConstantBias
                normalBias = cfg.shadowNormalBias
                stable = true
            }
        LightManager
            .Builder(LightManager.Type.DIRECTIONAL)
            .castShadows(true)
            .shadowOptions(shadowOptions)
            .direction(cfg.sunDirection.x, cfg.sunDirection.y, cfg.sunDirection.z)
            .color(cfg.sunColor.r, cfg.sunColor.g, cfg.sunColor.b)
            .intensity(cfg.sunIntensity)
            .build(engine, entity)
        scene.addEntity(entity)
        sunEntity = entity
    }

    private fun clearPreviousEnvironment() {
        val prev = activeEnvironment ?: return
        if (ownsProceduralEnv) {
            prev.indirectLight?.let { engine.destroyIndirectLight(it) }
            prev.skybox?.let { engine.destroySkybox(it) }
            proceduralSkyTexture?.let { engine.destroyTexture(it) }
            proceduralSkyTexture = null
        } else {
            environmentLoader.destroyEnvironment(prev)
        }
        activeEnvironment = null
    }

    private fun buildProceduralSphericalHarmonics(cfg: FilamentBiomeConfig): FloatArray {
        val sky = cfg.zenithColor
        val horiz = cfg.horizonColor
        val ground = cfg.groundColor
        val l00r = (sky.r * 0.44f + horiz.r * 0.42f + ground.r * 0.14f)
        val l00g = (sky.g * 0.44f + horiz.g * 0.42f + ground.g * 0.14f)
        val l00b = (sky.b * 0.44f + horiz.b * 0.42f + ground.b * 0.14f)
        val l10r = (sky.r - ground.r) * 0.25f
        val l10g = (sky.g - ground.g) * 0.25f
        val l10b = (sky.b - ground.b) * 0.25f
        return floatArrayOf(
            l00r, l00g, l00b,
            l10r, l10g, l10b,
            0f, 0f, 0f,
            cfg.sunColor.r * 0.10f, cfg.sunColor.g * 0.10f, cfg.sunColor.b * 0.10f,
            0f, 0f, 0f,
            0f, 0f, 0f,
            0f, 0f, 0f,
            0f, 0f, 0f,
            0f, 0f, 0f,
        )
    }

    private fun biomeSlug(biome: Rowing3DBiome): String =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> "alpine"
            Rowing3DBiome.NORDIC_FJORD -> "fjord"
            Rowing3DBiome.CANYON_RIVER -> "canyon"
            Rowing3DBiome.URBAN_WATERFRONT -> "urban"
        }
}

internal fun fitbud3dInfo(message: String) {
    runCatching { Log.i("Fitbud3D", message) }
}

internal fun fitbud3dError(
    message: String,
    error: Throwable? = null,
) {
    runCatching { Log.e("Fitbud3D", message, error) }
}
