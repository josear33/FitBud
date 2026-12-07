@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import com.google.android.filament.TransformManager
import io.github.sceneview.loaders.MaterialLoader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class PropPlacement(
    val archetype: PropArchetype,
    val x: Float,
    val y: Float,
    val localZ: Float,
    val yawRad: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
)

private val ALPINE_TREE_POOL =
    listOf(
        PropArchetype.PINE_SPRUCE,
        PropArchetype.PINE_SCOTS,
        PropArchetype.SILVER_BIRCH,
        PropArchetype.OAK_BROADLEAF,
        PropArchetype.WEEPING_WILLOW,
        PropArchetype.SHRUB_JUNIPER,
    )

private val CANYON_TREE_POOL =
    listOf(
        PropArchetype.SHRUB_JUNIPER,
        PropArchetype.PINE_SCOTS,
        PropArchetype.OAK_BROADLEAF,
        PropArchetype.WEEPING_WILLOW,
        PropArchetype.SILVER_BIRCH,
        PropArchetype.PINE_SPRUCE,
    )

private val URBAN_TREE_POOL =
    listOf(
        PropArchetype.OAK_BROADLEAF,
        PropArchetype.SILVER_BIRCH,
        PropArchetype.WEEPING_WILLOW,
        PropArchetype.SHRUB_JUNIPER,
        PropArchetype.PINE_SCOTS,
        PropArchetype.PINE_SPRUCE,
    )

private val SHORE_FLORA_POOL =
    listOf(
        PropArchetype.REEDS_CATTAIL,
        PropArchetype.MEADOW_GRASS_TUFT,
        PropArchetype.RIVER_FERN,
        PropArchetype.WATER_LILIES,
        PropArchetype.MOSSY_DRIFTWOOD,
        PropArchetype.BOULDER_SMOOTH,
    )

fun buildChunkPlacements(
    biome: Rowing3DBiome,
    chunkIndex: Int,
): List<PropPlacement> {
    val placements = ArrayList<PropPlacement>(56)
    val worldStartZ = -chunkIndex * CHUNK_LENGTH
    val treePool =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> ALPINE_TREE_POOL
            Rowing3DBiome.CANYON_RIVER -> CANYON_TREE_POOL
            Rowing3DBiome.URBAN_WATERFRONT -> URBAN_TREE_POOL
        }

    addBankTrees(biome, chunkIndex, worldStartZ, treePool, placements)
    addShoreFlora(biome, chunkIndex, worldStartZ, placements)
    addPeriodicDockIfScheduled(biome, chunkIndex, worldStartZ, placements)
    if (biome == Rowing3DBiome.URBAN_WATERFRONT) {
        addUrbanBuildings(chunkIndex, worldStartZ, placements)
    }
    return placements
}

private fun addBankTrees(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    treePool: List<PropArchetype>,
    out: MutableList<PropPlacement>,
) {
    val slotsPerSide = 12
    for (slot in 0 until slotsPerSide) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 31, sideIdx + 1, biome.ordinal + 5)
            val h2 = hash2DSeeded(slot + chunkIndex * 47, sideIdx + 7, biome.ordinal + 17)
            val h3 = hash2DSeeded(slot + chunkIndex * 59, sideIdx + 13, biome.ordinal + 29)
            val localZ = -((slot + 0.15f + h1 * 0.70f) / slotsPerSide) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val halfW = riverHalfWidth(worldZ, side)
            val maxExtra = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 12f else 52f
            val bankDist = 4.2f + h2 * maxExtra
            val x = riverCenterX(worldZ) + side * (halfW + bankDist)
            val y = sampleTerrainHeight(biome, x, worldZ) - 0.65f
            val archetype = treePool[(slot + chunkIndex + sideIdx * 3) % treePool.size]
            val scale = 0.80f + h3 * 0.65f
            out.add(
                PropPlacement(
                    archetype = archetype,
                    x = x,
                    y = y,
                    localZ = localZ,
                    yawRad = h1 * (2f * PI.toFloat()),
                    scaleX = scale,
                    scaleY = scale * (0.90f + h2 * 0.28f),
                    scaleZ = scale,
                ),
            )
        }
    }
}

