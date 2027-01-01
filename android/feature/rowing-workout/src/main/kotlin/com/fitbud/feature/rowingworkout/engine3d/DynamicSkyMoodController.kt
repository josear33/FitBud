@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.MaterialInstance

enum class WorkoutSkyPhase {
    WARMUP,
    MAIN_WORK,
    PEAK_INTERVAL,
    COOLDOWN,
}

private data class PhaseModulator(
    val zenithScaleR: Float,
    val zenithScaleG: Float,
    val zenithScaleB: Float,
    val horizonScaleR: Float,
    val horizonScaleG: Float,
    val horizonScaleB: Float,
    val sunGlowScale: Float,
    val sunScale: Float,
    val sunElevDelta: Float,
    val waterDeepScale: Float,
    val waterShallowScale: Float,
    val cloudCoverOffset: Float,
    val shimmerBoost: Float,
)

/**
 * Biome-aware subtle solar & water mood modulator (`CHG-0033` / `UI-0005 v5.0.0`).
 * Anchors all sky, fog, and water uniforms to the active [Rowing3DBiome]'s canonical palette so
 * `MAIN_WORK` preserves 100% of the reference biome colors while `WARMUP`, `PEAK_INTERVAL`, and
 * `COOLDOWN` apply a subtle atmospheric variation (`<= 14%`) with zero per-frame allocations.
 */
