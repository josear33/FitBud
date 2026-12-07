@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import android.content.Context
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import com.google.android.filament.TransformManager
import com.google.android.filament.View
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.environment.Environment
import io.github.sceneview.loaders.EnvironmentLoader
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.node.CameraNode
import kotlin.math.floor

data class FilamentWorldDeps(
    val context: Context,
    val engine: Engine,
    val scene: Scene,
    val view: View,
    val cameraNode: CameraNode,
    val materialLoader: MaterialLoader,
    val environmentLoader: EnvironmentLoader,
)

/**
 * Orchestrates the hybrid PBR Filament 3D world: scrolling `144x72` terrain chunks, PBR river water,
 * instanced 3D props, unobstructed water-level camera, aerial actors, 3D clouds, and atmospheric motes.
 */
class FilamentWorldController(
    private val deps: FilamentWorldDeps,
) {
    private val context = deps.context
    private val engine = deps.engine
    private val scene = deps.scene
    private val materialLoader = deps.materialLoader

    private val physics = BoatPhysicsController()
    private val environmentManager = BiomeEnvironmentManager(engine, scene, deps.view, deps.environmentLoader)
    private val propPool = InstancedPropPool(engine, scene, materialLoader)
    private val aerialAndMotes = DynamicParticlesAndAerialController(engine, scene, materialLoader)

    private val terrainEntities = IntArray(NUM_CHUNKS)
    private val terrainBuffers = arrayOfNulls<GpuMeshBuffers>(NUM_CHUNKS)
    private val chunkOriginZ = FloatArray(NUM_CHUNKS) { -it * CHUNK_LENGTH }
    private var terrainCompiledMat: Material? = null
    private var terrainMaterial: MaterialInstance? = null

    private var waterEntity: Int = 0
    private var waterBuffers: GpuMeshBuffers? = null
    private var waterCompiledMat: Material? = null
    private var waterMaterial: MaterialInstance? = null

    private val matrixScratch = FloatArray(16)
    private var lastFrameNanos: Long = 0L
    private var currentBiome: Rowing3DBiome? = null
    private var currentEnvironment: Environment? = null

    fun applyBiome(biome: Rowing3DBiome): Environment {
        val existingEnv = currentEnvironment
        if (currentBiome == biome && existingEnv != null) {
            return existingEnv
        }
        val env = environmentManager.applyBiome(biome)
        currentEnvironment = env
        rebuildTerrain(biome)
        rebuildWater(biome)
        aerialAndMotes.ensureInitialized(biome)
        propPool.rebuildForBiome(biome)
        syncChunkTransforms()
        currentBiome = biome
        return env
    }

    fun onDragLook(
        deltaYawRad: Float,
        deltaPitchRad: Float,
    ) {
        physics.adjustLook(deltaYawRad, deltaPitchRad)
    }

    fun onFrame(
        frameTimeNanos: Long,
        speedFactor: Float,
        cadenceSpm: Double,
        aspect: Float,
    ) {
        val dt =
            if (lastFrameNanos == 0L) {
                0.016f
            } else {
                ((frameTimeNanos - lastFrameNanos) * 1e-9f).coerceIn(0.001f, 0.05f)
            }
        lastFrameNanos = frameTimeNanos

        physics.step(dt, speedFactor, cadenceSpm, aspect)

        deps.cameraNode.setProjection(
            computeAdaptiveFovDeg(aspect),
            aspect.coerceAtLeast(0.25f).toDouble(),
            0.15,
            520.0,
            Camera.Fov.VERTICAL,
        )
        deps.cameraNode.lookAt(
            Float3(physics.camX, physics.camY, physics.camZ),
            Float3(physics.lookTargetX, physics.lookTargetY, physics.lookTargetZ),
            Float3(0f, 1f, 0f),
        )

        recycleChunksAroundCamera()
        updateWaterTransform()
        aerialAndMotes.update(physics)
    }

    fun destroy() {
        clearTerrain()
        clearWater()

        aerialAndMotes.destroy()
        propPool.destroy()
        environmentManager.destroy()
        terrainCompiledMat?.let { materialLoader.destroyMaterial(it) }
        waterCompiledMat?.let { materialLoader.destroyMaterial(it) }
        terrainCompiledMat = null
        waterCompiledMat = null
        currentEnvironment = null
        currentBiome = null
    }

    private fun rebuildTerrain(biome: Rowing3DBiome) {
        clearTerrain()
        if (terrainCompiledMat == null) {
            terrainCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "terrain_pbr.filamat")
        }
        val matInst =
            terrainCompiledMat?.let { materialLoader.createInstance(it) }
                ?: ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                    materialLoader = materialLoader,
                    doubleSided = false,
                    metallic = 0.0f,
                    roughness = 0.90f,
                )
        terrainMaterial = matInst
        applyOptionalTerrainUniforms(matInst, filamentBiomeConfig(biome))

        val tm = engine.transformManager
        val em = EntityManager.get()
        for (i in 0 until NUM_CHUNKS) {
            chunkOriginZ[i] = -i * CHUNK_LENGTH
            val chunkData = ProceduralTerrainMeshBuilder.buildTerrainChunkData(biome, i)
            val buffers =
                ProceduralTerrainMeshBuilder.uploadMesh(
                    engine,
                    chunkData.mesh,
                    chunkData.boundsCenter,
                    chunkData.boundsHalfExtent,
                )
            terrainBuffers[i] = buffers
            val entity = em.create()
            fillTranslationMatrix(matrixScratch, 0f, 0f, chunkOriginZ[i])
            tm.create(entity, 0, matrixScratch)
            RenderableManager
                .Builder(1)
                .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buffers.vertexBuffer, buffers.indexBuffer)
                .material(0, matInst)
                .boundingBox(buffers.bounds)
                .castShadows(false)
                .receiveShadows(true)
                .build(engine, entity)
            scene.addEntity(entity)
            terrainEntities[i] = entity
        }
    }

    private fun rebuildWater(biome: Rowing3DBiome) {
        clearWater()
        if (waterCompiledMat == null) {
            waterCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "water_pbr.filamat")
        }
        val matInst =
            waterCompiledMat?.let { materialLoader.createInstance(it) }
                ?: ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                    materialLoader = materialLoader,
                    doubleSided = false,
                    metallic = 0.02f,
                    roughness = 0.24f,
                )
        waterMaterial = matInst
        applyOptionalWaterUniforms(matInst, filamentBiomeConfig(biome))

        val waterMesh = ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh(biome)
        val buffers =
            ProceduralTerrainMeshBuilder.uploadMesh(
                engine,
                waterMesh,
                Vec3(0f, 0f, -WORLD_PERIOD_Z * 0.5f),
                Vec3(80f, 1f, WORLD_PERIOD_Z * 0.6f),
            )
        waterBuffers = buffers
        val entity = EntityManager.get().create()
        fillTranslationMatrix(matrixScratch, 0f, 0f, 0f)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buffers.vertexBuffer, buffers.indexBuffer)
            .material(0, matInst)
            .boundingBox(buffers.bounds)
            .castShadows(false)
            .receiveShadows(true)
            .build(engine, entity)
        scene.addEntity(entity)
        waterEntity = entity
    }

    private fun recycleChunksAroundCamera() {
        val tm = engine.transformManager
        val camZ = physics.camZ
        for (i in 0 until NUM_CHUNKS) {
            if (chunkOriginZ[i] - CHUNK_LENGTH > camZ + CHUNK_LENGTH * 0.45f) {
                recycleSingleChunk(i, tm)
            }
        }
    }

    private fun recycleSingleChunk(
        index: Int,
        tm: TransformManager,
    ) {
        chunkOriginZ[index] -= WORLD_PERIOD_Z
        val entity = terrainEntities[index]
        if (entity != 0) {
            val inst = tm.getInstance(entity)
            if (inst != 0) {
                fillTranslationMatrix(matrixScratch, 0f, 0f, chunkOriginZ[index])
                tm.setTransform(inst, matrixScratch)
            }
        }
        propPool.setChunkOriginZ(index, chunkOriginZ[index])
    }

    private fun syncChunkTransforms() {
        val tm = engine.transformManager
        for (i in 0 until NUM_CHUNKS) {
            val inst = tm.getInstance(terrainEntities[i])
            if (inst != 0) {
                fillTranslationMatrix(matrixScratch, 0f, 0f, chunkOriginZ[i])
                tm.setTransform(inst, matrixScratch)
            }
            propPool.setChunkOriginZ(i, chunkOriginZ[i])
        }
    }

    private fun updateWaterTransform() {
        if (waterEntity == 0) return
        val waterSnapZ = floor((physics.camZ + 80f) / 40f) * 40f
        val tm = engine.transformManager
        val inst = tm.getInstance(waterEntity)
        if (inst != 0) {
            fillTranslationMatrix(matrixScratch, 0f, 0f, waterSnapZ)
            tm.setTransform(inst, matrixScratch)
        }
        val waterMat = waterMaterial ?: return
        if (waterCompiledMat != null && waterMat.material.hasParameter("uTime")) {
            waterMat.setParameter("uTime", physics.elapsedSec)
            if (waterMat.material.hasParameter("uWakeStrength")) {
                waterMat.setParameter("uWakeStrength", physics.wakeStrength)
            }
            if (waterMat.material.hasParameter("uBoatZ")) {
                waterMat.setParameter("uBoatZ", physics.camZ)
            }
        }
    }

    private fun applyOptionalTerrainUniforms(
        mat: MaterialInstance,
        cfg: FilamentBiomeConfig,
    ) {
        if (terrainCompiledMat == null) return
        if (mat.material.hasParameter("uBiomeId")) mat.setParameter("uBiomeId", cfg.biomeId)
        if (mat.material.hasParameter("uGroundColor")) {
            mat.setParameter("uGroundColor", cfg.groundColor.r, cfg.groundColor.g, cfg.groundColor.b)
        }
        if (mat.material.hasParameter("uGrassColor")) {
            mat.setParameter("uGrassColor", cfg.grassColor.r, cfg.grassColor.g, cfg.grassColor.b)
        }
        if (mat.material.hasParameter("uRockColor")) {
            mat.setParameter("uRockColor", cfg.rockColor.r, cfg.rockColor.g, cfg.rockColor.b)
        }
    }

    private fun applyOptionalWaterUniforms(
        mat: MaterialInstance,
        cfg: FilamentBiomeConfig,
    ) {
        if (waterCompiledMat == null) return
        if (mat.material.hasParameter("uDeepColor")) {
            mat.setParameter("uDeepColor", cfg.deepWaterColor.r, cfg.deepWaterColor.g, cfg.deepWaterColor.b)
        }
        if (mat.material.hasParameter("uShallowColor")) {
            mat.setParameter("uShallowColor", cfg.shallowWaterColor.r, cfg.shallowWaterColor.g, cfg.shallowWaterColor.b)
        }
        if (mat.material.hasParameter("uFoamColor")) {
            mat.setParameter("uFoamColor", cfg.foamColor.r, cfg.foamColor.g, cfg.foamColor.b)
        }
    }

    private fun clearTerrain() {
        val em = EntityManager.get()
        for (i in 0 until NUM_CHUNKS) {
            val e = terrainEntities[i]
            if (e != 0) {
                scene.removeEntity(e)
                engine.destroyEntity(e)
                em.destroy(e)
                terrainEntities[i] = 0
            }
            terrainBuffers[i]?.destroy(engine)
            terrainBuffers[i] = null
        }
        terrainMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        terrainMaterial = null
    }

    private fun clearWater() {
        if (waterEntity != 0) {
            scene.removeEntity(waterEntity)
            engine.destroyEntity(waterEntity)
            EntityManager.get().destroy(waterEntity)
            waterEntity = 0
        }
        waterBuffers?.destroy(engine)
        waterBuffers = null
        waterMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        waterMaterial = null
    }

    private fun fillTranslationMatrix(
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
