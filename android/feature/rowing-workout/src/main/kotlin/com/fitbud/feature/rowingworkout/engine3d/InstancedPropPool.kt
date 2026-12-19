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
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.TransformManager
import io.github.sceneview.loaders.MaterialLoader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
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
    val archLabel: String? = null,
)

private val HERO_BROADLEAF_POOL =
    listOf(
        PropArchetype.OAK_BROADLEAF,
        PropArchetype.SILVER_BIRCH,
    )

private val HERO_PINE_POOL =
    listOf(
        PropArchetype.PINE_SPRUCE,
        PropArchetype.PINE_SCOTS,
    )

fun isFootprintStable(
    biome: Rowing3DBiome,
    x: Float,
    worldZ: Float,
    radius: Float,
    minNormalY: Float,
    minGroundY: Float = 0.20f,
): Boolean {
    val centerY = sampleTerrainHeight(biome, x, worldZ)
    var stable = centerY >= minGroundY && sampleTerrainNormal(biome, x, worldZ).y >= minNormalY
    if (stable) {
        val offsets = listOf(radius to 0f, -radius to 0f, 0f to radius, 0f to -radius)
        for ((dx, dz) in offsets) {
            val sampleY = sampleTerrainHeight(biome, x + dx, worldZ + dz)
            val ny = sampleTerrainNormal(biome, x + dx, worldZ + dz).y
            if (ny < minNormalY - 0.08f || abs(sampleY - centerY) > 1.75f) {
                stable = false
                break
            }
        }
    }
    return stable
}

fun buildChunkPlacements(
    biome: Rowing3DBiome,
    chunkIndex: Int,
): List<PropPlacement> {
    val placements = ArrayList<PropPlacement>(196)
    val worldStartZ = -chunkIndex * CHUNK_LENGTH
    addShorelineBoulderBorder(biome, chunkIndex, worldStartZ, placements)
    addShorelineGrassAndFlora(biome, chunkIndex, worldStartZ, placements)
    when (biome) {
        Rowing3DBiome.ALPINE_LAKE -> {
            addAlpineTreeRows(chunkIndex, worldStartZ, placements)
            addAlpineShoreProps(chunkIndex, worldStartZ, placements)
        }
        Rowing3DBiome.CANYON_RIVER -> addCanyonShoreProps(chunkIndex, worldStartZ, placements)
        Rowing3DBiome.URBAN_WATERFRONT -> addUrbanWaterfrontProps(chunkIndex, worldStartZ, placements)
    }
    addPeriodicDockIfScheduled(biome, chunkIndex, worldStartZ, placements)
    addRegattaBuoys(worldStartZ, placements)
    addMilestoneArches(biome, chunkIndex, worldStartZ, placements)
    return placements
}

private fun addShorelineBoulderBorder(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    if (biome == Rowing3DBiome.URBAN_WATERFRONT) return
    val rockType = if (biome == Rowing3DBiome.CANYON_RIVER) PropArchetype.BOULDER_CRAG else PropArchetype.BOULDER_SMOOTH
    val count = 44
    for (slot in 0 until count) {
        val localZ = -((slot + 0.5f) / count) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val center = riverCenterX(worldZ)
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 19, sideIdx + 3, 11)
            val h2 = hash2DSeeded(slot + chunkIndex * 31, sideIdx + 7, 29)
            val x = center + side * (riverHalfWidth(worldZ, side) + 0.35f + h1 * 0.55f)
            val y = sampleTerrainHeight(biome, x, worldZ) - 0.18f
            val sx = 0.72f + h2 * 0.52f
            val sy = 0.70f + h1 * 0.45f
            out.add(PropPlacement(rockType, x, y, localZ, h1 * TWO_PI_F, sx, sy, sx))
        }
    }
}