class DynamicSkyMoodController(
    initialPhase: WorkoutSkyPhase = WorkoutSkyPhase.MAIN_WORK,
    initialBiome: Rowing3DBiome = Rowing3DBiome.ALPINE_LAKE,
) {
    private var activeBiome: Rowing3DBiome = initialBiome
    private var baseCfg: FilamentBiomeConfig = filamentBiomeConfig(initialBiome)
    private var mod: PhaseModulator = modulatorFor(initialPhase)

    var currentPhase: WorkoutSkyPhase = initialPhase
        private set

    private val targetZenith = FloatArray(3)
    private val targetHorizon = FloatArray(3)
    private val targetFog = FloatArray(3)
    private val targetSunGlow = FloatArray(3)
    private val targetSun = FloatArray(3)
    private val targetSunDir = FloatArray(3)
    private val targetCloudLight = FloatArray(3)
    private val targetCloudShadow = FloatArray(3)
    private val targetDeep = FloatArray(3)
    private val targetShallow = FloatArray(3)
    private val targetFoam = FloatArray(3)
    private var targetCloudCover: Float = baseCfg.cloudCover
    private var targetShimmer: Float = baseCfg.urbanShimmer

    val zenithColor = FloatArray(3)
    val horizonColor = FloatArray(3)
    val fogColor = FloatArray(3)
    val sunGlowColor = FloatArray(3)
    val sunColor = FloatArray(3)
    val sunDir = FloatArray(3)
    val cloudLightColor = FloatArray(3)
    val cloudShadowColor = FloatArray(3)
    val deepColor = FloatArray(3)
    val shallowColor = FloatArray(3)
    val foamColor = FloatArray(3)

    var cloudCover: Float = baseCfg.cloudCover
        private set
    var urbanShimmer: Float = baseCfg.urbanShimmer
        private set

    init {
        recomputeTargets()
        snapCurrentToTargets()
    }

    fun setBiome(biome: Rowing3DBiome) {
        activeBiome = biome
        baseCfg = filamentBiomeConfig(biome)
        recomputeTargets()
        snapCurrentToTargets()
    }

    fun setTargetPhase(phase: WorkoutSkyPhase) {
        if (currentPhase == phase) return
        currentPhase = phase
        mod = modulatorFor(phase)
        recomputeTargets()
    }

    fun step(dtSeconds: Float) {
        val t = (dtSeconds.coerceIn(0f, 0.25f) * INTERP_RATE).coerceIn(0f, 1f)
        lerpVec3(zenithColor, targetZenith, t, 0f, 1f)
        lerpVec3(horizonColor, targetHorizon, t, 0f, 1f)
        lerpVec3(fogColor, targetFog, t, 0f, 1f)
        lerpVec3(sunGlowColor, targetSunGlow, t, 0f, 1f)
        lerpVec3(sunColor, targetSun, t, 0f, 1f)
        lerpVec3(sunDir, targetSunDir, t, -1f, 1f)
        lerpVec3(cloudLightColor, targetCloudLight, t, 0f, 1f)
        lerpVec3(cloudShadowColor, targetCloudShadow, t, 0f, 1f)
        lerpVec3(deepColor, targetDeep, t, 0f, 1f)
        lerpVec3(shallowColor, targetShallow, t, 0f, 1f)
        lerpVec3(foamColor, targetFoam, t, 0f, 1f)
        cloudCover = lerpScalar(cloudCover, targetCloudCover, t).coerceIn(0f, 1f)
        urbanShimmer = lerpScalar(urbanShimmer, targetShimmer, t).coerceIn(0f, 1f)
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
        setVec3IfPresent(mat, "sunGlowColor", sunGlowColor)
        setVec3IfPresent(mat, "sunDir", sunDir)
        if (mat.material.hasParameter("urbanShimmer")) {
            mat.setParameter("urbanShimmer", urbanShimmer)
        }
    }

    fun applyToPropMaterial(mat: MaterialInstance) {
        setVec3IfPresent(mat, "sunDir", sunDir)
        setVec3IfPresent(mat, "sunGlowColor", sunGlowColor)
    }

    private fun recomputeTargets() {
        val c = baseCfg
        val m = mod
        setScaledRgb(targetZenith, c.zenithColor, m.zenithScaleR, m.zenithScaleG, m.zenithScaleB)
        setScaledRgb(targetHorizon, c.horizonColor, m.horizonScaleR, m.horizonScaleG, m.horizonScaleB)
        setScaledRgb(targetFog, c.fogColor, m.horizonScaleR, m.horizonScaleG, m.horizonScaleB)
        setScaledRgb(targetSunGlow, c.sunGlowColor, m.sunGlowScale, m.sunGlowScale * 0.98f, m.sunGlowScale * 0.95f)
        setScaledRgb(targetSun, c.sunColor, m.sunScale, m.sunScale, m.sunScale * 0.98f)
        setScaledRgb(targetCloudLight, c.cloudLightColor, m.horizonScaleR, m.horizonScaleG, m.horizonScaleB)
        setScaledRgb(targetCloudShadow, c.cloudShadowColor, m.zenithScaleR, m.zenithScaleG, m.zenithScaleB)
        setScaledRgb(targetDeep, c.deepWaterColor, m.waterDeepScale, m.waterDeepScale, m.waterDeepScale)
        setScaledRgb(targetShallow, c.shallowWaterColor, m.waterShallowScale, m.waterShallowScale, m.waterShallowScale)
        setScaledRgb(targetFoam, c.foamColor, m.horizonScaleR, m.horizonScaleG, m.horizonScaleB)

        val sunY = (-c.sunDirection.y + m.sunElevDelta).coerceIn(0.16f, 0.85f)
        val toSun = Vec3(-c.sunDirection.x, sunY, -c.sunDirection.z).normalized()
        targetSunDir[0] = toSun.x
        targetSunDir[1] = toSun.y
        targetSunDir[2] = toSun.z

        targetCloudCover = (c.cloudCover + m.cloudCoverOffset).coerceIn(0.10f, 0.65f)
        targetShimmer = (c.urbanShimmer + m.shimmerBoost).coerceIn(0f, 1f)
    }

    private fun snapCurrentToTargets() {
        targetZenith.copyInto(zenithColor)
        targetHorizon.copyInto(horizonColor)
        targetFog.copyInto(fogColor)
        targetSunGlow.copyInto(sunGlowColor)
        targetSun.copyInto(sunColor)
        targetSunDir.copyInto(sunDir)
        targetCloudLight.copyInto(cloudLightColor)
        targetCloudShadow.copyInto(cloudShadowColor)
        targetDeep.copyInto(deepColor)
        targetShallow.copyInto(shallowColor)
        targetFoam.copyInto(foamColor)
        cloudCover = targetCloudCover
        urbanShimmer = targetShimmer
    }

    companion object {
        private const val INTERP_RATE = 0.90f
    }
}

