@file:Suppress("MagicNumber", "LongMethod")

package com.fitbud.feature.strengthworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.components.equipmentLabelEs
import com.fitbud.core.ui.components.muscleLabelEs
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun ExerciseCatalogFiltersHeader(
    state: StrengthWorkoutUiState,
    visibleCount: Int,
    onQueryChange: (String) -> Unit = {},
    onSelectMuscle: (MuscleGroup?) -> Unit = {},
    onSelectEquipment: (EquipmentType?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val muscleOptions: List<MuscleGroup?> =
        listOf(null) + MuscleGroup.entries.filterNot { it == MuscleGroup.CARDIO }
    val equipmentOptions: List<EquipmentType?> = listOf(null) + EquipmentType.entries

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar ejercicio (${state.filteredCatalog.size})") },
            singleLine = true,
        )
        Text(
            text = "Ordenado A–Z · Mostrando $visibleCount de ${state.filteredCatalog.size} ejercicios",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            muscleOptions.forEach { muscle ->
                FilterChip(
                    selected = state.selectedMuscle == muscle,
                    onClick = { onSelectMuscle(muscle) },
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                    shape = RoundedCornerShape(7.dp),
                    label = { Text(muscle?.let(::muscleLabelEs) ?: "Todos") },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            equipmentOptions.forEach { eq ->
                FilterChip(
                    selected = state.selectedEquipment == eq,
                    onClick = { onSelectEquipment(eq) },
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                    shape = RoundedCornerShape(7.dp),
                    label = { Text(eq?.let(::equipmentLabelEs) ?: "Todo equipo") },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                )
            }
        }
    }
}

@Composable
fun ExerciseDetailDialogHost(
    exercise: ExerciseDefinition,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    allStrengthSets: List<StrengthSetLogEntity> = emptyList(),
    onQuickStart: () -> Unit = {},
    onAddToPlan: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val coordinator = remember { StrengthSessionCoordinator(initialCatalog = emptyList()) }
    val stats =
        coordinator.computeExerciseThreeMonthStats(
            exerciseId = exercise.exerciseId,
            allSets = allStrengthSets,
            nowUtcMillis = System.currentTimeMillis(),
        )
    ExerciseDetailModal(
        exercise = exercise,
        stats = stats,
        unitSystem = unitSystem,
        onQuickStart = onQuickStart,
        onAddToPlan = onAddToPlan,
        onDismiss = onDismiss,
    )
}

@Composable
fun ExerciseCatalogItemCard(
    exercise: ExerciseDefinition,
    onInspect: () -> Unit,
    onQuickStart: () -> Unit,
    onAddToPlan: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onInspect),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = exercise.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${muscleLabelEs(exercise.primaryMuscle)} · ${equipmentLabelEs(exercise.equipment)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.inkSecondary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onQuickStart,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    border = BorderStroke(1.dp, ext.mintPrimary.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                ) {
                    Text(
                        text = "Iniciar ${QuickStrengthDefaults.DEFAULT_SETS}×${QuickStrengthDefaults.DEFAULT_REPS}",
                        color = ext.mintPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(
                    onClick = onAddToPlan,
                    modifier = Modifier.heightIn(min = 42.dp),
                ) {
                    Text("+ Plan", color = ext.inkPrimary)
                }
            }
        }
    }
}

@Composable
private fun ExerciseDetailModal(
    exercise: ExerciseDefinition,
    stats: ExerciseThreeMonthStats = ExerciseThreeMonthStats(),
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onQuickStart: () -> Unit = {},
    onAddToPlan: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(exercise.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Text(
                    text = "${muscleLabelEs(exercise.primaryMuscle)} · ${equipmentLabelEs(exercise.equipment)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Técnica y ejecución",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = exercise.instructions ?: "Mantén la técnica controlada en todo el recorrido.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ExerciseThreeMonthStatsBox(stats = stats, unitSystem = unitSystem)
            }
        },
        confirmButton = {
            Button(
                onClick = onQuickStart,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    "Iniciar ${QuickStrengthDefaults.DEFAULT_SETS}×${QuickStrengthDefaults.DEFAULT_REPS}",
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(onClick = onAddToPlan) { Text("+ Entrenamiento") }
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

@Composable
private fun ExerciseThreeMonthStatsBox(
    stats: ExerciseThreeMonthStats,
    unitSystem: MeasurementUnitSystem,
) {
    val weightUnit = UnitConverters.weightUnitLabel(unitSystem)
    val volumeDisplay = UnitConverters.kgToDisplay(stats.totalVolumeKg, unitSystem).roundToInt()
    val bestDisplay =
        stats.bestWeightKg?.let { "${formatNumeric(UnitConverters.kgToDisplay(it, unitSystem))} $weightUnit" } ?: "--"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "Historial últimos 3 meses",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (stats.completedSets == 0) {
                Text(
                    text = "Sin registros todavía en los últimos 3 meses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text =
                        "Volumen: $volumeDisplay $weightUnit · Reps: ${stats.totalReps} · " +
                            "Series: ${stats.completedSets}",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                Text(
                    text = "Sesiones: ${stats.sessionCount} · Máximo: $bestDisplay",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
