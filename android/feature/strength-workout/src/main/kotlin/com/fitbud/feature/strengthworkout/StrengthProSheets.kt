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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseSwapEngine
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import com.fitbud.core.domain.strength.ProgressiveOverloadAdvisor
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.ui.theme.FitBudDimens

private const val DEFAULT_REP_MIN = 8
private const val DEFAULT_REP_MAX = 12
private const val SWAP_LIST_HEIGHT_DP = 280

data class StrengthProCallbacks(
    val plateInventory: PlateInventory = PlateInventory(PlateCalculatorEngine.DEFAULT_METRIC_PLATES),
    val pinnedNotesByExerciseId: Map<String, String> = emptyMap(),
    val onApplyPlateWeightKg: (entryId: String, setId: String, weightKg: Double) -> Unit = { _, _, _ -> },
    val onGenerateWarmups: (entryId: String, workingWeightKg: Double) -> Unit = { _, _ -> },
    val onSwapExercise: (entryId: String, replacementId: String, updatePlan: Boolean) -> Unit = { _, _, _ -> },
    val onSaveExerciseNotes: (
        entryId: String,
        exerciseId: String,
        sessionNote: String?,
        pinnedNote: String?,
    ) -> Unit = { _, _, _, _ -> },
    val onUpdateSetRpe: (entryId: String, setId: String, rpe: Double?) -> Unit = { _, _, _ -> },
)

data class ExerciseProRowActions(
    val onOpenPlates: () -> Unit = {},
    val onGenerateWarmup: () -> Unit = {},
    val onOpenSwap: () -> Unit = {},
    val onOpenNotes: () -> Unit = {},
    val onOpenKeypad: () -> Unit = {},
)

@Composable
internal fun ExerciseProActionRow(
    exercise: ExerciseDefinition?,
    hasPinnedOrSessionNote: Boolean,
    actions: ExerciseProRowActions,
) {
    val supportsPlates =
        exercise?.equipment in setOf(EquipmentType.BARBELL, EquipmentType.EZ_BAR, EquipmentType.SMITH_MACHINE)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        if (supportsPlates) {
            ProActionChip(label = "Discos", onClick = actions.onOpenPlates)
        }
        ProActionChip(label = "Calentar", onClick = actions.onGenerateWarmup)
        ProActionChip(label = "Cambiar", onClick = actions.onOpenSwap)
        ProActionChip(label = if (hasPinnedOrSessionNote) "Nota ✓" else "Nota", onClick = actions.onOpenNotes)
        ProActionChip(label = "Teclado", onClick = actions.onOpenKeypad)
    }
}

@Composable
private fun ProActionChip(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun OverloadSuggestionBanner(
    previousSets: List<PreviousSetRecord>,
    unitSystem: MeasurementUnitSystem,
) {
    val lastSet = previousSets.firstOrNull { (it.weightKg ?: 0.0) > 0.0 && (it.reps ?: 0) > 0 }
    val suggestion =
        lastSet?.let {
            ProgressiveOverloadAdvisor.suggestNextTarget(
                targetRepRange = DEFAULT_REP_MIN..DEFAULT_REP_MAX,
                lastWorkingWeightKg = it.weightKg,
                lastCompletedReps = it.reps,
                lastRpe = null,
            )
        }
    val targetKg = suggestion?.suggestedWeightKg
    if (suggestion != null && targetKg != null) {
        val display = formatNumeric(UnitConverters.kgToDisplay(targetKg, unitSystem))
        val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(FitBudDimens.CornerSm),
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        ) {
            Text(
                text = "Objetivo sugerido: $display $unitLabel × ${suggestion.suggestedReps ?: DEFAULT_REP_MIN}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXs),
            )
        }
    }
}

@Composable
internal fun SwapExerciseDialog(
    current: ExerciseDefinition,
    catalog: List<ExerciseDefinition>,
    onSwap: (replacementId: String, updatePlan: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val alternatives = remember(current, catalog) { ExerciseSwapEngine.rankAlternatives(current, catalog) }
    var applyToPlan by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "Sustituir ${current.name}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                SwapScopeToggleRow(applyToPlan = applyToPlan, onSelect = { applyToPlan = it })
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = SWAP_LIST_HEIGHT_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
                ) {
                    items(alternatives, key = { it.exerciseId }) { alt ->
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = FitBudDimens.TouchMin)
                                    .clickable { onSwap(alt.exerciseId, applyToPlan) },
                            shape = RoundedCornerShape(FitBudDimens.CornerSm),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(FitBudDimens.SpaceSm)) {
                                Text(alt.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${alt.primaryMuscle.name} · ${alt.equipment.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) { Text("Cerrar") }
        },
    )
}

@Composable
private fun SwapScopeToggleRow(
    applyToPlan: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        OutlinedButton(
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text(if (!applyToPlan) "✓ Solo hoy" else "Solo hoy")
        }
        OutlinedButton(
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text(if (applyToPlan) "✓ Plan y hoy" else "Plan y hoy")
        }
    }
}

@Composable
internal fun ExerciseNotesDialog(
    entry: StrengthExerciseEntry,
    exerciseName: String,
    pinnedNote: String?,
    onSave: (sessionNote: String?, pinnedNote: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var sessionText by remember(entry.entryId) { mutableStateOf(entry.notes.orEmpty()) }
    var pinnedText by remember(entry.exerciseId) { mutableStateOf(pinnedNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Notas · $exerciseName", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd)) {
                OutlinedTextField(
                    value = pinnedText,
                    onValueChange = { pinnedText = it },
                    label = { Text("Nota fija del ejercicio (ej. asiento/agarre)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sessionText,
                    onValueChange = { sessionText = it },
                    label = { Text("Nota de esta sesión") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(sessionText.trim().ifEmpty { null }, pinnedText.trim().ifEmpty { null }) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) { Text("Guardar", color = MaterialTheme.colorScheme.onPrimary) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) { Text("Cancelar") }
        },
    )
}
