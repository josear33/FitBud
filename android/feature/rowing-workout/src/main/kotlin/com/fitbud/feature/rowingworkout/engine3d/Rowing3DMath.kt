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
    val fogMaxOpacity: Float,
    val sunColor: Rgb,
    val sunGlowColor: Rgb,
    val sunIntensity: Float,
    val sunDirection: Vec3,
    val deepWaterColor: Rgb,
    val shallowWaterColor: Rgb,
    val foamColor: Rgb,
    val groundColor: Rgb,
    val grassColor: Rgb,
    val shoreColor: Rgb,
    val rockColor: Rgb,
    val rockShadeColor: Rgb,
    val snowColor: Rgb,
    val mtnStartY: Float,
    val mtnEndY: Float,
    val snowStartY: Float,
    val snowEndY: Float,
    val urbanShimmer: Float,
    val cloudLightColor: Rgb,
    val cloudShadowColor: Rgb,
    val cloudCover: Float,
    val iblIntensity: Float,
    val shadowFar: Float,
    val shadowNormalBias: Float,
    val shadowConstantBias: Float,
    val contrast: Float,
    val saturation: Float,
    val bloomStrength: Float = 0.08f,
    val reflectionMinMix: Float,
    val reflectionMaxMix: Float,
    val waveDistortion: Float,
    val fresnelPower: Float,
    val shoreFoamWidth: Float,
)

fun filamentBiomeConfig(biome: Rowing3DBiome): FilamentBiomeConfig =
    when (biome) {
        Rowing3DBiome.ALPINE_LAKE -> alpineBiomeConfig(RowingSceneRecipe.currentAlpine())
        Rowing3DBiome.NORDIC_FJORD -> nordicFjordBiomeConfig()
        Rowing3DBiome.CANYON_RIVER -> canyonBiomeConfig()
        Rowing3DBiome.URBAN_WATERFRONT -> urbanBiomeConfig()
    }

private fun alpineBiomeConfig(recipe: RowingSceneRecipe): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.ALPINE_LAKE,
        biomeId = 0f,
        zenithColor = hexToLinearRgb(recipe.skyZenithHex),
        horizonColor = hexToLinearRgb(recipe.skyHorizonHex),
        fogColor = hexToLinearRgb(recipe.fogColorHex),
        fogDistance = recipe.fogDistance,
        fogDensity = recipe.fogDensity,
        fogHeightFalloff = 0.028f,
        fogMaxOpacity = recipe.fogMaxOpacity,
        sunColor = hexToLinearRgb(recipe.sunColorHex),
        sunGlowColor = hexToLinearRgb(recipe.sunGlowHex),
        sunIntensity = recipe.sunIntensity,
        sunDirection = recipe.sunDirection,
        deepWaterColor = hexToLinearRgb(recipe.deepWaterHex),
        shallowWaterColor = hexToLinearRgb(recipe.shallowWaterHex),
        foamColor = hexToLinearRgb(recipe.foamHex),
        groundColor = hexToLinearRgb(recipe.meadowLowHex),
        grassColor = hexToLinearRgb(recipe.meadowHighHex),
        shoreColor = hexToLinearRgb(recipe.shoreColorHex),
        rockColor = hexToLinearRgb(recipe.rockLitHex),
        rockShadeColor = hexToLinearRgb(recipe.rockShadeHex),
        snowColor = hexToLinearRgb(recipe.snowHex),
        mtnStartY = recipe.mtnStartY,
        mtnEndY = recipe.mtnEndY,
        snowStartY = recipe.snowStartY,
        snowEndY = recipe.snowEndY,
        urbanShimmer = 0f,
        cloudLightColor = hexToLinearRgb(recipe.cloudLightHex),
        cloudShadowColor = hexToLinearRgb(recipe.cloudShadowHex),
        cloudCover = recipe.skyCloudCover,
        iblIntensity = recipe.iblIntensity,
        shadowFar = recipe.shadowFar,
        shadowNormalBias = recipe.shadowNormalBias,
        shadowConstantBias = recipe.shadowConstantBias,
        contrast = recipe.contrast,
        saturation = recipe.saturation,
        bloomStrength = recipe.bloomStrength,
        reflectionMinMix = recipe.reflectionMinMix,
        reflectionMaxMix = recipe.reflectionMaxMix,
        waveDistortion = recipe.waveDistortion,
        fresnelPower = recipe.fresnelPower,
        shoreFoamWidth = recipe.shoreFoamWidth,
    )

