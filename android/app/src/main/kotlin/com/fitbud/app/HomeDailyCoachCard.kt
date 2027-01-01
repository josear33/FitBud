@file:Suppress("MagicNumber")

package com.fitbud.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.analytics.DailyCoachAction
import com.fitbud.core.domain.analytics.DailyCoachRecommendation
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianPerforatedTicket
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.components.MeridianTicketStubSpec
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily

private data class CoachTicketSpec(
    val estMinutes: String,
    val stubBadge: String,
    val stampText: String,
)

private fun resolveCoachTicketSpec(
    action: DailyCoachAction,
    score: Int?,
): CoachTicketSpec =
    when (action) {
        DailyCoachAction.ACTIVE_RECOVERY ->
            CoachTicketSpec("25", "ZONA 2", score?.let { "LISTO $it%" } ?: "AI COACH")
        DailyCoachAction.ONBOARDING_OR_IMPORT_HEVY ->
            CoachTicketSpec("05", "CSV", score?.let { "LISTO $it%" } ?: "AI COACH")
        else ->
            CoachTicketSpec("45", "5 EJ.", score?.let { "LISTO $it%" } ?: "AI COACH")
    }

/**
 * FitBud Meridian Perforated Expedition Pass for AI Bio-Coach daily guidance (`UI-0007` §4.4).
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
    val spec = resolveCoachTicketSpec(recommendation.action, recommendation.readinessScore ?: readiness?.score)

    MeridianPerforatedTicket(
        modifier = modifier,
        stub = MeridianTicketStubSpec("PASE HOY", spec.estMinutes, "MINUTOS", spec.stubBadge),
    ) {
        CoachTicketHeader(stampText = spec.stampText)
        Text(
            text = suggestionTitle ?: recommendation.title,
            fontFamily = DisplayFontFamily,
            fontSize = 16.5.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendation.rationale,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = ext.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        CoachTicketFooter(
            ctaLabel = recommendation.ctaLabel,
            isRefreshing = isRefreshingSuggestion,
            onPrimaryClick = { onActionClick(recommendation.action) },
            onRefreshClick = onRefreshSuggestion,
        )
    }
}

@Composable
private fun CoachTicketHeader(stampText: String) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "RECOMENDACIÓN DE HOY",
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkSecondary,
        )
        MeridianStampBadge(text = stampText, style = MeridianStampStyle.PERSIMMON)
    }
}

@Composable
private fun CoachTicketFooter(
    ctaLabel: String,
    isRefreshing: Boolean,
    onPrimaryClick: () -> Unit,
    onRefreshClick: (() -> Unit)?,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onRefreshClick != null) {
            Text(
                text = if (isRefreshing) "CALCULANDO..." else "↻ CAMBIAR",
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkSecondary,
                modifier = Modifier.clickable(enabled = !isRefreshing, onClick = onRefreshClick),
            )
        } else {
            Text(
                text = "RPE OBJ. 8.0",
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
        }
        MeridianKeycapButton(
            label = "${ctaLabel.uppercase()} →",
            onClick = onPrimaryClick,
            style = MeridianKeycapStyle.PERSIMMON,
        )
    }
}
