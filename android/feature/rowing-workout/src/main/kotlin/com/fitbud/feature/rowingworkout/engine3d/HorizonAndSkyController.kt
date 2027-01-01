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

    private val cloudEntities = IntArray(MAX_CLOUD_CLUSTERS)
    private val cloudBuffers = arrayOfNulls<GpuMeshBuffers>(MAX_CLOUD_CLUSTERS)
    private val cloudBaseX = FloatArray(MAX_CLOUD_CLUSTERS)
    private val cloudBaseY = FloatArray(MAX_CLOUD_CLUSTERS)
    private val cloudBaseZ = FloatArray(MAX_CLOUD_CLUSTERS)
    private val cloudScale = FloatArray(MAX_CLOUD_CLUSTERS)
    private var cloudCompiledMat: Material? = null
    private var cloudMaterial: MaterialInstance? = null
    private var activeCloudCount: Int = 0

    private val matrixScratch = FloatArray(16)

    fun rebuild(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        rebuildHorizonLayers(biome, physics)
        rebuildSkyDome(biome, physics)
        rebuildLowPolyClouds(biome, physics)
    }

    fun update(physics: BoatPhysicsController) {
        val tm = engine.transformManager
        setEntityTranslation(tm, horizonEntity, physics.camX, -2f, physics.camZ)
        setEntityTranslation(tm, midValleyEntity, physics.camX, -1f, physics.camZ)
        setEntityTranslation(tm, skyEntity, physics.camX, 0f, physics.camZ)
        val drift = if (physics.speedMps == 0f) 0f else ((physics.elapsedSec * CLOUD_DRIFT_MPS) % CLOUD_WRAP_SPAN)
        for (i in 0 until activeCloudCount) {
            val rawX = cloudBaseX[i] + drift
            val wrappedX = if (rawX > CLOUD_WRAP_HALF) rawX - CLOUD_WRAP_SPAN else rawX
            setEntityTranslationScale(
                entity = cloudEntities[i],
                tx = physics.camX + wrappedX,
                ty = cloudBaseY[i],
                tz = physics.camZ + cloudBaseZ[i],
                scale = cloudScale[i],
            )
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
        clearHorizonLayers()
        clearSkyDome()
        clearClouds()
        skyCompiledMat?.let { materialLoader.destroyMaterial(it) }
        skyCompiledMat = null
        cloudCompiledMat?.let { materialLoader.destroyMaterial(it) }
        cloudCompiledMat = null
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

    private fun rebuildLowPolyClouds(
        biome: Rowing3DBiome,
        physics: BoatPhysicsController,
    ) {
        clearClouds()
        if (biome != Rowing3DBiome.ALPINE_LAKE) return
        val count = RowingSceneRecipe.currentAlpine().cloudClusterCount.coerceIn(0, MAX_CLOUD_CLUSTERS)
        if (count <= 0) return
        val mat = createCloudMaterial(biome)
        cloudMaterial = mat
        val em = EntityManager.get()
        for (i in 0 until count) {
            val preset = CLOUD_PRESETS[i]
            cloudBaseX[i] = preset[0]
            cloudBaseY[i] = preset[1]
            cloudBaseZ[i] = preset[2]
            cloudScale[i] = preset[3]
            val mesh = ProceduralPlaceholderMeshes.buildLowPolyCloudClusterMesh(i * 19 + 7)
            val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 1.0f, 0f), Vec3(20f, 8f, 10f))
            cloudBuffers[i] = buf
            val entity = em.create()
            fillTranslationScale(
                matrixScratch,
                physics.camX + cloudBaseX[i],
                cloudBaseY[i],
                physics.camZ + cloudBaseZ[i],
                cloudScale[i],
            )
            engine.transformManager.create(entity, 0, matrixScratch)
            RenderableManager
                .Builder(1)
                .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
                .material(0, mat)
                .boundingBox(buf.bounds)
                .fog(false)
                .castShadows(false)
                .receiveShadows(false)
                .build(engine, entity)
            scene.addEntity(entity)
            cloudEntities[i] = entity
        }
        activeCloudCount = count
    }

    private fun createCloudMaterial(biome: Rowing3DBiome): MaterialInstance {
        if (cloudCompiledMat == null) {
            cloudCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "prop_pbr.filamat")
        }
        val cfg = filamentBiomeConfig(biome)
        val compiledCloud = cloudCompiledMat
        return if (compiledCloud != null) {
            materialLoader.createInstance(compiledCloud).apply {
                if (material.hasParameter("metallic")) setParameter("metallic", 0f)
                if (material.hasParameter("roughness")) setParameter("roughness", 0.96f)
                if (material.hasParameter("reflectance")) setParameter("reflectance", 0.10f)
                if (material.hasParameter("sunDir")) {
                    val s = cfg.sunDirection
                    setParameter("sunDir", -s.x, -s.y, -s.z)
                }
                setRgb(this, "sunGlowColor", cfg.sunGlowColor)
            }
        } else {
            ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0f, 0.96f)
        }
    }

    private fun clearClouds() {
        val em = EntityManager.get()
        for (i in 0 until MAX_CLOUD_CLUSTERS) {
            val entity = cloudEntities[i]
            if (entity != 0) {
                scene.removeEntity(entity)
                engine.destroyEntity(entity)
                em.destroy(entity)
                cloudEntities[i] = 0
            }
            cloudBuffers[i]?.destroy(engine)
            cloudBuffers[i] = null
        }
        cloudMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        cloudMaterial = null
        activeCloudCount = 0
    }

    private fun setEntityTranslationScale(
        entity: Int,
        tx: Float,
        ty: Float,
        tz: Float,
        scale: Float,
    ) {
        if (entity == 0) return
        val tm = engine.transformManager
        val inst = tm.getInstance(entity)
        if (inst != 0) {
            fillTranslationScale(matrixScratch, tx, ty, tz, scale)
            tm.setTransform(inst, matrixScratch)
        }
    }

    private fun fillTranslationScale(
        out: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        scale: Float,
    ) {
        out.fill(0f)
        out[0] = scale
        out[5] = scale
        out[10] = scale
        out[15] = 1f
        out[12] = tx
        out[13] = ty
        out[14] = tz
    }

    private companion object {
        const val MAX_CLOUD_CLUSTERS = 6
        const val CLOUD_DRIFT_MPS = 0.35f
        const val CLOUD_WRAP_SPAN = 420f
        const val CLOUD_WRAP_HALF = 210f

        // (baseX, baseY, baseZ, uniformScale): hero cluster upper-right, mid-left warm puff, distant valley puffs
        val CLOUD_PRESETS =
            arrayOf(
                floatArrayOf(82f, 54f, -215f, 1.75f),
                floatArrayOf(-76f, 44f, -255f, 1.15f),
                floatArrayOf(26f, 35f, -320f, 0.80f),
                floatArrayOf(-128f, 62f, -305f, 1.10f),
                floatArrayOf(148f, 48f, -280f, 1.05f),
                floatArrayOf(-24f, 64f, -345f, 0.72f),
            )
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
