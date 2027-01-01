@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RadarAxisPoint(
    val label: String,
    val normalizedValue: Float,
    val rawLabel: String = "",
)

data class DonutSlice(
    val label: String,
    val value: Double,
    val color: Color,
)

data class BiomarkerCardSpec(
    val title: String,
    val unit: String,
    val latestValue: String,
    val avgValue: String,
    val deltaLabel: String? = null,
    val statusTag: String? = null,
    val points: List<ChartBarBucket> = emptyList(),
    val accentColor: Color,
)

/**
 * 6-axis spider/radar chart in Meridian architectural ink style (`CHG-0039`).
 */
@Composable
fun MeridianRadarChart(
    axes: List<RadarAxisPoint>,
    title: String,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = title.uppercase(),
                headerRight = "${axes.size} EJES",
                bodyPadding = PaddingValues(14.dp),
            ),
    ) {
        if (axes.size < 3) {
            Text(
                text = "Completa más sesiones para construir tu perfil equilibrado.",
                fontSize = 12.sp,
                color = ext.inkSecondary,
            )
            return@MeridianFieldModule
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RadarCanvasPlot(axes = axes)
            RadarAxisLegend(axes = axes)
        }
    }
}

@Composable
private fun RadarCanvasPlot(axes: List<RadarAxisPoint>) {
    val ext = FitBudThemeTokens.extended
    Box(modifier = Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(182.dp)) {
            val count = axes.size
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.42f
            listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                val ringPath = Path()
                for (i in 0 until count) {
                    val angle = ((i.toFloat() / count) * 2.0 * PI) - (PI / 2.0)
                    val pt =
                        Offset(
                            center.x + (cos(angle) * maxR * ring).toFloat(),
                            center.y + (sin(angle) * maxR * ring).toFloat(),
                        )
                    if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                }
                ringPath.close()
                drawPath(ringPath, color = ext.borderSubtle, style = Stroke(width = 1.2.dp.toPx()))
            }
            val dataPath = Path()
            val vertices = mutableListOf<Offset>()
            axes.forEachIndexed { i, axis ->
                val angle = ((i.toFloat() / count) * 2.0 * PI) - (PI / 2.0)
                val spokeEnd =
                    Offset(
                        center.x + (cos(angle) * maxR).toFloat(),
                        center.y + (sin(angle) * maxR).toFloat(),
                    )
                drawLine(ext.borderSubtle, center, spokeEnd, strokeWidth = 1.dp.toPx())
                val v = axis.normalizedValue.coerceIn(0.08f, 1f)
                val pt =
                    Offset(
                        center.x + (cos(angle) * maxR * v).toFloat(),
                        center.y + (sin(angle) * maxR * v).toFloat(),
                    )
                vertices.add(pt)
                if (i == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
            }
            dataPath.close()
            drawPath(dataPath, color = ext.glacierFjord.copy(alpha = 0.28f))
            drawPath(dataPath, color = ext.glacierFjord, style = Stroke(width = 2.4.dp.toPx()))
            vertices.forEach { pt ->
                drawCircle(color = ext.signalPersimmon, radius = 4.dp.toPx(), center = pt)
            }
        }
    }
}

@Composable
private fun RadarAxisLegend(axes: List<RadarAxisPoint>) {
    val ext = FitBudThemeTokens.extended
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        axes.chunked(3).forEach { colAxes ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                colAxes.forEach { axis ->
                    val valueText = axis.rawLabel.ifBlank { "${(axis.normalizedValue * 100).toInt()}%" }
                    Text(
                        text = "${axis.label}: $valueText",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ext.inkPrimary,
                    )
                }
            }
        }
    }
}

/**
 * Donut distribution chart with centered headline KPI and horizontal legend (`CHG-0039`).
 */
@Composable
fun MeridianDonutChart(
    slices: List<DonutSlice>,
    centerValue: String,
    centerLabel: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val validSlices = slices.filter { it.value > 0.0 }
    val total = validSlices.sumOf { it.value }.coerceAtLeast(1.0)
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = title.uppercase(),
                headerRight = "${validSlices.size} TIPOS",
                bodyPadding = PaddingValues(14.dp),
            ),
    ) {
        if (validSlices.isEmpty()) {
            Text(
                text = "Sin sesiones en el periodo seleccionado.",
                fontSize = 12.sp,
                color = ext.inkSecondary,
            )
            return@MeridianFieldModule
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DonutRingBox(validSlices, total, centerValue, centerLabel)
            DonutLegendList(validSlices, total, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun DonutRingBox(
    validSlices: List<DonutSlice>,
    total: Double,
    centerValue: String,
    centerLabel: String,
) {
    val ext = FitBudThemeTokens.extended
    Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(124.dp)) {
            val strokeW = 20.dp.toPx()
            val inset = strokeW * 0.5f
            val arcSize = Size(size.width - strokeW, size.height - strokeW)
            var startDeg = -90f
            validSlices.forEach { slice ->
                val sweep = ((slice.value / total) * 360.0).toFloat()
                drawArc(
                    color = slice.color,
                    startAngle = startDeg,
                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                )
                startDeg += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                fontFamily = DisplayFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
            Text(
                text = centerLabel,
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
        }
    }
}

@Composable
private fun DonutLegendList(
    validSlices: List<DonutSlice>,
    total: Double,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        validSlices.forEach { slice ->
            val pct = ((slice.value / total) * 100.0).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(slice.color))
                Text(
                    text = slice.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.inkPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$pct%",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkSecondary,
                )
            }
        }
    }
}

