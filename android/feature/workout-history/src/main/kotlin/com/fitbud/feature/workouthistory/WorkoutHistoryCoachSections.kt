@file:Suppress("MagicNumber")

package com.fitbud.feature.workouthistory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.components.BiomarkerCardSpec
import com.fitbud.core.ui.components.DonutSlice
import com.fitbud.core.ui.components.MeridianBiomarkerTrendCard
import com.fitbud.core.ui.components.MeridianCellGrid3
import com.fitbud.core.ui.components.MeridianDonutChart
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianHistogramChart
import com.fitbud.core.ui.components.MeridianMetricCell
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianRadarChart
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

/**
 * Coach-grade KPI strip for `Progreso → Resumen` (`CHG-0039`).
 */
@Composable
internal fun CoachKpiGridCard(
    coach: CoachSummaryAnalytics,
    delta: PeriodComparisonDelta,
    periodTag: String,
) {
    val ext = FitBudThemeTokens.extended
    val deltaStr = delta.volumeDeltaPercent?.let { if (it >= 0) "+$it%" else "$it%" } ?: "—"
    MeridianFieldModule(
        config =
            MeridianModuleConfig(
                headerLeft = "INDICADORES COACH · $periodTag",
                headerRight = "Δ VOL $deltaStr",
                headerRightColor = ext.glacierFjord,
            ),
        content = null,
        footerGrid = {
            MeridianCellGrid3(
                cells =
                    listOf(
                        MeridianMetricCell(
                            value = "%.1f".format(coach.sessionsPerWeek).replace('.', ','),
                            label = "SES / SEM",
                        ),
                        MeridianMetricCell(
                            value = "${coach.avgDurationMinutes} m",
                            label = "DURACIÓN Ø",
                        ),
                        MeridianMetricCell(
                            value = "${coach.consistencyPercent}%",
                            label = "CONSTANCIA",
                        ),
                    ),
                drawTopBorder = false,
            )
        },
    )
}

@Composable
internal fun CoachRadarAndDonutSection(
    coach: CoachSummaryAnalytics,
    totalSessions: Int,
) {
    val ext = FitBudThemeTokens.extended
    val slices =
        listOf(
            DonutSlice("Fuerza", coach.modalitySplit.strengthCount.toDouble(), ext.signalPersimmon),
            DonutSlice("Remo 3D", coach.modalitySplit.rowingCount.toDouble(), ext.glacierFjord),
            DonutSlice("Otros", coach.modalitySplit.otherCardioCount.toDouble(), ext.pineInk),
        )
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        MeridianRadarChart(axes = coach.radarAxes, title = "Perfil de equilibrio (6 ejes)")
        MeridianDonutChart(
            slices = slices,
            centerValue = "$totalSessions",
            centerLabel = "SESIONES",
            title = "Distribución por modalidad",
        )
    }
}

@Composable
internal fun CoachHistogramsSection(coach: CoachSummaryAnalytics) {
    val ext = FitBudThemeTokens.extended
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        MeridianHistogramChart(
            bars = coach.weekdayBuckets,
            title = "Frecuencia por día",
            unitLabel = "ses",
            accentColor = ext.glacierFjord,
        )
        MeridianHistogramChart(
            bars = coach.rpeHistogramBuckets,
            title = "Intensidad percibida (RPE)",
            unitLabel = "ser",
            accentColor = ext.signalPersimmon,
        )
    }
}

/**
 * Metabolic response & Google Health Connect biomarkers section for `Progreso → Cuerpo` (`CHG-0039`).
 */
@Composable
internal fun BiomarkersResponseSection(
    summary: BiomarkerWindowSummary,
    periodTag: String,
    onRefreshHealthConnect: (() -> Unit)?,
) {
    val ext = FitBudThemeTokens.extended
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        MeridianFieldModule(
            config =
                MeridianModuleConfig(
                    headerLeft = "RESPUESTA METABÓLICA · $periodTag",
                    headerRight = summary.metabolicStatus.uppercase(),
                    headerRightColor = ext.glacierFjord,
                    bodyPadding = PaddingValues(12.dp),
                ),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = summary.metabolicAdvice,
                    fontSize = 12.5.sp,
                    color = ext.inkPrimary,
                )
                if (!summary.hasAnyData && onRefreshHealthConnect != null) {
                    Button(
                        onClick = onRefreshHealthConnect,
                        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                    ) {
                        Text(
                            text = "Sincronizar Google Health",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        BiomarkerSeriesGrid(summary = summary)
    }
}

@Composable
private fun BiomarkerSeriesGrid(summary: BiomarkerWindowSummary) {
    val ext = FitBudThemeTokens.extended
    val specs =
        listOf(
            summary.restingHeartRate to
                BiomarkerCardMeta(
                    "Frecuencia cardíaca en reposo (FCR)",
                    "PPM",
                    "ppm",
                    "GOOGLE HEALTH",
                    ext.signalPersimmon,
                    true,
                ),
            summary.hrvRmssd to
                BiomarkerCardMeta("Variabilidad cardíaca (VFC / HRV)", "MS", "ms", "RMSSD", ext.glacierFjord, true),
            summary.spo2Percent to
                BiomarkerCardMeta(
                    "Saturación de oxígeno (SpO₂)",
                    "%",
                    "%",
                    "OXIGENACIÓN",
                    ext.glacierFjord,
                    false,
                ),
            summary.sleepHours to
                BiomarkerCardMeta("Sueño registrado", "H", "h", "RECUPERACIÓN", ext.pineInk, false),
            summary.vo2Max to
                BiomarkerCardMeta(
                    "Capacidad aeróbica (VO₂ Máx)",
                    "ml/kg/min",
                    "",
                    "AERÓBICO",
                    ext.signalPersimmon,
                    false,
                ),
            summary.activeCaloriesKcal to
                BiomarkerCardMeta("Calorías activas", "KCAL", "kcal", "GASTO", ext.signalPersimmon, true),
        )
    val cards = specs.mapNotNull { (series, meta) -> biomarkerCard(series, meta) }
    if (cards.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            cards.forEach { spec -> MeridianBiomarkerTrendCard(spec = spec) }
        }
    }
}

private data class BiomarkerCardMeta(
    val title: String,
    val unit: String,
    val deltaUnit: String,
    val statusTag: String,
    val accentColor: androidx.compose.ui.graphics.Color,
    val integerFormat: Boolean,
)

private fun biomarkerCard(
    series: BiomarkerSeriesSummary,
    meta: BiomarkerCardMeta,
): BiomarkerCardSpec? {
    val latest = series.latest ?: return null
    val avg = series.average ?: latest
    val fmt: (Double) -> String = { v -> if (meta.integerFormat) "${v.roundToInt()}" else "%.1f".format(v) }
    return BiomarkerCardSpec(
        title = meta.title,
        unit = meta.unit,
        latestValue = fmt(latest),
        avgValue = fmt(avg),
        deltaLabel = formatDelta(series.delta, meta.deltaUnit),
        statusTag = meta.statusTag,
        points = series.points,
        accentColor = meta.accentColor,
    )
}

private fun formatDelta(
    delta: Double?,
    unit: String,
): String? {
    val d = delta ?: return null
    val sign = if (d >= 0.0) "+" else ""
    val num = if (kotlin.math.abs(d) >= 10.0) d.roundToInt().toString() else "%.1f".format(d)
    return if (unit.isBlank()) "$sign$num" else "$sign$num $unit"
}
