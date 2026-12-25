@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import android.content.Context
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import io.github.sceneview.loaders.MaterialLoader

/**
 * Manages the `820 m` distant biome horizon silhouette ring and `1200 m` active `sky_clouds.filamat`
 * volumetric sky dome centered around the camera with zero per-frame heap allocations.
 */
class HorizonAndSkyController(
    private val context: Context,
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private var horizonEntity: Int = 0
    private var horizonBuffers: GpuMeshBuffers? = null
    private var horizonMaterial: MaterialInstance? = null

    private var skyEntity: Int = 0
    private var skyBuffers: GpuMeshBuffers? = null
    private var skyCompiledMat: Material? = null
    private var skyMaterial: MaterialInstance? = null

    private val matrixScratch = FloatArray(16)

    fun rebuild(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        rebuildHorizon(biome, physics)
        rebuildSkyDome(biome, physics)
    }

    fun update(physics: BoatPhysicsController) {
        val tm = engine.transformManager
        if (horizonEntity != 0) {
            val inst = tm.getInstance(horizonEntity)
            if (inst != 0) {
                fillTranslation(matrixScratch, physics.camX, -2f, physics.camZ)
                tm.setTransform(inst, matrixScratch)
            }
        }
        if (skyEntity != 0) {
            val inst = tm.getInstance(skyEntity)
            if (inst != 0) {
                fillTranslation(matrixScratch, physics.camX, 0f, physics.camZ)
                tm.setTransform(inst, matrixScratch)
            }
        }
        skyMaterial?.let { mat ->
            if (mat.material.hasParameter("time")) {
                mat.setParameter("time", physics.elapsedSec)
            }
        }
    }

    fun applyDynamicSkyMood(controller: DynamicSkyMoodController) {
        skyMaterial?.let { mat ->
            controller.applyToSkyMaterial(mat)
        }
    }

    fun destroy() {
        clearHorizon()
        clearSkyDome()
        skyCompiledMat?.let { materialLoader.destroyMaterial(it) }
        skyCompiledMat = null
    }

    private fun rebuildHorizon(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        clearHorizon()
        val mesh = ProceduralPlaceholderMeshes.buildHorizonSilhouetteMesh(biome, 820f)
        val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 40f, 0f), Vec3(840f, 180f, 840f))
        val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.95f)
        horizonBuffers = buf
        horizonMaterial = mat
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, physics.camX, -2f, physics.camZ)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
            .material(0, mat)
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        horizonEntity = entity
    }

    private fun rebuildSkyDome(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        clearSkyDome()
        if (skyCompiledMat == null) {
            skyCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "sky_clouds.filamat")
        }
        val compiled = skyCompiledMat ?: return
        val matInst = materialLoader.createInstance(compiled)
        val cfg = filamentBiomeConfig(biome)
        setRgb(matInst, "zenithColor", cfg.zenithColor)
        setRgb(matInst, "horizonColor", cfg.horizonColor)
        setRgb(matInst, "sunGlowColor", cfg.sunGlowColor)
        setRgb(matInst, "sunColor", cfg.sunColor)
        setRgb(matInst, "cloudLightColor", cfg.cloudLightColor)
        setRgb(matInst, "cloudShadowColor", cfg.cloudShadowColor)
        if (matInst.material.hasParameter("cloudCover")) matInst.setParameter("cloudCover", cfg.cloudCover)
        if (matInst.material.hasParameter("time")) matInst.setParameter("time", physics.elapsedSec)
        if (matInst.material.hasParameter("sunDir")) {
            val s = cfg.sunDirection
            matInst.setParameter("sunDir", -s.x, -s.y, -s.z)
        }
        skyMaterial = matInst

        val domeMesh = ProceduralPlaceholderMeshes.buildSkyDomeMesh(1200f)
        val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, domeMesh, Vec3(0f, 0f, 0f), Vec3(1220f, 1220f, 1220f))
        skyBuffers = buf
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, physics.camX, 0f, physics.camZ)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
            .material(0, matInst)
            .priority(6)
            .fog(false)
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        skyEntity = entity
    }

    private fun clearHorizon() {
        if (horizonEntity != 0) {
            scene.removeEntity(horizonEntity)
            engine.destroyEntity(horizonEntity)
            EntityManager.get().destroy(horizonEntity)
            horizonEntity = 0
        }
        horizonBuffers?.destroy(engine)
        horizonBuffers = null
        horizonMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        horizonMaterial = null
    }

    private fun clearSkyDome() {
        if (skyEntity != 0) {
            scene.removeEntity(skyEntity)
            engine.destroyEntity(skyEntity)
            EntityManager.get().destroy(skyEntity)
            skyEntity = 0
        }
        skyBuffers?.destroy(engine)
        skyBuffers = null
        skyMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        skyMaterial = null
    }

    private fun setRgb(
        mat: MaterialInstance,
        name: String,
        rgb: Rgb,
    ) {
        if (mat.material.hasParameter(name)) {
            mat.setParameter(name, rgb.r, rgb.g, rgb.b)
        }
    }

    private fun fillTranslation(
        out: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
    ) {
        out.fill(0f)
        out[0] = 1f
        out[5] = 1f
        out[10] = 1f
        out[15] = 1f
        out[12] = tx
        out[13] = ty
        out[14] = tz
    }
}
