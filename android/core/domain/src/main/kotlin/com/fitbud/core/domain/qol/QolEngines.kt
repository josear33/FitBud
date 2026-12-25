package com.fitbud.core.domain.qol

data class SupersetEntryRef(
    val entryId: String,
    val supersetGroupId: String?,
    val hasPendingSets: Boolean,
)

/**
 * Pure JVM engine resolving automatic focus transitions across supersets and pending exercises
 * (`CHG-0029` / `TASK-0016`).
 */
object SupersetFocusEngine {
    fun nextPendingEntryIndex(
        entries: List<SupersetEntryRef>,
        completedEntryIndex: Int,
    ): Int? {
        if (entries.isEmpty() || completedEntryIndex !in entries.indices) return null
        val groupId = entries[completedEntryIndex].supersetGroupId
        val partnerIndex =
            groupId?.let { gid ->
                entries.indexOfFirst { ref ->
                    ref.supersetGroupId == gid &&
                        ref.entryId != entries[completedEntryIndex].entryId &&
                        ref.hasPendingSets
                }
            }?.takeIf { it >= 0 }
        return partnerIndex
            ?: entries.withIndex()
                .firstOrNull { (idx, ref) -> idx != completedEntryIndex && ref.hasPendingSets }
                ?.index
    }
}

/**
 * Resolves automatic daytime high-contrast theme (`07:00–18:59`) when enabled (`CHG-0029`).
 */
object DaylightThemeResolver {
    private const val DAY_START_HOUR = 7
    private const val DAY_END_HOUR_INCLUSIVE = 18

    fun shouldUseDayTheme(
        hourOfDay: Int,
        autoDaylightEnabled: Boolean,
    ): Boolean = autoDaylightEnabled && hourOfDay in DAY_START_HOUR..DAY_END_HOUR_INCLUSIVE
}

/**
 * Evaluates whether an interrupted local session draft is still within the recovery window (`60 min`).
 */
object SessionRecoveryEvaluator {
    const val MAX_RECOVERY_WINDOW_MILLIS = 3_600_000L

    fun isRecoverable(
        savedAtUtcMillis: Long,
        nowUtcMillis: Long,
    ): Boolean {
        val elapsed = nowUtcMillis - savedAtUtcMillis
        return savedAtUtcMillis > 0L && elapsed in 0L..MAX_RECOVERY_WINDOW_MILLIS
    }
}
