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
    val tint: Rgb = Rgb(1f, 1f, 1f),
)

private val ALPINE_PINE_POOL =
    listOf(
        PropArchetype.PINE_SPRUCE,
        PropArchetype.PINE_SCOTS,
    )

private val FJORD_TREE_POOL =
    listOf(
        PropArchetype.FJORD_SPRUCE,
        PropArchetype.PINE_SPRUCE,
        PropArchetype.SILVER_BIRCH,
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
            if (ny < minNormalY - 0.08f || abs(sampleY - centerY) > 1.95f) {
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
    val placements = ArrayList<PropPlacement>(280)
    val worldStartZ = -chunkIndex * CHUNK_LENGTH
    addShorelineBoulderAndPebbleBorder(biome, chunkIndex, worldStartZ, placements)
    addShorelineGrassAndFlora(biome, chunkIndex, worldStartZ, placements)
    when (biome) {
        Rowing3DBiome.ALPINE_LAKE -> addAlpineThreeLayerForest(chunkIndex, worldStartZ, placements)
        Rowing3DBiome.NORDIC_FJORD -> addNordicFjordForestAndRorbu(chunkIndex, worldStartZ, placements)
        Rowing3DBiome.CANYON_RIVER -> addCanyonShoreProps(chunkIndex, worldStartZ, placements)
        Rowing3DBiome.URBAN_WATERFRONT -> addUrbanWaterfrontProps(chunkIndex, worldStartZ, placements)
    }
    addPeriodicDockIfScheduled(biome, chunkIndex, worldStartZ, placements)
    addMilestonePortals(biome, chunkIndex, worldStartZ, placements)
    addChannelMarkerBuoys(chunkIndex, worldStartZ, placements)
    return placements
}

private fun addShorelineBoulderAndPebbleBorder(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    if (biome == Rowing3DBiome.URBAN_WATERFRONT) return
    val heroRock =
        when (biome) {
            Rowing3DBiome.CANYON_RIVER -> PropArchetype.BOULDER_CRAG
            Rowing3DBiome.NORDIC_FJORD -> PropArchetype.BOULDER_FJORD_SLAB
            else -> PropArchetype.BOULDER_SMOOTH
        }
    val slots = 36
    for (slot in 0 until slots) {
        val localZ = -((slot + 0.5f) / slots) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val center = riverCenterX(worldZ)
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 19, sideIdx + 3, 11)
            val h2 = hash2DSeeded(slot + chunkIndex * 31, sideIdx + 7, 29)
            val halfW = riverHalfWidth(worldZ, side)
            // Continuous low pebble riprap shelf along the waterline
            val px = center + side * (halfW - 0.10f + h2 * 0.45f)
            val py = sampleTerrainHeight(biome, px, worldZ).coerceAtLeast(0.01f)
            out.add(PropPlacement(PropArchetype.RIVER_PEBBLE_CLUSTER, px, py, localZ, h2 * TWO_PI_F, 1.1f, 1.0f, 1.1f))
            // Hero planar-cut shoreline boulders
            val bx = center + side * (halfW + 0.45f + h1 * 0.95f)
            val by = sampleTerrainHeight(biome, bx, worldZ).coerceAtLeast(0.02f) - 0.04f
            val isHero = (slot + sideIdx) % 4 == 0
            val sx = if (isHero) 1.05f + h2 * 0.55f else 0.68f + h2 * 0.38f
            val sy = if (isHero) 0.95f + h1 * 0.45f else 0.62f + h1 * 0.32f
            out.add(PropPlacement(heroRock, bx, by, localZ, h1 * TWO_PI_F, sx, sy, sx))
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
            Rowing3DBiome.ALPINE_LAKE, Rowing3DBiome.NORDIC_FJORD -> PropArchetype.MEADOW_GRASS_TUFT
            Rowing3DBiome.CANYON_RIVER -> PropArchetype.DRY_GRASS_TUFT
            Rowing3DBiome.URBAN_WATERFRONT -> PropArchetype.SHRUB_JUNIPER
        }
    val count = 64
    for (slot in 0 until count) {
        val side = if (slot % 2 == 0) -1f else 1f
        val h1 = hash2DSeeded(slot + chunkIndex * 41, 13, biome.ordinal + 53)
        val h2 = hash2DSeeded(slot + chunkIndex * 61, 17, biome.ordinal + 79)
        val localZ = -((slot + 0.14f + h1 * 0.72f) / count) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val halfW = riverHalfWidth(worldZ, side)
        val isReed = biome == Rowing3DBiome.ALPINE_LAKE && slot % 3 == 0
        val bankOffset =
            when {
                biome == Rowing3DBiome.URBAN_WATERFRONT -> 3.2f + h2 * 2.6f
                isReed -> 0.08f + h2 * 0.62f
                else -> 0.55f + h2 * 1.95f
            }
        val x = riverCenterX(worldZ) + side * (halfW + bankOffset)
        val y = sampleTerrainHeight(biome, x, worldZ).coerceAtLeast(if (isReed) 0.01f else 0.05f) - 0.03f
        val s = if (isReed) 0.90f + h1 * 0.36f else 0.78f + h1 * 0.44f
        val arch = if (isReed) PropArchetype.REEDS_CATTAIL else tuftType
        out.add(PropPlacement(arch, x, y, localZ, h2 * TWO_PI_F, s, s, s))
    }
}

