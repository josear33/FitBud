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
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun ConnectivityStatusPill(
    label: String,
    connected: Boolean,
    accentColor: Color = FitBudThemeTokens.extended.glacierFjord,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val dotColor = if (connected) accentColor else ext.inkDim
    val borderColor = if (connected) accentColor else ext.borderStrong
    val shape = RoundedCornerShape(FitBudDimens.CornerSm)
    Surface(
        modifier =
            modifier
                .border(FitBudDimens.BorderArchitectural, borderColor, shape)
                .semantics { contentDescription = label },
        shape = shape,
        color = ext.surfaceParchment,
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
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MetricReadoutCard(
    label: String,
    value: String,
    unit: String = "",
    containerColor: Color = FitBudThemeTokens.extended.surfaceParchment,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(FitBudDimens.CornerMd)
    Surface(
        modifier = modifier.border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape),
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
                color = ext.inkSecondary,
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
                    color = ext.inkPrimary,
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.inkSecondary,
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
    val ext = FitBudThemeTokens.extended
    val bannerShape = RoundedCornerShape(FitBudDimens.CornerLg)
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = FitBudDimens.TouchMin)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, bannerShape)
                .clickable(onClick = onResumeClick)
                .semantics { contentDescription = "Reanudar sesión activa $title" },
        color = ext.pineInk,
        shape = bannerShape,
        tonalElevation = 0.dp,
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
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$elapsedText · $liveMetricText",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = Color(0xFFA5B8B0),
                    maxLines = 1,
                )
            }
            Text(
                text = "ABRIR →",
                style = MaterialTheme.typography.labelLarge,
                color = ext.electricLichen,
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
