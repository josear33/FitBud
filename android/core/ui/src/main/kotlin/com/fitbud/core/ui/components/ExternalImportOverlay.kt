package com.fitbud.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

private const val SCRIM_ALPHA = 0.72f
private const val PROGRESS_ANIM_MS = 180
private const val PERCENT_SCALE = 100
private val PROGRESS_BAR_HEIGHT = 8.dp

/**
 * Full-screen non-dismissible overlay that keeps the app dimmed and non-interactive
 * while external workout or measurement data is being imported (`CHG-0037`).
 */
@Composable
fun ExternalImportBlockingOverlay(
    sourceLabel: String,
    stageLabel: String,
    fraction: Float?,
) {
    Dialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        val ext = FitBudThemeTokens.extended
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(ext.pineInk.copy(alpha = SCRIM_ALPHA))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(FitBudDimens.SpaceLg),
            contentAlignment = Alignment.Center,
        ) {
            ExternalImportProgressCard(
                sourceLabel = sourceLabel,
                stageLabel = stageLabel,
                fraction = fraction,
            )
        }
    }
}

@Composable
private fun ExternalImportProgressCard(
    sourceLabel: String,
    stageLabel: String,
    fraction: Float?,
) {
    val ext = FitBudThemeTokens.extended
    val animatedFraction by animateFloatAsState(
        targetValue = (fraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = PROGRESS_ANIM_MS),
        label = "externalImportProgress",
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        color = ext.surfaceParchment,
        border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "IMPORTACIÓN EN CURSO // ${sourceLabel.uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = ext.glacierFjord,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Importando datos externos",
                style = MaterialTheme.typography.titleMedium,
                color = ext.inkPrimary,
                fontWeight = FontWeight.Bold,
            )
            ExternalImportProgressBar(fraction = fraction, animatedFraction = animatedFraction)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stageLabel,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkPrimary,
                )
                if (fraction != null) {
                    Text(
                        text = "${(animatedFraction * PERCENT_SCALE).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = ext.signalPersimmon,
                    )
                }
            }
            Text(
                text = "La app volverá a estar disponible al finalizar la importación.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
            )
        }
    }
}

@Composable
private fun ExternalImportProgressBar(
    fraction: Float?,
    animatedFraction: Float,
) {
    val ext = FitBudThemeTokens.extended
    val barModifier =
        Modifier
            .fillMaxWidth()
            .height(PROGRESS_BAR_HEIGHT)
            .clip(RoundedCornerShape(FitBudDimens.CornerFull))
    if (fraction == null) {
        LinearProgressIndicator(
            modifier = barModifier,
            color = ext.signalPersimmon,
            trackColor = ext.surfaceRecessedTrack,
        )
    } else {
        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = barModifier,
            color = ext.signalPersimmon,
            trackColor = ext.surfaceRecessedTrack,
        )
    }
}