private fun addShorelineGrassAndFlora(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val tuftType =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> PropArchetype.MEADOW_GRASS_TUFT
            Rowing3DBiome.CANYON_RIVER -> PropArchetype.DRY_GRASS_TUFT
            Rowing3DBiome.URBAN_WATERFRONT -> PropArchetype.SHRUB_JUNIPER
        }
    val count = 30
    for (slot in 0 until count) {
        val side = if (slot % 2 == 0) -1f else 1f
        val h1 = hash2DSeeded(slot + chunkIndex * 41, 13, biome.ordinal + 53)
        val h2 = hash2DSeeded(slot + chunkIndex * 61, 17, biome.ordinal + 79)
        val localZ = -((slot + 0.12f + h1 * 0.76f) / count) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val halfW = riverHalfWidth(worldZ, side)
        val x = riverCenterX(worldZ) + side * (halfW + 1.85f + h2 * 2.4f)
        val y = sampleTerrainHeight(biome, x, worldZ) - 0.08f
        val s = 0.80f + h1 * 0.50f
        val arch = if (biome == Rowing3DBiome.ALPINE_LAKE && slot % 7 == 0) PropArchetype.REEDS_CATTAIL else tuftType
        out.add(PropPlacement(arch, x, y, localZ, h2 * TWO_PI_F, s, s, s))
    }
}

private fun addAlpineTreeRows(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    // Row 1: Front Hero Broadleaf + Pine alternating with sunny gaps for crisp diagonal grass shadows
    val frontSlots = 16
    for (slot in 0 until frontSlots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 23, sideIdx + 5, 19)
            val h2 = hash2DSeeded(slot + chunkIndex * 47, sideIdx + 9, 43)
            val localZ = -((slot + 0.15f + h1 * 0.65f) / frontSlots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 4.4f + h2 * 5.2f)
            val arch =
                if ((slot + sideIdx) % 3 == 0) {
                    HERO_PINE_POOL[(slot + chunkIndex) % HERO_PINE_POOL.size]
                } else {
                    HERO_BROADLEAF_POOL[(slot + chunkIndex + sideIdx) % HERO_BROADLEAF_POOL.size]
                }
            if (isFootprintStable(Rowing3DBiome.ALPINE_LAKE, x, worldZ, 1.1f, 0.78f)) {
                val gy = sampleTerrainHeight(Rowing3DBiome.ALPINE_LAKE, x, worldZ) - 0.25f
                val sc = 0.85f + h2 * 0.35f
                out.add(PropPlacement(arch, x, gy, localZ, h1 * TWO_PI_F, sc, sc, sc))
            }
        }
    }
    // Row 2: Dense forest backdrop of pyramid pines + broadleaf framing the mountain foothills
    val backSlots = 20
    for (slot in 0 until backSlots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 59, sideIdx + 11, 67)
            val h2 = hash2DSeeded(slot + chunkIndex * 71, sideIdx + 17, 89)
            val localZ = -((slot + 0.12f + h1 * 0.75f) / backSlots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 12.0f + h2 * 11.0f)
            val arch =
                if ((slot + chunkIndex) % 4 == 0) {
                    PropArchetype.OAK_BROADLEAF
                } else {
                    HERO_PINE_POOL[(slot + sideIdx) % HERO_PINE_POOL.size]
                }
            if (isFootprintStable(Rowing3DBiome.ALPINE_LAKE, x, worldZ, 1.0f, 0.76f)) {
                val gy = sampleTerrainHeight(Rowing3DBiome.ALPINE_LAKE, x, worldZ) - 0.30f
                val sc = 0.90f + h1 * 0.45f
                out.add(PropPlacement(arch, x, gy, localZ, h2 * TWO_PI_F, sc, sc, sc))
            }
        }
    }
}

private fun addAlpineShoreProps(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val bushCount = 12
    for (b in 0 until bushCount) {
        val side = if (b % 2 == 0) -1f else 1f
        val h1 = hash2DSeeded(b + chunkIndex * 31, 7, 131)
        val localZ = -((b + 0.25f + h1 * 0.50f) / bushCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 3.2f + h1 * 4.0f)
        if (isFootprintStable(Rowing3DBiome.ALPINE_LAKE, x, worldZ, 0.7f, 0.72f)) {
            val gy = sampleTerrainHeight(Rowing3DBiome.ALPINE_LAKE, x, worldZ) - 0.12f
            val sc = 0.75f + h1 * 0.40f
            out.add(PropPlacement(PropArchetype.SHRUB_JUNIPER, x, gy, localZ, h1 * TWO_PI_F, sc, sc, sc))
        }
    }
}

