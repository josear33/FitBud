@file:Suppress("MagicNumber")

package com.fitbud.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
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
    val shortMonthLabel: String,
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
    val esLocale = Locale("es", "ES")
    val monthFull =
        yearMonth.month.getDisplayName(TextStyle.FULL, esLocale).replaceFirstChar { it.uppercase() }
    val monthShort =
        yearMonth.month.getDisplayName(TextStyle.SHORT, esLocale).trimEnd('.').uppercase()
    return MonthlyCalendarModel(
        monthLabel = "$monthFull ${yearMonth.year}",
        shortMonthLabel = "$monthShort · ${yearMonth.year}",
        leadingEmptySlots = leadingEmptySlots,
        days = cells,
        workoutDaysCount = cells.count { it.sessionCount > 0 },
    )
}

/**
 * Right column tile of the `01 · INICIO` asymmetric Bento grid: 7-column Punch-Card monthly matrix (`UI-0007`).
 */
@Composable
fun CurrentMonthCalendarCard(
    sessions: List<WorkoutSessionEntity>,
    modifier: Modifier = Modifier,
) {
    val model = remember(sessions) { buildMonthlyCalendarModel(sessions) }
    var selectedDay by remember(model) { mutableStateOf<CalendarDayCell?>(null) }

    MeridianFieldModule(
        modifier = modifier.fillMaxHeight(),
        config =
            MeridianModuleConfig(
                headerLeft = model.shortMonthLabel,
                headerRight = "${model.workoutDaysCount} SES.",
                bodyPadding = PaddingValues(horizontal = 9.dp, vertical = 9.dp),
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
                PunchWeekdayHeader()
                PunchMatrixWeeks(
                    model = model,
                    onSelectDay = { cell ->
                        selectedDay = if (selectedDay?.dayOfMonth == cell.dayOfMonth) null else cell
                    },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                selectedDay?.takeIf { it.sessionCount > 0 }?.let { day ->
                    Text(
                        text = "DÍA ${day.dayOfMonth}: ${day.sessionTitles.distinct().joinToString(" · ")}",
                        fontFamily = MonoFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FitBudThemeTokens.extended.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PunchLegendRow()
            }
        }
    }
}

@Composable
private fun PunchWeekdayHeader() {
    val ext = FitBudThemeTokens.extended
    val labels = listOf("L", "M", "X", "J", "V", "S", "D")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkDim,
            )
        }
    }
}

@Composable
private fun PunchMatrixWeeks(
    model: MonthlyCalendarModel,
    onSelectDay: (CalendarDayCell) -> Unit,
) {
    val slots: List<CalendarDayCell?> = List(model.leadingEmptySlots) { null } + model.days
    val weeks = slots.chunked(7)
    Column(verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (col in 0 until 7) {
                    val cell = week.getOrNull(col)
                    if (cell == null) {
                        Spacer(modifier = Modifier.weight(1f).height(21.dp))
                    } else {
                        PunchDaySquare(
                            cell = cell,
                            onClick = { onSelectDay(cell) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private data class PunchSquarePalette(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val isDual: Boolean,
)

@Composable
private fun resolvePunchSquarePalette(cell: CalendarDayCell): PunchSquarePalette {
    val ext = FitBudThemeTokens.extended
    val isActive = cell.isToday || cell.sessionCount > 0
    val isDual = cell.hasStrength && cell.hasRowing && !cell.isToday
    val bg =
        when {
            cell.isToday -> ext.electricLichen
            cell.hasStrength && !cell.hasRowing -> ext.signalPersimmon
            cell.hasRowing && !cell.hasStrength -> ext.glacierFjord
            else -> ext.surfaceParchmentWarm
        }
    val fg =
        if (cell.isToday) {
            Color(0xFF11241E)
        } else if (cell.sessionCount > 0) {
            Color.White
        } else {
            ext.inkPrimary
        }
    val border = if (isActive) ext.borderStrong else ext.borderSubtle
    return PunchSquarePalette(bg = bg, fg = fg, border = border, isDual = isDual)
}

@Composable
private fun PunchDaySquare(
    cell: CalendarDayCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(5.dp)
    val palette = resolvePunchSquarePalette(cell)
    val dualMod =
        if (palette.isDual) {
            Modifier.drawBehind {
                val tri =
                    Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(0f, size.height)
                        close()
                    }
                drawRect(ext.glacierFjord)
                drawPath(tri, ext.signalPersimmon)
            }
        } else {
            Modifier
        }

    Box(
        modifier =
            modifier
                .height(21.dp)
                .clip(shape)
                .background(palette.bg)
                .then(dualMod)
                .border(1.dp, palette.border, shape)
                .clickable(enabled = cell.sessionCount > 0, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cell.dayOfMonth.toString(),
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = if (cell.isToday || cell.sessionCount > 0) FontWeight.ExtraBold else FontWeight.Bold,
            color = palette.fg,
        )
    }
}

@Composable
private fun PunchLegendRow() {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendDotItem(label = "FUERZA", color = ext.signalPersimmon)
        LegendDotItem(label = "REMO", color = ext.glacierFjord)
        LegendDotItem(label = "HOY", color = ext.electricLichen)
    }
}

@Composable
private fun LegendDotItem(
    label: String,
    color: Color,
) {
    val ext = FitBudThemeTokens.extended
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier =
                Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
                    .border(1.dp, ext.borderStrong, RoundedCornerShape(2.dp)),
        )
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkSecondary,
        )
    }
}
