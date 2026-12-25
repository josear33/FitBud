@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import com.google.android.filament.MaterialInstance

enum class WorkoutSkyPhase {
    WARMUP,
    MAIN_WORK,
    PEAK_INTERVAL,
    COOLDOWN,
}

internal data class SkyMoodPreset(
    val zenithColor: FloatArray,
    val horizonColor: FloatArray,
    val sunGlowColor: FloatArray,
    val sunColor: FloatArray,
    val sunDir: FloatArray,
    val cloudLightColor: FloatArray,
    val cloudShadowColor: FloatArray,
    val cloudCover: Float,
    val deepColor: FloatArray,
    val shallowColor: FloatArray,
    val foamColor: FloatArray,
    val urbanShimmer: Float,
)

/**
 * Zero-allocation dynamic solar & water mood interpolator (`CHG-0027` / `TASK-0011`).
 * Interpolates existing uniforms of `sky_clouds.mat` and `water_pbr.mat` using preallocated
 * `FloatArray(3)` buffers so zero heap allocations occur in the Filament frame loop.
 */
class DynamicSkyMoodController(
    initialPhase: WorkoutSkyPhase = WorkoutSkyPhase.WARMUP,
) {
    private var targetPreset: SkyMoodPreset = presetForPhase(initialPhase)
    var currentPhase: WorkoutSkyPhase = initialPhase
        private set

    val zenithColor = targetPreset.zenithColor.copyOf()
    val horizonColor = targetPreset.horizonColor.copyOf()
    val sunGlowColor = targetPreset.sunGlowColor.copyOf()
    val sunColor = targetPreset.sunColor.copyOf()
    val sunDir = targetPreset.sunDir.copyOf()
    val cloudLightColor = targetPreset.cloudLightColor.copyOf()
    val cloudShadowColor = targetPreset.cloudShadowColor.copyOf()
    val deepColor = targetPreset.deepColor.copyOf()
    val shallowColor = targetPreset.shallowColor.copyOf()
    val foamColor = targetPreset.foamColor.copyOf()

    var cloudCover: Float = targetPreset.cloudCover
        private set
    var urbanShimmer: Float = targetPreset.urbanShimmer
        private set

    fun setTargetPhase(phase: WorkoutSkyPhase) {
        if (currentPhase == phase) return
        currentPhase = phase
        targetPreset = presetForPhase(phase)
    }

    fun step(dtSeconds: Float) {
        val t = (dtSeconds.coerceIn(0f, 0.25f) * INTERP_RATE).coerceIn(0f, 1f)
        lerpVec3(zenithColor, targetPreset.zenithColor, t)
        lerpVec3(horizonColor, targetPreset.horizonColor, t)
        lerpVec3(sunGlowColor, targetPreset.sunGlowColor, t)
        lerpVec3(sunColor, targetPreset.sunColor, t)
        lerpVec3(sunDir, targetPreset.sunDir, t)
        lerpVec3(cloudLightColor, targetPreset.cloudLightColor, t)
        lerpVec3(cloudShadowColor, targetPreset.cloudShadowColor, t)
        lerpVec3(deepColor, targetPreset.deepColor, t)
        lerpVec3(shallowColor, targetPreset.shallowColor, t)
        lerpVec3(foamColor, targetPreset.foamColor, t)
        cloudCover = lerpScalar(cloudCover, targetPreset.cloudCover, t).coerceIn(0f, 1f)
        urbanShimmer = lerpScalar(urbanShimmer, targetPreset.urbanShimmer, t).coerceIn(0f, 1f)
    }

    fun applyToSkyMaterial(mat: MaterialInstance) {
        setVec3IfPresent(mat, "zenithColor", zenithColor)
        setVec3IfPresent(mat, "horizonColor", horizonColor)
        setVec3IfPresent(mat, "sunGlowColor", sunGlowColor)
        setVec3IfPresent(mat, "sunColor", sunColor)
        setVec3IfPresent(mat, "sunDir", sunDir)
        setVec3IfPresent(mat, "cloudLightColor", cloudLightColor)
        setVec3IfPresent(mat, "cloudShadowColor", cloudShadowColor)
        if (mat.material.hasParameter("cloudCover")) {
            mat.setParameter("cloudCover", cloudCover)
        }
    }

    fun applyToWaterMaterial(mat: MaterialInstance) {
        setVec3IfPresent(mat, "deepColor", deepColor)
        setVec3IfPresent(mat, "shallowColor", shallowColor)
        setVec3IfPresent(mat, "foamColor", foamColor)
        if (mat.material.hasParameter("urbanShimmer")) {
            mat.setParameter("urbanShimmer", urbanShimmer)
        }
    }

    companion object {
        private const val INTERP_RATE = 0.85f
    }
}

private fun lerpScalar(
    current: Float,
    target: Float,
    alpha: Float,
): Float = current + (target - current) * alpha