private fun addAlpineThreeLayerForest(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val recipe = RowingSceneRecipe.currentAlpine()
    val band1Offset = recipe.pineMinBankOffset.coerceIn(3.2f, 8.5f)
    val band1Scale = recipe.pineBaseScale.coerceIn(0.60f, 1.20f)
    // Layer 1 (Foreground hero conifers): sunlit olive-pines leaving meadow & limestone boulders visible
    addForestDepthBand(
        biome = Rowing3DBiome.ALPINE_LAKE,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec = ForestBandSpec(18, band1Offset, 4.6f, band1Scale, 0.34f, Rgb(1.00f, 1.00f, 1.00f), 19, ALPINE_PINE_POOL),
        out = out,
    )
    // Layer 2 (Mid-slope dense conifer corridor)
    addForestDepthBand(
        biome = Rowing3DBiome.ALPINE_LAKE,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec =
            ForestBandSpec(
                26,
                band1Offset + 5.2f,
                7.6f,
                band1Scale * 0.92f,
                0.34f,
                Rgb(0.90f, 0.94f, 0.95f),
                67,
                ALPINE_PINE_POOL,
            ),
        out = out,
    )
    // Layer 3 (Foothill misty forest backdrop)
    addForestDepthBand(
        biome = Rowing3DBiome.ALPINE_LAKE,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec =
            ForestBandSpec(
                30,
                band1Offset + 13.0f,
                9.5f,
                band1Scale * 0.78f,
                0.30f,
                Rgb(0.84f, 0.90f, 0.94f),
                113,
                ALPINE_PINE_POOL,
            ),
        out = out,
    )

    val bushCount = 14
    for (b in 0 until bushCount) {
        val side = if (b % 2 == 0) -1f else 1f
        val h1 = hash2DSeeded(b + chunkIndex * 31, 7, 131)
        val localZ = -((b + 0.22f + h1 * 0.54f) / bushCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 2.8f + h1 * 3.8f)
        if (isFootprintStable(Rowing3DBiome.ALPINE_LAKE, x, worldZ, 0.7f, 0.74f)) {
            val gy = sampleTerrainHeight(Rowing3DBiome.ALPINE_LAKE, x, worldZ) - 0.06f
            val sc = 0.72f + h1 * 0.36f
            out.add(PropPlacement(PropArchetype.SHRUB_JUNIPER, x, gy, localZ, h1 * TWO_PI_F, sc, sc, sc))
        }
    }
}

