@file:Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")

package com.fitbud.feature.rowingworkout.engine3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 100% flat-shaded mesh builder. Every triangle emits unshared vertices carrying
 * the exact geometric face normal `(v1 - v0) x (v2 - v0)` so every flared conifer tier, planar-cut
 * shoreline boulder, 3D cloud puff, mountain peak, and rustic KM arch renders with crisp facets.
 */
class FlatLowPolyMeshBuilder(
    initialTriangles: Int = 256,
) {
    private val pos = ArrayList<Float>(initialTriangles * 9)
    private val tan = ArrayList<Float>(initialTriangles * 12)
    private val col = ArrayList<Float>(initialTriangles * 12)
    private val uv = ArrayList<Float>(initialTriangles * 6)
    private val idx = ArrayList<Int>(initialTriangles * 3)

    fun addFlatTriangle(
        p0: Vec3,
        p1: Vec3,
        p2: Vec3,
        rgb: Rgb,
        ao: Float = 1f,
        uv0: Pair<Float, Float> = 0.5f to 0.5f,
        uv1: Pair<Float, Float> = 0.5f to 0.5f,
        uv2: Pair<Float, Float> = 0.5f to 0.5f,
    ) {
        val base = pos.size / 3
        val n = (p1 - p0).cross(p2 - p0).normalized()
        emitVertex(p0, n, rgb, ao, uv0.first, uv0.second)
        emitVertex(p1, n, rgb, ao, uv1.first, uv1.second)
        emitVertex(p2, n, rgb, ao, uv2.first, uv2.second)
        idx.add(base)
        idx.add(base + 1)
        idx.add(base + 2)
    }

    fun addFlatQuad(
        p0: Vec3,
        p1: Vec3,
        p2: Vec3,
        p3: Vec3,
        rgb: Rgb,
        ao: Float = 1f,
        u0: Float = 0f,
        v0: Float = 0f,
        u1: Float = 1f,
        v1: Float = 1f,
    ) {
        addFlatTriangle(p0, p1, p2, rgb, ao, u0 to v1, u1 to v1, u1 to v0)
        addFlatTriangle(p0, p2, p3, rgb, ao, u0 to v1, u1 to v0, u0 to v0)
    }

    fun addFlatBox(
        center: Vec3,
        size: Vec3,
        rgb: Rgb,
        yawRad: Float = 0f,
        tiltZRad: Float = 0f,
        ao: Float = 1f,
    ) {
        val hx = size.x * 0.5f
        val hy = size.y * 0.5f
        val hz = size.z * 0.5f
        val cz = cos(tiltZRad)
        val sz = sin(tiltZRad)

        fun xform(
            lx: Float,
            ly: Float,
            lz: Float,
        ): Vec3 {
            val tx = lx * cz - ly * sz
            val ty = lx * sz + ly * cz
            return Vec3(tx, ty, lz).rotatedY(yawRad) + center
        }

        val b00 = xform(-hx, -hy, hz)
        val b10 = xform(hx, -hy, hz)
        val b11 = xform(hx, -hy, -hz)
        val b01 = xform(-hx, -hy, -hz)
        val t00 = xform(-hx, hy, hz)
        val t10 = xform(hx, hy, hz)
        val t11 = xform(hx, hy, -hz)
        val t01 = xform(-hx, hy, -hz)

        addFlatQuad(b00, b10, t10, t00, rgb, ao)
        addFlatQuad(b10, b11, t11, t10, rgb, ao)
        addFlatQuad(b11, b01, t01, t11, rgb, ao)
        addFlatQuad(b01, b00, t00, t01, rgb, ao)
        addFlatQuad(t00, t10, t11, t01, rgb, ao)
        addFlatQuad(b01, b11, b10, b00, rgb, ao)
    }

    fun addFlatIcosahedron(
        center: Vec3,
        rx: Float,
        ry: Float,
        rz: Float,
        topRgb: Rgb,
        midRgb: Rgb,
        botRgb: Rgb,
        jitterSeed: Int = 0,
        emissiveBoost: Float = 0f,
    ) {
        val phi = ((1.0 + sqrt(5.0)) * 0.5).toFloat()
        val raw =
            listOf(
                Vec3(-1f, phi, 0f), Vec3(1f, phi, 0f), Vec3(-1f, -phi, 0f), Vec3(1f, -phi, 0f),
                Vec3(0f, -1f, phi), Vec3(0f, 1f, phi), Vec3(0f, -1f, -phi), Vec3(0f, 1f, -phi),
                Vec3(phi, 0f, -1f), Vec3(phi, 0f, 1f), Vec3(-phi, 0f, -1f), Vec3(-phi, 0f, 1f),
            )
        val verts =
            raw.mapIndexed { idxV, v ->
                val n = v.normalized()
                val jitter = 0.91f + hash2DSeeded(idxV, jitterSeed, 17) * 0.20f
                Vec3(n.x * rx * jitter, n.y * ry * jitter, n.z * rz * jitter) + center
            }
        for (tri in ICOSA_FACES) {
            val v0 = verts[tri[0]]
            val v1 = verts[tri[1]]
            val v2 = verts[tri[2]]
            val ny = (v1 - v0).cross(v2 - v0).normalized().y
            val faceRgb =
                when {
                    ny > 0.28f -> topRgb
                    ny > -0.24f -> midRgb
                    else -> botRgb
                }
            val faceAo =
                if (emissiveBoost > 0f) {
                    val tier =
                        when {
                            ny > 0.28f -> 1.0f
                            ny > -0.24f -> 0.68f
                            else -> 0.42f
                        }
                    1.0f + emissiveBoost * tier
                } else if (ny < -0.24f) {
                    0.72f
                } else {
                    1f
                }
            addFlatTriangle(v0, v1, v2, faceRgb, ao = faceAo)
        }
    }

    /**
     * Flared low-poly conifer skirt with uniform natural albedo per tier (zero artificial
     * even/odd zebra striping) and a tucked inward underside bevel so real directional sunlight
     * and self-occlusion shade the boughs like the Alpine reference image.
     */
    fun addFlatPyramidCone(
        baseCenter: Vec3,
        radius: Float,
        height: Float,
        sides: Int = 8,
        topRgb: Rgb,
        shadeRgb: Rgb,
        yawOffset: Float = 0f,
    ) {
        val apex = Vec3(baseCenter.x, baseCenter.y + height, baseCenter.z)
        val underCenter = Vec3(baseCenter.x, baseCenter.y + height * 0.14f, baseCenter.z)
        val step = (2.0 * PI / sides).toFloat()
        for (i in 0 until sides) {
            val a0 = yawOffset + i * step
            val a1 = yawOffset + ((i + 1) % sides) * step
            val r0 = radius * (0.96f + (i % 2) * 0.06f)
            val r1 = radius * (0.96f + ((i + 1) % 2) * 0.06f)
            val drop0 = if (i % 2 == 0) -0.05f * height else 0.02f * height
            val drop1 = if ((i + 1) % 2 == 0) -0.05f * height else 0.02f * height
            val p0 = Vec3(baseCenter.x + cos(a0) * r0, baseCenter.y + drop0, baseCenter.z + sin(a0) * r0)
            val p1 = Vec3(baseCenter.x + cos(a1) * r1, baseCenter.y + drop1, baseCenter.z + sin(a1) * r1)
            addFlatTriangle(p0, apex, p1, topRgb, ao = 0.96f)
            addFlatTriangle(underCenter, p0, p1, shadeRgb, ao = 0.56f)
        }
    }

    fun addFlatTaperedTrunk(
        baseCenter: Vec3,
        rBot: Float,
        rTop: Float,
        height: Float,
        sides: Int = 6,
        rgb: Rgb,
        leanX: Float = 0f,
        leanZ: Float = 0f,
        ao: Float = 0.86f,
    ) {
        val step = (2.0 * PI / sides).toFloat()
        val topCenter = Vec3(baseCenter.x + leanX, baseCenter.y + height, baseCenter.z + leanZ)
        for (i in 0 until sides) {
            val a0 = i * step
            val a1 = ((i + 1) % sides) * step
            val b0 = Vec3(baseCenter.x + cos(a0) * rBot, baseCenter.y, baseCenter.z + sin(a0) * rBot)
            val b1 = Vec3(baseCenter.x + cos(a1) * rBot, baseCenter.y, baseCenter.z + sin(a1) * rBot)
            val t0 = Vec3(topCenter.x + cos(a0) * rTop, topCenter.y, topCenter.z + sin(a0) * rTop)
            val t1 = Vec3(topCenter.x + cos(a1) * rTop, topCenter.y, topCenter.z + sin(a1) * rTop)
            addFlatTriangle(b0, t0, t1, rgb, ao)
            addFlatTriangle(b0, t1, b1, rgb, ao)
        }
    }

    /**
     * Sculpted flat-bottomed planar-cut boulder polyhedron (`100%` outward CCW triangle normals,
     * zero deep underwater protrusion below `center.y`). Produces broad limestone/sandstone planes.
     */
    fun addFlatRockPolyhedron(
        center: Vec3,
        rx: Float,
        ry: Float,
        rz: Float,
        topRgb: Rgb,
        sideRgb: Rgb,
        seed: Int = 0,
    ) {
        val sides = 7
        val step = (2.0 * PI / sides).toFloat()
        val shadeRgb = Rgb(sideRgb.r * 0.78f, sideRgb.g * 0.80f, sideRgb.b * 0.84f)
        val baseY = center.y
        val midY = center.y + ry * 0.56f
        val topY = center.y + ry * 0.94f
        val apex = Vec3(center.x + rx * 0.06f, center.y + ry * 1.04f, center.z - rz * 0.04f)
        val baseCenter = Vec3(center.x, baseY, center.z)

        val bRing =
            Array(sides) { i ->
                val a = i * step + hash2DSeeded(i, seed, 11) * 0.22f
                val j = 0.84f + hash2DSeeded(i, seed, 23) * 0.28f
                Vec3(center.x + cos(a) * rx * j, baseY, center.z + sin(a) * rz * j)
            }
        val mRing =
            Array(sides) { i ->
                val a = i * step + 0.08f + hash2DSeeded(i, seed, 37) * 0.20f
                val j = 0.86f + hash2DSeeded(i, seed, 43) * 0.26f
                val hy = midY + (hash2DSeeded(i, seed, 53) - 0.5f) * ry * 0.16f
                Vec3(center.x + cos(a) * rx * 0.94f * j, hy, center.z + sin(a) * rz * 0.94f * j)
            }
        val tRing =
            Array(sides) { i ->
                val a = i * step + 0.15f + hash2DSeeded(i, seed, 61) * 0.18f
                val j = 0.46f + hash2DSeeded(i, seed, 71) * 0.24f
                val hy = topY + (hash2DSeeded(i, seed, 79) - 0.5f) * ry * 0.10f
                Vec3(center.x + cos(a) * rx * j, hy, center.z + sin(a) * rz * j)
            }

        for (i in 0 until sides) {
            val n = (i + 1) % sides
            // Outward CCW lower wall (bRing -> mRing)
            addFlatTriangle(bRing[i], mRing[i], mRing[n], shadeRgb, ao = 0.82f)
            addFlatTriangle(bRing[i], mRing[n], bRing[n], shadeRgb, ao = 0.78f)
            // Outward CCW upper bevel (mRing -> tRing)
            addFlatTriangle(mRing[i], tRing[i], tRing[n], sideRgb, ao = 0.94f)
            addFlatTriangle(mRing[i], tRing[n], mRing[n], sideRgb, ao = 0.92f)
            // Outward CCW crown facet (tRing -> apex)
            addFlatTriangle(tRing[i], apex, tRing[n], topRgb, ao = 1.0f)
            // Downward CCW bottom cap
            addFlatTriangle(baseCenter, bRing[i], bRing[n], shadeRgb, ao = 0.55f)
        }
    }

    fun addFlatGrassCluster(
        center: Vec3,
        bladeCount: Int = 5,
        height: Float = 0.72f,
        rgb: Rgb,
    ) {
        for (i in 0 until bladeCount) {
            val a = (i.toFloat() / bladeCount) * (2f * PI.toFloat())
            val lean = 0.22f + (i % 3) * 0.11f
            val h = height * (0.76f + (i % 3) * 0.16f)
            val perpX = -sin(a) * 0.11f
            val perpZ = cos(a) * 0.11f
            val p0 = Vec3(center.x + perpX, center.y, center.z + perpZ)
            val p1 = Vec3(center.x - perpX, center.y, center.z - perpZ)
            val tip = Vec3(center.x + cos(a) * lean, center.y + h, center.z + sin(a) * lean)
            addFlatTriangle(p0, tip, p1, rgb, ao = 0.95f)
            addFlatTriangle(p1, tip, p0, rgb, ao = 0.95f)
        }
    }

    /**
     * Appends an existing [IndexedMeshData] transformed by translation, Y-rotation, non-uniform
     * scale, and optional color tinting so an entire `200 m` chunk's static props compile into a
     * single static GPU draw call (`Static Chunk Batching`).
     */
    fun appendTransformedMesh(
        source: IndexedMeshData,
        offset: Vec3,
        yawRad: Float,
        scale: Vec3,
        tint: Rgb = Rgb(1f, 1f, 1f),
    ) {
        val c = cos(yawRad)
        val s = sin(yawRad)
        val triCount = source.triangleCount
        for (t in 0 until triCount) {
            val i0 = source.indices[t * 3]
            val i1 = source.indices[t * 3 + 1]
            val i2 = source.indices[t * 3 + 2]
            val p0 = transformPoint(source.positions, i0, c, s, scale, offset)
            val p1 = transformPoint(source.positions, i1, c, s, scale, offset)
            val p2 = transformPoint(source.positions, i2, c, s, scale, offset)
            val n = (p1 - p0).cross(p2 - p0).normalized()
            val base = pos.size / 3
            emitCopiedVertex(p0, n, source, i0, tint)
            emitCopiedVertex(p1, n, source, i1, tint)
            emitCopiedVertex(p2, n, source, i2, tint)
            idx.add(base)
            idx.add(base + 1)
            idx.add(base + 2)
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

    private fun transformPoint(
        positions: FloatArray,
        vIdx: Int,
        cosYaw: Float,
        sinYaw: Float,
        scale: Vec3,
        offset: Vec3,
    ): Vec3 {
        val sx = positions[vIdx * 3] * scale.x
        val sy = positions[vIdx * 3 + 1] * scale.y
        val sz = positions[vIdx * 3 + 2] * scale.z
        val rx = sx * cosYaw - sz * sinYaw
        val rz = sx * sinYaw + sz * cosYaw
        return Vec3(rx + offset.x, sy + offset.y, rz + offset.z)
    }

    private fun emitCopiedVertex(
        p: Vec3,
        n: Vec3,
        src: IndexedMeshData,
        vIdx: Int,
        tint: Rgb,
    ) {
        val cOff = vIdx * 4
        val uOff = vIdx * 2
        val cr = (src.colors[cOff] * tint.r).coerceIn(0f, 1f)
        val cg = (src.colors[cOff + 1] * tint.g).coerceIn(0f, 1f)
        val cb = (src.colors[cOff + 2] * tint.b).coerceIn(0f, 1f)
        val ao = src.colors[cOff + 3]
        emitVertex(p, n, Rgb(cr, cg, cb), ao, src.uvs[uOff], src.uvs[uOff + 1])
    }

    private fun emitVertex(
        p: Vec3,
        n: Vec3,
        rgb: Rgb,
        ao: Float,
        u: Float,
        v: Float,
    ) {
        val q = normalToTangentQuaternion(n)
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
        uv.add(u)
        uv.add(v)
    }

    companion object {
        private val ICOSA_FACES =
            arrayOf(
                intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7),
                intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
                intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2),
                intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
                intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6),
                intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
                intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10),
                intArrayOf(8, 6, 7), intArrayOf(9, 8, 1),
            )
    }
}
