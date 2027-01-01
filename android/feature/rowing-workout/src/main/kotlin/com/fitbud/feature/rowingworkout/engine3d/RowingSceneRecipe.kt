@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.feature.rowingworkout.engine3d

import android.content.Context
import kotlin.math.pow

/**
 * Deterministic frame freeze configuration used by automated Visual TDD captures
 * (`UI-0005 v5.2.0` / `CHG-0036`). When [enabled] is true, simulation time stays at `0`,
 * camera yaw/pitch offsets are zeroed, and the boat remains at [distanceMeters].
 */
data class DeterministicSnapshotConfig(
    val enabled: Boolean = false,
    val seed: Long = 42L,
    val distanceMeters: Float = 0f,
    val strokePhase: Float = 0.25f,
    val hideHud: Boolean = true,
    val recipeOverrideJson: String? = null,
)

/**
 * Parametric visual recipe controlling the Alpine diorama without hardcoding values across
 * multiple Kotlin/shader files (`assets/scenes/alpine_rowing_recipe.json`).
 * Hex colors are authored in sRGB and converted to linear RGB via [hexToLinearRgb].
 */
data class RowingSceneRecipe(
    val fovDeg: Float = 50.0f,
    val camY: Float = 1.52f,
    val lookTargetY: Float = 1.36f,
    val riverHalfWidthBase: Float = 9.4f,
    val riverSwayScale: Float = 0.45f,
    val sunDirX: Float = 0.54f,
    val sunDirY: Float = -0.45f,
    val sunDirZ: Float = 0.71f,
    val sunColorHex: String = "#FFE7C2",
    val sunGlowHex: String = "#F7CB8A",
    val sunIntensity: Float = 205_000f,
    val iblIntensity: Float = 16_000f,
    val shadowFar: Float = 90.0f,
    val shadowNormalBias: Float = 0.24f,
    val shadowConstantBias: Float = 0.0010f,
    val contrast: Float = 1.09f,
    val saturation: Float = 1.14f,
    val bloomStrength: Float = 0.09f,
    val cloudClusterCount: Int = 6,
    val skyCloudCover: Float = 0.18f,
    val skyZenithHex: String = "#82B0DA",
    val skyHorizonHex: String = "#F4DBB8",
    val fogColorHex: String = "#EEE2CE",
    val fogDistance: Float = 120.0f,
    val fogDensity: Float = 0.00080f,
    val fogMaxOpacity: Float = 0.40f,
    val cloudLightHex: String = "#FFFBF2",
    val cloudShadowHex: String = "#D4C2B2",
    val cloudCover: Float = 0.18f,
    val meadowLowHex: String = "#627A34",
    val meadowHighHex: String = "#B8BE52",
    val shoreColorHex: String = "#967C58",
    val rockLitHex: String = "#967660",
    val rockShadeHex: String = "#5E5254",
    val snowHex: String = "#F8F5EF",
    val mtnStartDist: Float = 32.0f,
    val mtnHeightScale: Float = 0.66f,
    val snowStartY: Float = 16.0f,
    val snowEndY: Float = 23.0f,
    val mtnStartY: Float = 5.2f,
    val mtnEndY: Float = 11.5f,
    val pineLitHex: String = "#7A8E3A",
    val pineTopHex: String = "#9FB44E",
    val pineUnderHex: String = "#3B5229",
    val trunkHex: String = "#603C20",
    val boulderTopHex: String = "#DDD6CC",
    val boulderSideHex: String = "#9FA6AF",
    val portalWoodHex: String = "#825A3B",
    val portalAccentHex: String = "#5F4028",
    val buoyHex: String = "#E05428",
    val portalAheadDist: Float = 78.0f,
    val pineMinBankOffset: Float = 4.2f,
    val pineBaseScale: Float = 0.94f,
    val buoySpacing: Float = 18.0f,
    val buoyInsetFromBank: Float = 2.6f,
    val deepWaterHex: String = "#155458",
    val shallowWaterHex: String = "#317D7A",
    val foamHex: String = "#EAEBE2",
    val reflectionMinMix: Float = 0.28f,
    val reflectionMaxMix: Float = 0.64f,
    val waveDistortion: Float = 1.24f,
    val fresnelPower: Float = 1.75f,
    val shoreFoamWidth: Float = 0.20f,
) {
    val sunDirection: Vec3
        get() = Vec3(sunDirX, sunDirY, sunDirZ).normalized()

    companion object {
        const val ALPINE_RECIPE_ASSET_PATH = "scenes/alpine_rowing_recipe.json"

        @Volatile
        private var activeAlpineRecipe: RowingSceneRecipe = RowingSceneRecipe()

        fun defaultAlpine(): RowingSceneRecipe = RowingSceneRecipe()

        fun currentAlpine(): RowingSceneRecipe = activeAlpineRecipe

        fun setActiveAlpine(recipe: RowingSceneRecipe) {
            activeAlpineRecipe = recipe
        }

        fun loadAlpineFromAssets(context: Context): RowingSceneRecipe {
            val loaded =
                runCatching {
                    context.assets.open(ALPINE_RECIPE_ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
                        fromJson(it.readText())
                    }
                }.onFailure { err ->
                    fitbud3dError("Failed to load $ALPINE_RECIPE_ASSET_PATH; using built-in defaults", err)
                }.getOrDefault(defaultAlpine())
            activeAlpineRecipe = loaded
            return loaded
        }

        fun fromJson(json: String): RowingSceneRecipe {
            val nums = parseNumberFields(json)
            val strs = parseStringFields(json)
            val sunArr = parseVec3Field(json, "sunDir")
            val d = RowingSceneRecipe()
            return RowingSceneRecipe(
                fovDeg = nums["fovDeg"] ?: d.fovDeg,
                camY = nums["camY"] ?: d.camY,
                lookTargetY = nums["lookTargetY"] ?: d.lookTargetY,
                riverHalfWidthBase = nums["riverHalfWidthBase"] ?: d.riverHalfWidthBase,
                riverSwayScale = nums["riverSwayScale"] ?: d.riverSwayScale,
                sunDirX = sunArr?.get(0) ?: d.sunDirX,
                sunDirY = sunArr?.get(1) ?: d.sunDirY,
                sunDirZ = sunArr?.get(2) ?: d.sunDirZ,
                sunColorHex = strs["sunColorHex"] ?: d.sunColorHex,
                sunGlowHex = strs["sunGlowHex"] ?: d.sunGlowHex,
                sunIntensity = nums["sunIntensity"] ?: d.sunIntensity,
                iblIntensity = nums["iblIntensity"] ?: d.iblIntensity,
                shadowFar = nums["shadowFar"] ?: d.shadowFar,
                shadowNormalBias = nums["shadowNormalBias"] ?: d.shadowNormalBias,
                shadowConstantBias = nums["shadowConstantBias"] ?: d.shadowConstantBias,
                contrast = nums["contrast"] ?: d.contrast,
                saturation = nums["saturation"] ?: d.saturation,
                bloomStrength = nums["bloomStrength"] ?: d.bloomStrength,
                cloudClusterCount = (nums["cloudClusterCount"]?.toInt() ?: d.cloudClusterCount).coerceIn(0, 12),
                skyCloudCover = nums["skyCloudCover"] ?: nums["cloudCover"] ?: d.skyCloudCover,
                skyZenithHex = strs["skyZenithHex"] ?: d.skyZenithHex,
                skyHorizonHex = strs["skyHorizonHex"] ?: d.skyHorizonHex,
                fogColorHex = strs["fogColorHex"] ?: d.fogColorHex,
                fogDistance = nums["fogDistance"] ?: d.fogDistance,
                fogDensity = nums["fogDensity"] ?: d.fogDensity,
                fogMaxOpacity = nums["fogMaxOpacity"] ?: d.fogMaxOpacity,
                cloudLightHex = strs["cloudLightHex"] ?: d.cloudLightHex,
                cloudShadowHex = strs["cloudShadowHex"] ?: d.cloudShadowHex,
                cloudCover = nums["cloudCover"] ?: d.cloudCover,
                meadowLowHex = strs["meadowLowHex"] ?: d.meadowLowHex,
                meadowHighHex = strs["meadowHighHex"] ?: d.meadowHighHex,
                shoreColorHex = strs["shoreColorHex"] ?: d.shoreColorHex,
                rockLitHex = strs["rockLitHex"] ?: d.rockLitHex,
                rockShadeHex = strs["rockShadeHex"] ?: d.rockShadeHex,
                snowHex = strs["snowHex"] ?: d.snowHex,
                mtnStartDist = nums["mtnStartDist"] ?: d.mtnStartDist,
                mtnHeightScale = nums["mtnHeightScale"] ?: d.mtnHeightScale,
                snowStartY = nums["snowStartY"] ?: d.snowStartY,
                snowEndY = nums["snowEndY"] ?: d.snowEndY,
                mtnStartY = nums["mtnStartY"] ?: d.mtnStartY,
                mtnEndY = nums["mtnEndY"] ?: d.mtnEndY,
                pineLitHex = strs["pineLitHex"] ?: d.pineLitHex,
                pineTopHex = strs["pineTopHex"] ?: d.pineTopHex,
                pineUnderHex = strs["pineUnderHex"] ?: d.pineUnderHex,
                trunkHex = strs["trunkHex"] ?: d.trunkHex,
                boulderTopHex = strs["boulderTopHex"] ?: d.boulderTopHex,
                boulderSideHex = strs["boulderSideHex"] ?: d.boulderSideHex,
                portalWoodHex = strs["portalWoodHex"] ?: d.portalWoodHex,
                portalAccentHex = strs["portalAccentHex"] ?: d.portalAccentHex,
                buoyHex = strs["buoyHex"] ?: d.buoyHex,
                portalAheadDist = nums["portalAheadDist"] ?: d.portalAheadDist,
                pineMinBankOffset = nums["pineMinBankOffset"] ?: d.pineMinBankOffset,
                pineBaseScale = nums["pineBaseScale"] ?: d.pineBaseScale,
                buoySpacing = nums["buoySpacing"] ?: d.buoySpacing,
                buoyInsetFromBank = nums["buoyInsetFromBank"] ?: d.buoyInsetFromBank,
                deepWaterHex = strs["deepWaterHex"] ?: d.deepWaterHex,
                shallowWaterHex = strs["shallowWaterHex"] ?: d.shallowWaterHex,
                foamHex = strs["foamHex"] ?: d.foamHex,
                reflectionMinMix = nums["reflectionMinMix"] ?: d.reflectionMinMix,
                reflectionMaxMix = nums["reflectionMaxMix"] ?: d.reflectionMaxMix,
                waveDistortion = nums["waveDistortion"] ?: d.waveDistortion,
                fresnelPower = nums["fresnelPower"] ?: d.fresnelPower,
                shoreFoamWidth = nums["shoreFoamWidth"] ?: d.shoreFoamWidth,
            )
        }
    }
}

