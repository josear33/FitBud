@file:Suppress("MagicNumber", "MatchingDeclarationName", "LongMethod")

package com.fitbud.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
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
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            modifier = Modifier.weight(1f),
        ) {
            IconButton(
                onClick = onHomeClick,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) {
                Icon(
                    imageVector = FitBudIcons.Home,
                    contentDescription = "Volver a Inicio",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "fitbud",
                    modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            content = actions,
        )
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("¿Cancelar entrenamiento en curso?", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Text("Puedes guardar las métricas registradas hasta ahora en tu historial o descartar la sesión.")
        },
        confirmButton = {
            Button(
                onClick = onSaveAndCancel,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Guardar y salir", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(onClick = onKeepTraining) {
                    Text("Seguir")
                }
                OutlinedButton(onClick = onDiscard) {
                    Text("Descartar", color = FitBudColors.FailureRed)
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
    val chartShape = RoundedCornerShape(16.dp)
    val barActive = MaterialTheme.colorScheme.primary
    val barEmpty = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, chartShape),
        shape = chartShape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Máx ${maxVal.roundToInt()} $unitLabel",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Canvas(
                modifier = Modifier.fillMaxWidth().height(92.dp),
            ) {
                if (buckets.isEmpty()) return@Canvas
                val slotWidth = size.width / buckets.size.toFloat()
                val barWidth = (slotWidth * 0.56f).coerceAtLeast(8f)
                buckets.forEachIndexed { index, bucket ->
                    val fraction = (bucket.value / maxVal).toFloat().coerceIn(0.06f, 1f)
                    val barHeight = size.height * fraction
                    val left = index * slotWidth + (slotWidth - barWidth) * 0.5f
                    val top = size.height - barHeight
                    val barColor = if (bucket.value > 0.0) barActive else barEmpty
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelMedium.tabular(),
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
    badgeText: String,
    modifier: Modifier = Modifier,
) {
    val heroShape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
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
