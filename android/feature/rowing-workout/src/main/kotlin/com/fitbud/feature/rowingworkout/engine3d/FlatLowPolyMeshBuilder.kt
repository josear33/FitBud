@file:Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")

package com.fitbud.feature.rowingworkout.engine3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 100% flat-shaded mesh builder. Every triangle emits unshared vertices carrying
 * the exact geometric face normal `(v1 - v0) x (v2 - v0)` so every tree icosahedron, pine pyramid,
 * shoreline boulder, mountain peak, and wooden arch renders with crisp modern low-poly facets.
 */
class FlatLowPolyMeshBuilder {
    private val pos = ArrayList<Float>(768)
    private val tan = ArrayList<Float>(1024)
    private val col = ArrayList<Float>(1024)
    private val uv = ArrayList<Float>(512)
    private val idx = ArrayList<Int>(512)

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
                val jitter = 0.90f + hash2DSeeded(idxV, jitterSeed, 17) * 0.22f
                Vec3(n.x * rx * jitter, n.y * ry * jitter, n.z * rz * jitter) + center
            }
        for (tri in ICOSA_FACES) {
            val v0 = verts[tri[0]]
            val v1 = verts[tri[1]]
            val v2 = verts[tri[2]]
            val faceNormal = (v1 - v0).cross(v2 - v0).normalized()
            val ny = faceNormal.y
            val faceRgb =
                when {
                    ny > 0.30f -> topRgb
                    ny > -0.25f -> midRgb
                    else -> botRgb
                }
            addFlatTriangle(v0, v1, v2, faceRgb, ao = if (ny < -0.25f) 0.72f else 1f)
        }
    }

    fun addFlatPyramidCone(
        baseCenter: Vec3,
        radius: Float,
        height: Float,
        sides: Int = 6,
        topRgb: Rgb,
        shadeRgb: Rgb,
        yawOffset: Float = 0f,
    ) {
        val apex = Vec3(baseCenter.x, baseCenter.y + height, baseCenter.z)
        val step = (2.0 * PI / sides).toFloat()
        for (i in 0 until sides) {
            val a0 = yawOffset + i * step
            val a1 = yawOffset + ((i + 1) % sides) * step
            val p0 = Vec3(baseCenter.x + cos(a0) * radius, baseCenter.y, baseCenter.z + sin(a0) * radius)
            val p1 = Vec3(baseCenter.x + cos(a1) * radius, baseCenter.y, baseCenter.z + sin(a1) * radius)
            val colSide = if (i % 2 == 0) topRgb else shadeRgb
            addFlatTriangle(p0, apex, p1, colSide, ao = 1f)
            addFlatTriangle(baseCenter, p0, p1, shadeRgb, ao = 0.65f)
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
        ao: Float = 0.85f,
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

    fun addFlatRockPolyhedron(
        center: Vec3,
        rx: Float,
        ry: Float,
        rz: Float,
        topRgb: Rgb,
        sideRgb: Rgb,
        seed: Int = 0,
    ) {
        val botRgb = Rgb(sideRgb.r * 0.72f, sideRgb.g * 0.74f, sideRgb.b * 0.76f)
        addFlatIcosahedron(
            center = center + Vec3(0f, ry * 0.34f, 0f),
            rx = rx,
            ry = ry,
            rz = rz,
            topRgb = topRgb,
            midRgb = sideRgb,
            botRgb = botRgb,
            jitterSeed = seed,
        )
    }

    fun addFlatGrassCluster(
        center: Vec3,
        bladeCount: Int = 7,
        height: Float = 0.95f,
        rgb: Rgb,
    ) {
        for (i in 0 until bladeCount) {
            val a = (i.toFloat() / bladeCount) * (2f * PI.toFloat())
            val lean = 0.28f + (i % 3) * 0.14f
            val h = height * (0.78f + (i % 3) * 0.18f)
            val perpX = -sin(a) * 0.14f
            val perpZ = cos(a) * 0.14f
            val p0 = Vec3(center.x + perpX, center.y, center.z + perpZ)
            val p1 = Vec3(center.x - perpX, center.y, center.z - perpZ)
            val tip = Vec3(center.x + cos(a) * lean, center.y + h, center.z + sin(a) * lean)
            addFlatTriangle(p0, tip, p1, rgb, ao = 0.95f)
            addFlatTriangle(p1, tip, p0, rgb, ao = 0.95f)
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
