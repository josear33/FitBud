@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val NUM_CHUNKS = 5
const val CHUNK_LENGTH = 200f
const val CHUNK_WIDTH = 440f
const val WORLD_PERIOD_Z = NUM_CHUNKS * CHUNK_LENGTH
const val SEG_X = 144
const val SEG_Z = 72

private const val TWO_PI = (2.0 * PI).toFloat()

data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }

    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

    fun cross(other: Vec3): Vec3 =
        Vec3(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x,
        )

    fun scaled(scale: Float): Vec3 = Vec3(x * scale, y * scale, z * scale)

    fun rotatedY(angleRad: Float): Vec3 {
        val c = cos(angleRad)
        val s = sin(angleRad)
        return Vec3(x * c - z * s, y, x * s + z * c)
    }
}

data class Rgb(
    val r: Float,
    val g: Float,
    val b: Float,
)

data class FilamentBiomeConfig(
    val biome: Rowing3DBiome,
    val biomeId: Float,
    val zenithColor: Rgb,
    val horizonColor: Rgb,
    val fogColor: Rgb,
    val fogDistance: Float,
    val fogDensity: Float,
    val fogHeightFalloff: Float,
    val sunColor: Rgb,
    val sunGlowColor: Rgb,
    val sunIntensity: Float,
    val sunDirection: Vec3,
    val deepWaterColor: Rgb,
    val shallowWaterColor: Rgb,
    val foamColor: Rgb,
    val groundColor: Rgb,
    val grassColor: Rgb,
    val rockColor: Rgb,
    val urbanShimmer: Float,
    val cloudLightColor: Rgb,
    val cloudShadowColor: Rgb,
    val cloudCover: Float,
    val iblIntensity: Float,
)

fun filamentBiomeConfig(biome: Rowing3DBiome): FilamentBiomeConfig =
    when (biome) {
        Rowing3DBiome.ALPINE_LAKE -> alpineBiomeConfig()
        Rowing3DBiome.CANYON_RIVER -> canyonBiomeConfig()
        Rowing3DBiome.URBAN_WATERFRONT -> urbanBiomeConfig()
    }

private fun alpineBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.ALPINE_LAKE,
        biomeId = 0f,
        zenithColor = Rgb(0.400f, 0.640f, 0.860f),
        horizonColor = Rgb(0.950f, 0.920f, 0.860f),
        fogColor = Rgb(0.900f, 0.890f, 0.850f),
        fogDistance = 128f,
        fogDensity = 0.0018f,
        fogHeightFalloff = 0.014f,
        sunColor = Rgb(1.0f, 0.96f, 0.88f),
        sunGlowColor = Rgb(1.0f, 0.88f, 0.72f),
        sunIntensity = 115_000f,
        sunDirection = Vec3(-0.62f, -0.58f, 0.52f).normalized(),
        deepWaterColor = Rgb(0.100f, 0.440f, 0.550f),
        shallowWaterColor = Rgb(0.240f, 0.660f, 0.740f),
        foamColor = Rgb(0.95f, 0.98f, 1.0f),
        groundColor = Rgb(0.42f, 0.66f, 0.22f),
        grassColor = Rgb(0.56f, 0.77f, 0.24f),
        rockColor = Rgb(0.54f, 0.60f, 0.66f),
        urbanShimmer = 0f,
        cloudLightColor = Rgb(1.00f, 0.95f, 0.89f),
        cloudShadowColor = Rgb(0.74f, 0.76f, 0.83f),
        cloudCover = 0.38f,
        iblIntensity = 24_000f,
    )

