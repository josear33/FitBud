@file:Suppress("MagicNumber", "MatchingDeclarationName", "LongMethod")

package com.fitbud.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

data class ChartBarBucket(
    val label: String,
    val value: Double,
)

@Composable
fun FitBudTopBar(
    title: String,
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (showBackButton) {
                    MeridianIconKeycap(
                        icon = FitBudIcons.BackChevron,
                        contentDescription = "Volver",
                        onClick = onHomeClick,
                    )
                }
                Text(
                    text = title.uppercase(),
                    fontFamily = DisplayFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = actions,
            )
        }
        HorizontalDivider(thickness = FitBudDimens.BorderArchitectural, color = ext.borderStrong.copy(alpha = 0.2f))
    }
}

@Composable
fun CancelWorkoutDialog(
    onSaveAndCancel: () -> Unit,
    onDiscard: () -> Unit,
    onKeepTraining: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    AlertDialog(
        onDismissRequest = onKeepTraining,
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        containerColor = ext.surfaceParchment,
        title = {
            Text(
                "¿Cancelar entrenamiento en curso?",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        },
        text = {
            Text(
                text = "Puedes guardar las métricas registradas hasta ahora en tu historial o descartar la sesión.",
                color = ext.inkSecondary,
            )
        },
        confirmButton = {
            Button(
                onClick = onSaveAndCancel,
                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                colors = ButtonDefaults.buttonColors(containerColor = ext.pineInk, contentColor = ext.electricLichen),
            ) {
                Text("Guardar y salir", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(onClick = onKeepTraining) {
                    Text("Seguir", color = ext.inkPrimary)
                }
                OutlinedButton(
                    onClick = onDiscard,
                    shape = RoundedCornerShape(FitBudDimens.CornerSm),
                ) {
                    Text("Descartar", color = ext.danger)
                }
            }
        },
    )
}

/**
 * Topographic smooth spline chart in Glacier Fjord (`#158086`) over a `-45°` diagonal hatched area
 * with a Signal Persimmon peak callout tag (`UI-0007` §4.4).
 */
@Composable
fun MeridianVolumeSplineChart(
    title: String,
    unitLabel: String,
    buckets: List<ChartBarBucket>,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val rawMax = buckets.maxOfOrNull { it.value } ?: 0.0
    val hasData = buckets.any { it.value > 0.0 }
    val peakIndex = buckets.indexOfFirst { it.value == rawMax && rawMax > 0.0 }

    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = title.uppercase(),
                headerRight = unitLabel.uppercase(),
                headerRightColor = ext.glacierFjord,
                bodyPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
            ),
    ) {
        if (!hasData) {
            Box(
                modifier = Modifier.fillMaxWidth().height(92.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Aún no hay carga registrada en este periodo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary,
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                Canvas(modifier = Modifier.fillMaxWidth().height(96.dp)) {
                    drawSplineWithHatch(
                        buckets = buckets,
                        maxValue = rawMax.coerceAtLeast(1.0),
                        lineColor = ext.glacierFjord,
                        gridColor = ext.borderStrong.copy(alpha = 0.14f),
                        peakIndex = peakIndex,
                        peakRingColor = ext.electricLichen,
                        borderColor = ext.borderStrong,
                    )
                }
                if (peakIndex >= 0) {
                    val peakText = "${rawMax.roundToInt()} $unitLabel"
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .clip(RoundedCornerShape(5.dp))
                                .background(ext.signalPersimmon)
                                .border(1.2.dp, ext.borderStrong, RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "PICO $peakText",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.label.uppercase(),
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = ext.inkSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSplineWithHatch(
    buckets: List<ChartBarBucket>,
    maxValue: Double,
    lineColor: Color,
    gridColor: Color,
    peakIndex: Int,
    peakRingColor: Color,
    borderColor: Color,
) {
    val topPad = 24.dp.toPx()
    val botPad = 6.dp.toPx()
    val usableH = (size.height - topPad - botPad).coerceAtLeast(10f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    for (g in 0..2) {
        val gy = topPad + usableH * (g / 2f)
        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx(), pathEffect = dash)
    }
    if (buckets.size < 2) return
    val stepX = size.width / (buckets.size - 1).toFloat()
    val points =
        buckets.mapIndexed { idx, bucket ->
            val ratio = (bucket.value / maxValue).toFloat().coerceIn(0f, 1f)
            Offset(idx * stepX, topPad + usableH * (1f - ratio))
        }
    val linePath =
        Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) * 0.5f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }
    val fillPath =
        Path().apply {
            addPath(linePath)
            lineTo(points.last().x, topPad + usableH)
            lineTo(points.first().x, topPad + usableH)
            close()
        }
    clipPath(fillPath) {
        drawDiagonalHatch(color = lineColor.copy(alpha = 0.22f), spacingPx = 8.dp.toPx(), strokePx = 1.6.dp.toPx())
    }
    drawPath(linePath, color = lineColor, style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round))
    if (peakIndex in points.indices) {
        val peak = points[peakIndex]
        drawCircle(peakRingColor, radius = 5.5.dp.toPx(), center = peak)
        drawCircle(borderColor, radius = 5.5.dp.toPx(), center = peak, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun MetricBarChart(
    title: String,
    buckets: List<ChartBarBucket>,
    unitLabel: String,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val rawMax = buckets.maxOfOrNull { it.value } ?: 0.0
    val scaleMax = rawMax.coerceAtLeast(1.0)
    val nonZeroAvg = buckets.filter { it.value > 0.0 }.map { it.value }.average().takeIf { !it.isNaN() } ?: 0.0

    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = title.uppercase(),
                headerRight = if (rawMax > 0.0) "MÁX ${rawMax.roundToInt()} $unitLabel" else "SIN DATOS",
                headerRightColor = if (rawMax > 0.0) ext.glacierFjord else ext.inkSecondary,
                bodyPadding = PaddingValues(13.dp),
            ),
    ) {
        if (rawMax <= 0.0) {
            Text(
                text = "Sin registros suficientes para mostrar tendencia.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
            )
        } else {
            Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                if (buckets.isEmpty()) return@Canvas
                if (nonZeroAvg > 0.0) {
                    val avgY = size.height * (1f - (nonZeroAvg / scaleMax).toFloat().coerceIn(0.06f, 0.95f))
                    drawLine(
                        color = ext.signalPersimmon.copy(alpha = 0.72f),
                        start = Offset(0f, avgY),
                        end = Offset(size.width, avgY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    )
                }
                val slotWidth = size.width / buckets.size.toFloat()
                val maxBarPx = 30.dp.toPx()
                val barWidth = (slotWidth * 0.56f).coerceIn(8f, maxBarPx)
                buckets.forEachIndexed { index, bucket ->
                    val fraction =
                        if (bucket.value <= 0.0) 0.04f else (bucket.value / scaleMax).toFloat().coerceIn(0.08f, 1f)
                    val barHeight = size.height * fraction
                    val left = index * slotWidth + (slotWidth - barWidth) * 0.5f
                    val top = size.height - barHeight
                    val aboveRef = bucket.value > 0.0 && bucket.value >= nonZeroAvg
                    drawRoundRect(
                        color = if (aboveRef) ext.glacierFjord else ext.surfaceRecessedTrack,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = ext.borderStrong,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = ext.inkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun VisualHeroBanner(
    title: String,
    subtitle: String,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    MeridianFieldModule(
        modifier = modifier,
        pineDeck = {
            if (!badgeText.isNullOrBlank()) {
                MeridianStampBadge(text = badgeText, style = MeridianStampStyle.LICHEN)
            }
            Text(
                text = title.uppercase(),
                fontFamily = DisplayFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFA5B8B0),
                modifier = Modifier.padding(top = 2.dp),
            )
        },
    )
}