private fun setScaledRgb(
    out: FloatArray,
    base: Rgb,
    sr: Float,
    sg: Float,
    sb: Float,
) {
    out[0] = (base.r * sr).coerceIn(0f, 1f)
    out[1] = (base.g * sg).coerceIn(0f, 1f)
    out[2] = (base.b * sb).coerceIn(0f, 1f)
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
    minV: Float,
    maxV: Float,
) {
    out[0] = (out[0] + (target[0] - out[0]) * alpha).coerceIn(minV, maxV)
    out[1] = (out[1] + (target[1] - out[1]) * alpha).coerceIn(minV, maxV)
    out[2] = (out[2] + (target[2] - out[2]) * alpha).coerceIn(minV, maxV)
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

private val WARMUP_MOD =
    PhaseModulator(
        zenithScaleR = 0.97f,
        zenithScaleG = 0.96f,
        zenithScaleB = 0.95f,
        horizonScaleR = 1.04f,
        horizonScaleG = 0.98f,
        horizonScaleB = 0.94f,
        sunGlowScale = 1.05f,
        sunScale = 1.00f,
        sunElevDelta = -0.05f,
        waterDeepScale = 0.96f,
        waterShallowScale = 0.98f,
        cloudCoverOffset = 0.03f,
        shimmerBoost = 0.08f,
    )

private val MAIN_WORK_MOD =
    PhaseModulator(
        zenithScaleR = 1.00f,
        zenithScaleG = 1.00f,
        zenithScaleB = 1.00f,
        horizonScaleR = 1.00f,
        horizonScaleG = 1.00f,
        horizonScaleB = 1.00f,
        sunGlowScale = 1.00f,
        sunScale = 1.00f,
        sunElevDelta = 0.00f,
        waterDeepScale = 1.00f,
        waterShallowScale = 1.00f,
        cloudCoverOffset = 0.00f,
        shimmerBoost = 0.00f,
    )

private val PEAK_MOD =
    PhaseModulator(
        zenithScaleR = 0.95f,
        zenithScaleG = 0.97f,
        zenithScaleB = 1.02f,
        horizonScaleR = 1.03f,
        horizonScaleG = 0.97f,
        horizonScaleB = 0.93f,
        sunGlowScale = 1.08f,
        sunScale = 1.04f,
        sunElevDelta = 0.04f,
        waterDeepScale = 0.95f,
        waterShallowScale = 1.04f,
        cloudCoverOffset = -0.03f,
        shimmerBoost = 0.22f,
    )

private val COOLDOWN_MOD =
    PhaseModulator(
        zenithScaleR = 0.88f,
        zenithScaleG = 0.89f,
        zenithScaleB = 0.93f,
        horizonScaleR = 0.98f,
        horizonScaleG = 0.93f,
        horizonScaleB = 0.90f,
        sunGlowScale = 1.03f,
        sunScale = 0.96f,
        sunElevDelta = -0.08f,
        waterDeepScale = 0.90f,
        waterShallowScale = 0.93f,
        cloudCoverOffset = 0.04f,
        shimmerBoost = 0.14f,
    )

private fun modulatorFor(phase: WorkoutSkyPhase): PhaseModulator =
    when (phase) {
        WorkoutSkyPhase.WARMUP -> WARMUP_MOD
        WorkoutSkyPhase.MAIN_WORK -> MAIN_WORK_MOD
        WorkoutSkyPhase.PEAK_INTERVAL -> PEAK_MOD
        WorkoutSkyPhase.COOLDOWN -> COOLDOWN_MOD
    }