private fun canyonBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.CANYON_RIVER,
        biomeId = 1f,
        zenithColor = Rgb(0.340f, 0.450f, 0.740f),
        horizonColor = Rgb(0.980f, 0.720f, 0.460f),
        fogColor = Rgb(0.940f, 0.720f, 0.500f),
        fogDistance = 135f,
        fogDensity = 0.0017f,
        fogHeightFalloff = 0.014f,
        sunColor = Rgb(1.0f, 0.88f, 0.62f),
        sunGlowColor = Rgb(1.0f, 0.68f, 0.38f),
        sunIntensity = 118_000f,
        sunDirection = Vec3(-0.60f, -0.50f, 0.62f).normalized(),
        deepWaterColor = Rgb(0.090f, 0.380f, 0.440f),
        shallowWaterColor = Rgb(0.200f, 0.580f, 0.600f),
        foamColor = Rgb(0.96f, 0.92f, 0.86f),
        groundColor = Rgb(0.82f, 0.54f, 0.30f),
        grassColor = Rgb(0.90f, 0.64f, 0.36f),
        rockColor = Rgb(0.76f, 0.33f, 0.18f),
        urbanShimmer = 0f,
        cloudLightColor = Rgb(1.00f, 0.86f, 0.64f),
        cloudShadowColor = Rgb(0.66f, 0.46f, 0.44f),
        cloudCover = 0.36f,
        iblIntensity = 24_000f,
    )

private fun urbanBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.URBAN_WATERFRONT,
        biomeId = 2f,
        zenithColor = Rgb(0.180f, 0.300f, 0.560f),
        horizonColor = Rgb(0.760f, 0.560f, 0.540f),
        fogColor = Rgb(0.680f, 0.540f, 0.550f),
        fogDistance = 130f,
        fogDensity = 0.0018f,
        fogHeightFalloff = 0.016f,
        sunColor = Rgb(1.00f, 0.82f, 0.60f),
        sunGlowColor = Rgb(0.94f, 0.58f, 0.42f),
        sunIntensity = 92_000f,
        sunDirection = Vec3(-0.54f, -0.40f, 0.74f).normalized(),
        deepWaterColor = Rgb(0.070f, 0.240f, 0.380f),
        shallowWaterColor = Rgb(0.160f, 0.420f, 0.540f),
        foamColor = Rgb(0.82f, 0.88f, 0.96f),
        groundColor = Rgb(0.54f, 0.58f, 0.63f),
        grassColor = Rgb(0.42f, 0.68f, 0.24f),
        rockColor = Rgb(0.64f, 0.68f, 0.74f),
        urbanShimmer = 1f,
        cloudLightColor = Rgb(0.96f, 0.74f, 0.66f),
        cloudShadowColor = Rgb(0.44f, 0.38f, 0.52f),
        cloudCover = 0.34f,
        iblIntensity = 22_000f,
    )

fun smoothstep(
    edge0: Float,
    edge1: Float,
    x: Float,
): Float {
    val span = (edge1 - edge0).coerceAtLeast(1e-5f)
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

fun riverCenterX(z: Float): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    return sin(a) * 8.5f + sin(a * 2.0f + 1.1f) * 3.0f
}

fun riverHalfWidth(
    z: Float,
    side: Float,
    bankAsymmetry: Float = 1.0f,
): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val wave =
        if (side < 0f) {
            sin(a * 2f + 0.4f) * 1.1f + cos(a * 3f + 1.7f) * 0.6f
        } else {
            cos(a * 2f + 2.3f) * 1.1f + sin(a * 3f + 4.1f) * 0.6f
        }
    return 8.2f + wave * 0.45f * bankAsymmetry.coerceIn(0f, 1f)
}

fun bankHeightScale(
    z: Float,
    side: Float,
): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val raw =
        if (side < 0f) {
            0.55f + 0.35f * sin(a * 2f + 0.3f) + 0.25f * cos(a * 3f + 1.4f)
        } else {
            0.58f + 0.35f * cos(a * 2f + 2.1f) + 0.25f * sin(a * 4f + 0.6f)
        }
    return (0.28f + raw * 1.15f).coerceIn(0.28f, 1.60f)
}

fun bankSlopeSteepness(
    z: Float,
    side: Float,
): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val raw =
        if (side < 0f) {
            0.5f + 0.32f * cos(a * 3f + 0.9f)
        } else {
            0.5f + 0.32f * sin(a * 3f + 2.6f)
        }
    return (0.45f + raw * 1.10f).coerceIn(0.45f, 1.60f)
}

fun hash2D(
    x: Int,
    y: Int,
): Float {
    var n = x * 374761393 + y * 668265263
    n = (n xor (n shr 13)) * 1274126177
    val masked = (n xor (n shr 16)) and 0x7fffffff
    return masked / 2147483647.0f
}

