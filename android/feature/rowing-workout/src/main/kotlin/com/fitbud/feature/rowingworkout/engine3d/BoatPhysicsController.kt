@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-allocation stroke physics and water-skimming low camera controller (`UI-0005 v5.0.0`):
 * - Drive phase: `0.0..0.34`, recovery phase: `0.34..1.0`
 * - Low editorial camera (`camY ≈ 1.18 m`, `lookTargetY ≈ 1.28 m`) matching the reference framing
 * - Smooth spring-back drag-to-look and adaptive portrait/landscape FOV
 */
class BoatPhysicsController {
    var elapsedSec: Float = 0f
        private set
    var travelZ: Float = -CHUNK_LENGTH * 0.5f
        private set
    var strokePhase: Float = 0f
        private set
    val isDrivePhase: Boolean
        get() = strokePhase < DRIVE_END_PHASE
    var wakeStrength: Float = 0.5f
        private set
    var speedMps: Float = 4.0f
        private set
    var camX: Float = 0f
        private set
    var camY: Float = 1.52f
        private set
    var camZ: Float = travelZ
        private set
    var lookTargetX: Float = 0f
        private set
    var lookTargetY: Float = 1.36f
        private set
    var lookTargetZ: Float = travelZ - 28f
        private set
    var bowOffsetY: Float = -1.12f
        private set
    var bowOffsetZ: Float = -1.55f
        private set
    var bowPitchDeg: Float = 0f
        private set
    var bowRollDeg: Float = 0f
        private set
    var fovBoostDeg: Float = 0f
        private set
    var riverYawRad: Float = 0f
        private set
    var orbitYawRad: Float = 0f
        private set
    var orbitPitchRad: Float = 0f
        private set

    fun adjustLook(
        deltaYawRad: Float,
        deltaPitchRad: Float,
    ) {
        orbitYawRad = (orbitYawRad + deltaYawRad).coerceIn(-0.62f, 0.62f)
        orbitPitchRad = (orbitPitchRad + deltaPitchRad).coerceIn(-0.18f, 0.34f)
    }

    private var snapshotFrozen: Boolean = false

    fun applyDeterministicSnapshot(
        distanceMeters: Float,
        strokePhase: Float,
        aspect: Float,
        recipe: RowingSceneRecipe,
    ) {
        snapshotFrozen = true
        elapsedSec = 0f
        this.strokePhase = strokePhase.coerceIn(0f, 0.999f)
        wakeStrength = 0.35f
        speedMps = 0f
        travelZ = -CHUNK_LENGTH * 0.5f - distanceMeters
        orbitYawRad = 0f
        orbitPitchRad = 0f
        fovBoostDeg = 0f
        val hereX = riverCenterX(travelZ)
        val aheadX = riverCenterX(travelZ - 26f)
        riverYawRad = atan2(aheadX - hereX, 26f)
        camX = hereX
        camY = recipe.camY
        camZ = travelZ
        lookTargetX = hereX + sin(riverYawRad) * 28f
        lookTargetY = recipe.lookTargetY
        lookTargetZ = travelZ - 28f
        bowOffsetY = if (aspect < 0.75f) -1.24f else -1.12f
        bowOffsetZ = -1.55f
        bowPitchDeg = 0f
        bowRollDeg = 0f
    }

    fun step(
        dtSec: Float,
        speedFactor: Float,
        cadenceSpm: Double,
        aspect: Float,
    ) {
        if (snapshotFrozen) return
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        elapsedSec += dt
        val spm = cadenceSpm.toFloat().coerceIn(10f, 44f)
        val cycleFreq = spm / 60f
        strokePhase = (strokePhase + dt * cycleFreq) % 1.0f

        val driveCurve =
            if (isDrivePhase) {
                sin((strokePhase / DRIVE_END_PHASE) * PI.toFloat())
            } else {
                0.28f * (1f - (strokePhase - DRIVE_END_PHASE) / (1f - DRIVE_END_PHASE))
            }
        val sf = speedFactor.coerceIn(0f, 1.6f)
        speedMps = 2.4f + sf * (7.2f + driveCurve * 2.9f)
        wakeStrength = (0.30f + sf * 0.60f + driveCurve * 0.40f).coerceIn(0.15f, 1.35f)
        travelZ -= speedMps * dt

        val returnDecay = exp(-dt * 2.2f)
        orbitYawRad *= returnDecay
        orbitPitchRad *= returnDecay

        val heave = sin(strokePhase * 2f * PI.toFloat()) * 0.026f * sf.coerceAtMost(1.2f)
        val aheadX = riverCenterX(travelZ - 26f)
        val hereX = riverCenterX(travelZ)
        val targetYaw = atan2(aheadX - hereX, 26f)
        riverYawRad += (targetYaw - riverYawRad) * (1f - exp(-dt * 4.5f))

        val recipe = RowingSceneRecipe.currentAlpine()
        camX = hereX
        camY = recipe.camY + heave + orbitPitchRad * 1.25f
        camZ = travelZ
        val totalYaw = riverYawRad + orbitYawRad
        lookTargetX = hereX + sin(totalYaw) * 28f
        lookTargetY = recipe.lookTargetY + orbitPitchRad * 7.8f
        lookTargetZ = travelZ - 28f

        fovBoostDeg = (driveCurve * 0.65f * sf.coerceIn(0.4f, 1.2f)).coerceIn(0f, 0.80f)
        bowOffsetY = if (aspect < 0.75f) -1.24f else -1.12f
        bowOffsetZ = -1.55f
        bowPitchDeg = (driveCurve - 0.35f) * 1.15f
        bowRollDeg = sin(strokePhase * 2f * PI.toFloat()) * 0.45f
    }

    companion object {
        const val DRIVE_END_PHASE = 0.34f
    }
}
