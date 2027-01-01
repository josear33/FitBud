@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import kotlinx.coroutines.delay

data class ActionFeedbackNotice(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val isError: Boolean = false,
)

@Composable
fun AutoDismissNotificationModal(
    notice: ActionFeedbackNotice,
    durationMillis: Long = 2200L,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(notice.id) {
        delay(durationMillis)
        onDismiss()
    }
    val ext = FitBudThemeTokens.extended
    val accent = if (notice.isError) ext.danger else ext.glacierFjord
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss),
            shape = RoundedCornerShape(FitBudDimens.CornerLg),
            color = ext.surfaceParchment,
            border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(FitBudDimens.SpaceLg),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text(
                    text = notice.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.inkPrimary,
                )
            }
        }
    }
}
