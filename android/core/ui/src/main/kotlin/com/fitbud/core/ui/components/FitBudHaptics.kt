@file:Suppress("MatchingDeclarationName")

package com.fitbud.core.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

enum class FitBudHapticEvent {
    NUMERIC_TICK,
    SET_COMPLETED,
    PR_ACHIEVED,
    REST_FINISHED,
    BLOCK_CHANGE,
}

/**
 * Unified haptic vocabulary across strength, rowing, and UI interactions (`CHG-0029` / `TASK-0016`).
 */
fun performFitBudHaptic(
    haptic: HapticFeedback,
    event: FitBudHapticEvent,
) {
    val feedbackType =
        when (event) {
            FitBudHapticEvent.NUMERIC_TICK -> HapticFeedbackType.TextHandleMove
            FitBudHapticEvent.SET_COMPLETED -> HapticFeedbackType.TextHandleMove
            FitBudHapticEvent.PR_ACHIEVED -> HapticFeedbackType.LongPress
            FitBudHapticEvent.REST_FINISHED -> HapticFeedbackType.LongPress
            FitBudHapticEvent.BLOCK_CHANGE -> HapticFeedbackType.LongPress
        }
    haptic.performHapticFeedback(feedbackType)
}