private fun addCanyonShoreProps(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val pool = listOf(PropArchetype.CANYON_CACTUS, PropArchetype.CANYON_SCRUB, PropArchetype.BOULDER_CRAG)
    val slots = 16
    for (slot in 0 until slots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 37, sideIdx + 3, 71)
            val h2 = hash2DSeeded(slot + chunkIndex * 53, sideIdx + 7, 83)
            val localZ = -((slot + 0.15f + h1 * 0.70f) / slots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 3.2f + h2 * 14.0f)
            val arch = pool[(slot + chunkIndex + sideIdx) % pool.size]
            if (isFootprintStable(Rowing3DBiome.CANYON_RIVER, x, worldZ, 1.0f, 0.76f)) {
                val gy = sampleTerrainHeight(Rowing3DBiome.CANYON_RIVER, x, worldZ) - 0.18f
                val sc = 0.85f + h1 * 0.45f
                out.add(PropPlacement(arch, x, gy, localZ, h2 * TWO_PI_F, sc, sc, sc))
            }
        }
    }
}

private fun addUrbanWaterfrontProps(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    addPromenadeFurniture(worldStartZ, out)
    val treeSlots = 10
    for (slot in 0 until treeSlots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 29, sideIdx + 1, 101)
            val localZ = -((slot + 0.20f + h1 * 0.60f) / treeSlots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 5.2f + h1 * 3.5f)
            val gy = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, x, worldZ) - 0.15f
            val arch = HERO_BROADLEAF_POOL[(slot + sideIdx) % HERO_BROADLEAF_POOL.size]
            out.add(PropPlacement(arch, x, gy, localZ, h1 * TWO_PI_F, 0.78f, 0.78f, 0.78f))
        }
    }
    val bldgs = 6
    for (i in 0 until bldgs) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(i + chunkIndex * 37, sideIdx + 3, 211)
            val h2 = hash2DSeeded(i + chunkIndex * 53, sideIdx + 9, 223)
            val localZ = -((i + 0.20f + h1 * 0.55f) / bldgs) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val halfW = riverHalfWidth(worldZ, side)
            val yaw = if (side < 0f) 0f else PI.toFloat()
            val frontX = riverCenterX(worldZ) + side * (halfW + 14.5f + h2 * 5.0f)
            val frontY = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, frontX, worldZ) - 0.4f
            out.add(PropPlacement(PropArchetype.URBAN_BUILDING, frontX, frontY, localZ, yaw, 1f, 0.9f + h2 * 0.3f, 1f))
            val backX = riverCenterX(worldZ) + side * (halfW + 29.0f + h1 * 9.0f)
            val backY = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, backX, worldZ) - 0.4f
            out.add(
                PropPlacement(PropArchetype.URBAN_TOWER_TALL, backX, backY, localZ - 5f, yaw, 1f, 0.9f + h1 * 0.4f, 1f),
            )
        }
    }
}

private fun addPromenadeFurniture(
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val railCount = 24
    for (r in 0 until railCount) {
        val localZ = -((r + 0.5f) / railCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        for (side in listOf(-1f, 1f)) {
            val rx = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 1.8f)
            val ry = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, rx, worldZ) - 0.05f
            out.add(PropPlacement(PropArchetype.PROMENADE_RAILING, rx, ry, localZ, 0f, 1f, 1f, 1f))
        }
    }
    val lampCount = 6
    for (l in 0 until lampCount) {
        val localZ = -((l + 0.5f) / lampCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        for (side in listOf(-1f, 1f)) {
            val lx = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 2.2f)
            val ly = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, lx, worldZ) - 0.05f
            val yaw = if (side < 0f) 0f else PI.toFloat()
            out.add(PropPlacement(PropArchetype.PROMENADE_LAMP, lx, ly, localZ, yaw, 1f, 1f, 1f))
        }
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
    val x = riverCenterX(worldZ) + lowerSide * (halfW - 0.8f)
    val yaw = if (lowerSide < 0f) 0f else PI.toFloat()
    val dockY = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 0.14f else 0.08f
    out.add(PropPlacement(PropArchetype.WOODEN_DOCK, x, dockY, localZ, yaw, 1f, 1f, 1f))
    out.add(
        PropPlacement(PropArchetype.ROWBOAT_MOORED, x - lowerSide * 1.8f, 0.02f, localZ + 2.2f, yaw + 0.2f, 1f, 1f, 1f),
    )
}