private fun nordicFjordBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.NORDIC_FJORD,
        biomeId = 3f,
        zenithColor = hexToLinearRgb("#5E92C4"),
        horizonColor = hexToLinearRgb("#EAD4BC"),
        fogColor = hexToLinearRgb("#DDC7B0"),
        fogDistance = 128f,
        fogDensity = 0.00068f,
        fogHeightFalloff = 0.020f,
        fogMaxOpacity = 0.48f,
        sunColor = hexToLinearRgb("#FFE7BE"),
        sunGlowColor = hexToLinearRgb("#F5CFA0"),
        sunIntensity = 200_000f,
        sunDirection = Vec3(0.54f, -0.46f, -0.70f).normalized(),
        deepWaterColor = hexToLinearRgb("#102F40"),
        shallowWaterColor = hexToLinearRgb("#235062"),
        foamColor = hexToLinearRgb("#E2E6E8"),
        groundColor = hexToLinearRgb("#546B34"),
        grassColor = hexToLinearRgb("#778A42"),
        shoreColor = hexToLinearRgb("#4B4742"),
        rockColor = hexToLinearRgb("#6C7484"),
        rockShadeColor = hexToLinearRgb("#424A58"),
        snowColor = hexToLinearRgb("#F4EFE8"),
        mtnStartY = 6.5f,
        mtnEndY = 14.0f,
        snowStartY = 28.0f,
        snowEndY = 48.0f,
        urbanShimmer = 0f,
        cloudLightColor = hexToLinearRgb("#FFF6E8"),
        cloudShadowColor = hexToLinearRgb("#B7BCC8"),
        cloudCover = 0.40f,
        iblIntensity = 11_800f,
        shadowFar = 90f,
        shadowNormalBias = 0.24f,
        shadowConstantBias = 0.0010f,
        contrast = 1.08f,
        saturation = 1.12f,
        reflectionMinMix = 0.24f,
        reflectionMaxMix = 0.72f,
        waveDistortion = 1.15f,
        fresnelPower = 1.55f,
        shoreFoamWidth = 0.26f,
    )

private fun canyonBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.CANYON_RIVER,
        biomeId = 1f,
        zenithColor = hexToLinearRgb("#5482BE"),
        horizonColor = hexToLinearRgb("#F5BC7A"),
        fogColor = hexToLinearRgb("#EAB880"),
        fogDistance = 135f,
        fogDensity = 0.00058f,
        fogHeightFalloff = 0.024f,
        fogMaxOpacity = 0.46f,
        sunColor = hexToLinearRgb("#FFDC9E"),
        sunGlowColor = hexToLinearRgb("#FFB866"),
        sunIntensity = 220_000f,
        sunDirection = Vec3(0.58f, -0.48f, -0.66f).normalized(),
        deepWaterColor = hexToLinearRgb("#144B46"),
        shallowWaterColor = hexToLinearRgb("#2D6E62"),
        foamColor = hexToLinearRgb("#EDE6D2"),
        groundColor = hexToLinearRgb("#BE844C"),
        grassColor = hexToLinearRgb("#DA9C60"),
        shoreColor = hexToLinearRgb("#804B2E"),
        rockColor = hexToLinearRgb("#D6854E"),
        rockShadeColor = hexToLinearRgb("#A65032"),
        snowColor = hexToLinearRgb("#ECC096"),
        mtnStartY = 6.0f,
        mtnEndY = 14.0f,
        snowStartY = 65.0f,
        snowEndY = 90.0f,
        urbanShimmer = 0f,
        cloudLightColor = hexToLinearRgb("#FFECD0"),
        cloudShadowColor = hexToLinearRgb("#C89B84"),
        cloudCover = 0.36f,
        iblIntensity = 11_200f,
        shadowFar = 90f,
        shadowNormalBias = 0.24f,
        shadowConstantBias = 0.0010f,
        contrast = 1.09f,
        saturation = 1.14f,
        reflectionMinMix = 0.24f,
        reflectionMaxMix = 0.70f,
        waveDistortion = 1.15f,
        fresnelPower = 1.55f,
        shoreFoamWidth = 0.24f,
    )

