@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PropArchetype(
    val glbAssetName: String,
    val baseMetallic: Float = 0f,
    val baseRoughness: Float = 0.85f,
    val emissiveHex: Int = 0,
) {
    PINE_SPRUCE("pine_spruce.glb"),
    PINE_SCOTS("pine_scots.glb"),
    OAK_BROADLEAF("oak_broadleaf.glb"),
    SILVER_BIRCH("silver_birch.glb"),
    WEEPING_WILLOW("weeping_willow.glb"),
    SHRUB_JUNIPER("shrub_juniper.glb"),
    CANYON_SCRUB("canyon_scrub.glb", baseRoughness = 0.88f),
    REEDS_CATTAIL("reeds_cattail.glb", baseRoughness = 0.82f),
    MEADOW_GRASS_TUFT("meadow_grass_tuft.glb", baseRoughness = 0.82f),
    DRY_GRASS_TUFT("dry_grass_tuft.glb", baseRoughness = 0.86f),
    RIVER_FERN("river_fern.glb", baseRoughness = 0.82f),
    WATER_LILIES("water_lilies.glb", baseRoughness = 0.72f),
    MOSSY_DRIFTWOOD("mossy_driftwood.glb", baseRoughness = 0.88f),
    BOULDER_SMOOTH("boulder_smooth.glb", baseRoughness = 0.84f),
    BOULDER_CRAG("boulder_crag.glb", baseRoughness = 0.86f),
    WOODEN_DOCK("wooden_dock.glb", baseRoughness = 0.84f),
    ALPINE_CABIN("alpine_cabin.glb", baseRoughness = 0.84f),
    CAMP_TENT("camp_tent.glb", baseRoughness = 0.85f),
    SAILBOAT("sailboat.glb", baseRoughness = 0.78f),
    ROWBOAT_MOORED("rowboat_moored.glb", baseRoughness = 0.82f),
    CANYON_CACTUS("canyon_cactus.glb", baseRoughness = 0.86f),
    URBAN_BUILDING("urban_building_a.glb", baseMetallic = 0.12f, baseRoughness = 0.68f),
    URBAN_BUILDING_ALT("urban_building_b.glb", baseMetallic = 0.12f, baseRoughness = 0.68f),
    URBAN_TOWER_TALL("urban_tower_tall.glb", baseMetallic = 0.16f, baseRoughness = 0.62f),
    URBAN_TOWER_ALT("urban_tower_alt.glb", baseMetallic = 0.16f, baseRoughness = 0.62f),
    PROMENADE_RAILING("promenade_railing.glb", baseMetallic = 0.25f, baseRoughness = 0.68f),
    PROMENADE_LAMP("promenade_lamp.glb", baseMetallic = 0.30f, baseRoughness = 0.58f),
    REGATTA_BUOY_VOLT("regatta_buoy_volt.glb", baseMetallic = 0.10f, baseRoughness = 0.55f),
    REGATTA_BUOY_CYAN("regatta_buoy_cyan.glb", baseMetallic = 0.10f, baseRoughness = 0.55f),
    BRIDGE_ALPINE("bridge_alpine.glb", baseMetallic = 0.0f, baseRoughness = 0.86f),
    BRIDGE_CANYON("bridge_canyon.glb", baseMetallic = 0.0f, baseRoughness = 0.86f),
    BRIDGE_URBAN("bridge_urban.glb", baseMetallic = 0.18f, baseRoughness = 0.68f),
    WOODEN_ARCH_BUNTING("wooden_arch_bunting.glb", baseMetallic = 0.0f, baseRoughness = 0.86f),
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
 * Generates 100% flat-shaded faceted low-poly geometry sculpted to match the exact visual style
 * of the FitBud reference video: chunky icosahedral broadleaf trees on Y-forked trunks, wide
 * hexagonal pyramid pines, angular grey shoreline boulders, jagged horizon mountains, and rustic
 * wooden milestone/bunting river arches.
 */
object ProceduralPlaceholderMeshes {
    private val archetypeBuilders: Map<PropArchetype, (FlatLowPolyMeshBuilder) -> Unit> =
        mapOf(
            PropArchetype.PINE_SPRUCE to { b -> buildHeroPine(b, tiers = 5, scale = 1.0f) },
            PropArchetype.PINE_SCOTS to { b -> buildHeroPine(b, tiers = 4, scale = 0.86f) },
            PropArchetype.OAK_BROADLEAF to
                {
                        b ->
                    buildHeroBroadleaf(b, Rgb(0.42f, 0.26f, 0.15f), Rgb(0.53f, 0.78f, 0.24f), Rgb(0.30f, 0.58f, 0.18f))
                },
            PropArchetype.SILVER_BIRCH to
                {
                        b ->
                    buildHeroBroadleaf(b, Rgb(0.46f, 0.29f, 0.17f), Rgb(0.62f, 0.82f, 0.28f), Rgb(0.38f, 0.64f, 0.22f))
                },
            PropArchetype.WEEPING_WILLOW to
                {
                        b ->
                    buildHeroBroadleaf(b, Rgb(0.38f, 0.24f, 0.14f), Rgb(0.45f, 0.72f, 0.24f), Rgb(0.24f, 0.48f, 0.18f))
                },
            PropArchetype.SHRUB_JUNIPER to {
                    b ->
                buildFlatShrub(b, Rgb(0.48f, 0.74f, 0.24f), Rgb(0.26f, 0.52f, 0.18f))
            },
            PropArchetype.CANYON_SCRUB to {
                    b ->
                buildFlatShrub(b, Rgb(0.56f, 0.58f, 0.26f), Rgb(0.36f, 0.34f, 0.16f))
            },
            PropArchetype.REEDS_CATTAIL to {
                    b ->
                b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 8, 1.35f, Rgb(0.40f, 0.68f, 0.20f))
            },
            PropArchetype.MEADOW_GRASS_TUFT to
                { b -> b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 7, 1.05f, Rgb(0.46f, 0.74f, 0.22f)) },
            PropArchetype.DRY_GRASS_TUFT to
                { b -> b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 6, 0.90f, Rgb(0.70f, 0.58f, 0.28f)) },
            PropArchetype.RIVER_FERN to
                { b -> b.addFlatGrassCluster(Vec3(0f, 0f, 0f), 9, 0.88f, Rgb(0.34f, 0.64f, 0.20f)) },
            PropArchetype.WATER_LILIES to { b -> buildFlatWaterLilies(b) },
            PropArchetype.MOSSY_DRIFTWOOD to { b -> buildFlatDriftwood(b) },
            PropArchetype.BOULDER_SMOOTH to
                { b -> buildFlatBoulderCluster(b, Rgb(0.70f, 0.74f, 0.78f), Rgb(0.42f, 0.46f, 0.50f), 1) },
            PropArchetype.BOULDER_CRAG to
                { b -> buildFlatBoulderCluster(b, Rgb(0.76f, 0.44f, 0.26f), Rgb(0.48f, 0.24f, 0.15f), 2) },
            PropArchetype.WOODEN_DOCK to { b -> buildFlatDock(b) },
            PropArchetype.ALPINE_CABIN to { b -> buildAlpineCabin(b) },
            PropArchetype.CAMP_TENT to { b -> buildCampTent(b) },
            PropArchetype.SAILBOAT to { b -> buildFlatSailboat(b) },
            PropArchetype.ROWBOAT_MOORED to { b -> buildFlatRowboat(b) },
            PropArchetype.CANYON_CACTUS to { b -> buildFlatCactus(b) },
            PropArchetype.URBAN_BUILDING to { b -> buildFlatBuilding(b, tall = false, warmAccent = true) },
            PropArchetype.URBAN_BUILDING_ALT to { b -> buildFlatBuilding(b, tall = false, warmAccent = false) },
            PropArchetype.URBAN_TOWER_TALL to { b -> buildFlatBuilding(b, tall = true, warmAccent = true) },
            PropArchetype.URBAN_TOWER_ALT to { b -> buildFlatBuilding(b, tall = true, warmAccent = false) },
            PropArchetype.PROMENADE_RAILING to { b -> buildFlatRailing(b) },
            PropArchetype.PROMENADE_LAMP to { b -> buildFlatLamp(b) },
            PropArchetype.REGATTA_BUOY_VOLT to { b -> buildFlatBuoy(b, Rgb(0.831f, 1.0f, 0.0f)) },
            PropArchetype.REGATTA_BUOY_CYAN to { b -> buildFlatBuoy(b, Rgb(0.0f, 0.898f, 1.0f)) },
            PropArchetype.BRIDGE_ALPINE to { b -> buildWoodenArchFrame(b, bunting = false, urban = false) },
            PropArchetype.BRIDGE_CANYON to { b -> buildWoodenArchFrame(b, bunting = false, urban = false) },
            PropArchetype.BRIDGE_URBAN to { b -> buildWoodenArchFrame(b, bunting = false, urban = true) },
            PropArchetype.WOODEN_ARCH_BUNTING to { b -> buildWoodenArchFrame(b, bunting = true, urban = false) },
        )

    fun buildArchetypeMesh(archetype: PropArchetype): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        archetypeBuilders[archetype]?.invoke(b)
        return b.build()
    }

    fun buildSkyDomeMesh(radius: Float = 1200f): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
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
        radius: Float = 820f,
    ): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        val peakCount = 36
        val leftFaceRgb =
            when (biome) {
                Rowing3DBiome.ALPINE_LAKE -> Rgb(0.68f, 0.74f, 0.80f)
                Rowing3DBiome.CANYON_RIVER -> Rgb(0.84f, 0.56f, 0.36f)
                Rowing3DBiome.URBAN_WATERFRONT -> Rgb(0.32f, 0.36f, 0.48f)
            }
        val rightFaceRgb =
            when (biome) {
                Rowing3DBiome.ALPINE_LAKE -> Rgb(0.50f, 0.58f, 0.66f)
                Rowing3DBiome.CANYON_RIVER -> Rgb(0.68f, 0.38f, 0.24f)
                Rowing3DBiome.URBAN_WATERFRONT -> Rgb(0.22f, 0.26f, 0.38f)
            }
        for (i in 0 until peakCount) {
            val aCenter = (i.toFloat() / peakCount) * 2f * PI.toFloat()
            val halfSpan = (PI.toFloat() / peakCount) * 1.45f
            val h = 76f + ((i * 29) % 5) * 26f + (i % 2) * 18f
            val left = Vec3(cos(aCenter - halfSpan) * radius, -16f, sin(aCenter - halfSpan) * radius)
            val right = Vec3(cos(aCenter + halfSpan) * radius, -16f, sin(aCenter + halfSpan) * radius)
            val center = Vec3(cos(aCenter) * (radius - 26f), -16f, sin(aCenter) * (radius - 26f))
            val apex = Vec3(cos(aCenter) * radius, h, sin(aCenter) * radius)
            b.addFlatTriangle(left, center, apex, leftFaceRgb)
            b.addFlatTriangle(center, right, apex, rightFaceRgb)
        }
        return b.build()
    }

    fun buildBirdFlockMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        val dark = Rgb(0.14f, 0.16f, 0.20f)
        for (i in 0 until 7) {
            val rank = (i + 1) / 2
            val side =
                if (i == 0) {
                    0f
                } else if (i % 2 == 1) {
                    -1f
                } else {
                    1f
                }
            val c = Vec3(side * rank * 3.4f, rank * 0.5f, -rank * 3.2f)
            b.addFlatBox(c, Vec3(0.4f, 0.18f, 1.3f), dark)
            b.addFlatBox(c + Vec3(-1.2f, 0.2f, 0f), Vec3(2.0f, 0.08f, 0.4f), dark, yawRad = 0.24f)
            b.addFlatBox(c + Vec3(1.2f, 0.2f, 0f), Vec3(2.0f, 0.08f, 0.4f), dark, yawRad = -0.24f)
        }
        return b.build()
    }

    fun buildAirplaneMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        val body = Rgb(0.92f, 0.94f, 0.96f)
        b.addFlatBox(Vec3(0f, 0f, 0f), Vec3(0.6f, 0.6f, 6.0f), body)
        b.addFlatBox(Vec3(0f, 0f, -0.4f), Vec3(6.6f, 0.14f, 1.2f), body)
        b.addFlatBox(Vec3(0f, 0.55f, 2.5f), Vec3(0.16f, 1.0f, 0.85f), body)
        return b.build()
    }

    private fun buildHeroBroadleaf(
        b: FlatLowPolyMeshBuilder,
        bark: Rgb,
        lightLeaf: Rgb,
        shadeLeaf: Rgb,
    ) {
        val midLeaf =
            Rgb(
                (lightLeaf.r + shadeLeaf.r) * 0.5f,
                (lightLeaf.g + shadeLeaf.g) * 0.5f,
                (lightLeaf.b + shadeLeaf.b) * 0.5f,
            )
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.48f, 0.26f, 3.8f, 6, bark)
        b.addFlatTaperedTrunk(Vec3(0f, 2.4f, 0f), 0.24f, 0.14f, 1.85f, 5, bark, leanX = -1.1f, leanZ = 0.45f)
        b.addFlatTaperedTrunk(Vec3(0f, 2.5f, 0f), 0.22f, 0.14f, 1.75f, 5, bark, leanX = 1.05f, leanZ = -0.35f)

        b.addFlatIcosahedron(Vec3(0f, 5.2f, 0f), 2.55f, 2.15f, 2.45f, lightLeaf, midLeaf, shadeLeaf, 11)
        b.addFlatIcosahedron(Vec3(-1.55f, 4.35f, 0.65f), 1.85f, 1.60f, 1.80f, lightLeaf, midLeaf, shadeLeaf, 23)
        b.addFlatIcosahedron(Vec3(1.50f, 4.45f, -0.55f), 1.75f, 1.55f, 1.70f, lightLeaf, midLeaf, shadeLeaf, 37)
        b.addFlatIcosahedron(Vec3(0.15f, 6.25f, 0.15f), 1.50f, 1.35f, 1.50f, lightLeaf, midLeaf, shadeLeaf, 49)
    }

    private fun buildHeroPine(
        b: FlatLowPolyMeshBuilder,
        tiers: Int,
        scale: Float,
    ) {
        val bark = Rgb(0.38f, 0.23f, 0.13f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.38f * scale, 0.14f * scale, 5.2f * scale, 6, bark)
        val lightPine = Rgb(0.34f, 0.62f, 0.22f)
        val shadePine = Rgb(0.18f, 0.40f, 0.16f)
        for (i in 0 until tiers) {
            val baseY = (1.65f + i * 1.45f) * scale
            val rad = (2.85f - i * 0.42f).coerceAtLeast(0.85f) * scale
            val h = (2.70f - i * 0.15f) * scale
            b.addFlatPyramidCone(Vec3(0f, baseY, 0f), rad, h, 6, lightPine, shadePine, i * 0.42f)
        }
    }

    private fun buildFlatShrub(
        b: FlatLowPolyMeshBuilder,
        topRgb: Rgb,
        botRgb: Rgb,
    ) {
        val midRgb = Rgb((topRgb.r + botRgb.r) * 0.5f, (topRgb.g + botRgb.g) * 0.5f, (topRgb.b + botRgb.b) * 0.5f)
        b.addFlatIcosahedron(Vec3(0f, 0.68f, 0f), 1.15f, 0.85f, 1.10f, topRgb, midRgb, botRgb, 5)
        b.addFlatIcosahedron(Vec3(0.75f, 0.50f, 0.40f), 0.82f, 0.65f, 0.80f, topRgb, midRgb, botRgb, 19)
    }

    private fun buildFlatBoulderCluster(
        b: FlatLowPolyMeshBuilder,
        topRgb: Rgb,
        sideRgb: Rgb,
        seed: Int,
    ) {
        b.addFlatRockPolyhedron(Vec3(0f, 0f, 0f), 1.45f, 0.92f, 1.30f, topRgb, sideRgb, seed * 13)
        b.addFlatRockPolyhedron(Vec3(1.1f, -0.08f, 0.45f), 0.85f, 0.58f, 0.80f, topRgb, sideRgb, seed * 29)
    }

    private fun buildWoodenArchFrame(
        b: FlatLowPolyMeshBuilder,
        bunting: Boolean,
        urban: Boolean,
    ) {
        val wood = if (urban) Rgb(0.28f, 0.32f, 0.38f) else Rgb(0.42f, 0.25f, 0.14f)
        val woodDark = if (urban) Rgb(0.20f, 0.24f, 0.30f) else Rgb(0.32f, 0.19f, 0.10f)
        val spanHalf = 9.0f
        for (sx in listOf(-spanHalf, spanHalf)) {
            b.addFlatBox(Vec3(sx, 3.6f, 0f), Vec3(0.68f, 8.2f, 0.68f), wood)
            b.addFlatBox(Vec3(sx, 0.25f, 0f), Vec3(1.15f, 0.65f, 1.15f), woodDark)
            val braceDir = if (sx < 0f) 1f else -1f
            b.addFlatBox(
                center = Vec3(sx + braceDir * 1.15f, 5.75f, 0f),
                size = Vec3(2.8f, 0.40f, 0.40f),
                rgb = woodDark,
                tiltZRad = braceDir * 0.78f,
            )
        }
        b.addFlatBox(Vec3(0f, 6.75f, 0f), Vec3(spanHalf * 2f + 1.4f, 0.58f, 0.58f), wood)
        if (bunting) {
            val colors =
                listOf(
                    Rgb(0.88f, 0.26f, 0.22f),
                    Rgb(0.94f, 0.55f, 0.18f),
                    Rgb(0.95f, 0.80f, 0.26f),
                    Rgb(0.22f, 0.72f, 0.58f),
                    Rgb(0.24f, 0.48f, 0.86f),
                    Rgb(0.54f, 0.32f, 0.76f),
                    Rgb(0.92f, 0.34f, 0.44f),
                )
            for (k in colors.indices) {
                val fx = -5.4f + k * 1.8f
                b.addFlatTriangle(
                    Vec3(fx - 0.78f, 6.48f, 0.08f),
                    Vec3(fx + 0.78f, 6.48f, 0.08f),
                    Vec3(fx, 5.38f, 0.14f),
                    colors[k],
                )
                b.addFlatTriangle(
                    Vec3(fx + 0.78f, 6.48f, -0.08f),
                    Vec3(fx - 0.78f, 6.48f, -0.08f),
                    Vec3(fx, 5.38f, -0.14f),
                    colors[k],
                )
            }
        }
    }

    private fun buildFlatWaterLilies(b: FlatLowPolyMeshBuilder) {
        val pad = Rgb(0.28f, 0.62f, 0.22f)
        val flower = Rgb(0.98f, 0.90f, 0.94f)
        b.addFlatPyramidCone(Vec3(0f, 0.03f, 0f), 0.58f, 0.05f, 6, pad, pad)
        b.addFlatPyramidCone(Vec3(0.65f, 0.03f, 0.35f), 0.42f, 0.05f, 6, pad, pad)
        b.addFlatBox(Vec3(0f, 0.10f, 0f), Vec3(0.18f, 0.12f, 0.18f), flower)
    }

    private fun buildFlatDriftwood(b: FlatLowPolyMeshBuilder) {
        val wood = Rgb(0.42f, 0.30f, 0.20f)
        b.addFlatBox(Vec3(0f, 0.22f, 0f), Vec3(2.8f, 0.38f, 0.42f), wood, yawRad = 0.25f)
    }

    private fun buildFlatDock(b: FlatLowPolyMeshBuilder) {
        val wood = Rgb(0.45f, 0.29f, 0.17f)
        val plank = Rgb(0.56f, 0.37f, 0.22f)
        val lantern = Rgb(1.0f, 0.85f, 0.48f)
        for (px in listOf(-1.9f, 1.9f)) {
            for (pz in listOf(-0.9f, 0.9f)) {
                b.addFlatTaperedTrunk(Vec3(px, -1.2f, pz), 0.16f, 0.14f, 1.8f, 6, wood)
            }
        }
        b.addFlatBox(Vec3(0f, 0.42f, 0f), Vec3(4.8f, 0.24f, 2.2f), plank)
        b.addFlatTaperedTrunk(Vec3(2.1f, 0.50f, -0.9f), 0.08f, 0.06f, 1.5f, 5, wood)
        b.addFlatBox(Vec3(2.1f, 2.05f, -0.9f), Vec3(0.24f, 0.28f, 0.24f), lantern, ao = 2.6f)
    }

    private fun buildAlpineCabin(b: FlatLowPolyMeshBuilder) {
        val wall = Rgb(0.58f, 0.38f, 0.22f)
        val roof = Rgb(0.68f, 0.24f, 0.18f)
        val glow = Rgb(1.0f, 0.84f, 0.50f)
        b.addFlatBox(Vec3(0f, 1.6f, 0f), Vec3(4.8f, 3.2f, 4.0f), wall)
        b.addFlatPyramidCone(Vec3(0f, 3.2f, 0f), 3.65f, 2.2f, 4, roof, Rgb(0.52f, 0.18f, 0.14f), 0.785f)
        b.addFlatBox(Vec3(2.44f, 1.7f, 0f), Vec3(0.08f, 0.95f, 1.15f), glow, ao = 2.1f)
    }

    private fun buildCampTent(b: FlatLowPolyMeshBuilder) {
        b.addFlatPyramidCone(Vec3(0f, 0f, 0f), 1.8f, 2.1f, 4, Rgb(0.92f, 0.52f, 0.18f), Rgb(0.76f, 0.36f, 0.12f))
    }

    private fun buildFlatSailboat(b: FlatLowPolyMeshBuilder) {
        val hull = Rgb(0.86f, 0.88f, 0.92f)
        val mast = Rgb(0.44f, 0.28f, 0.16f)
        val sail = Rgb(0.98f, 0.95f, 0.88f)
        b.addFlatBox(Vec3(0f, 0.25f, 0f), Vec3(1.5f, 0.55f, 4.2f), hull)
        b.addFlatTaperedTrunk(Vec3(0f, 0.5f, 0f), 0.08f, 0.06f, 4.4f, 5, mast)
        b.addFlatTriangle(Vec3(0f, 1.2f, -1.3f), Vec3(0f, 1.2f, 0.2f), Vec3(0f, 4.8f, 0.2f), sail)
    }

    private fun buildFlatRowboat(b: FlatLowPolyMeshBuilder) {
        b.addFlatBox(Vec3(0f, 0.16f, 0f), Vec3(1.0f, 0.36f, 2.8f), Rgb(0.52f, 0.32f, 0.18f))
    }

    private fun buildFlatCactus(b: FlatLowPolyMeshBuilder) {
        val g = Rgb(0.28f, 0.58f, 0.24f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.34f, 0.28f, 3.6f, 6, g)
        b.addFlatBox(Vec3(-0.68f, 1.85f, 0f), Vec3(1.1f, 0.42f, 0.42f), g)
        b.addFlatTaperedTrunk(Vec3(-1.05f, 1.85f, 0f), 0.24f, 0.20f, 1.35f, 5, g)
        b.addFlatBox(Vec3(0.64f, 2.25f, 0f), Vec3(1.0f, 0.40f, 0.40f), g)
        b.addFlatTaperedTrunk(Vec3(0.98f, 2.25f, 0f), 0.22f, 0.18f, 1.15f, 5, g)
    }

    private fun buildFlatBuilding(
        b: FlatLowPolyMeshBuilder,
        tall: Boolean,
        warmAccent: Boolean,
    ) {
        val h = if (tall) 28f else 15f
        val w = if (tall) 10.5f else 11.5f
        val wall = if (warmAccent) Rgb(0.32f, 0.36f, 0.44f) else Rgb(0.26f, 0.30f, 0.38f)
        val trim = Rgb(0.46f, 0.50f, 0.58f)
        val win = if (warmAccent) Rgb(1.0f, 0.84f, 0.52f) else Rgb(0.44f, 0.90f, 1.0f)
        b.addFlatBox(Vec3(0f, h * 0.5f, 0f), Vec3(w, h, w), wall)
        b.addFlatBox(Vec3(0f, h + 0.6f, 0f), Vec3(w * 0.84f, 1.2f, w * 0.84f), trim)
        val rows = if (tall) 6 else 3
        val face = w * 0.5f + 0.08f
        for (r in 1..rows) {
            val wy = 2.4f + r * ((h - 3.2f) / rows)
            for (c in -1..1) {
                if ((r + c) % 2 == 0) {
                    val wc = c * (w * 0.26f)
                    b.addFlatBox(Vec3(face, wy, wc), Vec3(0.08f, 1.05f, 1.5f), win, ao = 2.2f)
                    b.addFlatBox(Vec3(-face, wy, wc), Vec3(0.08f, 1.05f, 1.5f), win, ao = 2.2f)
                    b.addFlatBox(Vec3(wc, wy, face), Vec3(1.5f, 1.05f, 0.08f), win, ao = 2.2f)
                    b.addFlatBox(Vec3(wc, wy, -face), Vec3(1.5f, 1.05f, 0.08f), win, ao = 2.2f)
                }
            }
        }
    }

    private fun buildFlatRailing(b: FlatLowPolyMeshBuilder) {
        val metal = Rgb(0.34f, 0.38f, 0.44f)
        b.addFlatBox(Vec3(0f, 0.14f, 0f), Vec3(0.30f, 0.28f, 8.0f), metal)
        b.addFlatBox(Vec3(0f, 0.98f, 0f), Vec3(0.10f, 0.08f, 8.0f), metal)
        for (pz in listOf(-3.8f, 0f, 3.8f)) {
            b.addFlatBox(Vec3(0f, 0.56f, pz), Vec3(0.08f, 0.86f, 0.08f), metal)
        }
    }

    private fun buildFlatLamp(b: FlatLowPolyMeshBuilder) {
        val pole = Rgb(0.24f, 0.28f, 0.34f)
        b.addFlatTaperedTrunk(Vec3(0f, 0f, 0f), 0.14f, 0.08f, 4.8f, 6, pole)
        b.addFlatBox(Vec3(0.45f, 4.75f, 0f), Vec3(1.0f, 0.10f, 0.10f), pole)
        b.addFlatBox(Vec3(0.88f, 4.52f, 0f), Vec3(0.28f, 0.32f, 0.28f), Rgb(1.0f, 0.84f, 0.48f), ao = 3.0f)
    }

    private fun buildFlatBuoy(
        b: FlatLowPolyMeshBuilder,
        bandRgb: Rgb,
    ) {
        b.addFlatTaperedTrunk(Vec3(0f, -0.25f, 0f), 0.34f, 0.30f, 0.55f, 6, Rgb(0.18f, 0.20f, 0.24f))
        b.addFlatTaperedTrunk(Vec3(0f, 0.28f, 0f), 0.30f, 0.22f, 0.45f, 6, bandRgb, ao = 2.2f)
    }
}