private fun addRegattaBuoys(
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    for (localZ in listOf(-100f, -200f)) {
        val worldZ = worldStartZ + localZ
        val metersAbs = abs(worldZ).roundToInt()
        val archetype =
            if (metersAbs > 0 && metersAbs % 500 == 0) {
                PropArchetype.REGATTA_BUOY_CYAN
            } else {
                PropArchetype.REGATTA_BUOY_VOLT
            }
        val center = riverCenterX(worldZ)
        for (side in listOf(-1f, 1f)) {
            val x = center + side * (riverHalfWidth(worldZ, side) - 1.6f)
            out.add(PropPlacement(archetype, x, 0.02f, localZ, 0f, 1f, 1f, 1f))
        }
    }
}

private fun addMilestoneArches(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val archSignType =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> PropArchetype.BRIDGE_ALPINE
            Rowing3DBiome.CANYON_RIVER -> PropArchetype.BRIDGE_CANYON
            Rowing3DBiome.URBAN_WATERFRONT -> PropArchetype.BRIDGE_URBAN
        }
    // 2 rustic river arches every 200 m chunk (at -65 m with KM plaque and -165 m with festive bunting)
    val slots = listOf(-65f to true, -165f to false)
    for ((localZ, isSign) in slots) {
        val worldZ = worldStartZ + localZ
        val dx = riverCenterX(worldZ - 6f) - riverCenterX(worldZ + 6f)
        val tangentYaw = atan2(dx, 12f)
        val archType = if (isSign) archSignType else PropArchetype.WOODEN_ARCH_BUNTING
        val label =
            if (isSign) {
                val km = ((chunkIndex + 1) * 0.5f)
                if (km % 1.0f == 0f) "KM ${km.toInt()}.0" else "${(km * 1000).toInt()} m"
            } else {
                null
            }
        out.add(PropPlacement(archType, riverCenterX(worldZ), 0f, localZ, tangentYaw, 1f, 1f, 1f, label))
    }
}

private const val TWO_PI_F = (2.0 * PI).toFloat()

private val NO_SHADOW_ARCHETYPES =
    setOf(
        PropArchetype.WATER_LILIES,
        PropArchetype.MEADOW_GRASS_TUFT,
        PropArchetype.DRY_GRASS_TUFT,
        PropArchetype.RIVER_FERN,
        PropArchetype.REEDS_CATTAIL,
    )

private val WATERLINE_PIVOT_ARCHETYPES =
    setOf(
        PropArchetype.WOODEN_DOCK,
        PropArchetype.ROWBOAT_MOORED,
        PropArchetype.REGATTA_BUOY_VOLT,
        PropArchetype.REGATTA_BUOY_CYAN,
        PropArchetype.BRIDGE_ALPINE,
        PropArchetype.BRIDGE_CANYON,
        PropArchetype.BRIDGE_URBAN,
        PropArchetype.WOODEN_ARCH_BUNTING,
        PropArchetype.PROMENADE_RAILING,
    )

/**
 * GPU pool of 100% flat-shaded low-poly hero props (icosahedral trees, pyramid pines, shoreline
 * boulders, wooden KM & bunting arches) parented under scrolling chunk roots (zero GC in `onFrame`).
 */