fun hash2DSeeded(
    x: Int,
    y: Int,
    seed: Int,
): Float = hash2D(x + seed * 131, y - seed * 197)

fun periodicSignedNoise2D(
    x: Float,
    z: Float,
    freqX: Float,
    cellsPerPeriodZ: Int,
    seed: Int = 0,
): Float {
    val safePeriod = cellsPerPeriodZ.coerceAtLeast(1)
    val gx = x * freqX + seed * 17.3f
    val gz = (z / WORLD_PERIOD_Z) * safePeriod
    val xi = floor(gx).toInt()
    val zi = floor(gz).toInt()
    val xf = gx - xi
    val zf = gz - zi
    val u = xf * xf * (3f - 2f * xf)
    val v = zf * zf * (3f - 2f * zf)
    val z0 = ((zi % safePeriod) + safePeriod) % safePeriod
    val z1 = (z0 + 1) % safePeriod
    val sOff = seed * 131
    val n00 = hash2D(xi + sOff, z0)
    val n10 = hash2D(xi + 1 + sOff, z0)
    val n01 = hash2D(xi + sOff, z1)
    val n11 = hash2D(xi + 1 + sOff, z1)
    val nx0 = n00 + (n10 - n00) * u
    val nx1 = n01 + (n11 - n01) * u
    return (nx0 + (nx1 - nx0) * v) * 2f - 1f
}

fun ridgedMultifractal5(
    x: Float,
    z: Float,
    baseFreqX: Float,
    periodCellsZ: Int,
    seed: Int,
): Float {
    var sum = 0f
    var amp = 0.5f
    var freq = 1f
    var norm = 0f
    for (o in 0 until 5) {
        val cellsZ = (periodCellsZ * freq).toInt().coerceAtLeast(4)
        val n = periodicSignedNoise2D(x, z, baseFreqX * freq, cellsZ, seed + o * 23)
        val ridge = 1f - abs(n)
        sum += ridge * ridge * amp
        norm += amp
        amp *= 0.48f
        freq *= 2.08f
    }
    return (sum / norm).coerceIn(0f, 1f)
}

fun sampleTerrainHeight(
    biome: Rowing3DBiome,
    worldX: Float,
    worldZ: Float,
): Float {
    val warpX = periodicSignedNoise2D(worldX, worldZ, 0.015f, 15, 19) * 5.2f
    val warpZ = periodicSignedNoise2D(worldX, worldZ, 0.012f, 12, 31) * 4.5f
    val relX = worldX + warpX * 0.25f - riverCenterX(worldZ)
    val side = if (relX < 0f) -1f else 1f
    val halfWidth = riverHalfWidth(worldZ, side)
    val dist = abs(relX)
    val riverbedY = -0.06f
    if (dist <= halfWidth - 1.2f) {
        return riverbedY
    }
    val bankDist = (dist - halfWidth).coerceAtLeast(0f)
    val hScale = bankHeightScale(worldZ, side)
    val steep = bankSlopeSteepness(worldZ, side)
    val ridge = ridgedMultifractal5(worldX + warpX, worldZ + warpZ, 0.018f, 20, 47)
    val micro = periodicSignedNoise2D(worldX, worldZ, 0.08f, 80, 89) * 0.35f

    val bankHeight =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> {
                val meadow = 0.72f + smoothstep(0f, 20f, bankDist) * 1.45f
                val mountainMask = smoothstep(26f, (72f / steep).coerceIn(36f, 92f), bankDist)
                meadow + mountainMask * hScale * (14f + ridge * 46f) + micro
            }
            Rowing3DBiome.CANYON_RIVER -> {
                val shelf = 0.78f + smoothstep(0f, 18f, bankDist) * 1.35f
                val raw = smoothstep(22f, 70f, bankDist) * hScale * (14f + ridge * 40f)
                val step = 6.5f
                val frac = smoothstep(0.18f, 0.72f, (raw % step) / step)
                val terraced = floor(raw / step) * step + frac * step * 0.58f
                shelf + terraced + micro
            }
            Rowing3DBiome.URBAN_WATERFRONT -> {
                val quay = smoothstep(0f, 2.6f, bankDist) * 1.85f
                val lawn = smoothstep(2.6f, 24f, bankDist) * 0.85f
                val hills = smoothstep(42f, 110f, bankDist) * (4.0f + ridge * 14f)
                quay + lawn + hills + micro * 0.25f
            }
        }
    val shoreBlend = smoothstep(halfWidth - 1.2f, halfWidth + 1.4f, dist)
    return riverbedY + (bankHeight - riverbedY) * shoreBlend
}