private fun urbanBiomeConfig(): FilamentBiomeConfig =
    FilamentBiomeConfig(
        biome = Rowing3DBiome.URBAN_WATERFRONT,
        biomeId = 2f,
        zenithColor = hexToLinearRgb("#5B86BA"),
        horizonColor = hexToLinearRgb("#F2BC88"),
        fogColor = hexToLinearRgb("#E3BE9E"),
        fogDistance = 132f,
        fogDensity = 0.00062f,
        fogHeightFalloff = 0.024f,
        fogMaxOpacity = 0.46f,
        sunColor = hexToLinearRgb("#FFDBA2"),
        sunGlowColor = hexToLinearRgb("#F8B872"),
        sunIntensity = 205_000f,
        sunDirection = Vec3(0.56f, -0.44f, -0.70f).normalized(),
        deepWaterColor = hexToLinearRgb("#183E52"),
        shallowWaterColor = hexToLinearRgb("#306072"),
        foamColor = hexToLinearRgb("#E8E6DC"),
        groundColor = hexToLinearRgb("#63803C"),
        grassColor = hexToLinearRgb("#849A4C"),
        shoreColor = hexToLinearRgb("#B4AA9A"),
        rockColor = hexToLinearRgb("#D6CBC0"),
        rockShadeColor = hexToLinearRgb("#9C938C"),
        snowColor = hexToLinearRgb("#F2ECE2"),
        mtnStartY = 6.0f,
        mtnEndY = 14.0f,
        snowStartY = 80.0f,
        snowEndY = 110.0f,
        urbanShimmer = 0.65f,
        cloudLightColor = hexToLinearRgb("#FFEFD8"),
        cloudShadowColor = hexToLinearRgb("#BEAEAC"),
        cloudCover = 0.36f,
        iblIntensity = 11_600f,
        shadowFar = 90f,
        shadowNormalBias = 0.24f,
        shadowConstantBias = 0.0010f,
        contrast = 1.08f,
        saturation = 1.12f,
        reflectionMinMix = 0.24f,
        reflectionMaxMix = 0.70f,
        waveDistortion = 1.05f,
        fresnelPower = 1.60f,
        shoreFoamWidth = 0.20f,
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
    val sway = RowingSceneRecipe.currentAlpine().riverSwayScale.coerceIn(0.15f, 1.25f)
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    return (sin(a) * 9.2f + sin(a * 2.0f + 1.1f) * 3.2f) * sway
}

fun riverHalfWidth(
    z: Float,
    side: Float,
    bankAsymmetry: Float = 1.0f,
): Float {
    val baseWidth = RowingSceneRecipe.currentAlpine().riverHalfWidthBase.coerceIn(7.0f, 13.0f)
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val wave =
        if (side < 0f) {
            sin(a * 2f + 0.4f) * 1.1f + cos(a * 3f + 1.7f) * 0.6f
        } else {
            cos(a * 2f + 2.3f) * 1.1f + sin(a * 3f + 4.1f) * 0.6f
        }
    return baseWidth + wave * 0.45f * bankAsymmetry.coerceIn(0f, 1f)
}

fun bankHeightScale(
    z: Float,
    side: Float,
): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val raw =
        if (side < 0f) {
            0.62f + 0.32f * sin(a * 2f + 0.3f) + 0.22f * cos(a * 3f + 1.4f)
        } else {
            0.65f + 0.32f * cos(a * 2f + 2.1f) + 0.22f * sin(a * 4f + 0.6f)
        }
    return (0.42f + raw * 1.08f).coerceIn(0.42f, 1.65f)
}

fun bankSlopeSteepness(
    z: Float,
    side: Float,
): Float {
    val a = (z / WORLD_PERIOD_Z) * TWO_PI
    val raw =
        if (side < 0f) {
            0.52f + 0.30f * cos(a * 3f + 0.9f)
        } else {
            0.52f + 0.30f * sin(a * 3f + 2.6f)
        }
    return (0.50f + raw * 1.05f).coerceIn(0.50f, 1.60f)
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
    var amp = 0.52f
    var freq = 1f
    var norm = 0f
    for (o in 0 until 4) {
        val cellsZ = (periodCellsZ * freq).toInt().coerceAtLeast(4)
        val n = periodicSignedNoise2D(x, z, baseFreqX * freq, cellsZ, seed + o * 23)
        val ridge = 1f - abs(n)
        sum += ridge * ridge * amp
        norm += amp
        amp *= 0.46f
        freq *= 2.04f
    }
    return (sum / norm).coerceIn(0f, 1f)
}

