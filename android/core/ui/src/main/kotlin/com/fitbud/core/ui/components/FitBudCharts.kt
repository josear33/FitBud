@file:Suppress("MagicNumber", "MatchingDeclarationName", "LongMethod")

package com.fitbud.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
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
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = FitBudDimens.SpaceLg, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(FitBudDimens.CornerSm),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier =
                        Modifier
                            .size(FitBudDimens.IconButtonSize)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                ) {
                    IconButton(onClick = onHomeClick) {
                        Icon(
                            imageVector = FitBudIcons.Home,
                            contentDescription = "Volver a Inicio",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(FitBudDimens.CornerXs),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "FITBUD",
                        modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier =
                        Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(6.dp),
                        ),
                ) {
                    Text(
                        text = title.uppercase(),
                        modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
                content = actions,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun CancelWorkoutDialog(
    onSaveAndCancel: () -> Unit,
    onDiscard: () -> Unit,
    onKeepTraining: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeepTraining,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("¿Cancelar entrenamiento en curso?", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Text(
                text = "Puedes guardar las métricas registradas hasta ahora en tu historial o descartar la sesión.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onSaveAndCancel,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Guardar y salir", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(onClick = onKeepTraining) {
                    Text("Seguir", color = MaterialTheme.colorScheme.onSurface)
                }
                OutlinedButton(
                    onClick = onDiscard,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                ) {
                    Text("Descartar", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@Composable
fun MetricBarChart(
    title: String,
    buckets: List<ChartBarBucket>,
    unitLabel: String,
    modifier: Modifier = Modifier,
) {
    val maxVal = buckets.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val nonZeroAvg = buckets.filter { it.value > 0.0 }.map { it.value }.average().takeIf { !it.isNaN() } ?: 0.0
    val chartShape = RoundedCornerShape(FitBudDimens.CornerMd)
    val barActive = MaterialTheme.colorScheme.primary
    val barInactive = MaterialTheme.colorScheme.surfaceContainerHighest
    val barOutline = MaterialTheme.colorScheme.outline
    val targetLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, chartShape),
        shape = chartShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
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
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "MÁX ${maxVal.roundToInt()} $unitLabel",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                if (buckets.isEmpty()) return@Canvas
                if (nonZeroAvg > 0.0) {
                    val avgY = size.height * (1f - (nonZeroAvg / maxVal).toFloat().coerceIn(0.06f, 0.95f))
                    drawLine(
                        color = targetLineColor,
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
                    val fraction = (bucket.value / maxVal).toFloat().coerceIn(0.06f, 1f)
                    val barHeight = size.height * fraction
                    val left = index * slotWidth + (slotWidth - barWidth) * 0.5f
                    val top = size.height - barHeight
                    val aboveRef = bucket.value > 0.0 && bucket.value >= nonZeroAvg
                    drawRoundRect(
                        color = if (aboveRef) barActive else barInactive,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    if (!aboveRef) {
                        drawRoundRect(
                            color = barOutline,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val heroShape = RoundedCornerShape(FitBudDimens.CornerMd)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, heroShape),
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.techGridBackground().padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(FitBudDimens.CornerXs),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = badgeText.uppercase(),
                        modifier =
                            Modifier.padding(
                                horizontal = FitBudDimens.SpaceSm,
                                vertical = FitBudDimens.SpaceXxs,
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
