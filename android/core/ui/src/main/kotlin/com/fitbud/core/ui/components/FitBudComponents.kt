@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.labelForHeartRateZone
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun ConnectivityStatusPill(
    label: String,
    connected: Boolean,
    accentColor: Color = FitBudColors.PrimaryEmerald,
    modifier: Modifier = Modifier,
) {
    val dotColor = if (connected) accentColor else FitBudColors.ZoneBelowMuted
    Surface(
        modifier = modifier.semantics { contentDescription = label },
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        color = FitBudColors.SurfaceElevatedDark,
        tonalElevation = 2.dp,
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
                text = label,
                style = MaterialTheme.typography.labelMedium,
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
                .border(1.dp, zoneColor.copy(alpha = 0.65f), RoundedCornerShape(FitBudDimens.CornerFull))
                .semantics { contentDescription = "Frecuencia cardíaca $label" },
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        color = zoneColor.copy(alpha = 0.18f),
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
    containerColor: Color = FitBudColors.SurfaceDark,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = FitBudColors.TextSecondaryDark,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = FitBudColors.TextPrimaryDark,
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = FitBudColors.TextSecondaryDark,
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
                .clip(RoundedCornerShape(FitBudDimens.CornerSm))
                .background(FitBudColors.SurfaceElevatedDark),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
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
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = FitBudDimens.TouchMin)
                .clickable(onClick = onResumeClick)
                .semantics { contentDescription = "Reanudar sesión activa $title" },
        color = FitBudColors.SurfaceElevatedDark,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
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
                    color = FitBudColors.PrimaryEmerald,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$elapsedText · $liveMetricText",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = FitBudColors.TextSecondaryDark,
                    maxLines = 1,
                )
            }
            Text(
                text = "Abrir →",
                style = MaterialTheme.typography.labelLarge,
                color = FitBudColors.PrimaryEmerald,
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