private fun addNordicFjordForestAndRorbu(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    addForestDepthBand(
        biome = Rowing3DBiome.NORDIC_FJORD,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec = ForestBandSpec(16, 3.2f, 3.8f, 0.88f, 0.34f, Rgb(1.0f, 1.0f, 1.0f), 23, FJORD_TREE_POOL),
        out = out,
    )
    addForestDepthBand(
        biome = Rowing3DBiome.NORDIC_FJORD,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec = ForestBandSpec(22, 7.6f, 5.8f, 0.82f, 0.34f, Rgb(0.88f, 0.93f, 0.96f), 73, FJORD_TREE_POOL),
        out = out,
    )
    addForestDepthBand(
        biome = Rowing3DBiome.NORDIC_FJORD,
        chunkIndex = chunkIndex,
        worldStartZ = worldStartZ,
        spec =
            ForestBandSpec(
                slots = 24,
                minBankOffset = 13.5f,
                bankSpan = 6.0f,
                baseScale = 0.70f,
                scaleSpread = 0.30f,
                tint = Rgb(0.80f, 0.88f, 0.94f),
                seed = 127,
                pool = listOf(PropArchetype.FJORD_SPRUCE),
            ),
        out = out,
    )
    if (chunkIndex % 2 == 1) {
        val side = if (chunkIndex % 4 == 1) -1f else 1f
        val localZ = -CHUNK_LENGTH * 0.34f
        val worldZ = worldStartZ + localZ
        val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 2.4f)
        val yaw = if (side < 0f) 0f else PI.toFloat()
        val y = sampleTerrainHeight(Rowing3DBiome.NORDIC_FJORD, x, worldZ).coerceAtLeast(0.15f) - 0.10f
        out.add(PropPlacement(PropArchetype.FJORD_RORBU_CABIN, x, y, localZ, yaw, 0.92f, 0.92f, 0.92f))
    }
}

private data class ForestBandSpec(
    val slots: Int,
    val minBankOffset: Float,
    val bankSpan: Float,
    val baseScale: Float,
    val scaleSpread: Float,
    val tint: Rgb,
    val seed: Int,
    val pool: List<PropArchetype>,
)

private fun addForestDepthBand(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    spec: ForestBandSpec,
    out: MutableList<PropPlacement>,
) {
    for (slot in 0 until spec.slots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 29, sideIdx + 5, spec.seed)
            val h2 = hash2DSeeded(slot + chunkIndex * 53, sideIdx + 9, spec.seed + 17)
            val localZ = -((slot + 0.12f + h1 * 0.76f) / spec.slots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val bankOffset = spec.minBankOffset + h2 * spec.bankSpan
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + bankOffset)
            if (isFootprintStable(biome, x, worldZ, 0.95f, 0.76f)) {
                val gy = sampleTerrainHeight(biome, x, worldZ).coerceAtLeast(0.18f) - 0.14f
                val sc = spec.baseScale + h2 * spec.scaleSpread
                val arch = spec.pool[(slot + chunkIndex + sideIdx) % spec.pool.size]
                val warmShift = (hash2DSeeded(slot + chunkIndex * 17, sideIdx + 11, spec.seed + 31) - 0.5f) * 0.18f
                val instanceTint =
                    Rgb(
                        (spec.tint.r * (1f + warmShift)).coerceIn(0.65f, 1.15f),
                        (spec.tint.g * (1f + warmShift * 0.45f)).coerceIn(0.65f, 1.15f),
                        (spec.tint.b * (1f - warmShift * 0.65f)).coerceIn(0.65f, 1.15f),
                    )
                out.add(PropPlacement(arch, x, gy, localZ, h1 * TWO_PI_F, sc, sc, sc, tint = instanceTint))
            }
        }
    }
}

