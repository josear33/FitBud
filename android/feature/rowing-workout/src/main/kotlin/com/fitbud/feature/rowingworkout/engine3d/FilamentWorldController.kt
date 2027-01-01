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
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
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
    val renderer: Renderer,
    val cameraNode: CameraNode,
    val materialLoader: MaterialLoader,
    val environmentLoader: EnvironmentLoader,
)

/**
 * Orchestrates the 4-biome flat-shaded low-poly Filament 3D diorama (`UI-0005 v5.0.0` / `CHG-0033`)
 * with real-time `768x384` planar mirror water reflections, Delaunay-jittered scrolling terrain,
 * static-batched 3-layer conifer forests, hanging `KM` portals, 3D shaded clouds, and `AgX` grading.
 */
class FilamentWorldController(
    private val deps: FilamentWorldDeps,
    private val deterministicSnapshot: DeterministicSnapshotConfig? = null,
) {
    private val context = deps.context
    private val engine = deps.engine
    private val scene = deps.scene
    private val materialLoader = deps.materialLoader

    private val physics = BoatPhysicsController()
    private val environmentManager = BiomeEnvironmentManager(engine, scene, deps.view, deps.environmentLoader)
    private val planarReflection = PlanarReflectionController(engine, scene)
    private val horizonAndSky = HorizonAndSkyController(context, engine, scene, materialLoader)
    private val propPool = InstancedPropPool(context, engine, scene, materialLoader)
    private val aerialAndMotes = DynamicParticlesAndAerialController(engine, scene, materialLoader)
    private val dynamicSkyMood = DynamicSkyMoodController()

    private val terrainEntities = IntArray(NUM_CHUNKS)
    private val terrainBuffers = arrayOfNulls<GpuMeshBuffers>(NUM_CHUNKS)
    private val chunkOriginZ = FloatArray(NUM_CHUNKS) { -it * CHUNK_LENGTH }
    private var terrainCompiledMat: Material? = null
    private var terrainMaterial: MaterialInstance? = null

    private var waterEntity: Int = 0
    private var waterBuffers: GpuMeshBuffers? = null
    private var waterCompiledMat: Material? = null
    private var waterMaterial: MaterialInstance? = null

    private var waterNormalTex: Texture? = null
    private var waterTextureAttempted: Boolean = false
    private val repeatSampler =
        TextureSampler(
            TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
            TextureSampler.MagFilter.LINEAR,
            TextureSampler.WrapMode.REPEAT,
        ).apply {
            anisotropy = 4f
        }

    private val clampSampler =
        TextureSampler(
            TextureSampler.MinFilter.LINEAR,
            TextureSampler.MagFilter.LINEAR,
            TextureSampler.WrapMode.CLAMP_TO_EDGE,
        )

    private val matrixScratch = FloatArray(16)
    private val ghostMatrix = FloatArray(16)
    private var ghostEntity: Int = 0
    private var ghostBuffers: GpuMeshBuffers? = null
    private var ghostMaterial: MaterialInstance? = null
    private var lastGhostDeltaMeters: Float? = null
    private var lastFrameNanos: Long = 0L
    private var currentBiome: Rowing3DBiome? = null
    private var currentEnvironment: Environment? = null

    fun applyBiome(biome: Rowing3DBiome): Environment {
        val existingEnv = currentEnvironment
        if (currentBiome == biome && existingEnv != null) {
            return existingEnv
        }
        val overrideJson = deterministicSnapshot?.recipeOverrideJson
        if (overrideJson != null) {
            RowingSceneRecipe.setActiveAlpine(RowingSceneRecipe.fromJson(overrideJson))
        } else {
            RowingSceneRecipe.loadAlpineFromAssets(context)
        }
        dynamicSkyMood.setBiome(biome)
        val env = environmentManager.applyBiome(biome)
        planarReflection.applyBiome(biome)
        currentEnvironment = env
        rebuildTerrain(biome)
        rebuildWater(biome)
        ensureGhostPacerEntity()
        horizonAndSky.rebuild(biome, physics)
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

    fun setWorkoutSkyPhase(phase: WorkoutSkyPhase) {
        dynamicSkyMood.setTargetPhase(phase)
    }

    /**
     * Updates the virtual Ghost Pacer lane transform reusing a preallocated 16-float matrix
     * so zero GC allocations occur per frame (`TASK-0004` / `PLAN-0002`).
     */
    fun updateGhostPacer(deltaMeters: Float?) {
        lastGhostDeltaMeters = deltaMeters
        if (ghostEntity == 0) return
        val tm = engine.transformManager
        val inst = tm.getInstance(ghostEntity)
        if (inst == 0) return
        if (deltaMeters == null) {
            fillTranslationMatrix(ghostMatrix, 0f, GHOST_HIDDEN_Y, physics.camZ)
        } else {
            val clampedZ = deltaMeters.coerceIn(-40f, 40f)
            val ghostZ = physics.camZ + clampedZ
            val laneX = riverCenterX(ghostZ) + GHOST_LANE_OFFSET_X
            fillTranslationMatrix(ghostMatrix, laneX, GHOST_WATER_OFFSET_Y, ghostZ)
        }
        tm.setTransform(inst, ghostMatrix)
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

        val snap = deterministicSnapshot
        if (snap != null && snap.enabled) {
            physics.applyDeterministicSnapshot(
                distanceMeters = snap.distanceMeters,
                strokePhase = snap.strokePhase,
                aspect = aspect,
                recipe = RowingSceneRecipe.currentAlpine(),
            )
        } else {
            physics.step(dt, speedFactor, cadenceSpm, aspect)
        }

        val fovDeg = computeAdaptiveFovDeg(aspect) + physics.fovBoostDeg.toDouble()
        deps.cameraNode.setProjection(
            fovDeg,
            aspect.coerceAtLeast(0.25f).toDouble(),
            0.15,
            1500.0,
            Camera.Fov.VERTICAL,
        )
        deps.cameraNode.lookAt(
            Float3(physics.camX, physics.camY, physics.camZ),
            Float3(physics.lookTargetX, physics.lookTargetY, physics.lookTargetZ),
            Float3(0f, 1f, 0f),
        )

        recycleChunksAroundCamera()
        updateWaterTransform()
        dynamicSkyMood.step(dt)
        horizonAndSky.update(physics)
        horizonAndSky.applyDynamicSkyMood(dynamicSkyMood)
        propPool.applyDynamicSkyMood(dynamicSkyMood)
        environmentManager.syncDynamicFogColor(dynamicSkyMood.fogColor)
        planarReflection.syncDynamicFogColor(dynamicSkyMood.fogColor)
        waterMaterial?.let { mat ->
            if (waterCompiledMat != null) {
                dynamicSkyMood.applyToWaterMaterial(mat)
            }
        }
        updateCompiledTerrainTime()
        aerialAndMotes.update(physics)
        updateGhostPacer(lastGhostDeltaMeters)
        planarReflection.renderReflection(deps.renderer, waterEntity, physics, fovDeg, aspect)
    }

    fun destroy() {
        clearTerrain()
        clearWater()
        clearGhostPacer()
        horizonAndSky.destroy()
        aerialAndMotes.destroy()
        propPool.destroy()
        planarReflection.destroy()
        environmentManager.destroy()
        terrainCompiledMat?.let { materialLoader.destroyMaterial(it) }
        waterCompiledMat?.let { materialLoader.destroyMaterial(it) }
        terrainCompiledMat = null
        waterCompiledMat = null
        waterNormalTex?.let { engine.destroyTexture(it) }
        waterNormalTex = null
        waterTextureAttempted = false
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
                ?: run {
                    fitbud3dError("Terrain using fallback vertex-color PBR material")
                    ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                        materialLoader = materialLoader,
                        doubleSided = false,
                        metallic = 0.0f,
                        roughness = 0.90f,
                    )
                }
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
        ensureWaterNormalTextureLoaded()
        val hasWaterSampler = waterNormalTex != null
        if (hasWaterSampler && waterCompiledMat == null) {
            waterCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "water_pbr.filamat")
        } else if (!hasWaterSampler) {
            fitbud3dError("Water normal texture missing; using vertex-color PBR fallback")
        }
        val matInst =
            (if (hasWaterSampler) waterCompiledMat else null)?.let { materialLoader.createInstance(it) }
                ?: run {
                    fitbud3dError("Water using fallback vertex-color PBR material")
                    ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                        materialLoader = materialLoader,
                        doubleSided = false,
                        metallic = 0.02f,
                        roughness = 0.24f,
                    )
                }
        waterMaterial = matInst
        applyOptionalWaterUniforms(matInst, filamentBiomeConfig(biome))

        val waterMesh = ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh(biome)
        val buffers =
            ProceduralTerrainMeshBuilder.uploadMesh(
                engine,
                waterMesh,
                Vec3(0f, 0f, -WORLD_PERIOD_Z * 0.5f),
                Vec3(124f, 1f, WORLD_PERIOD_Z * 0.6f),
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

    private fun ensureGhostPacerEntity() {
        if (ghostEntity != 0) return
        val mesh = ProceduralPlaceholderMeshes.buildGhostPacerMesh()
        val buffers = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 0.2f, 0f), Vec3(1f, 1f, 3f))
        val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0.05f, 0.60f)
        val entity = EntityManager.get().create()
        fillTranslationMatrix(ghostMatrix, 0f, GHOST_HIDDEN_Y, physics.camZ)
        engine.transformManager.create(entity, 0, ghostMatrix)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buffers.vertexBuffer, buffers.indexBuffer)
            .material(0, mat)
            .boundingBox(buffers.bounds)
            .castShadows(false)
            .receiveShadows(true)
            .build(engine, entity)
        scene.addEntity(entity)
        ghostBuffers = buffers
        ghostMaterial = mat
        ghostEntity = entity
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
        if (waterCompiledMat != null && waterMat.material.hasParameter("time")) {
            waterMat.setParameter("time", physics.elapsedSec)
            if (waterMat.material.hasParameter("wakeStrength")) {
                waterMat.setParameter("wakeStrength", physics.wakeStrength)
            }
            if (waterMat.material.hasParameter("boatPos")) {
                waterMat.setParameter("boatPos", physics.camX, 0f, physics.camZ)
            }
        }
    }

    private fun updateCompiledTerrainTime() {
        val mat = terrainMaterial ?: return
        if (terrainCompiledMat != null && mat.material.hasParameter("time")) {
            mat.setParameter("time", physics.elapsedSec)
        }
    }

    private fun ensureWaterNormalTextureLoaded() {
        if (waterTextureAttempted) return
        waterTextureAttempted = true
        waterNormalTex =
            ProceduralTerrainMeshBuilder.loadAssetTexture(
                engine = engine,
                context = context,
                assetPath = "textures/water_normal.png",
                srgb = false,
            )
    }

    private fun setFloatIfPresent(
        mat: MaterialInstance,
        name: String,
        value: Float,
    ) {
        if (mat.material.hasParameter(name)) {
            mat.setParameter(name, value)
        }
    }

    private fun setRgbIfPresent(
        mat: MaterialInstance,
        name: String,
        rgb: Rgb,
    ) {
        if (mat.material.hasParameter(name)) {
            mat.setParameter(name, rgb.r, rgb.g, rgb.b)
        }
    }

    private fun applyOptionalTerrainUniforms(
        mat: MaterialInstance,
        cfg: FilamentBiomeConfig,
    ) {
        if (terrainCompiledMat == null) return
        setFloatIfPresent(mat, "biomeId", cfg.biomeId)
        setFloatIfPresent(mat, "time", physics.elapsedSec)
        setRgbIfPresent(mat, "meadowLow", cfg.groundColor)
        setRgbIfPresent(mat, "meadowHigh", cfg.grassColor)
        setRgbIfPresent(mat, "shoreColor", cfg.shoreColor)
        setRgbIfPresent(mat, "rockShade", cfg.rockShadeColor)
        setRgbIfPresent(mat, "rockLit", cfg.rockColor)
        setRgbIfPresent(mat, "snowColor", cfg.snowColor)
        setFloatIfPresent(mat, "mtnStartY", cfg.mtnStartY)
        setFloatIfPresent(mat, "mtnEndY", cfg.mtnEndY)
        setFloatIfPresent(mat, "snowStartY", cfg.snowStartY)
        setFloatIfPresent(mat, "snowEndY", cfg.snowEndY)
    }

    private fun applyOptionalWaterUniforms(
        mat: MaterialInstance,
        cfg: FilamentBiomeConfig,
    ) {
        if (waterCompiledMat == null) return
        if (mat.material.hasParameter("reflectionMap")) {
            mat.setParameter("reflectionMap", planarReflection.colorTexture, clampSampler)
        }
        setFloatIfPresent(mat, "hasReflection", 1.0f)
        val normalTex = waterNormalTex
        if (normalTex != null && mat.material.hasParameter("waterNormal")) {
            mat.setParameter("waterNormal", normalTex, repeatSampler)
        }
        val recipe = RowingSceneRecipe.currentAlpine()
        setRgbIfPresent(mat, "deepColor", cfg.deepWaterColor)
        setRgbIfPresent(mat, "shallowColor", cfg.shallowWaterColor)
        setRgbIfPresent(mat, "foamColor", cfg.foamColor)
        setRgbIfPresent(mat, "sunGlowColor", cfg.sunGlowColor)
        if (mat.material.hasParameter("sunDir")) {
            val s = cfg.sunDirection
            mat.setParameter("sunDir", -s.x, -s.y, -s.z)
        }
        setFloatIfPresent(mat, "bankAsymmetry", 1.0f)
        setFloatIfPresent(mat, "worldPeriodZ", WORLD_PERIOD_Z)
        setFloatIfPresent(mat, "urbanShimmer", cfg.urbanShimmer)
        setFloatIfPresent(mat, "wakeStrength", physics.wakeStrength)
        setFloatIfPresent(mat, "reflectionMinMix", cfg.reflectionMinMix)
        setFloatIfPresent(mat, "reflectionMaxMix", cfg.reflectionMaxMix)
        setFloatIfPresent(mat, "waveDistortion", cfg.waveDistortion)
        setFloatIfPresent(mat, "fresnelPower", cfg.fresnelPower)
        setFloatIfPresent(mat, "shoreFoamWidth", cfg.shoreFoamWidth)
        setFloatIfPresent(mat, "riverHalfWidthBase", recipe.riverHalfWidthBase)
        setFloatIfPresent(mat, "riverSwayScale", recipe.riverSwayScale)
        if (mat.material.hasParameter("boatPos")) mat.setParameter("boatPos", physics.camX, 0f, physics.camZ)
        setFloatIfPresent(mat, "time", physics.elapsedSec)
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

    private fun clearGhostPacer() {
        if (ghostEntity != 0) {
            scene.removeEntity(ghostEntity)
            engine.destroyEntity(ghostEntity)
            EntityManager.get().destroy(ghostEntity)
            ghostEntity = 0
        }
        ghostBuffers?.destroy(engine)
        ghostBuffers = null
        ghostMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        ghostMaterial = null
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

    private companion object {
        const val GHOST_LANE_OFFSET_X = 3.2f
        const val GHOST_WATER_OFFSET_Y = 0.08f
        const val GHOST_HIDDEN_Y = -60f
    }
}
