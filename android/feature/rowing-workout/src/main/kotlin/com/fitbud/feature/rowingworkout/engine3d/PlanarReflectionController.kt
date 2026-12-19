@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.RenderTarget
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport

private const val REFLECTION_WIDTH = 512
private const val REFLECTION_HEIGHT = 256

/**
 * Offscreen real-time planar reflection pass using Filament `RenderTarget` + `renderStandaloneView`.
 * Captures an inverted-Y mirror camera view BEFORE `Renderer.beginFrame()` in `onFrame` with
 * zero per-frame allocations, powering crisp water reflections of trees, rocks, arches, and sky.
 */
class PlanarReflectionController(
    private val engine: Engine,
    private val mainScene: Scene,
) {
    val colorTexture: Texture =
        Texture
            .Builder()
            .width(REFLECTION_WIDTH)
            .height(REFLECTION_HEIGHT)
            .levels(1)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.R11F_G11F_B10F)
            .usage(Texture.Usage.COLOR_ATTACHMENT or Texture.Usage.SAMPLEABLE)
            .build(engine)

    private val depthTexture: Texture =
        Texture
            .Builder()
            .width(REFLECTION_WIDTH)
            .height(REFLECTION_HEIGHT)
            .levels(1)
            .sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.DEPTH24)
            .usage(Texture.Usage.DEPTH_ATTACHMENT)
            .build(engine)

    private val renderTarget: RenderTarget =
        RenderTarget
            .Builder()
            .texture(RenderTarget.AttachmentPoint.COLOR, colorTexture)
            .texture(RenderTarget.AttachmentPoint.DEPTH, depthTexture)
            .build(engine)

    private val reflectionCamEntity: Int = EntityManager.get().create()
    private val reflectionCamera: Camera = engine.createCamera(reflectionCamEntity)
    private val reflectionView: View =
        engine.createView().apply {
            scene = mainScene
            camera = reflectionCamera
            renderTarget = this@PlanarReflectionController.renderTarget
            viewport = Viewport(0, 0, REFLECTION_WIDTH, REFLECTION_HEIGHT)
            isPostProcessingEnabled = false
            setShadowingEnabled(false)
            antiAliasing = View.AntiAliasing.NONE
        }

    fun applyBiome(biome: Rowing3DBiome) {
        val cfg = filamentBiomeConfig(biome)
        reflectionView.fogOptions =
            View.FogOptions().apply {
                enabled = true
                distance = cfg.fogDistance
                cutOffDistance = 980f
                maximumOpacity = 0.58f
                height = 28f
                heightFalloff = cfg.fogHeightFalloff
                color = floatArrayOf(cfg.fogColor.r, cfg.fogColor.g, cfg.fogColor.b)
                density = cfg.fogDensity
                inScatteringStart = 40f
                inScatteringSize = 120f
                fogColorFromIbl = false
            }
    }

    fun renderReflection(
        renderer: Renderer,
        waterEntity: Int,
        physics: BoatPhysicsController,
        fovDeg: Double,
        aspect: Float,
    ) {
        val safeAspect = aspect.coerceAtLeast(0.25f).toDouble()
        reflectionCamera.setProjection(fovDeg, safeAspect, 0.15, 1500.0, Camera.Fov.VERTICAL)
        reflectionCamera.lookAt(
            physics.camX.toDouble(),
            -physics.camY.toDouble(),
            physics.camZ.toDouble(),
            physics.lookTargetX.toDouble(),
            -physics.lookTargetY.toDouble(),
            physics.lookTargetZ.toDouble(),
            0.0,
            1.0,
            0.0,
        )
        if (waterEntity != 0) {
            mainScene.removeEntity(waterEntity)
        }
        renderer.renderStandaloneView(reflectionView)
        if (waterEntity != 0) {
            mainScene.addEntity(waterEntity)
        }
    }

    fun destroy() {
        engine.destroyView(reflectionView)
        engine.destroyCameraComponent(reflectionCamEntity)
        EntityManager.get().destroy(reflectionCamEntity)
        engine.destroyRenderTarget(renderTarget)
        engine.destroyTexture(colorTexture)
        engine.destroyTexture(depthTexture)
    }
}