private fun addCanyonShoreProps(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val pool = listOf(PropArchetype.CANYON_CACTUS, PropArchetype.CANYON_SCRUB, PropArchetype.BOULDER_CRAG)
    val slots = 24
    for (slot in 0 until slots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 37, sideIdx + 3, 71)
            val h2 = hash2DSeeded(slot + chunkIndex * 53, sideIdx + 7, 83)
            val localZ = -((slot + 0.14f + h1 * 0.72f) / slots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 2.8f + h2 * 16.5f)
            val arch = pool[(slot + chunkIndex + sideIdx) % pool.size]
            if (isFootprintStable(Rowing3DBiome.CANYON_RIVER, x, worldZ, 0.95f, 0.76f)) {
                val gy = sampleTerrainHeight(Rowing3DBiome.CANYON_RIVER, x, worldZ).coerceAtLeast(0.12f) - 0.08f
                val sc = 0.84f + h1 * 0.46f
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
    val treePool = listOf(PropArchetype.OAK_BROADLEAF, PropArchetype.SILVER_BIRCH)
    val treeSlots = 14
    for (slot in 0 until treeSlots) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(slot + chunkIndex * 29, sideIdx + 1, 101)
            val localZ = -((slot + 0.18f + h1 * 0.64f) / treeSlots) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val x = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 4.8f + (slot % 2) * 3.2f)
            val gy = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, x, worldZ).coerceAtLeast(0.2f) - 0.08f
            val arch = treePool[(slot + sideIdx) % treePool.size]
            out.add(PropPlacement(arch, x, gy, localZ, h1 * TWO_PI_F, 0.82f, 0.82f, 0.82f))
        }
    }
    val bldgs = 8
    for (i in 0 until bldgs) {
        for (sideIdx in 0..1) {
            val side = if (sideIdx == 0) -1f else 1f
            val h1 = hash2DSeeded(i + chunkIndex * 37, sideIdx + 3, 211)
            val h2 = hash2DSeeded(i + chunkIndex * 53, sideIdx + 9, 223)
            val localZ = -((i + 0.16f + h1 * 0.62f) / bldgs) * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            val halfW = riverHalfWidth(worldZ, side)
            val yaw = if (side < 0f) 0f else PI.toFloat()
            val frontArch =
                if ((i + sideIdx) % 2 == 0) {
                    PropArchetype.URBAN_BUILDING
                } else {
                    PropArchetype.URBAN_BUILDING_ALT
                }
            val frontX = riverCenterX(worldZ) + side * (halfW + 14.5f + h2 * 4.0f)
            val frontY = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, frontX, worldZ) - 0.15f
            out.add(PropPlacement(frontArch, frontX, frontY, localZ, yaw, 1f, 0.92f + h2 * 0.24f, 1f))
            if (i % 2 == 0) {
                val backX = riverCenterX(worldZ) + side * (halfW + 28.5f + h1 * 8.0f)
                val backY = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, backX, worldZ) - 0.15f
                val backTint = Rgb(0.90f, 0.91f, 0.94f)
                out.add(
                    PropPlacement(
                        PropArchetype.URBAN_TOWER_TALL,
                        backX,
                        backY,
                        localZ - 5f,
                        yaw,
                        1f,
                        0.88f + h1 * 0.34f,
                        1f,
                        tint = backTint,
                    ),
                )
            }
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
            val ry = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, rx, worldZ) - 0.04f
            out.add(PropPlacement(PropArchetype.PROMENADE_RAILING, rx, ry, localZ, 0f, 1f, 1f, 1f))
        }
    }
    val lampCount = 6
    for (l in 0 until lampCount) {
        val localZ = -((l + 0.5f) / lampCount) * CHUNK_LENGTH
        val worldZ = worldStartZ + localZ
        for (side in listOf(-1f, 1f)) {
            val lx = riverCenterX(worldZ) + side * (riverHalfWidth(worldZ, side) + 2.3f)
            val ly = sampleTerrainHeight(Rowing3DBiome.URBAN_WATERFRONT, lx, worldZ) - 0.04f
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
    val ahead = RowingSceneRecipe.currentAlpine().portalAheadDist.coerceIn(22f, 80f)
    val portalLocalZ = if (chunkIndex == 0) -(100f + ahead) else -ahead
    val localZ = portalLocalZ + 11f
    val worldZ = worldStartZ + localZ
    val dockY = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 0.14f else 0.06f
    for (side in listOf(-1f, 1f)) {
        val halfW = riverHalfWidth(worldZ, side)
        val x = riverCenterX(worldZ) + side * (halfW - 0.55f)
        val yaw = if (side < 0f) 0f else PI.toFloat()
        out.add(PropPlacement(PropArchetype.WOODEN_DOCK, x, dockY, localZ, yaw, 0.95f, 1f, 0.95f))
    }
}

/**
 * Places matte low-poly conical buoys along both channel borders across every chunk,
 * skipping ±6 m around milestone portals and docks so nothing clips or overlaps.
 */
private fun addChannelMarkerBuoys(
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val recipe = RowingSceneRecipe.currentAlpine()
    val spacing = recipe.buoySpacing.coerceIn(16f, 45f)
    val inset = recipe.buoyInsetFromBank.coerceIn(0.8f, 3.2f)
    val ahead = recipe.portalAheadDist.coerceIn(22f, 80f)
    val portalZ =
        when (chunkIndex) {
            0 -> -(100f + ahead)
            3 -> -ahead
            else -> Float.NaN
        }
    val dockZ = if (chunkIndex % 3 == 0) portalZ + 11f else Float.NaN
    var localZ = -12f
    while (localZ > -CHUNK_LENGTH + 6f) {
        val nearPortal = !portalZ.isNaN() && abs(localZ - portalZ) < 6f
        val nearDock = !dockZ.isNaN() && abs(localZ - dockZ) < 6f
        if (!nearPortal && !nearDock) {
            val worldZ = worldStartZ + localZ
            val center = riverCenterX(worldZ)
            for (side in listOf(-1f, 1f)) {
                val halfW = riverHalfWidth(worldZ, side)
                val bx = center + side * (halfW - inset)
                out.add(PropPlacement(PropArchetype.CHANNEL_MARKER, bx, 0f, localZ, 0f, 1f, 1f, 1f))
            }
        }
        localZ -= spacing
    }
}

/**
 * Places 2 clean navigable `KM` timber portals per `1000 m` cycle (every `500 m`):
 * - Chunk `0` at `localZ = -(100 + portalAheadDist)` (`~58 m` ahead of starting camera at `-100 m`).
 * - Chunk `3` at `localZ = -portalAheadDist` (`500 m` further downstream, `"KM 0.5"`).
 */
private fun addMilestonePortals(
    biome: Rowing3DBiome,
    chunkIndex: Int,
    worldStartZ: Float,
    out: MutableList<PropPlacement>,
) {
    val ahead = RowingSceneRecipe.currentAlpine().portalAheadDist.coerceIn(22f, 80f)
    val portalSlot: Pair<Float, String> =
        when (chunkIndex) {
            0 -> -(100f + ahead) to "KM 1.0"
            3 -> -ahead to "KM 0.5"
            else -> return
        }
    val archType =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> PropArchetype.BRIDGE_ALPINE
            Rowing3DBiome.NORDIC_FJORD -> PropArchetype.BRIDGE_FJORD
            Rowing3DBiome.CANYON_RIVER -> PropArchetype.BRIDGE_CANYON
            Rowing3DBiome.URBAN_WATERFRONT -> PropArchetype.BRIDGE_URBAN
        }
    val localZ = portalSlot.first
    val worldZ = worldStartZ + localZ
    val dx = riverCenterX(worldZ - 6f) - riverCenterX(worldZ + 6f)
    val tangentYaw = atan2(dx, 12f)
    out.add(PropPlacement(archType, riverCenterX(worldZ), 0f, localZ, tangentYaw, 1f, 1f, 1f, portalSlot.second))
}

