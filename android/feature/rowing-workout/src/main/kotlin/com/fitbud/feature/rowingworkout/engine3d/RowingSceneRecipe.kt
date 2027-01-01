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
    val sunDirX: Float = 0.56f,
    val sunDirY: Float = -0.50f,
    val sunDirZ: Float = -0.66f,
    val sunColorHex: String = "#FFF0D4",
    val sunGlowHex: String = "#FFE4B5",
    val sunIntensity: Float = 152_000f,
    val iblIntensity: Float = 8_500f,
    val shadowFar: Float = 85.0f,
    val shadowNormalBias: Float = 0.06f,
    val shadowConstantBias: Float = 0.0004f,
    val contrast: Float = 1.08f,
    val saturation: Float = 1.10f,
    val skyZenithHex: String = "#A9C7DC",
    val skyHorizonHex: String = "#F2E6D0",
    val fogColorHex: String = "#EFE3CC",
    val fogDistance: Float = 150.0f,
    val fogDensity: Float = 0.00055f,
    val fogMaxOpacity: Float = 0.45f,
    val cloudLightHex: String = "#FFF9EE",
    val cloudShadowHex: String = "#BDC8D4",
    val cloudCover: Float = 0.22f,
    val meadowLowHex: String = "#5D6E30",
    val meadowHighHex: String = "#828F46",
    val shoreColorHex: String = "#5B4732",
    val rockLitHex: String = "#ABA094",
    val rockShadeHex: String = "#6E7784",
    val snowHex: String = "#F1ECE3",
    val mtnStartDist: Float = 36.0f,
    val mtnHeightScale: Float = 0.64f,
    val snowStartY: Float = 30.0f,
    val snowEndY: Float = 50.0f,
    val mtnStartY: Float = 6.0f,
    val mtnEndY: Float = 14.0f,
    val pineLitHex: String = "#5A7434",
    val pineTopHex: String = "#708B42",
    val pineUnderHex: String = "#23381D",
    val trunkHex: String = "#4A321F",
    val boulderTopHex: String = "#9C968E",
    val boulderSideHex: String = "#616770",
    val portalWoodHex: String = "#6E4A2E",
    val portalAccentHex: String = "#4F341F",
    val buoyHex: String = "#DF542A",
    val portalAheadDist: Float = 58.0f,
    val pineMinBankOffset: Float = 4.8f,
    val pineBaseScale: Float = 0.88f,
    val buoySpacing: Float = 26.0f,
    val buoyInsetFromBank: Float = 1.6f,
    val deepWaterHex: String = "#29585C",
    val shallowWaterHex: String = "#477876",
    val foamHex: String = "#DAE7E6",
    val reflectionMinMix: Float = 0.28f,
    val reflectionMaxMix: Float = 0.76f,
    val waveDistortion: Float = 0.55f,
    val fresnelPower: Float = 1.75f,
    val shoreFoamWidth: Float = 0.38f,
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
