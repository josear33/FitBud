package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.DailyCoachAction
import com.fitbud.core.domain.analytics.DailyCoachRecommendation
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular

/**
 * Unified Hero Daily Coach card (`CHG-0026` / `CHG-0028` / `TASK-0012`).
 * Merges readiness score, deterministic daily recommendation, and suggestion switcher in one card.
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
    val accent = coachAccentColor(recommendation.action)
    val badgeScore = recommendation.readinessScore ?: readiness?.score
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            CoachHeaderRow(readinessScore = badgeScore, accent = accent)
            Text(
                text = suggestionTitle ?: recommendation.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = recommendation.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            readiness?.summaryText?.takeIf { it.isNotBlank() }?.let { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
            }
            CoachActionsRow(
                ctaLabel = recommendation.ctaLabel,
                accent = accent,
                isRefreshing = isRefreshingSuggestion,
                onPrimaryClick = { onActionClick(recommendation.action) },
                onRefreshClick = onRefreshSuggestion,
            )
        }
    }
}

@Composable
private fun CoachActionsRow(
    ctaLabel: String,
    accent: Color,
    isRefreshing: Boolean,
    onPrimaryClick: () -> Unit,
    onRefreshClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPrimaryClick,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
        ) {
            Text(
                text = ctaLabel,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.BackgroundDark,
            )
        }
        onRefreshClick?.let { refresh ->
            OutlinedButton(
                onClick = refresh,
                enabled = !isRefreshing,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
            ) {
                Text(text = if (isRefreshing) "..." else "Cambiar")
            }
        }
    }
}

@Composable
private fun CoachHeaderRow(
    readinessScore: Int?,
    accent: Color,
) {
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
                imageVector = FitBudIcons.Train,
                contentDescription = null,
                tint = accent,
            )
            Text(
                text = "COACH DIARIO",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
        readinessScore?.let { score ->
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent),
            ) {
                Text(
                    text = "Readiness $score",
                    modifier =
                        Modifier.padding(
                            horizontal = FitBudDimens.SpaceSm,
                            vertical = FitBudDimens.SpaceXs,
                        ),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
    }
}

private fun coachAccentColor(action: DailyCoachAction): Color =
    when (action) {
        DailyCoachAction.ONBOARDING_OR_IMPORT_HEVY -> FitBudColors.SecondaryTeal
        DailyCoachAction.ACTIVE_RECOVERY -> FitBudColors.WarmupAmber
        DailyCoachAction.UPPER_BODY_OR_ZONE2_ROW -> FitBudColors.Zone2Emerald
        DailyCoachAction.PROGRESSIVE_STRENGTH_OR_INTERVAL_ROW -> FitBudColors.PrimaryEmerald
    }
