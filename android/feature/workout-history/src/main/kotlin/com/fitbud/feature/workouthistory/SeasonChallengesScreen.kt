@file:Suppress("MagicNumber")

package com.fitbud.feature.workouthistory

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.analytics.ChallengeStatus
import com.fitbud.core.domain.analytics.SeasonChallengeProgress
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

/**
 * Offline monthly season challenges screen (`CHG-0027` / `TASK-0011`).
 * Completed challenges unlock a shareable PNG badge generated via [ShareCardBitmapRenderer].
 */
@Composable
fun SeasonChallengesScreen(
    challenges: List<SeasonChallengeProgress>,
    onShareBadgeUri: (Uri) -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = FitBudThemeTokens.extended
    val canvasBrush = Brush.verticalGradient(listOf(ext.canvasTop, ext.canvasBottom))
    Column(modifier = modifier.fillMaxSize().background(canvasBrush).safeDrawingPadding()) {
        FitBudTopBar(title = "Desafíos del Mes", onHomeClick = onHomeClick)
        LazyColumn(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
        ) {
            items(challenges, key = { it.definition.challengeId }) { progress ->
                SeasonChallengeCard(
                    progress = progress,
                    onShareBadge = {
                        val badgeSession = buildBadgeSessionEntity(progress)
                        val uri = ShareCardBitmapRenderer.renderToShareUri(context, badgeSession)
                        onShareBadgeUri(uri)
                    },
                )
            }
        }
    }
}

@Composable
private fun SeasonChallengeCard(
    progress: SeasonChallengeProgress,
    onShareBadge: () -> Unit,
) {
    val isCompleted = progress.status == ChallengeStatus.COMPLETED
    val accent = if (isCompleted) FitBudColors.PrimaryEmerald else FitBudColors.SecondaryTeal
    val pct = (progress.progressRatio * 100.0).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            ChallengeCardHeader(
                title = progress.definition.title,
                isCompleted = isCompleted,
                pct = pct,
                accent = accent,
            )
            Text(
                text = progress.definition.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChallengeCardProgressFooter(
                progress = progress,
                accent = accent,
                isCompleted = isCompleted,
                onShareBadge = onShareBadge,
            )
        }
    }
}

@Composable
private fun ChallengeCardHeader(
    title: String,
    isCompleted: Boolean,
    pct: Int,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (isCompleted) "COMPLETADO" else "$pct%",
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.Bold,
            color = accent,
        )
    }
}

@Composable
private fun ChallengeCardProgressFooter(
    progress: SeasonChallengeProgress,
    accent: Color,
    isCompleted: Boolean,
    onShareBadge: () -> Unit,
) {
    LinearProgressIndicator(
        progress = { progress.progressRatio.toFloat().coerceIn(0f, 1f) },
        modifier =
            Modifier
                .fillMaxWidth()
                .height(FitBudDimens.ZoneBarHeight)
                .clip(RoundedCornerShape(FitBudDimens.CornerFull)),
        color = accent,
        trackColor = FitBudColors.SurfaceElevatedDark,
    )
    val currentTxt = progress.currentValue.roundToInt()
    val targetTxt = progress.definition.targetValue.roundToInt()
    Text(
        text = "$currentTxt / $targetTxt ${progress.definition.unitLabel}",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (isCompleted) {
        Button(
            onClick = onShareBadge,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
        ) {
            Text(
                text = "Compartir insignia",
                fontWeight = FontWeight.Bold,
                color = FitBudColors.BackgroundDark,
            )
        }
    }
}

private fun buildBadgeSessionEntity(progress: SeasonChallengeProgress): WorkoutSessionEntity {
    val now = System.currentTimeMillis()
    return WorkoutSessionEntity(
        sessionId = "badge_${progress.definition.challengeId}",
        modality = WorkoutModality.ROWING.name,
        title = progress.definition.title,
        startedAtUtcMillis = now,
        endedAtUtcMillis = now,
        totalDistanceMeters = progress.currentValue,
        updatedAtUtcMillis = now,
    )
}