fun sampleTerrainNormal(
    biome: Rowing3DBiome,
    x: Float,
    z: Float,
): Vec3 {
    val eps = 0.7f
    val hL = sampleTerrainHeight(biome, x - eps, z)
    val hR = sampleTerrainHeight(biome, x + eps, z)
    val hD = sampleTerrainHeight(biome, x, z - eps)
    val hU = sampleTerrainHeight(biome, x, z + eps)
    return Vec3(hL - hR, 2f * eps, hD - hU).normalized()
}

fun computeTerrainVertexAo(
    biome: Rowing3DBiome,
    x: Float,
    z: Float,
    centerY: Float,
): Float {
    val r = 4.8f
    val hSum =
        maxOf(sampleTerrainHeight(biome, x + r, z) - centerY, 0f) +
            maxOf(sampleTerrainHeight(biome, x - r, z) - centerY, 0f) +
            maxOf(sampleTerrainHeight(biome, x, z + r) - centerY, 0f) +
            maxOf(sampleTerrainHeight(biome, x, z - r) - centerY, 0f)
    val occ = (hSum / 18f).coerceIn(0f, 1f)
    return (1f - occ * 0.68f).coerceIn(0.32f, 1f)
}

fun nonUniformTerrainX(normX: Float): Float =
    (if (normX < 0f) -1f else 1f) * abs(normX).pow(1.38f) * (CHUNK_WIDTH * 0.5f)

fun normalToTangentQuaternion(normal: Vec3): FloatArray {
    val n = normal.normalized()
    val ref = if (abs(n.y) < 0.95f) Vec3(0f, 1f, 0f) else Vec3(1f, 0f, 0f)
    val t = ref.cross(n).normalized()
    val b = n.cross(t).normalized()
    val m00 = t.x
    val m01 = b.x
    val m02 = n.x
    val m10 = t.y
    val m11 = b.y
    val m12 = n.y
    val m20 = t.z
    val m21 = b.z
    val m22 = n.z
    val trace = m00 + m11 + m22
    val qx: Float
    val qy: Float
    val qz: Float
    val qw: Float
    if (trace > 0f) {
        val s = sqrt(trace + 1f) * 2f
        qw = 0.25f * s
        qx = (m21 - m12) / s
        qy = (m02 - m20) / s
        qz = (m10 - m01) / s
    } else if (m00 > m11 && m00 > m22) {
        val s = sqrt(1f + m00 - m11 - m22) * 2f
        qw = (m21 - m12) / s
        qx = 0.25f * s
        qy = (m01 + m10) / s
        qz = (m02 + m20) / s
    } else if (m11 > m22) {
        val s = sqrt(1f + m11 - m00 - m22) * 2f
        qw = (m02 - m20) / s
        qx = (m01 + m10) / s
        qy = 0.25f * s
        qz = (m12 + m21) / s
    } else {
        val s = sqrt(1f + m22 - m00 - m11) * 2f
        qw = (m10 - m01) / s
        qx = (m02 + m20) / s
        qy = (m12 + m21) / s
        qz = 0.25f * s
    }
    val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-6f)
    return floatArrayOf(qx / len, qy / len, qz / len, qw / len)
}

fun computeAdaptiveFovDeg(aspect: Float): Double {
    val safeAspect = aspect.coerceAtLeast(0.25f)
    return if (safeAspect >= 1.0f) {
        50.0
    } else {
        (54.0 + (1.0 - safeAspect) * 18.0).coerceIn(52.0, 64.0)
    }
}

