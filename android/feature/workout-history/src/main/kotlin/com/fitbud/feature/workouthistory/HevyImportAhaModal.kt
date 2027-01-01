@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.fitbud.feature.workouthistory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.ui.components.MuscleHeatmapCard
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

data class HevyAhaModalData(
    val workoutsImported: Int,
    val totalVolumeKg: Double,
    val topSessions: List<WorkoutSessionEntity>,
    val muscleHeatmap: MuscleHeatmapSnapshot,
    val unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
)

/**
 * Immediate post-import summary modal highlighting imported workouts, total tonnage,
 * top 3 sessions by volume, and the live muscle heatmap (`CHG-0026` / `TASK-0009`).
 */
@Composable
fun HevyImportAhaModal(
    data: HevyAhaModalData,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "¡Importación lista!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.PrimaryEmerald,
            )
        },
        text = { HevyAhaModalBody(data = data) },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudThemeTokens.extended.coralEffort),
            ) {
                Text(
                    text = "Ver mi progreso",
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White,
                )
            }
        },
    )
}

@Composable
private fun HevyAhaModalBody(data: HevyAhaModalData) {
    val unitLabel = UnitConverters.weightUnitLabel(data.unitSystem)
    val displayVolume = UnitConverters.kgToDisplay(data.totalVolumeKg, data.unitSystem).roundToInt()
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            AhaMetricChip(
                label = "SESIONES",
                value = "${data.workoutsImported}",
                modifier = Modifier.weight(1f),
            )
            AhaMetricChip(
                label = "VOLUMEN",
                value = "$displayVolume $unitLabel",
                modifier = Modifier.weight(1f),
            )
        }
        if (data.topSessions.isNotEmpty()) {
            TopImportedSessionsCard(
                sessions = data.topSessions.take(3),
                unitSystem = data.unitSystem,
            )
        }
        MuscleHeatmapCard(snapshot = data.muscleHeatmap, periodLabel = "IMPORTADO")
    }
}

@Composable
private fun AhaMetricChip(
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

@Composable
private fun TopImportedSessionsCard(
    sessions: List<WorkoutSessionEntity>,
    unitSystem: MeasurementUnitSystem,
) {
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, FitBudColors.BorderDark),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "TOP 3 MARCAS DETECTADAS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.SecondaryTeal,
            )
            sessions.forEach { session ->
                val vol = UnitConverters.kgToDisplay(session.totalVolumeKg, unitSystem).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = session.title.take(24),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$vol $unitLabel",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = FitBudColors.PrimaryEmerald,
                    )
                }
            }
        }
    }
}
