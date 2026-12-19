package com.fitbud.core.domain.strength

object RestTimerReducer {
    fun start(
        exerciseId: String,
        seconds: Int,
        restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS,
    ): RestTimerState =
        if (seconds <= 0) {
            RestTimerState.Idle
        } else {
            RestTimerState.Running(
                exerciseId = exerciseId,
                totalSeconds = seconds,
                remainingSeconds = seconds,
                restKind = restKind,
            )
        }

    fun tick(
        current: RestTimerState,
        elapsedSeconds: Int = 1,
    ): RestTimerState =
        when (current) {
            is RestTimerState.Running -> {
                val updated = (current.remainingSeconds - elapsedSeconds.coerceAtLeast(0)).coerceAtLeast(0)
                if (updated == 0) {
                    RestTimerState.Finished(current.exerciseId, current.restKind)
                } else {
                    current.copy(remainingSeconds = updated)
                }
            }

            RestTimerState.Idle, is RestTimerState.Finished -> current
        }

    fun adjust(
        current: RestTimerState,
        deltaSeconds: Int,
    ): RestTimerState =
        when (current) {
            is RestTimerState.Running -> {
                val updatedRemaining = (current.remainingSeconds + deltaSeconds).coerceAtLeast(0)
                if (updatedRemaining == 0) {
                    RestTimerState.Finished(current.exerciseId, current.restKind)
                } else {
                    val updatedTotal = maxOf(current.totalSeconds, updatedRemaining)
                    current.copy(
                        totalSeconds = updatedTotal,
                        remainingSeconds = updatedRemaining,
                    )
                }
            }

            RestTimerState.Idle, is RestTimerState.Finished -> current
        }

    fun skip(): RestTimerState = RestTimerState.Idle
}
