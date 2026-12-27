package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.DailyCoachAction
import com.fitbud.core.domain.analytics.DailyCoachRecommendation
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.components.KineticGlassCard
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular

/**
 * Kinetic Ribbon AI Bio-Coach card (`UI-0006` / `CHG-0030`).
 */
@Composable
fun HomeDailyCoachCard(
    recommendation: DailyCoachRecommendation,
    onActionClick: (DailyCoachAction) -> Unit,
    readiness: ReadinessSnapshot? = null,
    suggestionTitle: String? = null,
    isRefreshingSuggestion: Boolean = false,
    onRefreshSuggestion: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val violetWash = ext.violetSecondary.copy(alpha = 0.10f)
    val badgeScore = recommendation.readinessScore ?: readiness?.score

    KineticGlassCard(
        modifier = modifier,
        backgroundColor = violetWash,
        borderColor = ext.violetSecondary.copy(alpha = 0.34f),
    ) {
        CoachHeaderRow(readinessScore = badgeScore, accent = ext.violetSecondary)
        Text(
            text = suggestionTitle ?: recommendation.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ext.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendation.rationale,
            style = MaterialTheme.typography.bodySmall,
            color = ext.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        CoachActionsRow(
            ctaLabel = recommendation.ctaLabel,
            isRefreshing = isRefreshingSuggestion,
            onPrimaryClick = { onActionClick(recommendation.action) },
            onRefreshClick = onRefreshSuggestion,
        )
    }
}

@Composable
private fun CoachActionsRow(
    ctaLabel: String,
    isRefreshing: Boolean,
    onPrimaryClick: () -> Unit,
    onRefreshClick: (() -> Unit)?,
) {
    val ext = FitBudThemeTokens.extended
    val pillBrush = Brush.horizontalGradient(listOf(ext.violetSecondary, ext.violetSecondary.copy(alpha = 0.78f)))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = FitBudDimens.TouchMin)
                    .clip(RoundedCornerShape(FitBudDimens.CornerFull))
                    .background(pillBrush)
                    .clickable(onClick = onPrimaryClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ctaLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd),
            )
        }
        onRefreshClick?.let { refresh ->
            OutlinedButton(
                onClick = refresh,
                enabled = !isRefreshing,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                border = BorderStroke(1.dp, ext.borderHighlight),
            ) {
                Text(text = if (isRefreshing) "..." else "Cambiar", color = ext.inkPrimary)
            }
        }
    }
}

@Composable
private fun CoachHeaderRow(
    readinessScore: Int?,
    accent: Color,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = FitBudIcons.AiSparkle,
                contentDescription = null,
                tint = accent,
            )
            Text(
                text = "AI BIO-COACH",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        readinessScore?.let { score ->
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = ext.mintPrimary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ext.mintPrimary.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "Readiness $score%",
                    modifier =
                        Modifier.padding(
                            horizontal = FitBudDimens.SpaceSm,
                            vertical = FitBudDimens.SpaceXs,
                        ),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = ext.mintPrimary,
                )
            }
        }
    }
}