fun buildProceduralSkyboxFacePixels(
    cfg: FilamentBiomeConfig,
    faceSize: Int = 64,
): ByteArray {
    val safeSize = faceSize.coerceIn(8, 256)
    val bytes = ByteArray(6 * safeSize * safeSize * 4)
    val toSun = Vec3(-cfg.sunDirection.x, -cfg.sunDirection.y, -cfg.sunDirection.z).normalized()
    var cursor = 0
    for (face in 0 until 6) {
        for (py in 0 until safeSize) {
            val v = ((py + 0.5f) / safeSize.toFloat()) * 2f - 1f
            for (px in 0 until safeSize) {
                val u = ((px + 0.5f) / safeSize.toFloat()) * 2f - 1f
                val dir = cubemapFaceDirection(face, u, v)
                val rgb = sampleSkyDirectionColor(cfg, dir, toSun)
                bytes[cursor++] = (rgb.r.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
                bytes[cursor++] = (rgb.g.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
                bytes[cursor++] = (rgb.b.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
                bytes[cursor++] = 255.toByte()
            }
        }
    }
    return bytes
}

fun cubemapFaceDirection(
    face: Int,
    u: Float,
    v: Float,
): Vec3 =
    when (face) {
        0 -> Vec3(1f, -v, -u).normalized()
        1 -> Vec3(-1f, -v, u).normalized()
        2 -> Vec3(u, 1f, v).normalized()
        3 -> Vec3(u, -1f, -v).normalized()
        4 -> Vec3(u, -v, 1f).normalized()
        else -> Vec3(-u, -v, -1f).normalized()
    }

private fun sampleSkyDirectionColor(
    cfg: FilamentBiomeConfig,
    dir: Vec3,
    toSun: Vec3,
): Rgb {
    val up = dir.y.coerceIn(0f, 1f)
    val skyT = up.pow(0.55f)
    var r = cfg.horizonColor.r + (cfg.zenithColor.r - cfg.horizonColor.r) * skyT
    var g = cfg.horizonColor.g + (cfg.zenithColor.g - cfg.horizonColor.g) * skyT
    var b = cfg.horizonColor.b + (cfg.zenithColor.b - cfg.horizonColor.b) * skyT

    if (dir.y < 0f) {
        val groundT = (-dir.y).coerceIn(0f, 1f).pow(0.45f)
        r += (cfg.deepWaterColor.r - r) * groundT * 0.72f
        g += (cfg.deepWaterColor.g - g) * groundT * 0.72f
        b += (cfg.deepWaterColor.b - b) * groundT * 0.72f
    }

    if (dir.y > 0.04f) {
        val invY = 1f / (dir.y + 0.22f)
        val cx = dir.x * invY * 1.3f
        val cz = dir.z * invY * 1.3f
        val warp = sin(cx * 1.1f + cz * 0.9f) * 0.45f
        val o1 = sin((cx + warp) * 1.9f + cz * 1.4f) * cos(cz * 2.3f - cx * 1.2f)
        val o2 = sin(cx * 4.3f - cz * 3.7f) * cos(cz * 4.1f + cx * 2.8f) * 0.52f
        val o3 = sin(cx * 9.1f + cz * 8.3f) * 0.24f
        val fbm = (o1 + o2 + o3) * 0.42f + 0.44f
        val cloudBand = smoothstep(0.05f, 0.24f, dir.y) * (1f - smoothstep(0.62f, 0.94f, dir.y))
        val cloudDensity = smoothstep(0.28f, 0.76f, fbm) * cloudBand * 0.64f
        r += (0.98f - r) * cloudDensity
        g += (0.98f - g) * cloudDensity
        b += (1.00f - b) * cloudDensity
    }

    val sunDot = (dir.x * toSun.x + dir.y * toSun.y + dir.z * toSun.z).coerceIn(-1f, 1f)
    val halo = sunDot.coerceAtLeast(0f).pow(10f) * 0.42f
    val disc = smoothstep(0.9965f, 0.9992f, sunDot) * 0.95f
    r = (r + cfg.sunGlowColor.r * halo + cfg.sunColor.r * disc).coerceIn(0f, 1f)
    g = (g + cfg.sunGlowColor.g * halo + cfg.sunColor.g * disc).coerceIn(0f, 1f)
    b = (b + cfg.sunGlowColor.b * halo + cfg.sunColor.b * disc).coerceIn(0f, 1f)
    return Rgb(r, g, b)
}
