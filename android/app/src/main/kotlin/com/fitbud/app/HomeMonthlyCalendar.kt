@file:Suppress("MagicNumber")

package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class CalendarDayCell(
    val dayOfMonth: Int,
    val isToday: Boolean,
    val sessionCount: Int,
    val hasRowing: Boolean,
    val hasStrength: Boolean,
    val sessionTitles: List<String>,
)

data class MonthlyCalendarModel(
    val monthLabel: String,
    val leadingEmptySlots: Int,
    val days: List<CalendarDayCell>,
    val workoutDaysCount: Int,
)

fun buildMonthlyCalendarModel(
    sessions: List<WorkoutSessionEntity>,
    yearMonth: YearMonth = YearMonth.now(),
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): MonthlyCalendarModel {
    val sessionsByDay =
        sessions.groupBy { session ->
            Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(zoneId).toLocalDate()
        }
    val daysInMonth = yearMonth.lengthOfMonth()
    val leadingEmptySlots = yearMonth.atDay(1).dayOfWeek.value - 1
    val cells =
        (1..daysInMonth).map { day ->
            val date = yearMonth.atDay(day)
            val daySessions = sessionsByDay[date].orEmpty()
            CalendarDayCell(
                dayOfMonth = day,
                isToday = date == today,
                sessionCount = daySessions.size,
                hasRowing = daySessions.any { it.modality == WorkoutModality.ROWING.name },
                hasStrength = daySessions.any { it.modality == WorkoutModality.STRENGTH.name },
                sessionTitles = daySessions.map { it.title.ifBlank { it.modality } },
            )
        }
    val monthName =
        yearMonth.month.getDisplayName(TextStyle.FULL, Locale("es", "ES"))
            .replaceFirstChar { it.uppercase() }
    return MonthlyCalendarModel(
        monthLabel = "$monthName ${yearMonth.year}",
        leadingEmptySlots = leadingEmptySlots,
        days = cells,
        workoutDaysCount = cells.count { it.sessionCount > 0 },
    )
}

@Composable
fun CurrentMonthCalendarCard(
    sessions: List<WorkoutSessionEntity>,
    modifier: Modifier = Modifier,
) {
    val model = remember(sessions) { buildMonthlyCalendarModel(sessions) }
    var selectedDay by remember(model) { mutableStateOf<CalendarDayCell?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = model.monthLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "${model.workoutDaysCount} días con entrenamiento",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CalendarWeekdayHeader()
            CalendarWeeksGrid(
                model = model,
                selectedDay = selectedDay,
                onSelectDay = { cell ->
                    selectedDay = if (selectedDay?.dayOfMonth == cell.dayOfMonth) null else cell
                },
            )
            selectedDay?.takeIf { it.sessionCount > 0 }?.let { day ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(FitBudDimens.CornerSm),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "Día ${day.dayOfMonth}: ${day.sessionTitles.distinct().joinToString(" · ")}",
                        modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarWeekdayHeader() {
    val labels = listOf("L", "M", "X", "J", "V", "S", "D")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEach { day ->
            Text(
                text = day,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalendarWeeksGrid(
    model: MonthlyCalendarModel,
    selectedDay: CalendarDayCell?,
    onSelectDay: (CalendarDayCell) -> Unit,
) {
    val slots: List<CalendarDayCell?> =
        List(model.leadingEmptySlots) { null } + model.days
    val weeks = slots.chunked(7)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 7) {
                    val cell = week.getOrNull(col)
                    if (cell == null) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        CalendarDayBadge(
                            cell = cell,
                            isSelected = selectedDay?.dayOfMonth == cell.dayOfMonth,
                            onClick = { onSelectDay(cell) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayBadge(
    cell: CalendarDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasWorkout = cell.sessionCount > 0
    val shape = RoundedCornerShape(8.dp)
    val bgColor =
        if (hasWorkout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = dayTextColor(hasWorkout = hasWorkout, isToday = cell.isToday)
    val borderColor = dayBorderColor(isToday = cell.isToday, isSelected = isSelected)
    val borderMod = borderColor?.let { Modifier.border(1.5.dp, it, shape) } ?: Modifier
    val hasMultiBadge = cell.sessionCount > 1 || (cell.hasRowing && cell.hasStrength)
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(shape)
                .background(bgColor.copy(alpha = if (hasWorkout) 1f else 0.5f))
                .then(borderMod)
                .clickable(enabled = hasWorkout, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = if (hasWorkout || cell.isToday) FontWeight.Bold else FontWeight.Normal,
                color = textColor,
            )
            if (hasMultiBadge) {
                Box(
                    modifier =
                        Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimary),
                )
            }
        }
    }
}

@Composable
private fun dayTextColor(
    hasWorkout: Boolean,
    isToday: Boolean,
) = when {
    hasWorkout -> MaterialTheme.colorScheme.onPrimary
    isToday -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun dayBorderColor(
    isToday: Boolean,
    isSelected: Boolean,
) = when {
    isToday -> MaterialTheme.colorScheme.secondary
    isSelected -> MaterialTheme.colorScheme.primary
    else -> null
}
