package com.fitbud.core.domain.qol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class QolEnginesTest {
    @Test
    fun `superset focus alternates to pending partner before unrelated exercises`() {
        val entries =
            listOf(
                SupersetEntryRef("e1", "groupA", hasPendingSets = true),
                SupersetEntryRef("e2", "groupB", hasPendingSets = true),
                SupersetEntryRef("e3", "groupA", hasPendingSets = true),
            )
        assertEquals(2, SupersetFocusEngine.nextPendingEntryIndex(entries, completedEntryIndex = 0))
        assertEquals(0, SupersetFocusEngine.nextPendingEntryIndex(entries, completedEntryIndex = 2))

        val completedAll = entries.map { it.copy(hasPendingSets = false) }
        assertNull(SupersetFocusEngine.nextPendingEntryIndex(completedAll, completedEntryIndex = 0))
    }

    @Test
    fun `daylight theme resolver switches between 7 and 18 hours when enabled`() {
        assertFalse(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 12, autoDaylightEnabled = false))
        assertFalse(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 6, autoDaylightEnabled = true))
        assertTrue(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 7, autoDaylightEnabled = true))
        assertTrue(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 12, autoDaylightEnabled = true))
        assertTrue(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 18, autoDaylightEnabled = true))
        assertFalse(DaylightThemeResolver.shouldUseDayTheme(hourOfDay = 19, autoDaylightEnabled = true))
    }

    @Test
    fun `session recovery evaluator accepts drafts within 60 minute window`() {
        val now = 1_765_200_000_000L
        assertTrue(SessionRecoveryEvaluator.isRecoverable(now - 600_000L, now))
        val maxWindow = SessionRecoveryEvaluator.MAX_RECOVERY_WINDOW_MILLIS
        assertTrue(SessionRecoveryEvaluator.isRecoverable(now - maxWindow, now))
        assertFalse(SessionRecoveryEvaluator.isRecoverable(now - maxWindow - 1L, now))
        assertFalse(SessionRecoveryEvaluator.isRecoverable(now + 5_000L, now))
        assertFalse(SessionRecoveryEvaluator.isRecoverable(0L, now))
    }
}