private val JSON_NUM_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
private val JSON_STR_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*\"([^\"]+)\"")

private fun parseNumberFields(json: String): Map<String, Float> {
    val out = HashMap<String, Float>()
    for (m in JSON_NUM_REGEX.findAll(json)) {
        m.groupValues[2].toFloatOrNull()?.let { out[m.groupValues[1]] = it }
    }
    return out
}

private fun parseStringFields(json: String): Map<String, String> {
    val out = HashMap<String, String>()
    for (m in JSON_STR_REGEX.findAll(json)) {
        out[m.groupValues[1]] = m.groupValues[2]
    }
    return out
}

private fun parseVec3Field(
    json: String,
    name: String,
): FloatArray? {
    val pattern =
        Regex("\"$name\"\\s*:\\s*\\[\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)")
    val match = pattern.find(json)
    val x = match?.groupValues?.get(1)?.toFloatOrNull()
    val y = match?.groupValues?.get(2)?.toFloatOrNull()
    val z = match?.groupValues?.get(3)?.toFloatOrNull()
    return if (x != null && y != null && z != null) floatArrayOf(x, y, z) else null
}

/** IEC 61966-2-1 sRGB to linear light conversion for a single normalized channel `[0, 1]`. */
fun srgbToLinearChannel(c: Float): Float {
    val clamped = c.coerceIn(0f, 1f)
    return if (clamped <= 0.04045f) {
        clamped / 12.92f
    } else {
        ((clamped + 0.055f) / 1.055f).pow(2.4f)
    }
}

/** Converts normalized sRGB components `[0, 1]` into linear RGB for Filament shaders and vertices. */
fun srgbRgb(
    r: Float,
    g: Float,
    b: Float,
): Rgb = Rgb(srgbToLinearChannel(r), srgbToLinearChannel(g), srgbToLinearChannel(b))

/** Parses `#RRGGBB` (or `RRGGBB`) authored in sRGB into linear RGB. */
fun hexToLinearRgb(hex: String): Rgb {
    val clean = hex.trim().removePrefix("#")
    val parsed = clean.toLongOrNull(16) ?: 0xFFFFFFL
    val r = ((parsed shr 16) and 0xFFL) / 255f
    val g = ((parsed shr 8) and 0xFFL) / 255f
    val b = (parsed and 0xFFL) / 255f
    return srgbRgb(r, g, b)
}