class InstancedPropPool(
    private val context: Context,
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private val sharedMeshes = mutableMapOf<PropArchetype, GpuMeshBuffers>()
    private val sharedMaterials = mutableMapOf<PropArchetype, MaterialInstance>()
    private var propCompiledMat: Material? = null
    private var signCompiledMat: Material? = null
    private var signBuffers: GpuMeshBuffers? = null
    private val signTextures = mutableListOf<Texture>()
    private val signMaterials = mutableListOf<MaterialInstance>()
    private val signSampler =
        TextureSampler(
            TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR,
            TextureSampler.MagFilter.LINEAR,
            TextureSampler.WrapMode.CLAMP_TO_EDGE,
        )

    private val chunkRoots = IntArray(NUM_CHUNKS)
    private val propEntities = mutableListOf<Int>()
    private val buoyEntities = mutableListOf<Int>()
    private val buoyBaseMatrices = mutableListOf<FloatArray>()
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
        val localMat = buildPlacementMatrix(placement)
        tm.create(entity, rootInst, localMat)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buffers.vertexBuffer, buffers.indexBuffer)
            .material(0, mat)
            .boundingBox(buffers.bounds)
            .castShadows(placement.archetype !in NO_SHADOW_ARCHETYPES)
            .receiveShadows(true)
            .build(engine, entity)
        scene.addEntity(entity)
        propEntities.add(entity)
        if (placement.archetype == PropArchetype.REGATTA_BUOY_VOLT ||
            placement.archetype == PropArchetype.REGATTA_BUOY_CYAN
        ) {
            buoyEntities.add(entity)
            buoyBaseMatrices.add(localMat)
        }
        val label = placement.archLabel
        if (label != null) {
            addArchSignPlaque(localMat, label, rootInst, tm)
        }
    }

    private fun addArchSignPlaque(
        localMat: FloatArray,
        label: String,
        rootInst: Int,
        tm: TransformManager,
    ) {
        val compiled = signCompiledMat ?: return
        val buf = signBuffers ?: return
        val tex = ArchSignTextureFactory.createSignTexture(engine, label)
        signTextures.add(tex)
        val matInst =
            materialLoader.createInstance(compiled).apply {
                if (material.hasParameter("signMap")) {
                    setParameter("signMap", tex, signSampler)
                }
            }
        signMaterials.add(matInst)
        val signEntity = EntityManager.get().create()
        tm.create(signEntity, rootInst, localMat)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buf.vertexBuffer, buf.indexBuffer)
            .material(0, matInst)
            .boundingBox(buf.bounds)
            .castShadows(true)
            .receiveShadows(true)
            .build(engine, signEntity)
        scene.addEntity(signEntity)
        propEntities.add(signEntity)
    }

    fun updateBuoys(elapsedSec: Float) {
        val tm = engine.transformManager
        for (i in buoyEntities.indices) {
            val inst = tm.getInstance(buoyEntities[i])
            if (inst != 0) {
                val base = buoyBaseMatrices[i]
                System.arraycopy(base, 0, matrixScratch, 0, 16)
                matrixScratch[13] = base[13] + sin(elapsedSec * 2.2f + i * 0.9f) * 0.08f
                tm.setTransform(inst, matrixScratch)
            }
        }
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
        signBuffers?.destroy(engine)
        signBuffers = null
        propCompiledMat?.let { materialLoader.destroyMaterial(it) }
        signCompiledMat?.let { materialLoader.destroyMaterial(it) }
        propCompiledMat = null
        signCompiledMat = null
    }

    private fun clearPlacedEntities() {
        val em = EntityManager.get()
        for (entity in propEntities) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            em.destroy(entity)
        }
        propEntities.clear()
        signMaterials.forEach { materialLoader.destroyMaterialInstance(it) }
        signMaterials.clear()
        signTextures.forEach { engine.destroyTexture(it) }
        signTextures.clear()
        buoyEntities.clear()
        buoyBaseMatrices.clear()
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
        if (propCompiledMat == null) {
            propCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "prop_pbr.filamat")
        }
        if (signCompiledMat == null) {
            signCompiledMat =
                ProceduralTerrainMeshBuilder.tryLoadCompiledMaterial(materialLoader, context, "arch_sign.filamat")
        }
        if (signBuffers == null) {
            signBuffers =
                ProceduralTerrainMeshBuilder.uploadMesh(
                    engine,
                    ArchSignTextureFactory.buildSignboardMesh(),
                    Vec3(0f, 6.95f, 0f),
                    Vec3(3.0f, 1.0f, 0.6f),
                )
        }
        if (sharedMeshes.isNotEmpty()) return
        val compiled = propCompiledMat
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
                if (compiled != null) {
                    materialLoader.createInstance(compiled).apply {
                        setParameter("metallic", archetype.baseMetallic)
                        setParameter("roughness", archetype.baseRoughness)
                        setParameter("reflectance", 0.25f)
                    }
                } else {
                    ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                        materialLoader = materialLoader,
                        doubleSided = true,
                        metallic = archetype.baseMetallic,
                        roughness = archetype.baseRoughness,
                    )
                }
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

    private fun buildPlacementMatrix(p: PropPlacement): FloatArray {
        val c = cos(p.yawRad)
        val s = sin(p.yawRad)
        val yPos = if (p.archetype in WATERLINE_PIVOT_ARCHETYPES) p.y else p.y
        return floatArrayOf(
            c * p.scaleX, 0f, -s * p.scaleX, 0f,
            0f, p.scaleY, 0f, 0f,
            s * p.scaleZ, 0f, c * p.scaleZ, 0f,
            p.x, yPos, p.localZ, 1f,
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
