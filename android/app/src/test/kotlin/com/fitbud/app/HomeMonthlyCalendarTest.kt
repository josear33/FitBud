package com.fitbud.app

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.WorkoutModality
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class HomeMonthlyCalendarTest {
    @Test
    fun `marks workout days, today indicator, and Monday-first offset accurately`() {
        val utc = ZoneOffset.UTC
        val dec2026 = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 7)

        val dec2Start = LocalDate.of(2026, 12, 2).atTime(18, 0).toInstant(utc).toEpochMilli()
        val dec7Start = LocalDate.of(2026, 12, 7).atTime(9, 30).toInstant(utc).toEpochMilli()
        val novStart = LocalDate.of(2026, 11, 30).atTime(18, 0).toInstant(utc).toEpochMilli()

        val sessions =
            listOf(
                session("s1", WorkoutModality.STRENGTH.name, "Lunes!", dec2Start),
                session("s2", WorkoutModality.ROWING.name, "Nordic 2K", dec7Start),
                session("s3", WorkoutModality.STRENGTH.name, "Prev Month", novStart),
            )

        val model = buildMonthlyCalendarModel(sessions, yearMonth = dec2026, today = today, zoneId = utc)
        // Dec 1, 2026 is Tuesday -> Monday-first leading empty slots = 1
        assertEquals(1, model.leadingEmptySlots)
        assertEquals(31, model.days.size)
        assertEquals(2, model.workoutDaysCount)

        val day2 = model.days[1]
        assertEquals(2, day2.dayOfMonth)
        assertEquals(1, day2.sessionCount)
        assertTrue(day2.hasStrength)
        assertFalse(day2.isToday)

        val day7 = model.days[6]
        assertEquals(7, day7.dayOfMonth)
        assertTrue(day7.isToday)
        assertEquals(1, day7.sessionCount)
        assertTrue(day7.hasRowing)

        val day10 = model.days[9]
        assertEquals(0, day10.sessionCount)
    }

    private fun session(
        id: String,
        modality: String,
        title: String,
        startedAt: Long,
    ): WorkoutSessionEntity =
        WorkoutSessionEntity(
            sessionId = id,
            modality = modality,
            title = title,
            startedAtUtcMillis = startedAt,
            updatedAtUtcMillis = startedAt,
        )
}