private fun lerpVec3(
    out: FloatArray,
    target: FloatArray,
    alpha: Float,
) {
    out[0] = (out[0] + (target[0] - out[0]) * alpha).coerceIn(-1f, 1f)
    out[1] = (out[1] + (target[1] - out[1]) * alpha).coerceIn(-1f, 1f)
    out[2] = (out[2] + (target[2] - out[2]) * alpha).coerceIn(-1f, 1f)
}

private fun setVec3IfPresent(
    mat: MaterialInstance,
    name: String,
    vec: FloatArray,
) {
    if (mat.material.hasParameter(name)) {
        mat.setParameter(name, vec[0], vec[1], vec[2])
    }
}

private val WARMUP_PRESET =
    SkyMoodPreset(
        zenithColor = floatArrayOf(0.24f, 0.36f, 0.62f),
        horizonColor = floatArrayOf(0.95f, 0.66f, 0.48f),
        sunGlowColor = floatArrayOf(1.0f, 0.72f, 0.42f),
        sunColor = floatArrayOf(1.0f, 0.90f, 0.72f),
        sunDir = floatArrayOf(0.35f, 0.22f, -0.91f),
        cloudLightColor = floatArrayOf(1.0f, 0.86f, 0.74f),
        cloudShadowColor = floatArrayOf(0.56f, 0.48f, 0.60f),
        cloudCover = 0.42f,
        deepColor = floatArrayOf(0.08f, 0.22f, 0.36f),
        shallowColor = floatArrayOf(0.26f, 0.46f, 0.58f),
        foamColor = floatArrayOf(0.96f, 0.92f, 0.86f),
        urbanShimmer = 0.2f,
    )

private val MAIN_WORK_PRESET =
    SkyMoodPreset(
        zenithColor = floatArrayOf(0.16f, 0.44f, 0.82f),
        horizonColor = floatArrayOf(0.66f, 0.82f, 0.96f),
        sunGlowColor = floatArrayOf(0.98f, 0.94f, 0.82f),
        sunColor = floatArrayOf(1.0f, 0.98f, 0.90f),
        sunDir = floatArrayOf(0.28f, 0.58f, -0.76f),
        cloudLightColor = floatArrayOf(0.98f, 0.98f, 0.96f),
        cloudShadowColor = floatArrayOf(0.62f, 0.70f, 0.82f),
        cloudCover = 0.35f,
        deepColor = floatArrayOf(0.05f, 0.28f, 0.46f),
        shallowColor = floatArrayOf(0.14f, 0.54f, 0.68f),
        foamColor = floatArrayOf(0.94f, 0.98f, 1.0f),
        urbanShimmer = 0.1f,
    )

private val PEAK_INTERVAL_PRESET =
    SkyMoodPreset(
        zenithColor = floatArrayOf(0.32f, 0.22f, 0.46f),
        horizonColor = floatArrayOf(0.98f, 0.46f, 0.28f),
        sunGlowColor = floatArrayOf(1.0f, 0.54f, 0.22f),
        sunColor = floatArrayOf(1.0f, 0.82f, 0.52f),
        sunDir = floatArrayOf(0.45f, 0.16f, -0.88f),
        cloudLightColor = floatArrayOf(1.0f, 0.68f, 0.48f),
        cloudShadowColor = floatArrayOf(0.40f, 0.26f, 0.42f),
        cloudCover = 0.58f,
        deepColor = floatArrayOf(0.10f, 0.16f, 0.30f),
        shallowColor = floatArrayOf(0.36f, 0.30f, 0.42f),
        foamColor = floatArrayOf(1.0f, 0.86f, 0.78f),
        urbanShimmer = 0.75f,
    )

private val COOLDOWN_PRESET =
    SkyMoodPreset(
        zenithColor = floatArrayOf(0.08f, 0.14f, 0.32f),
        horizonColor = floatArrayOf(0.34f, 0.42f, 0.64f),
        sunGlowColor = floatArrayOf(0.68f, 0.62f, 0.86f),
        sunColor = floatArrayOf(0.90f, 0.88f, 0.98f),
        sunDir = floatArrayOf(0.18f, 0.12f, -0.97f),
        cloudLightColor = floatArrayOf(0.76f, 0.74f, 0.88f),
        cloudShadowColor = floatArrayOf(0.22f, 0.26f, 0.44f),
        cloudCover = 0.48f,
        deepColor = floatArrayOf(0.04f, 0.10f, 0.22f),
        shallowColor = floatArrayOf(0.14f, 0.26f, 0.42f),
        foamColor = floatArrayOf(0.84f, 0.88f, 0.96f),
        urbanShimmer = 0.9f,
    )

private fun presetForPhase(phase: WorkoutSkyPhase): SkyMoodPreset =
    when (phase) {
        WorkoutSkyPhase.WARMUP -> WARMUP_PRESET
        WorkoutSkyPhase.MAIN_WORK -> MAIN_WORK_PRESET
        WorkoutSkyPhase.PEAK_INTERVAL -> PEAK_INTERVAL_PRESET
        WorkoutSkyPhase.COOLDOWN -> COOLDOWN_PRESET
    }