/**
 * Compact vertical histogram card (`L–D` weekday frequency, `RPE` intensity distribution, etc.).
 */
@Composable
fun MeridianHistogramChart(
    bars: List<ChartBarBucket>,
    title: String,
    unitLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val maxVal = bars.maxOfOrNull { it.value }?.takeIf { it > 0.0 } ?: 1.0
    val sumVal = bars.sumOf { it.value }
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = title.uppercase(),
                headerRight = "${sumVal.toInt()} $unitLabel".uppercase(),
                bodyPadding = PaddingValues(12.dp),
            ),
    ) {
        if (bars.isEmpty() || bars.all { it.value <= 0.0 }) {
            Text(
                text = "Sin datos suficientes en este periodo.",
                fontSize = 12.sp,
                color = ext.inkSecondary,
            )
            return@MeridianFieldModule
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HistogramBarsCanvas(bars = bars, maxVal = maxVal, accentColor = accentColor)
            HistogramLabelsRow(bars = bars)
        }
    }
}

@Composable
private fun HistogramBarsCanvas(
    bars: List<ChartBarBucket>,
    maxVal: Double,
    accentColor: Color,
) {
    val ext = FitBudThemeTokens.extended
    Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
        val count = bars.size
        val slotW = size.width / count.toFloat()
        val barW = (slotW * 0.62f).coerceAtLeast(8.dp.toPx())
        bars.forEachIndexed { idx, bucket ->
            val frac = (bucket.value / maxVal).toFloat().coerceIn(0f, 1f)
            val h = (size.height - 6.dp.toPx()) * frac
            val x = slotW * idx + (slotW - barW) / 2f
            drawRoundRect(
                color = ext.surfaceRecessedTrack,
                topLeft = Offset(x, 0f),
                size = Size(barW, size.height),
                cornerRadius = CornerRadius(6f, 6f),
            )
            if (h > 1f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
        }
    }
}

@Composable
private fun HistogramLabelsRow(bars: List<ChartBarBucket>) {
    val ext = FitBudThemeTokens.extended
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        bars.forEach { bucket ->
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (bucket.value > 0.0) bucket.value.toInt().toString() else "·",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ext.inkPrimary,
                )
                Text(
                    text = bucket.label,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    color = ext.inkSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Precision biomarker trend card for `Progreso → Cuerpo` (`FCR`, `VFC`, `SpO₂`, `Sueño`, `VO₂ Máx`, `Kcal`).
 */
@Composable
fun MeridianBiomarkerTrendCard(
    spec: BiomarkerCardSpec,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = spec.title.uppercase(),
                headerRight = spec.statusTag,
                headerRightColor = spec.accentColor,
                bodyPadding = PaddingValues(12.dp),
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BiomarkerSummaryHeader(spec = spec)
            if (spec.points.size >= 2) {
                BiomarkerSparkline(points = spec.points, accentColor = spec.accentColor)
            }
        }
    }
}

@Composable
private fun BiomarkerSummaryHeader(spec: BiomarkerCardSpec) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = spec.latestValue,
                fontFamily = DisplayFontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)),
            )
            Text(
                text = spec.unit,
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "PROM ${spec.avgValue}",
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
            spec.deltaLabel?.let { delta ->
                Text(
                    text = delta,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.accentColor,
                )
            }
        }
    }
}

@Composable
private fun BiomarkerSparkline(
    points: List<ChartBarBucket>,
    accentColor: Color,
) {
    val ext = FitBudThemeTokens.extended
    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val span = (maxV - minV).takeIf { it > 0.001 } ?: 1.0
    Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
        val line = Path()
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val pts =
            points.mapIndexed { idx, bucket ->
                val yNorm = ((bucket.value - minV) / span).toFloat().coerceIn(0f, 1f)
                Offset(idx * stepX, size.height - 6.dp.toPx() - yNorm * (size.height - 14.dp.toPx()))
            }
        pts.forEachIndexed { idx, p ->
            if (idx == 0) line.moveTo(p.x, p.y) else line.lineTo(p.x, p.y)
        }
        drawPath(
            line,
            color = accentColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
        pts.forEach { p -> drawCircle(accentColor, radius = 3.2.dp.toPx(), center = p) }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().label, fontFamily = MonoFontFamily, fontSize = 8.5.sp, color = ext.inkDim)
        Text(points.last().label, fontFamily = MonoFontFamily, fontSize = 8.5.sp, color = ext.inkDim)
    }
}
