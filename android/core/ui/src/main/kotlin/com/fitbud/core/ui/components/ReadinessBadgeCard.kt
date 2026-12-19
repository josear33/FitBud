@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.ReadinessLevel
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular

@Composable
fun ReadinessBadgeCard(
    snapshot: ReadinessSnapshot,
    modifier: Modifier = Modifier,
) {
    val accent =
        when (snapshot.recoveryLevel) {
            ReadinessLevel.OPTIMAL -> MaterialTheme.colorScheme.primary
            ReadinessLevel.MODERATE -> MaterialTheme.colorScheme.secondary
            ReadinessLevel.LOW -> FitBudColors.AlertDark
        }
    val levelLabel =
        when (snapshot.recoveryLevel) {
            ReadinessLevel.OPTIMAL -> "ÓPTIMO"
            ReadinessLevel.MODERATE -> "MODERADO"
            ReadinessLevel.LOW -> "RECUPERACIÓN"
        }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReadinessRing(score = snapshot.score, accent = accent)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXxs),
            ) {
                ReadinessHeaderRow(levelLabel = levelLabel, acwr = snapshot.acwr, accent = accent)
                Text(
                    text = snapshot.summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReadinessHeaderRow(
    levelLabel: String,
    acwr: Double,
    accent: androidx.compose.ui.graphics.Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Preparación · $levelLabel",
            style = MaterialTheme.typography.titleMedium,
            color = accent,
        )
        Surface(
            shape = RoundedCornerShape(FitBudDimens.CornerXs),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = "ACWR ${"%.2f".format(acwr)}",
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReadinessRing(
    score: Int,
    accent: androidx.compose.ui.graphics.Color,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val sweep = (score.coerceIn(0, 100) / 100f) * 360f
    Box(
        modifier = Modifier.size(60.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(60.dp)) {
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$score",
            style = MaterialTheme.typography.titleLarge.tabular(),
            color = accent,
        )
    }
}