private const val TWO_PI_F = (2.0 * PI).toFloat()

/**
 * Static-batched GPU prop pool (`UI-0005 v5.0.0` / `CHG-0033`).
 * Merges all `250+` flat-shaded trees, boulders, pebbles, shrubs, fences, and portal frames of each
 * `200 m` chunk into a SINGLE combined `GpuMeshBuffers` + `Entity` per chunk (`5` static draw calls
 * for the entire `1000 m` world, plus `2` textured `KM` signboard entities; `0` GC in `onFrame`).
 */
class InstancedPropPool(
    private val context: Context,
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private val prototypeMeshes = mutableMapOf<PropArchetype, IndexedMeshData>()
    private var propCompiledMat: Material? = null
    private var signCompiledMat: Material? = null
    private var chunkBatchMaterial: MaterialInstance? = null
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
    private val chunkBatchBuffers = arrayOfNulls<GpuMeshBuffers>(NUM_CHUNKS)
    private val placedEntities = mutableListOf<Int>()
    private val matrixScratch = FloatArray(16)

    fun rebuildForBiome(biome: Rowing3DBiome) {
        clearPlacedEntities()
        ensurePrototypesAndMaterials()
        val batchMat = chunkBatchMaterial ?: return
        val cfg = filamentBiomeConfig(biome)
        if (batchMat.material.hasParameter("sunDir")) {
            val s = cfg.sunDirection
            batchMat.setParameter("sunDir", -s.x, -s.y, -s.z)
        }
        if (batchMat.material.hasParameter("sunGlowColor")) {
            val g = cfg.sunGlowColor
            batchMat.setParameter("sunGlowColor", g.r, g.g, g.b)
        }
        val tm = engine.transformManager
        tm.openLocalTransformTransaction()
        try {
            for (chunkIdx in 0 until NUM_CHUNKS) {
                buildAndUploadChunkBatch(biome, chunkIdx, batchMat, tm)
            }
        } finally {
            tm.commitLocalTransformTransaction()
        }
    }

    fun applyDynamicSkyMood(controller: DynamicSkyMoodController) {
        chunkBatchMaterial?.let { controller.applyToPropMaterial(it) }
    }

    private fun buildAndUploadChunkBatch(
        biome: Rowing3DBiome,
        chunkIdx: Int,
        batchMat: MaterialInstance,
        tm: TransformManager,
    ) {
        val em = EntityManager.get()
        val rootEntity = em.create()
        fillTranslationMatrix(matrixScratch, 0f, 0f, -chunkIdx * CHUNK_LENGTH)
        val rootInst = tm.create(rootEntity, 0, matrixScratch)
        chunkRoots[chunkIdx] = rootEntity

        val placements = buildChunkPlacements(biome, chunkIdx)
        val batchBuilder = FlatLowPolyMeshBuilder(placements.size * 36)
        for (p in placements) {
            appendPlacementToBatch(p, batchBuilder)
            if (p.archLabel != null) {
                addArchSignPlaque(p, p.archLabel, rootInst, tm)
            }
        }
        val combinedMesh = batchBuilder.build()
        if (combinedMesh.triangleCount <= 0) return
        val (boundsCenter, boundsHalfExtent) = computeTightMeshBounds(combinedMesh.positions)
        val buffers =
            ProceduralTerrainMeshBuilder.uploadMesh(
                engine = engine,
                mesh = combinedMesh,
                boundsCenter = boundsCenter,
                boundsHalfExtent = boundsHalfExtent,
            )
        chunkBatchBuffers[chunkIdx] = buffers
        val batchEntity = em.create()
        fillTranslationMatrix(matrixScratch, 0f, 0f, 0f)
        tm.create(batchEntity, rootInst, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(
                0,
                RenderableManager.PrimitiveType.TRIANGLES,
                buffers.vertexBuffer,
                buffers.indexBuffer,
            ).material(0, batchMat)
            .boundingBox(buffers.bounds)
            .castShadows(true)
            .receiveShadows(true)
            .build(engine, batchEntity)
        scene.addEntity(batchEntity)
        placedEntities.add(batchEntity)
    }

    private fun computeTightMeshBounds(positions: FloatArray): Pair<Vec3, Vec3> {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < positions.size) {
            val x = positions[i]
            val y = positions[i + 1]
            val z = positions[i + 2]
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (z < minZ) minZ = z
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
            if (z > maxZ) maxZ = z
            i += 3
        }
        val center = Vec3((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f)
        val half =
            Vec3(
                ((maxX - minX) * 0.5f + 0.5f).coerceAtLeast(1f),
                ((maxY - minY) * 0.5f + 0.5f).coerceAtLeast(1f),
                ((maxZ - minZ) * 0.5f + 0.5f).coerceAtLeast(1f),
            )
        return center to half
    }

    private fun appendPlacementToBatch(
        p: PropPlacement,
        batchBuilder: FlatLowPolyMeshBuilder,
    ) {
        val proto = prototypeMeshes[p.archetype] ?: return
        batchBuilder.appendTransformedMesh(
            source = proto,
            offset = Vec3(p.x, p.y, p.localZ),
            yawRad = p.yawRad,
            scale = Vec3(p.scaleX, p.scaleY, p.scaleZ),
            tint = p.tint,
        )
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
        prototypeMeshes.clear()
        chunkBatchMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        chunkBatchMaterial = null
        signBuffers?.destroy(engine)
        signBuffers = null
        propCompiledMat?.let { materialLoader.destroyMaterial(it) }
        signCompiledMat?.let { materialLoader.destroyMaterial(it) }
        propCompiledMat = null
        signCompiledMat = null
    }

    private fun addArchSignPlaque(
        p: PropPlacement,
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
        val localMat = buildPlacementMatrix(p)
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
        placedEntities.add(signEntity)
    }

    private fun clearPlacedEntities() {
        val em = EntityManager.get()
        for (entity in placedEntities) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            em.destroy(entity)
        }
        placedEntities.clear()
        for (i in chunkBatchBuffers.indices) {
            chunkBatchBuffers[i]?.destroy(engine)
            chunkBatchBuffers[i] = null
        }
        signMaterials.forEach { materialLoader.destroyMaterialInstance(it) }
        signMaterials.clear()
        signTextures.forEach { engine.destroyTexture(it) }
        signTextures.clear()
        for (i in chunkRoots.indices) {
            val root = chunkRoots[i]
            if (root != 0) {
                engine.destroyEntity(root)
                em.destroy(root)
                chunkRoots[i] = 0
            }
        }
    }

    private fun ensurePrototypesAndMaterials() {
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
                    Vec3(0f, ArchSignTextureFactory.SIGN_CENTER_Y, 0f),
                    Vec3(2.4f, 0.9f, 0.4f),
                )
        }
        if (chunkBatchMaterial == null) {
            val compiled = propCompiledMat
            chunkBatchMaterial =
                if (compiled != null) {
                    materialLoader.createInstance(compiled).apply {
                        setParameter("metallic", 0.0f)
                        setParameter("roughness", 0.86f)
                        setParameter("reflectance", 0.22f)
                    }
                } else {
                    ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(
                        materialLoader = materialLoader,
                        doubleSided = true,
                        metallic = 0.0f,
                        roughness = 0.86f,
                    )
                }
        }
        if (prototypeMeshes.isEmpty()) {
            for (archetype in PropArchetype.entries) {
                prototypeMeshes[archetype] = ProceduralPlaceholderMeshes.buildArchetypeMesh(archetype)
            }
        }
    }

    private fun buildPlacementMatrix(p: PropPlacement): FloatArray {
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
