@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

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
    REEDS_CATTAIL("reeds_cattail.glb", baseRoughness = 0.72f),
    MEADOW_GRASS_TUFT("meadow_grass_tuft.glb", baseRoughness = 0.76f),
    RIVER_FERN("river_fern.glb", baseRoughness = 0.72f),
    WATER_LILIES("water_lilies.glb", baseRoughness = 0.45f),
    MOSSY_DRIFTWOOD("mossy_driftwood.glb", baseRoughness = 0.88f),
    BOULDER_SMOOTH("boulder_smooth.glb", baseRoughness = 0.58f),
    BOULDER_CRAG("boulder_crag.glb", baseRoughness = 0.86f),
    WOODEN_DOCK("wooden_dock.glb", baseRoughness = 0.82f),
    URBAN_BUILDING("urban_building_a.glb", baseMetallic = 0.25f, baseRoughness = 0.48f),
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
 * Generates compact 3D geometric placeholder meshes (zero 2D billboards) for Filament
 * Hardware Instancing whenever external `.glb` assets are not bundled yet.
 */
object ProceduralPlaceholderMeshes {
    fun buildArchetypeMesh(archetype: PropArchetype): IndexedMeshData {
        val b = MeshDataBuilder()
        if (!tryBuildTreeMesh(b, archetype)) {
            buildShoreOrStructureMesh(b, archetype)
        }
        return b.build()
    }

    private fun tryBuildTreeMesh(
        b: MeshDataBuilder,
        archetype: PropArchetype,
    ): Boolean =
        when (archetype) {
            PropArchetype.PINE_SPRUCE -> buildPineMesh(b, tiered = true, heightScale = 1.0f).let { true }
            PropArchetype.PINE_SCOTS -> buildPineMesh(b, tiered = false, heightScale = 0.92f).let { true }
            PropArchetype.OAK_BROADLEAF ->
                buildBroadleafMesh(b, Rgb(0.18f, 0.30f, 0.14f), Rgb(0.16f, 0.42f, 0.18f)).let { true }
            PropArchetype.SILVER_BIRCH ->
                buildBroadleafMesh(b, Rgb(0.76f, 0.75f, 0.72f), Rgb(0.46f, 0.58f, 0.20f)).let { true }
            PropArchetype.WEEPING_WILLOW -> buildWillowMesh(b).let { true }
            PropArchetype.SHRUB_JUNIPER -> buildShrubMesh(b).let { true }
            else -> false
        }

    private fun buildShoreOrStructureMesh(
        b: MeshDataBuilder,
        archetype: PropArchetype,
    ) {
        when (archetype) {
            PropArchetype.REEDS_CATTAIL -> buildReedsMesh(b)
            PropArchetype.MEADOW_GRASS_TUFT -> buildGrassTuftMesh(b)
            PropArchetype.RIVER_FERN -> buildFernMesh(b)
            PropArchetype.WATER_LILIES -> buildWaterLiliesMesh(b)
            PropArchetype.MOSSY_DRIFTWOOD -> buildDriftwoodMesh(b)
            PropArchetype.BOULDER_SMOOTH -> buildBoulderMesh(b, angular = false)
            PropArchetype.BOULDER_CRAG -> buildBoulderMesh(b, angular = true)
            PropArchetype.WOODEN_DOCK -> buildDockMesh(b)
            PropArchetype.URBAN_BUILDING -> buildBuildingMesh(b)
            else -> Unit
        }
    }

    fun buildCloudClusterMesh(): IndexedMeshData {
        val b = MeshDataBuilder()
        val top = Rgb(0.98f, 0.98f, 1.0f)
        val bottom = Rgb(0.80f, 0.85f, 0.93f)
        b.addSmoothSphere(SphereSpec(Vec3(0f, 0f, 0f), 8.2f, 4.4f, 6.2f, 5, 9), top, bottom)
        b.addSmoothSphere(SphereSpec(Vec3(-6.4f, -0.6f, 1.2f), 5.6f, 3.3f, 4.8f, 5, 8), top, bottom)
        b.addSmoothSphere(SphereSpec(Vec3(6.8f, -0.5f, -1.0f), 5.8f, 3.5f, 4.6f, 5, 8), top, bottom)
        b.addSmoothSphere(SphereSpec(Vec3(1.2f, 1.8f, 1.6f), 4.6f, 3.2f, 4.2f, 4, 8), top, bottom)
        return b.build()
    }