fun sampleTerrainHeight(
    biome: Rowing3DBiome,
    worldX: Float,
    worldZ: Float,
): Float {
    val warpX = periodicSignedNoise2D(worldX, worldZ, 0.013f, 13, 19) * 5.8f
    val warpZ = periodicSignedNoise2D(worldX, worldZ, 0.011f, 11, 31) * 5.0f
    val relX = worldX + warpX * 0.22f - riverCenterX(worldZ)
    val side = if (relX < 0f) -1f else 1f
    val halfWidth = riverHalfWidth(worldZ, side)
    val dist = abs(relX)
    val riverbedY = -0.04f
    if (dist <= halfWidth - 1.1f) {
        return riverbedY
    }
    val bankDist = (dist - halfWidth).coerceAtLeast(0f)
    val hScale = bankHeightScale(worldZ, side)
    val steep = bankSlopeSteepness(worldZ, side)
    val ridge = ridgedMultifractal5(worldX + warpX, worldZ + warpZ, 0.0135f, 14, 47)
    val macroPeak = (periodicSignedNoise2D(worldX, worldZ, 0.0085f, 8, 103) * 0.5f + 0.5f)
    val micro = periodicSignedNoise2D(worldX, worldZ, 0.055f, 55, 89) * 0.28f

    val bankHeight =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> {
                val recipe = RowingSceneRecipe.currentAlpine()
                val mtnStart = recipe.mtnStartDist.coerceIn(22f, 56f)
                val hMul = recipe.mtnHeightScale.coerceIn(0.35f, 1.15f)
                val slopedMeadow = 0.34f + smoothstep(0f, mtnStart, bankDist) * 4.2f
                val mtnSpan = (128f / steep).coerceIn(84f, 162f)
                val mountainMask = smoothstep(mtnStart, mtnStart + mtnSpan, bankDist)
                slopedMeadow + mountainMask * hScale * hMul * (24f + ridge * 68f + macroPeak * 30f) + micro
            }
            Rowing3DBiome.NORDIC_FJORD -> {
                val tundraShore = 0.34f + smoothstep(0f, 26f, bankDist) * 3.0f
                val cliffSpan = (104f / steep).coerceIn(72f, 138f)
                val cliffMask = smoothstep(26f, 26f + cliffSpan, bankDist)
                tundraShore + cliffMask * hScale * 0.72f * (38f + ridge * 78f + macroPeak * 32f) + micro
            }
            Rowing3DBiome.CANYON_RIVER -> {
                val desertShelf = 0.42f + smoothstep(0f, 28f, bankDist) * 2.75f
                val raw = smoothstep(28f, 132f, bankDist) * hScale * 0.78f * (24f + ridge * 62f + macroPeak * 24f)
                val step = 10.5f
                val frac = smoothstep(0.14f, 0.70f, (raw % step) / step)
                val terraced = floor(raw / step) * step + frac * step * 0.62f
                desertShelf + terraced + micro
            }
            Rowing3DBiome.URBAN_WATERFRONT -> {
                val quay = smoothstep(0f, 2.4f, bankDist) * 1.65f
                val promenade = smoothstep(2.4f, 34f, bankDist) * 1.45f
                val skylineHills = smoothstep(52f, 165f, bankDist) * (7.0f + ridge * 24f + macroPeak * 10f)
                quay + promenade + skylineHills + micro * 0.20f
            }
        }
    val shoreBlend = smoothstep(halfWidth - 1.1f, halfWidth + 1.25f, dist)
    return riverbedY + (bankHeight - riverbedY) * shoreBlend
}

fun sampleTerrainNormal(
    biome: Rowing3DBiome,
    x: Float,
    z: Float,
): Vec3 {
    val eps = 0.75f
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
    val occ = (hSum / 22f).coerceIn(0f, 1f)
    return (1f - occ * 0.56f).coerceIn(0.42f, 1f)
}

fun nonUniformTerrainX(normX: Float): Float =
    (if (normX < 0f) -1f else 1f) * abs(normX).pow(1.42f) * (CHUNK_WIDTH * 0.5f)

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
        RowingSceneRecipe.currentAlpine().fovDeg.toDouble().coerceIn(38.0, 62.0)
    } else {
        (52.0 + (1.0 - safeAspect) * 18.0).coerceIn(52.0, 62.0)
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

    val sunDot = (dir.x * toSun.x + dir.y * toSun.y + dir.z * toSun.z).coerceIn(-1f, 1f)
    val halo = sunDot.coerceAtLeast(0f).pow(8f) * 0.36f
    val disc = smoothstep(0.9965f, 0.9992f, sunDot) * 0.85f
    r = (r + cfg.sunGlowColor.r * halo + cfg.sunColor.r * disc).coerceIn(0f, 1f)
    g = (g + cfg.sunGlowColor.g * halo + cfg.sunColor.g * disc).coerceIn(0f, 1f)
    b = (b + cfg.sunGlowColor.b * halo + cfg.sunColor.b * disc).coerceIn(0f, 1f)
    return Rgb(r, g, b)
}
