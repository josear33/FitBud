package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

/**
 * Celebratory post-workout summary dialog with PNG share CTA (`CHG-0029` / `TASK-0017`).
 */
@Composable
fun WorkoutSummarySheet(
    session: WorkoutSessionEntity,
    unitSystem: MeasurementUnitSystem,
    onSharePng: (WorkoutSessionEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val isStrength = session.modality == WorkoutModality.STRENGTH.name
    val durationTxt = formatDurationSeconds(session.activeDurationMillis / MILLIS_PER_SECOND)
    val mainMetricLabel = if (isStrength) "VOLUMEN" else "DISTANCIA"
    val mainMetricVal =
        if (isStrength) {
            val v = UnitConverters.kgToDisplay(session.totalVolumeKg, unitSystem).roundToInt()
            "$v ${UnitConverters.weightUnitLabel(unitSystem)}"
        } else {
            "${session.totalDistanceMeters.roundToInt()} m"
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "¡Sesión completada!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.PrimaryEmerald,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                ) {
                    SummaryStatTile("DURACIÓN", durationTxt, Modifier.weight(1f))
                    SummaryStatTile(mainMetricLabel, mainMetricVal, Modifier.weight(1f))
                }
                Text(
                    text = "Energía estimada: ${session.totalEnergyKcal.roundToInt()} kcal",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSharePng(session) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text("Compartir PNG", color = FitBudColors.BackgroundDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Listo") }
        },
    )
}

private const val MILLIS_PER_SECOND = 1000L

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, FitBudColors.BorderDark),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceSm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