private fun addShoreFlora(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val floraCount = 12
    for (slot in 0 until floraCount) {
        val side = if (slot % 2 == 0) -1f else 1f
        val h1 = hash2DSeeded(slot + chunkIndex * 41, 19, biome.ordinal + 97)
        val h2 = hash2DSeeded(slot + chunkIndex * 61, 23, biome.ordinal + 109)
        val localZ = -((slot + 0.10f + h1 * 0.80f) / floraCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val archetype =
            if (biome == Rowing3DBiome.CANYON_RIVER && slot % 4 == 3) {
                PropArchetype.BOULDER_CRAG
            } else {
                SHORE_FLORA_POOL[(slot + chunkIndex) % SHORE_FLORA_POOL.size]
            }
        val halfW = riverHalfWidth(worldZ, side)
        val distOffset = if (archetype == PropArchetype.WATER_LILIES) -2.4f - h2 * 2.2f else 0.7f + h2 * 4.5f
        val x = riverCenterX(worldZ) + side * (halfW + distOffset)
        val y =
            if (archetype == PropArchetype.WATER_LILIES) {
                0.03f
            } else {
                sampleTerrainHeight(biome, x, worldZ) - 0.28f
            }
        val s = 0.75f + h1 * 0.55f
        out.add(PropPlacement(archetype, x, y, localZ, h2 * (2f * PI.toFloat()), s, s, s))
    }
}

private fun addPeriodicDockIfScheduled(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    if (chunkIndex % 3 != 0) return
    val localZ = -CHUNK_LENGTH * 0.48f
    val worldZ = worldStartZ + localZ
    val leftH = bankHeightScale(worldZ, -1f)
    val rightH = bankHeightScale(worldZ, 1f)
    val lowerSide = if (leftH <= rightH) -1f else 1f
    val halfW = riverHalfWidth(worldZ, lowerSide)
    val x = riverCenterX(worldZ) + lowerSide * (halfW - 1.2f)
    val yaw = if (lowerSide < 0f) 0f else PI.toFloat()
    out.add(
        PropPlacement(
            archetype = PropArchetype.WOODEN_DOCK,
            x = x,
            y = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 0.16f else 0.10f,
            localZ = localZ,
            yawRad = yaw,
            scaleX = 1.0f,
            scaleY = 1.0f,
            scaleZ = 1.0f,
        ),
    )
}

private fun addUrbanBuildings(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val buildingsPerBank = 6
    for (i in 0 until buildingsPerBank) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(i + chunkIndex * 37, sideIdx + 3, 211)
            val h2 = hash2DSeeded(i + chunkIndex * 53, sideIdx + 9, 223)
            val localZ = -((i + 0.20f + h1 * 0.55f) / buildingsPerBank) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val halfW = riverHalfWidth(worldZ, side)
            val x = riverCenterX(worldZ) + side * (halfW + 16f + h2 * 38f)
            val y = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, x, worldZ) - 1.2f
            val wScale = 0.85f + h1 * 0.70f
            val hScale = 0.90f + h2 * 2.10f
            out.add(
                PropPlacement(
                    archetype = PropArchetype.URBAN_BUILDING,
                    x = x,
                    y = y,
                    localZ = localZ,
                    yawRad = if (side < 0f) 0f else PI.toFloat(),
                    scaleX = wScale,
                    scaleY = hScale,
                    scaleZ = 0.85f + h1 * 0.60f,
                ),
            )
        }
    }
}

/**
 * GPU pool of shared-geometry/material Filament renderable props grouped by scrolling chunk parent
 * transforms so recycling chunks incurs zero per-frame allocations.
 */
