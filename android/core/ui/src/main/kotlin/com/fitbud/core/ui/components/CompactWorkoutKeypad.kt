package com.fitbud.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.util.Locale

private const val WEIGHT_STEP_KG = 2.5
private const val MIN_RPE = 6.0
private const val MAX_RPE = 10.0
private const val RPE_STEP = 1.0

data class CompactKeypadState(
    val exerciseName: String,
    val setOrderIndex: Int,
    val weightKg: Double?,
    val reps: Int?,
    val rpe: Double?,
    val setType: StrengthSetType,
    val unitSystem: MeasurementUnitSystem,
)

data class CompactKeypadCallbacks(
    val onWeightDeltaKg: (Double) -> Unit,
    val onRepsDelta: (Int) -> Unit,
    val onSelectRpe: (Double?) -> Unit,
    val onSelectSetType: (StrengthSetType) -> Unit,
    val onDone: () -> Unit,
)

@Composable
fun CompactWorkoutKeypad(
    state: CompactKeypadState,
    callbacks: CompactKeypadCallbacks,
    modifier: Modifier = Modifier,
) {
    val unitLabel = UnitConverters.weightUnitLabel(state.unitSystem)
    val weightDisplay =
        state.weightKg?.let { kg ->
            val v = UnitConverters.kgToDisplay(kg, state.unitSystem)
            if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
        } ?: "--"

    Surface(
        modifier = modifier.fillMaxWidth().padding(FitBudDimens.SpaceSm),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = FitBudDimens.SpaceSm,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            KeypadHeaderRow(
                title = "${state.exerciseName} · Serie ${state.setOrderIndex + 1}",
                onDone = callbacks.onDone,
            )
            KeypadAdjustmentsRow(
                weightLabel = "$weightDisplay $unitLabel",
                repsLabel = "${state.reps ?: 0} reps",
                onWeightDeltaKg = callbacks.onWeightDeltaKg,
                onRepsDelta = callbacks.onRepsDelta,
            )
            KeypadTypeAndRpeRow(
                currentType = state.setType,
                currentRpe = state.rpe,
                onSelectSetType = callbacks.onSelectSetType,
                onSelectRpe = callbacks.onSelectRpe,
            )
        }
    }
}

@Composable
private fun KeypadHeaderRow(
    title: String,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = onDone,
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text("Listo", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun KeypadAdjustmentsRow(
    weightLabel: String,
    repsLabel: String,
    onWeightDeltaKg: (Double) -> Unit,
    onRepsDelta: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { onWeightDeltaKg(-WEIGHT_STEP_KG) },
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
        ) { Text("-2.5", style = MaterialTheme.typography.labelLarge.tabular()) }
        Text(
            text = weightLabel,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedButton(
            onClick = { onWeightDeltaKg(WEIGHT_STEP_KG) },
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
        ) { Text("+2.5", style = MaterialTheme.typography.labelLarge.tabular()) }
        OutlinedButton(
            onClick = { onRepsDelta(-1) },
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
        ) { Text("-1", style = MaterialTheme.typography.labelLarge.tabular()) }
        Text(
            text = repsLabel,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedButton(
            onClick = { onRepsDelta(1) },
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
        ) { Text("+1", style = MaterialTheme.typography.labelLarge.tabular()) }
    }
}

@Composable
private fun KeypadTypeAndRpeRow(
    currentType: StrengthSetType,
    currentRpe: Double?,
    onSelectSetType: (StrengthSetType) -> Unit,
    onSelectRpe: (Double?) -> Unit,
) {
    val types =
        listOf(
            StrengthSetType.WARMUP to "W",
            StrengthSetType.NORMAL to "N",
            StrengthSetType.DROP_SET to "D",
            StrengthSetType.FAILURE to "F",
        )
    val rpeOptions = generateSequence(MIN_RPE) { it + RPE_STEP }.takeWhile { it <= MAX_RPE }.toList()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        types.forEach { (type, shortLabel) ->
            FilterChip(
                selected = currentType == type,
                onClick = { onSelectSetType(type) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text(shortLabel) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
        rpeOptions.forEach { value ->
            val selected = currentRpe == value
            FilterChip(
                selected = selected,
                onClick = { onSelectRpe(if (selected) null else value) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text("RPE ${value.toInt()}") },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                    ),
            )
        }
    }
}