    fun buildBirdFlockMesh(): IndexedMeshData {
        val b = MeshDataBuilder()
        val dark = Rgb(0.10f, 0.12f, 0.15f)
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
            val c = Vec3(side * rank * 2.1f, rank * 0.3f, -rank * 2.2f)
            b.addBox(c, Vec3(0.24f, 0.12f, 0.85f), dark)
            b.addBox(c + Vec3(-0.7f, 0.10f, -0.08f), Vec3(1.1f, 0.05f, 0.28f), dark)
            b.addBox(c + Vec3(0.7f, 0.10f, -0.08f), Vec3(1.1f, 0.05f, 0.28f), dark)
        }
        return b.build()
    }

    fun buildAirplaneMesh(): IndexedMeshData {
        val b = MeshDataBuilder()
        val body = Rgb(0.86f, 0.88f, 0.92f)
        b.addBox(Vec3(0f, 0f, 0f), Vec3(0.6f, 0.6f, 6.2f), body)
        b.addBox(Vec3(0f, 0f, -0.4f), Vec3(6.8f, 0.14f, 1.3f), body)
        b.addBox(Vec3(0f, 0.55f, 2.6f), Vec3(0.16f, 1.1f, 0.9f), body)
        return b.build()
    }

    private fun buildPineMesh(
        b: MeshDataBuilder,
        tiered: Boolean,
        heightScale: Float,
    ) {
        val bark = Rgb(0.26f, 0.17f, 0.10f)
        b.addCylinder(CylinderSpec(Vec3(0f, 0f, 0f), 0.32f, 0.12f, 5.4f * heightScale, 8), bark)
        val layers = if (tiered) 5 else 4
        for (i in 0 until layers) {
            val frac = i.toFloat() / (layers - 1).coerceAtLeast(1)
            val baseY = (1.9f + i * 1.32f) * heightScale
            val r = (2.5f - i * 0.40f).coerceAtLeast(0.75f)
            val leaf =
                if (tiered) {
                    Rgb(0.07f + frac * 0.05f, 0.22f + frac * 0.12f, 0.11f + frac * 0.04f)
                } else {
                    Rgb(0.12f + frac * 0.06f, 0.26f + frac * 0.11f, 0.13f + frac * 0.04f)
                }
            b.addCylinder(CylinderSpec(Vec3(0f, baseY, 0f), r, 0.04f, 2.25f, 8), leaf)
        }
    }

    private fun buildBroadleafMesh(
        b: MeshDataBuilder,
        bark: Rgb,
        foliage: Rgb,
    ) {
        val shade = Rgb(foliage.r * 0.58f, foliage.g * 0.60f, foliage.b * 0.58f)
        b.addCylinder(CylinderSpec(Vec3(0f, 0f, 0f), 0.30f, 0.16f, 3.8f, 8), bark)
        b.addSmoothSphere(SphereSpec(Vec3(0f, 4.7f, 0f), 2.35f, 1.95f, 2.25f, 5, 9), foliage, shade)
        b.addSmoothSphere(SphereSpec(Vec3(-1.25f, 4.0f, 0.85f), 1.45f, 1.25f, 1.45f, 5, 8), foliage, shade)
        b.addSmoothSphere(SphereSpec(Vec3(1.25f, 4.1f, -0.75f), 1.45f, 1.30f, 1.40f, 5, 8), foliage, shade)
        b.addSmoothSphere(SphereSpec(Vec3(0.15f, 5.5f, 0.15f), 1.35f, 1.25f, 1.35f, 4, 8), foliage, shade)
    }

    private fun buildWillowMesh(b: MeshDataBuilder) {
        val bark = Rgb(0.24f, 0.19f, 0.13f)
        val crown = Rgb(0.28f, 0.48f, 0.20f)
        val shade = Rgb(0.14f, 0.28f, 0.12f)
        b.addCylinder(CylinderSpec(Vec3(0f, 0f, 0f), 0.36f, 0.20f, 3.5f, 8), bark)
        b.addSmoothSphere(SphereSpec(Vec3(0f, 4.3f, 0.2f), 2.85f, 1.95f, 2.75f, 5, 10), crown, shade)
        b.addSmoothSphere(SphereSpec(Vec3(0.4f, 3.7f, 1.2f), 1.75f, 1.45f, 1.65f, 4, 8), crown, shade)
        for (i in 0 until 7) {
            val a = (i.toFloat() / 7f) * 2f * PI.toFloat()
            b.addCylinder(
                CylinderSpec(Vec3(cos(a) * 1.85f, 1.25f, sin(a) * 1.85f), 0.16f, 0.28f, 2.65f, 5),
                shade,
            )
        }
    }

    private fun buildShrubMesh(b: MeshDataBuilder) {
        val top = Rgb(0.24f, 0.36f, 0.18f)
        val bottom = Rgb(0.12f, 0.20f, 0.10f)
        b.addSmoothSphere(SphereSpec(Vec3(0f, 0.58f, 0f), 1.22f, 0.86f, 1.18f, 4, 8), top, bottom)
        b.addSmoothSphere(SphereSpec(Vec3(0.68f, 0.45f, 0.38f), 0.88f, 0.66f, 0.88f, 4, 8), top, bottom)
        b.addSmoothSphere(SphereSpec(Vec3(-0.55f, 0.40f, -0.35f), 0.78f, 0.58f, 0.78f, 4, 7), top, bottom)
    }

    private fun buildReedsMesh(b: MeshDataBuilder) {
        val stalk = Rgb(0.24f, 0.42f, 0.18f)
        val head = Rgb(0.32f, 0.18f, 0.10f)
        for (i in 0 until 5) {
            val a = i * 1.25f
            val x = cos(a) * 0.26f
            val z = sin(a) * 0.26f
            val h = 1.45f + (i % 3) * 0.32f
            b.addBox(Vec3(x, h * 0.5f, z), Vec3(0.06f, h, 0.06f), stalk)
            if (i % 2 == 0) b.addBox(Vec3(x, h - 0.18f, z), Vec3(0.11f, 0.26f, 0.11f), head)
        }
    }

    private fun buildGrassTuftMesh(b: MeshDataBuilder) {
        val green = Rgb(0.28f, 0.48f, 0.18f)
        for (i in 0 until 4) {
            val a = (i.toFloat() / 4f) * PI.toFloat()
            b.addBox(Vec3(cos(a) * 0.14f, 0.42f, sin(a) * 0.14f), Vec3(0.08f, 0.85f, 0.08f), green)
        }
    }

    private fun buildFernMesh(b: MeshDataBuilder) {
        val frond = Rgb(0.14f, 0.40f, 0.16f)
        for (i in 0 until 5) {
            val a = (i.toFloat() / 5f) * 2f * PI.toFloat()
            b.addBox(Vec3(cos(a) * 0.55f, 0.26f, sin(a) * 0.55f), Vec3(0.28f, 0.08f, 0.92f), frond, a)
        }
    }

    private fun buildWaterLiliesMesh(b: MeshDataBuilder) {
        val pad = Rgb(0.14f, 0.44f, 0.20f)
        val flower = Rgb(0.96f, 0.88f, 0.92f)
        b.addCylinder(CylinderSpec(Vec3(0f, 0.02f, 0f), 0.52f, 0.52f, 0.04f, 7), pad)
        b.addCylinder(CylinderSpec(Vec3(0.68f, 0.02f, 0.32f), 0.38f, 0.38f, 0.04f, 6), pad)
        b.addBox(Vec3(0f, 0.09f, 0f), Vec3(0.16f, 0.10f, 0.16f), flower)
    }

    private fun buildDriftwoodMesh(b: MeshDataBuilder) {
        val wood = Rgb(0.32f, 0.25f, 0.18f)
        val moss = Rgb(0.18f, 0.36f, 0.16f)
        b.addCylinder(CylinderSpec(Vec3(-0.2f, 0.18f, 0f), 0.28f, 0.22f, 2.8f, 6, rotateZ90 = true), wood)
        b.addBox(Vec3(0f, 0.36f, 0f), Vec3(1.1f, 0.12f, 0.36f), moss)
    }

    private fun buildBoulderMesh(
        b: MeshDataBuilder,
        angular: Boolean,
    ) {
        val top = if (angular) Rgb(0.48f, 0.44f, 0.40f) else Rgb(0.52f, 0.54f, 0.56f)
        val bottom = if (angular) Rgb(0.28f, 0.25f, 0.23f) else Rgb(0.32f, 0.34f, 0.36f)
        val h = if (angular) 1.35f else 0.92f
        val r = if (angular) 1.35f else 1.55f
        val sectors = if (angular) 6 else 9
        b.addSmoothSphere(SphereSpec(Vec3(0f, h * 0.32f, 0f), r, h, r * 0.9f, 4, sectors), top, bottom)
    }

    private fun buildDockMesh(b: MeshDataBuilder) {
        val pile = Rgb(0.22f, 0.15f, 0.10f)
        val plank = Rgb(0.38f, 0.26f, 0.16f)
        val lantern = Rgb(1.0f, 0.84f, 0.50f)
        for (px in listOf(-2.2f, 0.0f, 2.2f)) {
            for (pz in listOf(-1.15f, 1.15f)) {
                b.addCylinder(CylinderSpec(Vec3(px, -1.6f, pz), 0.14f, 0.14f, 2.02f, 6), pile)
            }
        }
        b.addBox(Vec3(0f, 0.42f, 0f), Vec3(6.0f, 0.24f, 2.7f), plank)
        for (plankIdx in -3..3) {
            val px = plankIdx * 0.84f
            b.addBox(Vec3(px, 0.58f, 0f), Vec3(0.72f, 0.08f, 2.82f), plank)
        }
        b.addCylinder(CylinderSpec(Vec3(2.6f, 0.54f, 1.1f), 0.11f, 0.09f, 0.48f, 6), pile)
        b.addCylinder(CylinderSpec(Vec3(-2.6f, 0.54f, -1.1f), 0.11f, 0.09f, 0.48f, 6), pile)
        b.addCylinder(CylinderSpec(Vec3(2.65f, 0.54f, -1.15f), 0.07f, 0.06f, 1.55f, 6), pile)
        b.addBox(Vec3(2.65f, 2.15f, -1.15f), Vec3(0.24f, 0.30f, 0.24f), lantern)
    }

    private fun buildBuildingMesh(b: MeshDataBuilder) {
        val facade = Rgb(0.28f, 0.31f, 0.36f)
        val roof = Rgb(0.18f, 0.20f, 0.24f)
        b.addBox(Vec3(0f, 11f, 0f), Vec3(14f, 22f, 14f), facade)
        b.addBox(Vec3(0f, 22.6f, 0f), Vec3(12f, 1.2f, 12f), roof)
    }

    private class MeshDataBuilder {
        private val pos = ArrayList<Float>(512)
        private val tan = ArrayList<Float>(512)
        private val col = ArrayList<Float>(512)
        private val uv = ArrayList<Float>(256)
        private val idx = ArrayList<Int>(512)

        fun addQuad(
            p0: Vec3,
            p1: Vec3,
            p2: Vec3,
            p3: Vec3,
            rgb: Rgb,
            ao: Float = 1f,
        ) {
            val base = pos.size / 3
            val n = (p1 - p0).cross(p2 - p0).normalized()
            val q = normalToTangentQuaternion(n)
            val corners = listOf(p0, p1, p2, p3)
            val coords = listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)
            for (i in 0 until 4) {
                val p = corners[i]
                pos.add(p.x)
                pos.add(p.y)
                pos.add(p.z)
                tan.add(q[0])
                tan.add(q[1])
                tan.add(q[2])
                tan.add(q[3])
                col.add(rgb.r)
                col.add(rgb.g)
                col.add(rgb.b)
                col.add(ao)
                uv.add(coords[i].first)
                uv.add(coords[i].second)
            }
            idx.add(base)
            idx.add(base + 1)
            idx.add(base + 2)
            idx.add(base)
            idx.add(base + 2)
            idx.add(base + 3)
        }

        fun addBox(
            center: Vec3,
            size: Vec3,
            rgb: Rgb,
            yawRad: Float = 0f,
        ) {
            val hx = size.x * 0.5f
            val hy = size.y * 0.5f
            val hz = size.z * 0.5f

            fun p(
                x: Float,
                y: Float,
                z: Float,
            ): Vec3 = Vec3(x, y, z).rotatedY(yawRad) + center
            val b00 = p(-hx, -hy, hz)
            val b10 = p(hx, -hy, hz)
            val b11 = p(hx, -hy, -hz)
            val b01 = p(-hx, -hy, -hz)
            val t00 = p(-hx, hy, hz)
            val t10 = p(hx, hy, hz)
            val t11 = p(hx, hy, -hz)
            val t01 = p(-hx, hy, -hz)
            addQuad(b00, b10, t10, t00, rgb)
            addQuad(b10, b11, t11, t10, rgb)
            addQuad(b11, b01, t01, t11, rgb)
            addQuad(b01, b00, t00, t01, rgb)
            addQuad(t00, t10, t11, t01, rgb)
        }

        fun addTriangle(
            p0: Vec3,
            p1: Vec3,
            p2: Vec3,
            rgb: Rgb,
            ao: Float = 1f,
        ) {
            val base = pos.size / 3
            val n = (p1 - p0).cross(p2 - p0).normalized()
            val q = normalToTangentQuaternion(n)
            for (p in listOf(p0, p1, p2)) {
                pos.add(p.x)
                pos.add(p.y)
                pos.add(p.z)
                tan.add(q[0])
                tan.add(q[1])
                tan.add(q[2])
                tan.add(q[3])
                col.add(rgb.r)
                col.add(rgb.g)
                col.add(rgb.b)
                col.add(ao)
                uv.add(0.5f)
                uv.add(0.5f)
            }
            idx.add(base)
            idx.add(base + 1)
            idx.add(base + 2)
        }

        fun addSmoothSphere(
            spec: SphereSpec,
            topRgb: Rgb,
            bottomRgb: Rgb,
        ) {
            val rings = spec.rings.coerceAtLeast(3)
            val sectors = spec.sectors.coerceAtLeast(5)
            val c = spec.center

            fun spherePt(
                phi: Float,
                theta: Float,
            ): Vec3 =
                Vec3(
                    sin(phi) * cos(theta) * spec.radiusX + c.x,
                    cos(phi) * spec.radiusY + c.y,
                    sin(phi) * sin(theta) * spec.radiusZ + c.z,
                )

            fun ringRgb(phi: Float): Rgb {
                val t = (cos(phi) + 1f) * 0.5f
                return Rgb(
                    bottomRgb.r + (topRgb.r - bottomRgb.r) * t,
                    bottomRgb.g + (topRgb.g - bottomRgb.g) * t,
                    bottomRgb.b + (topRgb.b - bottomRgb.b) * t,
                )
            }

            val north = c + Vec3(0f, spec.radiusY, 0f)
            val south = c + Vec3(0f, -spec.radiusY, 0f)
            for (r in 0 until rings) {
                val phi0 = (r.toFloat() / rings) * PI.toFloat()
                val phi1 = ((r + 1).toFloat() / rings) * PI.toFloat()
                val rgb = ringRgb((phi0 + phi1) * 0.5f)
                for (s in 0 until sectors) {
                    val t0 = (s.toFloat() / sectors) * 2f * PI.toFloat()
                    val t1 = ((s + 1).toFloat() / sectors) * 2f * PI.toFloat()
                    when (r) {
                        0 -> addTriangle(north, spherePt(phi1, t1), spherePt(phi1, t0), topRgb)
                        rings - 1 -> addTriangle(south, spherePt(phi0, t0), spherePt(phi0, t1), bottomRgb)
                        else ->
                            addQuad(
                                spherePt(phi0, t0),
                                spherePt(phi0, t1),
                                spherePt(phi1, t1),
                                spherePt(phi1, t0),
                                rgb,
                            )
                    }
                }
            }
        }

        fun addCylinder(
            spec: CylinderSpec,
            rgb: Rgb,
        ) {
            fun pt(
                r: Float,
                a: Float,
                y: Float,
            ): Vec3 =
                if (spec.rotateZ90) {
                    Vec3(y, cos(a) * r, sin(a) * r) + spec.base
                } else {
                    Vec3(cos(a) * r, y, sin(a) * r) + spec.base
                }
            val topCenter =
                if (spec.rotateZ90) {
                    spec.base + Vec3(spec.height, 0f, 0f)
                } else {
                    spec.base + Vec3(0f, spec.height, 0f)
                }
            for (i in 0 until spec.sides) {
                val a0 = (i.toFloat() / spec.sides) * 2f * PI.toFloat()
                val a1 = ((i + 1).toFloat() / spec.sides) * 2f * PI.toFloat()
                addQuad(
                    pt(spec.rBot, a1, 0f),
                    pt(spec.rBot, a0, 0f),
                    pt(spec.rTop, a0, spec.height),
                    pt(spec.rTop, a1, spec.height),
                    rgb,
                )
                if (spec.rTop > 0.05f) {
                    addTriangle(topCenter, pt(spec.rTop, a1, spec.height), pt(spec.rTop, a0, spec.height), rgb)
                }
            }
        }

        fun build(): IndexedMeshData =
            IndexedMeshData(
                positions = pos.toFloatArray(),
                tangents = tan.toFloatArray(),
                colors = col.toFloatArray(),
                uvs = uv.toFloatArray(),
                indices = idx.toIntArray(),
            )
    }

    private data class CylinderSpec(
        val base: Vec3,
        val rBot: Float,
        val rTop: Float,
        val height: Float,
        val sides: Int,
        val rotateZ90: Boolean = false,
    )

    private data class SphereSpec(
        val center: Vec3,
        val radiusX: Float,
        val radiusY: Float,
        val radiusZ: Float,
        val rings: Int = 5,
        val sectors: Int = 9,
    )
}
