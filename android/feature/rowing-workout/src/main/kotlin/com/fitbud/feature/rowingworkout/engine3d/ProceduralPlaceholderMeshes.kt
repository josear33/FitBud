@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PropArchetype(
    val baseMetallic: Float = 0f,
    val baseRoughness: Float = 0.88f,
) {
    PINE_SPRUCE,
    PINE_SCOTS,
    FJORD_SPRUCE,
    OAK_BROADLEAF,
    SILVER_BIRCH,
    SHRUB_JUNIPER,
    CANYON_SCRUB(baseRoughness = 0.90f),
    CANYON_CACTUS(baseRoughness = 0.88f),
    REEDS_CATTAIL(baseRoughness = 0.85f),
    MEADOW_GRASS_TUFT(baseRoughness = 0.85f),
    DRY_GRASS_TUFT(baseRoughness = 0.88f),
    RIVER_PEBBLE_CLUSTER(baseRoughness = 0.84f),
    BOULDER_SMOOTH(baseRoughness = 0.84f),
    BOULDER_FJORD_SLAB(baseRoughness = 0.82f),
    BOULDER_CRAG(baseRoughness = 0.87f),
    WOODEN_DOCK(baseRoughness = 0.85f),
    ALPINE_CABIN(baseRoughness = 0.85f),
    FJORD_RORBU_CABIN(baseRoughness = 0.85f),
    ROWBOAT_MOORED(baseRoughness = 0.82f),
    URBAN_BUILDING(baseMetallic = 0.04f, baseRoughness = 0.78f),
    URBAN_BUILDING_ALT(baseMetallic = 0.04f, baseRoughness = 0.78f),
    URBAN_TOWER_TALL(baseMetallic = 0.08f, baseRoughness = 0.72f),
    PROMENADE_RAILING(baseMetallic = 0.18f, baseRoughness = 0.72f),
    PROMENADE_LAMP(baseMetallic = 0.22f, baseRoughness = 0.65f),
    BRIDGE_ALPINE(baseRoughness = 0.86f),
    BRIDGE_FJORD(baseRoughness = 0.86f),
    BRIDGE_CANYON(baseRoughness = 0.86f),
    BRIDGE_URBAN(baseMetallic = 0.10f, baseRoughness = 0.74f),
    CHANNEL_MARKER(baseRoughness = 0.72f),
}

class IndexedMeshData(
    val positions: FloatArray,
    val tangents: FloatArray,
    val colors: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
) {
    val vertexCount: Int
        get() = positions.size / 3
    val triangleCount: Int
        get() = indices.size / 3
}

/**
 * Generates 100% flat-shaded editorial low-poly geometry across all 4 biomes (`UI-0005 v5.0.0`):
 * multi-tiered flared conifers without artificial zebra striping, planar-cut limestone/sandstone/basalt
 * boulders, pebble shore clusters, proportional `KM` portals with shoreline 2-rail fences and hanging
 * straps, 3D shaded low-poly cloud puffs, interlocking valley spurs, and misty distant treelines.
 */
