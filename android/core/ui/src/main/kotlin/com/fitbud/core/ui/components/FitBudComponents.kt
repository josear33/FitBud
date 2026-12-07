@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.LocalIsObsidianTheme
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.labelForHeartRateZone
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

/**
 * Technical 20dp grid texture overlay defined by UI-0002 section 2.4.
 */
@Composable
fun Modifier.techGridBackground(): Modifier {
    val gridColor =
        if (LocalIsObsidianTheme.current) {
            FitBudColors.TechGridDark
        } else {
            FitBudColors.TechGridLight
        }
    return drawBehind {
        val stepPx = FitBudDimens.TechGridStep.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
            x += stepPx
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
            y += stepPx
        }
    }
}

@Composable
fun SciFiHudBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(FitBudDimens.CornerMd)
    Surface(
        modifier = modifier.fillMaxWidth().border(1.dp, accentColor, shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            content = content,
        )
    }
}

@Composable
fun ConnectivityStatusPill(
    label: String,
    connected: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val dotColor = if (connected) accentColor else MaterialTheme.colorScheme.outline
    val borderColor =
        if (connected) accentColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(FitBudDimens.CornerSm)
    Surface(
        modifier = modifier.border(1.dp, borderColor, shape).semantics { contentDescription = label },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(FitBudDimens.StatusDotSize)
                        .clip(CircleShape)
                        .background(dotColor),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HeartRateZonePill(
    bpm: Int?,
    zone: HeartRateZone?,
    sourceLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val zoneColor = colorForHeartRateZone(zone)
    val zoneCode = labelForHeartRateZone(zone)
    val bpmText = bpm?.toString() ?: "--"
    val suffix = if (sourceLabel != null) " · $sourceLabel" else ""
    val label = "$bpmText bpm · $zoneCode$suffix"

    Surface(
        modifier =
            modifier
                .border(1.dp, zoneColor.copy(alpha = 0.75f), RoundedCornerShape(FitBudDimens.CornerSm))
                .semantics { contentDescription = "Frecuencia cardíaca $label" },
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = zoneColor.copy(alpha = 0.16f),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = zoneColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MetricReadoutCard(
    label: String,
    value: String,
    unit: String = "",
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        shape = shape,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
fun ZoneDistributionBar(
    zoneDurationsMillis: Map<HeartRateZone, Long>,
    modifier: Modifier = Modifier,
) {
    val zones =
        listOf(
            HeartRateZone.Z1,
            HeartRateZone.Z2,
            HeartRateZone.Z3,
            HeartRateZone.Z4,
            HeartRateZone.Z5,
        )
    val total = zones.sumOf { zoneDurationsMillis[it] ?: 0L }.coerceAtLeast(1L)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(FitBudDimens.ZoneBarHeight)
                .clip(RoundedCornerShape(FitBudDimens.CornerFull))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        zones.forEach { zone ->
            val duration = zoneDurationsMillis[zone] ?: 0L
            if (duration > 0L) {
                val weight = (duration.toFloat() / total.toFloat()).coerceAtLeast(0.04f)
                Box(
                    modifier =
                        Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(FitBudDimens.CornerFull))
                            .background(colorForHeartRateZone(zone)),
                )
            }
        }
    }
}

@Composable
fun ActiveSessionMiniBanner(
    title: String,
    elapsedText: String,
    liveMetricText: String,
    onResumeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bannerShape = RoundedCornerShape(FitBudDimens.CornerFull)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = FitBudDimens.TouchMin)
                .border(1.dp, MaterialTheme.colorScheme.secondary, bannerShape)
                .clickable(onClick = onResumeClick)
                .semantics { contentDescription = "Reanudar sesión activa $title" },
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = bannerShape,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$elapsedText · $liveMetricText",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = "ABRIR →",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

fun formatDurationSeconds(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    val minutes = safeSeconds / 60L
    val seconds = safeSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}

fun formatPaceSecondsPer500m(paceSeconds: Double?): String {
    if (paceSeconds == null || !paceSeconds.isFinite() || paceSeconds <= 0.0) {
        return "--:--"
    }
    val rounded = paceSeconds.roundToInt()
    val minutes = rounded / 60
    val seconds = rounded % 60
    return "%d:%02d".format(minutes, seconds)
}