class InstancedPropPool(
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private val sharedMeshes = mutableMapOf<PropArchetype, GpuMeshBuffers>()
    private val sharedMaterials = mutableMapOf<PropArchetype, MaterialInstance>()
    private val chunkRoots = IntArray(NUM_CHUNKS)
    private val propEntities = mutableListOf<Int>()
    private val matrixScratch = FloatArray(16)

    fun rebuildForBiome(biome: Rowing3DBiome) {
        clearPlacedEntities()
        ensureSharedArchetypes()
        val tm = engine.transformManager
        val em = EntityManager.get()
        tm.openLocalTransformTransaction()
        try {
            for (chunkIdx in 0 until NUM_CHUNKS) {
                val rootEntity = em.create()
                fillTranslationMatrix(matrixScratch, 0f, 0f, -chunkIdx * CHUNK_LENGTH)
                val rootInst = tm.create(rootEntity, 0, matrixScratch)
                chunkRoots[chunkIdx] = rootEntity
                buildChunkPlacements(biome, chunkIdx).forEach { placement ->
                    addPropEntity(placement, rootInst, tm)
                }
            }
        } finally {
            tm.commitLocalTransformTransaction()
        }
    }

    private fun addPropEntity(
        placement: PropPlacement,
        rootInst: Int,
        tm: TransformManager,
    ) {
        val buffers = sharedMeshes[placement.archetype] ?: return
        val mat = sharedMaterials[placement.archetype] ?: return
        val entity = EntityManager.get().create()
        val localMat = buildPlacementTransformMatrix(placement)
        tm.create(entity, rootInst, localMat)
        RenderableManager
            .Builder(1)
            .geometry(
                0,
                RenderableManager.PrimitiveType.TRIANGLES,
                buffers.vertexBuffer,
                buffers.indexBuffer,
            )
            .material(0, mat)
            .boundingBox(buffers.bounds)
            .castShadows(placement.archetype != PropArchetype.WATER_LILIES)
            .receiveShadows(true)
            .build(engine, entity)
        scene.addEntity(entity)
        propEntities.add(entity)
    }

    fun setChunkOriginZ(
        chunkIndex: Int,
        originZ: Float,
    ) {
        val rootEntity = chunkRoots.getOrNull(chunkIndex) ?: return
        if (rootEntity == 0) return
        val tm = engine.transformManager
        val inst = tm.getInstance(rootEntity)
        if (inst != 0) {
            fillTranslationMatrix(matrixScratch, 0f, 0f, originZ)
            tm.setTransform(inst, matrixScratch)
        }
    }

    fun destroy() {
        clearPlacedEntities()
        sharedMeshes.values.forEach { it.destroy(engine) }
        sharedMeshes.clear()
        sharedMaterials.values.forEach { materialLoader.destroyMaterialInstance(it) }
        sharedMaterials.clear()
    }

    private fun clearPlacedEntities() {
        val em = EntityManager.get()
        for (entity in propEntities) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            em.destroy(entity)
        }
        propEntities.clear()
        for (i in chunkRoots.indices) {
            val root = chunkRoots[i]
            if (root != 0) {
                engine.destroyEntity(root)
                em.destroy(root)
                chunkRoots[i] = 0
            }
        }
    }

    private fun ensureSharedArchetypes() {
        if (sharedMeshes.isNotEmpty()) return
        for (archetype in PropArchetype.entries) {
            val mesh = ProceduralPlaceholderMeshes.buildArchetypeMesh(archetype)
            val maxExtent = computeBoundsHalfExtent(mesh)
            sharedMeshes[archetype] =
                ProceduralTerrainMeshBuilder.uploadMesh(
                    engine = engine,
                    mesh = mesh,
                    boundsCenter = Vec3(0f, maxExtent.y * 0.5f, 0f),
                    boundsHalfExtent = maxExtent,
                )
            sharedMaterials[archetype] =
                ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                    materialLoader = materialLoader,
                    doubleSided = true,
                    metallic = archetype.baseMetallic,
                    roughness = archetype.baseRoughness,
                )
        }
    }

    private fun computeBoundsHalfExtent(mesh: IndexedMeshData): Vec3 {
        var maxAbsX = 0.5f
        var maxAbsY = 1.0f
        var maxAbsZ = 0.5f
        var i = 0
        while (i + 2 < mesh.positions.size) {
            maxAbsX = maxOf(maxAbsX, abs(mesh.positions[i]))
            maxAbsY = maxOf(maxAbsY, abs(mesh.positions[i + 1]))
            maxAbsZ = maxOf(maxAbsZ, abs(mesh.positions[i + 2]))
            i += 3
        }
        return Vec3(maxAbsX, maxAbsY, maxAbsZ)
    }

    private fun buildPlacementTransformMatrix(p: PropPlacement): FloatArray {
        val c = cos(p.yawRad)
        val s = sin(p.yawRad)
        return floatArrayOf(
            c * p.scaleX, 0f, -s * p.scaleX, 0f,
            0f, p.scaleY, 0f, 0f,
            s * p.scaleZ, 0f, c * p.scaleZ, 0f,
            p.x, p.y, p.localZ, 1f,
        )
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
