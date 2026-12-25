package com.fitbud.core.domain.programs

enum class HybridWorkoutState {
    ROWING_BLOCK,
    TRANSITION_READY,
    STRENGTH_BLOCK,
    COMPLETED,
}

data class HybridBlockSnapshot(
    val currentState: HybridWorkoutState,
    val targetMeters: Double,
    val accumulatedMeters: Double,
    val cadenceSpm: Double,
    val zeroCadenceSeconds: Double,
    val remainingBlocks: Int = 1,
)

data class HybridTransitionResult(
    val nextState: HybridWorkoutState,
    val audioCueText: String? = null,
    val autoTransitioned: Boolean = false,
)

/**
 * Pure JVM deterministic state machine for guided hybrid Rowing + Strength workouts (`CHG-0027`).
 * Advances hands-free when rowing reaches `>= 95%` of target and stays at `0 spm` for `>= 5 s`.
 */
object HybridWorkoutEngine {
    private const val COMPLETION_THRESHOLD_RATIO = 0.95
    private const val ZERO_CADENCE_HOLD_SECONDS = 5.0
    private const val RESUME_CADENCE_SPM = 12.0
    private const val ZERO_CADENCE_EPSILON = 0.5

    fun evaluate(snapshot: HybridBlockSnapshot): HybridTransitionResult =
        when (snapshot.currentState) {
            HybridWorkoutState.ROWING_BLOCK -> evaluateRowingBlock(snapshot)
            HybridWorkoutState.TRANSITION_READY -> evaluateTransitionReady(snapshot)
            HybridWorkoutState.STRENGTH_BLOCK ->
                HybridTransitionResult(nextState = HybridWorkoutState.STRENGTH_BLOCK)
            HybridWorkoutState.COMPLETED ->
                HybridTransitionResult(nextState = HybridWorkoutState.COMPLETED)
        }

    fun advanceAfterStrengthBlock(remainingBlocksAfterCurrent: Int): HybridTransitionResult =
        if (remainingBlocksAfterCurrent > 0) {
            HybridTransitionResult(
                nextState = HybridWorkoutState.TRANSITION_READY,
                audioCueText = "Bloque de fuerza completado. Retoma la remada cuando estés listo.",
                autoTransitioned = false,
            )
        } else {
            HybridTransitionResult(
                nextState = HybridWorkoutState.COMPLETED,
                audioCueText = "Sesión híbrida completada. Buen trabajo.",
                autoTransitioned = false,
            )
        }

    private fun evaluateRowingBlock(snapshot: HybridBlockSnapshot): HybridTransitionResult {
        val ratio = if (snapshot.targetMeters > 0.0) snapshot.accumulatedMeters / snapshot.targetMeters else 0.0
        val reachedThreshold = ratio >= COMPLETION_THRESHOLD_RATIO
        val isStopped = snapshot.cadenceSpm <= ZERO_CADENCE_EPSILON
        val heldLongEnough = snapshot.zeroCadenceSeconds >= ZERO_CADENCE_HOLD_SECONDS
        return if (reachedThreshold && isStopped && heldLongEnough) {
            HybridTransitionResult(
                nextState = HybridWorkoutState.STRENGTH_BLOCK,
                audioCueText = "Objetivo de remo completado. Pasa a tu estación de fuerza.",
                autoTransitioned = true,
            )
        } else {
            HybridTransitionResult(nextState = HybridWorkoutState.ROWING_BLOCK)
        }
    }

    private fun evaluateTransitionReady(snapshot: HybridBlockSnapshot): HybridTransitionResult =
        if (snapshot.cadenceSpm >= RESUME_CADENCE_SPM) {
            HybridTransitionResult(
                nextState = HybridWorkoutState.ROWING_BLOCK,
                audioCueText = "De vuelta en el agua. Mantén el ritmo.",
                autoTransitioned = true,
            )
        } else {
            HybridTransitionResult(nextState = HybridWorkoutState.TRANSITION_READY)
        }
}
