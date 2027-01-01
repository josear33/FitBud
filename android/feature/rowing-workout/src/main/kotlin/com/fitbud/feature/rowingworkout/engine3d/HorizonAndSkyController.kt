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
 * Manages the multi-layered distant horizon (`780 m` mountain range + `350 m` interlocking valley
 * spurs & misty distant treeline curtain) and the `1200 m` atmospheric sky dome with layered
 * sunlit cumulus & high cirrus clouds (`UI-0005 v5.1.0` / `CHG-0034`) — zero floating cloud blobs.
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

    private var midValleyEntity: Int = 0
    private var midValleyBuffers: GpuMeshBuffers? = null
    private var midValleyMaterial: MaterialInstance? = null

    private var skyEntity: Int = 0
    private var skyBuffers: GpuMeshBuffers? = null
    private var skyCompiledMat: Material? = null
    private var skyMaterial: MaterialInstance? = null

    private val matrixScratch = FloatArray(16)

    fun rebuild(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        rebuildHorizonLayers(biome, physics)
        rebuildSkyDome(biome, physics)
    }

    fun update(physics: BoatPhysicsController) {
        val tm = engine.transformManager
        setEntityTranslation(tm, horizonEntity, physics.camX, -2f, physics.camZ)
        setEntityTranslation(tm, midValleyEntity, physics.camX, -1f, physics.camZ)
        setEntityTranslation(tm, skyEntity, physics.camX, 0f, physics.camZ)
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
        clearHorizonLayers()
        clearSkyDome()
        skyCompiledMat?.let { materialLoader.destroyMaterial(it) }
        skyCompiledMat = null
    }

    private fun rebuildHorizonLayers(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        clearHorizonLayers()
        val farMesh = ProceduralPlaceholderMeshes.buildHorizonSilhouetteMesh(biome, 780f)
        val farBuf = ProceduralTerrainMeshBuilder.uploadMesh(engine, farMesh, Vec3(0f, 60f, 0f), Vec3(820f, 240f, 820f))
        val farMat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.96f)
        horizonBuffers = farBuf
        horizonMaterial = farMat
        horizonEntity = createCenteredEntity(farBuf, farMat, Vec3(physics.camX, -2f, physics.camZ), true)

        val midMesh = ProceduralPlaceholderMeshes.buildMidValleyAndDistantTreelineMesh(biome)
        val midBuf = ProceduralTerrainMeshBuilder.uploadMesh(engine, midMesh, Vec3(0f, 35f, 0f), Vec3(460f, 160f, 460f))
        val midMat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.95f)
        midValleyBuffers = midBuf
        midValleyMaterial = midMat
        midValleyEntity = createCenteredEntity(midBuf, midMat, Vec3(physics.camX, -1f, physics.camZ), true)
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
        val buf =
            ProceduralTerrainMeshBuilder.uploadMesh(
                engine,
                domeMesh,
                Vec3(0f, 0f, 0f),
                Vec3(1220f, 1220f, 1220f),
            )
        skyBuffers = buf
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, physics.camX, 0f, physics.camZ)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
            .material(0, matInst)
            .boundingBox(buf.bounds)
            .priority(6)
            .fog(false)
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        skyEntity = entity
    }

    private fun createCenteredEntity(
        buf: GpuMeshBuffers,
        mat: MaterialInstance,
        origin: Vec3,
        applyFog: Boolean,
    ): Int {
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, origin.x, origin.y, origin.z)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
            .material(0, mat)
            .fog(applyFog)
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        return entity
    }

    private fun setEntityTranslation(
        tm: com.google.android.filament.TransformManager,
        entity: Int,
        tx: Float,
        ty: Float,
        tz: Float,
    ) {
        if (entity == 0) return
        val inst = tm.getInstance(entity)
        if (inst != 0) {
            fillTranslation(matrixScratch, tx, ty, tz)
            tm.setTransform(inst, matrixScratch)
        }
    }

    private fun clearHorizonLayers() {
        destroySingleLayer(horizonEntity, horizonBuffers, horizonMaterial)
        horizonEntity = 0
        horizonBuffers = null
        horizonMaterial = null
        destroySingleLayer(midValleyEntity, midValleyBuffers, midValleyMaterial)
        midValleyEntity = 0
        midValleyBuffers = null
        midValleyMaterial = null
    }

    private fun clearSkyDome() {
        destroySingleLayer(skyEntity, skyBuffers, skyMaterial)
        skyEntity = 0
        skyBuffers = null
        skyMaterial = null
    }

    private fun destroySingleLayer(
        entity: Int,
        buffers: GpuMeshBuffers?,
        material: MaterialInstance?,
    ) {
        if (entity != 0) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
        buffers?.destroy(engine)
        material?.let { materialLoader.destroyMaterialInstance(it) }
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