object ProceduralPlaceholderMeshes {
    private val archetypeBuilders: Map<PropArchetype, (FlatLowPolyMeshBuilder) -> Unit> =
        mapOf(
            PropArchetype.PINE_SPRUCE to { b -> buildHeroPine(b, tiers = 6, scale = 0.90f, slender = true) },
            PropArchetype.PINE_SCOTS to { b -> buildHeroPine(b, tiers = 5, scale = 0.78f, slender = true) },
            PropArchetype.FJORD_SPRUCE to { b -> buildHeroPine(b, tiers = 6, scale = 0.88f, slender = true) },
            PropArchetype.OAK_BROADLEAF to { b ->
                buildParkBroadleaf(
                    b,
                    srgbRgb(0.40f, 0.27f, 0.18f),
                    srgbRgb(0.46f, 0.62f, 0.30f),
                    srgbRgb(0.24f, 0.40f, 0.18f),
                )
            },
            PropArchetype.SILVER_BIRCH to { b ->
                buildParkBroadleaf(
                    b,
                    srgbRgb(0.80f, 0.78f, 0.73f),
                    srgbRgb(0.54f, 0.65f, 0.32f),
                    srgbRgb(0.32f, 0.44f, 0.20f),
                )
            },
            PropArchetype.SHRUB_JUNIPER to { b ->
                buildFlatShrub(b, srgbRgb(0.42f, 0.56f, 0.28f), srgbRgb(0.22f, 0.34f, 0.16f))
            },
            PropArchetype.CANYON_SCRUB to { b ->
                buildFlatShrub(b, srgbRgb(0.50f, 0.50f, 0.26f), srgbRgb(0.30f, 0.30f, 0.16f))
            },
            PropArchetype.CANYON_CACTUS to { b -> buildFlatCactus(b) },
            PropArchetype.REEDS_CATTAIL to { b -> buildCattailReedCluster(b) },
            PropArchetype.MEADOW_GRASS_TUFT to { b -> buildMeadowGrassAndFlowerTuft(b) },
            PropArchetype.DRY_GRASS_TUFT to { b ->
                b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 5, 0.70f, srgbRgb(0.66f, 0.52f, 0.30f))
            },
            PropArchetype.RIVER_PEBBLE_CLUSTER to { b -> buildShorePebbleCluster(b) },
            PropArchetype.BOULDER_SMOOTH to { b ->
                val recipe = RowingSceneRecipe.currentAlpine()
                buildFlatBoulderCluster(
                    b,
                    hexToLinearRgb(recipe.boulderTopHex),
                    hexToLinearRgb(recipe.boulderSideHex),
                    1,
                )
            },
            PropArchetype.BOULDER_FJORD_SLAB to { b ->
                buildFlatBoulderCluster(b, srgbRgb(0.50f, 0.54f, 0.60f), srgbRgb(0.30f, 0.34f, 0.41f), 3)
            },
            PropArchetype.BOULDER_CRAG to { b ->
                buildFlatBoulderCluster(b, srgbRgb(0.76f, 0.43f, 0.28f), srgbRgb(0.50f, 0.26f, 0.18f), 2)
            },
            PropArchetype.WOODEN_DOCK to { b -> buildFlatDock(b) },
            PropArchetype.ALPINE_CABIN to { b -> buildAlpineCabin(b) },
            PropArchetype.FJORD_RORBU_CABIN to { b -> buildFjordRorbuCabin(b) },
            PropArchetype.ROWBOAT_MOORED to { b -> buildFlatRowboat(b) },
            PropArchetype.URBAN_BUILDING to { b -> buildStylizedWaterfrontHouse(b, warmPlaster = true) },
            PropArchetype.URBAN_BUILDING_ALT to { b -> buildStylizedWaterfrontHouse(b, warmPlaster = false) },
            PropArchetype.URBAN_TOWER_TALL to { b -> buildStylizedUrbanTower(b) },
            PropArchetype.PROMENADE_RAILING to { b -> buildFlatRailing(b) },
            PropArchetype.PROMENADE_LAMP to { b -> buildFlatLamp(b) },
            PropArchetype.BRIDGE_ALPINE to { b ->
                val recipe = RowingSceneRecipe.currentAlpine()
                buildMilestonePortal(
                    b = b,
                    beamRgb = hexToLinearRgb(recipe.portalWoodHex),
                    accentRgb = hexToLinearRgb(recipe.portalAccentHex),
                    stonePiers = false,
                    includeSideFences = false,
                )
            },
            PropArchetype.BRIDGE_FJORD to { b ->
                buildMilestonePortal(
                    b = b,
                    beamRgb = srgbRgb(0.52f, 0.20f, 0.17f),
                    accentRgb = srgbRgb(0.34f, 0.20f, 0.14f),
                    stonePiers = false,
                    includeSideFences = true,
                )
            },
            PropArchetype.BRIDGE_CANYON to { b ->
                buildMilestonePortal(
                    b = b,
                    beamRgb = srgbRgb(0.46f, 0.30f, 0.19f),
                    accentRgb = srgbRgb(0.60f, 0.32f, 0.20f),
                    stonePiers = true,
                    includeSideFences = false,
                )
            },
            PropArchetype.BRIDGE_URBAN to { b ->
                buildMilestonePortal(
                    b = b,
                    beamRgb = srgbRgb(0.24f, 0.33f, 0.37f),
                    accentRgb = srgbRgb(0.72f, 0.70f, 0.66f),
                    stonePiers = true,
                    includeSideFences = false,
                )
            },
            PropArchetype.CHANNEL_MARKER to { b -> buildChannelMarkerBuoy(b) },
        )

    fun buildArchetypeMesh(archetype: PropArchetype): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        archetypeBuilders[archetype]?.invoke(b)
        return b.build()
    }

    fun buildGhostPacerMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(32)
        val hull = srgbRgb(0.18f, 0.64f, 0.68f)
        val deck = srgbRgb(0.90f, 0.93f, 0.92f)
        b.addFlatBox(Vec3(0f, 0.12f, 0f), Vec3(0.52f, 0.20f, 4.4f), hull)
        b.addFlatPyramidCone(Vec3(0f, 0.22f, 0f), 0.32f, 0.24f, 4, deck, hull, 0.785f)
        return b.build()
    }

    /**
     * Builds a faceted 3D low-poly cumulus cloud cluster (`4-6` flattened polyhedra) with warm
     * cream sunlit crowns and soft peach-mauve shaded undersides (`CHG-0040`).
     */
    fun buildLowPolyCloudClusterMesh(seed: Int): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(160)
        val topRgb = hexToLinearRgb("#FFFBF2")
        val midRgb = hexToLinearRgb("#F2E4D4")
        val botRgb = hexToLinearRgb("#D8C6B8")
        val boost = 0.28f
        val puffCount = 4 + (kotlin.math.abs(seed) % 3)
        b.addFlatIcosahedron(Vec3(0f, 1.2f, 0f), 11.5f, 4.4f, 6.2f, topRgb, midRgb, botRgb, seed + 3, boost)
        b.addFlatIcosahedron(Vec3(-7.8f, -0.1f, 0.8f), 7.6f, 3.0f, 5.2f, topRgb, midRgb, botRgb, seed + 11, boost)
        b.addFlatIcosahedron(Vec3(8.2f, 0.0f, -0.6f), 7.2f, 2.9f, 5.0f, topRgb, midRgb, botRgb, seed + 23, boost)
        b.addFlatIcosahedron(Vec3(-1.4f, 3.6f, 0.4f), 6.4f, 2.8f, 4.8f, topRgb, midRgb, botRgb, seed + 37, boost)
        if (puffCount >= 5) {
            b.addFlatIcosahedron(Vec3(4.5f, 2.7f, 0.9f), 5.2f, 2.4f, 4.1f, topRgb, midRgb, botRgb, seed + 53, boost)
        }
        if (puffCount >= 6) {
            b.addFlatIcosahedron(Vec3(-12.2f, -0.8f, -0.5f), 4.6f, 2.0f, 3.8f, topRgb, midRgb, botRgb, seed + 71, boost)
        }
        return b.build()
    }

    fun buildSkyDomeMesh(radius: Float = 1200f): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(640)
        val latSteps = 14
        val lonSteps = 22
        val white = Rgb(1f, 1f, 1f)
        for (i in 0 until latSteps) {
            val v0 = -0.5f * PI.toFloat() + (i.toFloat() / latSteps) * PI.toFloat()
            val v1 = -0.5f * PI.toFloat() + ((i + 1).toFloat() / latSteps) * PI.toFloat()
            for (j in 0 until lonSteps) {
                val u0 = (j.toFloat() / lonSteps) * 2f * PI.toFloat()
                val u1 = ((j + 1).toFloat() / lonSteps) * 2f * PI.toFloat()
                val p00 = Vec3(cos(v0) * cos(u0) * radius, sin(v0) * radius, cos(v0) * sin(u0) * radius)
                val p10 = Vec3(cos(v0) * cos(u1) * radius, sin(v0) * radius, cos(v0) * sin(u1) * radius)
                val p11 = Vec3(cos(v1) * cos(u1) * radius, sin(v1) * radius, cos(v1) * sin(u1) * radius)
                val p01 = Vec3(cos(v1) * cos(u0) * radius, sin(v1) * radius, cos(v1) * sin(u0) * radius)
                b.addFlatQuad(p00, p10, p11, p01, white)
            }
        }
        return b.build()
    }

    fun buildHorizonSilhouetteMesh(
        biome: Rowing3DBiome,
        radius: Float = 780f,
    ): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(320)
        val peakCount = 32
        val (sunFaceRgb, shadeFaceRgb) = distantMassifColors(biome, farLayer = true)
        val hasSnowCaps = biome == Rowing3DBiome.ALPINE_LAKE || biome == Rowing3DBiome.NORDIC_FJORD
        val snowRgb = filamentBiomeConfig(biome).snowColor
        for (i in 0 until peakCount) {
            val aCenter = (i.toFloat() / peakCount) * 2f * PI.toFloat()
            val halfSpan = (PI.toFloat() / peakCount) * 1.95f
            val dirZ = sin(aCenter)
            val dirX = cos(aCenter)
            // V-shaped valley opening strictly along -Z so luminous sky stays clear behind KM 1.0
            val valleyFactor =
                if (dirZ < -0.15f) {
                    smoothstep(0.08f, 0.56f, kotlin.math.abs(dirX)) * 0.78f + 0.22f
                } else {
                    0.88f
                }
            val hBase = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 38f else 84f
            val hVar = if (biome == Rowing3DBiome.URBAN_WATERFRONT) 12f else 22f
            val h = (hBase + ((i * 29) % 4) * hVar + (i % 3) * 10f) * valleyFactor
            val ridgeShift = ((i % 3) - 1) * (halfSpan * 0.22f)
            val left = Vec3(cos(aCenter - halfSpan) * radius, -18f, sin(aCenter - halfSpan) * radius)
            val right = Vec3(cos(aCenter + halfSpan) * radius, -18f, sin(aCenter + halfSpan) * radius)
            val ridgeToe =
                Vec3(
                    cos(aCenter + ridgeShift) * (radius - 36f),
                    -18f,
                    sin(aCenter + ridgeShift) * (radius - 36f),
                )
            val apex = Vec3(cos(aCenter + ridgeShift * 0.5f) * radius, h, sin(aCenter + ridgeShift * 0.5f) * radius)
            if (hasSnowCaps && h > 72f) {
                val capL = lerpVec3(left, apex, 0.68f)
                val capR = lerpVec3(right, apex, 0.68f)
                val capM = lerpVec3(ridgeToe, apex, 0.64f)
                b.addFlatTriangle(left, ridgeToe, capM, shadeFaceRgb)
                b.addFlatTriangle(left, capM, capL, shadeFaceRgb)
                b.addFlatTriangle(ridgeToe, right, capR, sunFaceRgb)
                b.addFlatTriangle(ridgeToe, capR, capM, sunFaceRgb)
                b.addFlatTriangle(capL, capM, apex, shadeFaceRgb.mixedWith(snowRgb, 0.58f))
                b.addFlatTriangle(capM, capR, apex, snowRgb)
            } else {
                b.addFlatTriangle(left, ridgeToe, apex, shadeFaceRgb)
                b.addFlatTriangle(ridgeToe, right, apex, sunFaceRgb)
            }
        }
        return b.build()
    }

    /**
     * Builds the mid-distant (`385 m`) interlocking valley spurs shaped into a V-notch behind the
     * portal, plus the continuous misty distant treeline silhouette belt (`248 m`).
     */
    fun buildMidValleyAndDistantTreelineMesh(biome: Rowing3DBiome): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(384)
        val (sunSpur, shadeSpur) = distantMassifColors(biome, farLayer = false)
        val spurCount = 24
        val spurRadius = 385f
        for (i in 0 until spurCount) {
            val a = (i.toFloat() / spurCount) * 2f * PI.toFloat() + 0.13f
            val span = (PI.toFloat() / spurCount) * 1.48f
            val dirZ = sin(a)
            val dirX = cos(a)
            val valleyFactor =
                if (dirZ < -0.10f) {
                    smoothstep(0.08f, 0.60f, kotlin.math.abs(dirX)) * 0.85f + 0.15f
                } else {
                    0.85f
                }
            val h =
                (
                    if (biome == Rowing3DBiome.URBAN_WATERFRONT) {
                        22f + (i % 4) * 8f
                    } else {
                        58f + ((i * 17) % 5) * 18f
                    }
                ) * valleyFactor
            val left = Vec3(cos(a - span) * spurRadius, -12f, sin(a - span) * spurRadius)
            val right = Vec3(cos(a + span) * spurRadius, -12f, sin(a + span) * spurRadius)
            val mid = Vec3(cos(a) * (spurRadius - 24f), -12f, sin(a) * (spurRadius - 24f))
            val apex = Vec3(cos(a) * spurRadius, h, sin(a) * spurRadius)
            b.addFlatTriangle(left, mid, apex, shadeSpur)
            b.addFlatTriangle(mid, right, apex, sunSpur)
        }

        val treeBeltCount = 72
        val beltRadius = 248f
        val (treeLit, treeShade) = distantTreelineColors(biome)
        for (i in 0 until treeBeltCount) {
            val a = (i.toFloat() / treeBeltCount) * 2f * PI.toFloat()
            val span = (PI.toFloat() / treeBeltCount) * 1.35f
            val h = 10.5f + ((i * 13) % 5) * 2.8f
            val pL = Vec3(cos(a - span) * beltRadius, -1.5f, sin(a - span) * beltRadius)
            val pR = Vec3(cos(a + span) * beltRadius, -1.5f, sin(a + span) * beltRadius)
            val pM = Vec3(cos(a) * (beltRadius - 6f), -1.5f, sin(a) * (beltRadius - 6f))
            val top = Vec3(cos(a) * beltRadius, h, sin(a) * beltRadius)
            b.addFlatTriangle(pL, pM, top, treeShade)
            b.addFlatTriangle(pM, pR, top, treeLit)
        }
        return b.build()
    }

    fun buildBirdFlockMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(64)
        val dark = srgbRgb(0.24f, 0.27f, 0.30f)
        for (i in 0 until 5) {
            val rank = (i + 1) / 2
            val side =
                if (i == 0) {
                    0f
                } else if (i % 2 == 1) {
                    -1f
                } else {
                    1f
                }
            val c = Vec3(side * rank * 3.2f, rank * 0.45f, -rank * 3.0f)
            b.addFlatBox(c, Vec3(0.36f, 0.14f, 1.1f), dark)
            b.addFlatBox(c + Vec3(-1.1f, 0.16f, 0f), Vec3(1.8f, 0.07f, 0.36f), dark, yawRad = 0.22f)
            b.addFlatBox(c + Vec3(1.1f, 0.16f, 0f), Vec3(1.8f, 0.07f, 0.36f), dark, yawRad = -0.22f)
        }
        return b.build()
    }

    private fun distantMassifColors(
        biome: Rowing3DBiome,
        farLayer: Boolean,
    ): Pair<Rgb, Rgb> =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> {
                val recipe = RowingSceneRecipe.currentAlpine()
                val lit = hexToLinearRgb(recipe.rockLitHex)
                val shade = hexToLinearRgb(recipe.rockShadeHex)
                val fog = hexToLinearRgb(recipe.fogColorHex)
                if (farLayer) {
                    lit.mixedWith(fog, 0.36f) to shade.mixedWith(fog, 0.42f)
                } else {
                    lit.mixedWith(fog, 0.16f) to shade.mixedWith(fog, 0.22f)
                }
            }
            Rowing3DBiome.NORDIC_FJORD ->
                if (farLayer) {
                    srgbRgb(0.64f, 0.71f, 0.79f) to srgbRgb(0.45f, 0.53f, 0.63f)
                } else {
                    srgbRgb(0.51f, 0.58f, 0.66f) to srgbRgb(0.33f, 0.40f, 0.49f)
                }
            Rowing3DBiome.CANYON_RIVER ->
                if (farLayer) {
                    srgbRgb(0.88f, 0.64f, 0.48f) to srgbRgb(0.70f, 0.46f, 0.35f)
                } else {
                    srgbRgb(0.82f, 0.51f, 0.34f) to srgbRgb(0.60f, 0.33f, 0.24f)
                }
            Rowing3DBiome.URBAN_WATERFRONT ->
                if (farLayer) {
                    srgbRgb(0.76f, 0.69f, 0.66f) to srgbRgb(0.58f, 0.55f, 0.58f)
                } else {
                    srgbRgb(0.66f, 0.61f, 0.59f) to srgbRgb(0.48f, 0.48f, 0.52f)
                }
        }

    private fun distantTreelineColors(biome: Rowing3DBiome): Pair<Rgb, Rgb> =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> {
                val recipe = RowingSceneRecipe.currentAlpine()
                val pineLit = hexToLinearRgb(recipe.pineLitHex)
                val pineShade = hexToLinearRgb(recipe.pineUnderHex)
                val fog = hexToLinearRgb(recipe.fogColorHex)
                pineLit.mixedWith(fog, 0.24f) to pineShade.mixedWith(fog, 0.34f)
            }
            Rowing3DBiome.NORDIC_FJORD -> srgbRgb(0.36f, 0.47f, 0.46f) to srgbRgb(0.27f, 0.37f, 0.39f)
            Rowing3DBiome.CANYON_RIVER -> srgbRgb(0.74f, 0.50f, 0.36f) to srgbRgb(0.58f, 0.37f, 0.27f)
            Rowing3DBiome.URBAN_WATERFRONT -> srgbRgb(0.50f, 0.55f, 0.46f) to srgbRgb(0.39f, 0.44f, 0.40f)
        }

    private fun buildHeroPine(
        b: FlatLowPolyMeshBuilder,
        tiers: Int,
        scale: Float,
        slender: Boolean,
    ) {
        val recipe = RowingSceneRecipe.currentAlpine()
        val bark = hexToLinearRgb(recipe.trunkHex)
        val litBase = hexToLinearRgb(recipe.pineLitHex)
        val litTop = hexToLinearRgb(recipe.pineTopHex)
        val under = hexToLinearRgb(recipe.pineUnderHex)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.32f * scale, 0.12f * scale, 4.4f * scale, 6, bark)
        val widthMul = if (slender) 0.84f else 1.0f
        for (i in 0 until tiers) {
            val frac = i.toFloat() / (tiers - 1).coerceAtLeast(1)
            val baseY = (1.30f + i * 1.24f) * scale
            val rad = (2.42f - i * 0.32f).coerceAtLeast(0.68f) * scale * widthMul
            val h = (2.28f - i * 0.12f) * scale
            val tierRgb = litBase.mixedWith(litTop, frac)
            b.addFlatPyramidCone(Vec3(0f, baseY, 0f), rad, h, 8, tierRgb, under, i * 0.39f)
        }
    }

    private fun buildParkBroadleaf(
        b: FlatLowPolyMeshBuilder,
        bark: Rgb,
        lightLeaf: Rgb,
        shadeLeaf: Rgb,
    ) {
        val midLeaf = lightLeaf.mixedWith(shadeLeaf, 0.5f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.36f, 0.20f, 3.4f, 6, bark)
        b.addFlatIcosahedron(Vec3(0f, 4.8f, 0f), 2.15f, 1.95f, 2.10f, lightLeaf, midLeaf, shadeLeaf, 11)
        b.addFlatIcosahedron(Vec3(-1.15f, 4.1f, 0.5f), 1.45f, 1.35f, 1.45f, lightLeaf, midLeaf, shadeLeaf, 23)
        b.addFlatIcosahedron(Vec3(1.15f, 4.2f, -0.4f), 1.40f, 1.30f, 1.40f, lightLeaf, midLeaf, shadeLeaf, 37)
    }

    /**
     * Slender olive-green reed stalks topped with faceted dark-brown cattail spikes (`< 80` tris).
     */
    private fun buildCattailReedCluster(b: FlatLowPolyMeshBuilder) {
        val stalkCol = srgbRgb(0.34f, 0.47f, 0.21f)
        val stalkTip = srgbRgb(0.48f, 0.56f, 0.26f)
        val headCol = hexToLinearRgb("#52321D")
        val headShade = srgbRgb(0.22f, 0.13f, 0.08f)
        val stalks =
            listOf(
                Triple(Vec3(0f, 0f, 0f), 1.38f, Vec3(0.10f, 0f, 0.05f)),
                Triple(Vec3(-0.18f, 0f, 0.12f), 1.22f, Vec3(-0.14f, 0f, 0.09f)),
                Triple(Vec3(0.20f, 0f, -0.08f), 1.16f, Vec3(0.15f, 0f, -0.06f)),
                Triple(Vec3(-0.08f, 0f, -0.18f), 0.98f, Vec3(-0.08f, 0f, -0.14f)),
                Triple(Vec3(0.11f, 0f, 0.18f), 0.92f, Vec3(0.12f, 0f, 0.12f)),
            )
        stalks.forEachIndexed { idx, (base, h, lean) ->
            val col = if (idx % 2 == 0) stalkCol else stalkTip
            b.addFlatTaperedTrunk(base, 0.032f, 0.015f, h, sides = 4, col, lean.x, lean.z, ao = 0.80f)
            if (idx < 3) {
                val headBase = Vec3(base.x + lean.x * 0.72f, h * 0.70f, base.z + lean.z * 0.72f)
                b.addFlatPyramidCone(headBase, 0.055f, 0.28f, sides = 4, headCol, headShade, idx * 0.45f)
            }
        }
    }

    /**
     * Two-tone alpine meadow tuft with warm golden blade tips and tiny cream/yellow wildflower buds.
     */
    private fun buildMeadowGrassAndFlowerTuft(b: FlatLowPolyMeshBuilder) {
        val mossGreen = srgbRgb(0.36f, 0.48f, 0.22f)
        val goldenTip = srgbRgb(0.64f, 0.65f, 0.30f)
        val creamFlower = srgbRgb(0.95f, 0.90f, 0.66f)
        val yellowFlower = srgbRgb(0.96f, 0.82f, 0.34f)
        b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 4, 0.72f, mossGreen)
        b.addFlatGrassCluster(Vec3(0.08f, 0f, -0.06f), 3, 0.86f, goldenTip)
        b.addFlatBox(Vec3(0.18f, 0.56f, 0.12f), Vec3(0.09f, 0.09f, 0.09f), creamFlower, yawRad = 0.4f)
        b.addFlatBox(Vec3(-0.16f, 0.48f, -0.10f), Vec3(0.08f, 0.08f, 0.08f), yellowFlower, yawRad = 0.9f)
    }

    private fun buildFlatShrub(
        b: FlatLowPolyMeshBuilder,
        topRgb: Rgb,
        botRgb: Rgb,
    ) {
        val midRgb = topRgb.mixedWith(botRgb, 0.5f)
        b.addFlatIcosahedron(Vec3(0f, 0.58f, 0f), 1.05f, 0.72f, 1.00f, topRgb, midRgb, botRgb, 5)
        b.addFlatIcosahedron(Vec3(0.68f, 0.42f, 0.34f), 0.72f, 0.52f, 0.70f, topRgb, midRgb, botRgb, 19)
    }

    private fun buildFlatBoulderCluster(
        b: FlatLowPolyMeshBuilder,
        topRgb: Rgb,
        sideRgb: Rgb,
        seed: Int,
    ) {
        b.addFlatRockPolyhedron(Vec3(0f, 0f, 0f), 1.55f, 1.02f, 1.35f, topRgb, sideRgb, seed * 13)
        b.addFlatRockPolyhedron(Vec3(1.15f, 0f, 0.42f), 0.88f, 0.58f, 0.82f, topRgb, sideRgb, seed * 29)
    }

    private fun buildShorePebbleCluster(b: FlatLowPolyMeshBuilder) {
        val recipe = RowingSceneRecipe.currentAlpine()
        val top = hexToLinearRgb(recipe.boulderTopHex)
        val side = hexToLinearRgb(recipe.boulderSideHex)
        b.addFlatRockPolyhedron(Vec3(-0.45f, 0f, 0.12f), 0.78f, 0.36f, 0.64f, top, side, 41)
        b.addFlatRockPolyhedron(Vec3(0.48f, 0f, -0.15f), 0.64f, 0.30f, 0.55f, top, side, 59)
        b.addFlatRockPolyhedron(Vec3(0.05f, 0f, 0.55f), 0.52f, 0.25f, 0.46f, top, side, 73)
    }

    /**
     * Proportional milestone portal (`~10.7 m` span, `4.82 m` beam) standing in shallow water with
     * double bolster pilings, 45-degree knee braces, and 2 dark iron hanger straps below the
     * crossbeam for the 3-plank `KM` sign. Wide side fences are optional and omitted for Alpine.
     */
    private fun buildMilestonePortal(
        b: FlatLowPolyMeshBuilder,
        beamRgb: Rgb,
        accentRgb: Rgb,
        stonePiers: Boolean,
        includeSideFences: Boolean,
    ) {
        val spanHalf = 5.35f
        val iron = srgbRgb(0.18f, 0.16f, 0.15f)
        for (sx in listOf(-spanHalf, spanHalf)) {
            val dir = if (sx < 0f) 1f else -1f
            b.addFlatBox(Vec3(sx, 2.58f, 0f), Vec3(0.48f, 5.16f, 0.48f), beamRgb)
            val footCol = if (stonePiers) accentRgb else Rgb(beamRgb.r * 0.76f, beamRgb.g * 0.76f, beamRgb.b * 0.76f)
            b.addFlatBox(Vec3(sx - dir * 0.44f, 0.82f, 0f), Vec3(0.36f, 1.64f, 0.38f), footCol)
            b.addFlatBox(Vec3(sx + dir * 0.38f, 0.62f, 0f), Vec3(0.30f, 1.24f, 0.34f), footCol)
            b.addFlatBox(Vec3(sx, 4.82f, 0f), Vec3(0.62f, 0.54f, 0.60f), footCol)
            b.addFlatBox(
                center = Vec3(sx + dir * 0.92f, 3.96f, 0f),
                size = Vec3(2.15f, 0.30f, 0.30f),
                rgb = footCol,
                tiltZRad = dir * 0.78f,
            )
            if (includeSideFences) {
                val fenceMidX = sx - dir * 1.95f
                val fenceEndX = sx - dir * 3.65f
                b.addFlatBox(Vec3(fenceMidX, 1.06f, 0f), Vec3(3.40f, 0.14f, 0.12f), beamRgb, tiltZRad = -dir * 0.08f)
                b.addFlatBox(Vec3(fenceMidX, 0.66f, 0f), Vec3(3.40f, 0.14f, 0.12f), beamRgb, tiltZRad = -dir * 0.08f)
                b.addFlatBox(Vec3(fenceEndX, 0.88f, 0f), Vec3(0.26f, 1.48f, 0.26f), footCol)
            }
        }
        b.addFlatBox(Vec3(0f, 4.82f, 0f), Vec3(spanHalf * 2f + 1.55f, 0.44f, 0.44f), beamRgb)
        b.addFlatBox(Vec3(-1.32f, 4.35f, 0f), Vec3(0.07f, 0.54f, 0.07f), iron)
        b.addFlatBox(Vec3(1.32f, 4.35f, 0f), Vec3(0.07f, 0.54f, 0.07f), iron)
    }

    /** Matte low-poly conical channel marker buoy (non-neon, non-emissive). */
    private fun buildChannelMarkerBuoy(b: FlatLowPolyMeshBuilder) {
        val buoyCol = hexToLinearRgb(RowingSceneRecipe.currentAlpine().buoyHex)
        val buoyShade = Rgb(buoyCol.r * 0.72f, buoyCol.g * 0.72f, buoyCol.b * 0.72f)
        val baseCol = srgbRgb(0.28f, 0.25f, 0.24f)
        b.addFlatTaperedTrunk(Vec3(0f, -0.04f, 0f), 0.44f, 0.40f, 0.22f, 6, baseCol)
        b.addFlatPyramidCone(Vec3(0f, 0.16f, 0f), 0.38f, 0.78f, 6, buoyCol, buoyShade, 0.2f)
        b.addFlatBox(Vec3(0f, 0.94f, 0f), Vec3(0.10f, 0.18f, 0.10f), baseCol)
    }

    private fun buildFlatDock(b: FlatLowPolyMeshBuilder) {
        val wood = srgbRgb(0.36f, 0.24f, 0.15f)
        val plank = srgbRgb(0.50f, 0.35f, 0.22f)
        for (px in listOf(-1.8f, 1.8f)) {
            for (pz in listOf(-0.85f, 0.85f)) {
                b.addFlatTaperedTrunk(Vec3(px, 0f, pz), 0.15f, 0.13f, 0.76f, 6, wood)
            }
        }
        b.addFlatBox(Vec3(0f, 0.46f, 0f), Vec3(4.6f, 0.20f, 2.0f), plank)
    }

    private fun buildAlpineCabin(b: FlatLowPolyMeshBuilder) {
        val wall = srgbRgb(0.56f, 0.40f, 0.26f)
        val roof = srgbRgb(0.36f, 0.24f, 0.17f)
        val trim = srgbRgb(0.84f, 0.80f, 0.72f)
        b.addFlatBox(Vec3(0f, 1.55f, 0f), Vec3(4.6f, 3.1f, 3.8f), wall)
        b.addFlatPyramidCone(Vec3(0f, 3.1f, 0f), 3.55f, 2.1f, 4, roof, srgbRgb(0.24f, 0.16f, 0.11f), 0.785f)
        b.addFlatBox(Vec3(2.33f, 1.65f, 0f), Vec3(0.08f, 0.85f, 1.05f), trim)
    }

    private fun buildFjordRorbuCabin(b: FlatLowPolyMeshBuilder) {
        val falunRed = srgbRgb(0.54f, 0.18f, 0.15f)
        val slateRoof = srgbRgb(0.24f, 0.28f, 0.33f)
        val whiteTrim = srgbRgb(0.88f, 0.87f, 0.84f)
        val deck = srgbRgb(0.42f, 0.30f, 0.20f)
        b.addFlatBox(Vec3(0f, 0.22f, 0f), Vec3(5.2f, 0.24f, 4.2f), deck)
        b.addFlatBox(Vec3(0f, 1.85f, 0f), Vec3(4.4f, 3.0f, 3.6f), falunRed)
        b.addFlatPyramidCone(Vec3(0f, 3.35f, 0f), 3.45f, 2.15f, 4, slateRoof, srgbRgb(0.16f, 0.19f, 0.23f), 0.785f)
        b.addFlatBox(Vec3(2.23f, 1.90f, -0.75f), Vec3(0.08f, 0.82f, 0.82f), whiteTrim)
        b.addFlatBox(Vec3(2.23f, 1.90f, 0.75f), Vec3(0.08f, 0.82f, 0.82f), whiteTrim)
    }

    private fun buildFlatRowboat(b: FlatLowPolyMeshBuilder) {
        b.addFlatBox(Vec3(0f, 0.16f, 0f), Vec3(0.95f, 0.32f, 2.7f), srgbRgb(0.48f, 0.31f, 0.18f))
    }

    private fun buildFlatCactus(b: FlatLowPolyMeshBuilder) {
        val g = srgbRgb(0.28f, 0.49f, 0.24f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.32f, 0.26f, 3.5f, 6, g)
        b.addFlatBox(Vec3(-0.64f, 1.80f, 0f), Vec3(1.0f, 0.38f, 0.38f), g)
        b.addFlatTaperedTrunk(Vec3(-0.98f, 1.80f, 0f), 0.22f, 0.18f, 1.30f, 5, g)
        b.addFlatBox(Vec3(0.60f, 2.20f, 0f), Vec3(0.95f, 0.36f, 0.36f), g)
        b.addFlatTaperedTrunk(Vec3(0.92f, 2.20f, 0f), 0.20f, 0.16f, 1.10f, 5, g)
    }

    private fun buildStylizedWaterfrontHouse(
        b: FlatLowPolyMeshBuilder,
        warmPlaster: Boolean,
    ) {
        val h = 11.5f
        val w = 9.2f
        val wall = if (warmPlaster) srgbRgb(0.82f, 0.76f, 0.67f) else srgbRgb(0.75f, 0.67f, 0.58f)
        val roof = if (warmPlaster) srgbRgb(0.58f, 0.31f, 0.22f) else srgbRgb(0.32f, 0.39f, 0.45f)
        val plinth = srgbRgb(0.62f, 0.60f, 0.57f)
        val win = srgbRgb(0.30f, 0.40f, 0.47f)
        b.addFlatBox(Vec3(0f, 0.9f, 0f), Vec3(w + 0.3f, 1.8f, w + 0.3f), plinth)
        b.addFlatBox(Vec3(0f, h * 0.5f + 0.9f, 0f), Vec3(w, h, w), wall)
        val roofShade = Rgb(roof.r * 0.70f, roof.g * 0.70f, roof.b * 0.70f)
        b.addFlatPyramidCone(Vec3(0f, h + 0.9f, 0f), w * 0.76f, 3.4f, 4, roof, roofShade, 0.785f)
        val face = w * 0.5f + 0.06f
        for (r in 0..2) {
            val wy = 3.4f + r * 3.1f
            for (c in -1..1) {
                val wc = c * 2.4f
                b.addFlatBox(Vec3(face, wy, wc), Vec3(0.08f, 1.35f, 1.1f), win)
                b.addFlatBox(Vec3(-face, wy, wc), Vec3(0.08f, 1.35f, 1.1f), win)
            }
        }
    }

    private fun buildStylizedUrbanTower(b: FlatLowPolyMeshBuilder) {
        val h = 22.0f
        val w = 9.8f
        val limestone = srgbRgb(0.75f, 0.73f, 0.68f)
        val spire = srgbRgb(0.34f, 0.45f, 0.46f)
        val glass = srgbRgb(0.42f, 0.55f, 0.63f)
        b.addFlatBox(Vec3(0f, h * 0.5f, 0f), Vec3(w, h, w), limestone)
        b.addFlatBox(Vec3(0f, h + 1.4f, 0f), Vec3(w * 0.78f, 2.8f, w * 0.78f), limestone)
        b.addFlatPyramidCone(Vec3(0f, h + 2.8f, 0f), w * 0.58f, 4.5f, 4, spire, srgbRgb(0.22f, 0.31f, 0.32f), 0.785f)
        val face = w * 0.5f + 0.06f
        for (r in 1..5) {
            val wy = 2.6f + r * 3.3f
            b.addFlatBox(Vec3(face, wy, 0f), Vec3(0.08f, 1.5f, w * 0.66f), glass)
            b.addFlatBox(Vec3(-face, wy, 0f), Vec3(0.08f, 1.5f, w * 0.66f), glass)
        }
    }

    private fun buildFlatRailing(b: FlatLowPolyMeshBuilder) {
        val stone = srgbRgb(0.71f, 0.69f, 0.65f)
        val iron = srgbRgb(0.27f, 0.32f, 0.35f)
        b.addFlatBox(Vec3(0f, 0.16f, 0f), Vec3(0.34f, 0.32f, 8.0f), stone)
        b.addFlatBox(Vec3(0f, 0.96f, 0f), Vec3(0.14f, 0.10f, 8.0f), iron)
        for (pz in listOf(-3.8f, 0f, 3.8f)) {
            b.addFlatBox(Vec3(0f, 0.56f, pz), Vec3(0.24f, 0.84f, 0.24f), stone)
        }
    }

    private fun buildFlatLamp(b: FlatLowPolyMeshBuilder) {
        val pole = srgbRgb(0.24f, 0.28f, 0.31f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.14f, 0.08f, 4.4f, 6, pole)
        b.addFlatBox(Vec3(0.38f, 4.35f, 0f), Vec3(0.86f, 0.10f, 0.10f), pole)
        b.addFlatBox(Vec3(0.74f, 4.14f, 0f), Vec3(0.26f, 0.30f, 0.26f), srgbRgb(1.0f, 0.86f, 0.58f), ao = 2.2f)
    }

    private fun lerpVec3(
        a: Vec3,
        b: Vec3,
        t: Float,
    ): Vec3 = Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t)

    private fun Rgb.mixedWith(
        other: Rgb,
        t: Float,
    ): Rgb = Rgb(r + (other.r - r) * t, g + (other.g - g) * t, b + (other.b - b) * t)
}
