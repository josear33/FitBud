package com.fitbud.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import java.util.Locale

private const val WEIGHT_STEP_KG = 2.5
private const val MIN_RPE = 6.0
private const val MAX_RPE = 10.0
private const val RPE_STEP = 1.0
private const val MAX_BUFFER_LEN = 6

private enum class KeypadField { WEIGHT, REPS }

data class CompactKeypadState(
    val exerciseName: String,
    val setOrderIndex: Int,
    val weightKg: Double?,
    val reps: Int?,
    val rpe: Double?,
    val setType: StrengthSetType,
    val unitSystem: MeasurementUnitSystem,
    val isBodyweight: Boolean = false,
)

data class CompactKeypadCallbacks(
    val onWeightDeltaKg: (Double) -> Unit,
    val onRepsDelta: (Int) -> Unit,
    val onSelectRpe: (Double?) -> Unit,
    val onSelectSetType: (StrengthSetType) -> Unit,
    val onDone: () -> Unit,
    val onSetWeightKg: ((Double?) -> Unit)? = null,
    val onSetReps: ((Int?) -> Unit)? = null,
    val onDeleteSet: (() -> Unit)? = null,
)

@Composable
fun CompactWorkoutKeypad(
    state: CompactKeypadState,
    callbacks: CompactKeypadCallbacks,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val initialField =
        when {
            state.isBodyweight -> KeypadField.REPS
            state.weightKg == null -> KeypadField.WEIGHT
            else -> KeypadField.REPS
        }
    var activeField by remember(state.exerciseName, state.setOrderIndex, state.isBodyweight) {
        mutableStateOf(initialField)
    }
    var inputBuffer by remember(state.exerciseName, state.setOrderIndex, activeField) {
        mutableStateOf("")
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXs),
        shape = RoundedCornerShape(18.dp),
        color = ext.surfaceParchment,
        border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
        tonalElevation = 0.dp,
    ) {
        KeypadSurfaceBody(
            state = state,
            callbacks = callbacks,
            editor =
                KeypadEditorState(
                    activeField = activeField,
                    inputBuffer = inputBuffer,
                    onActiveFieldChange = { activeField = it },
                    onInputBufferChange = { inputBuffer = it },
                ),
        )
    }
}

private data class KeypadEditorState(
    val activeField: KeypadField,
    val inputBuffer: String,
    val onActiveFieldChange: (KeypadField) -> Unit,
    val onInputBufferChange: (String) -> Unit,
)

private data class KeypadFieldSelectorSpec(
    val isBodyweight: Boolean,
    val activeField: KeypadField,
    val weightText: String,
    val repsText: String,
)

@Composable
private fun KeypadSurfaceBody(
    state: CompactKeypadState,
    callbacks: CompactKeypadCallbacks,
    editor: KeypadEditorState,
) {
    val unitLabel = UnitConverters.weightUnitLabel(state.unitSystem)
    val weightDisplay = formatKeypadWeight(state.weightKg, state.unitSystem)
    val repsDisplay = state.reps?.toString() ?: "0"
    val shownWeight =
        if (editor.activeField == KeypadField.WEIGHT && editor.inputBuffer.isNotEmpty()) {
            "${editor.inputBuffer} $unitLabel"
        } else {
            "$weightDisplay $unitLabel"
        }
    val shownReps =
        if (editor.activeField == KeypadField.REPS && editor.inputBuffer.isNotEmpty()) {
            "${editor.inputBuffer} reps"
        } else {
            "$repsDisplay reps"
        }
    val onStep: (Int) -> Unit = { dir ->
        editor.onInputBufferChange("")
        if (editor.activeField == KeypadField.WEIGHT) {
            callbacks.onWeightDeltaKg(WEIGHT_STEP_KG * dir)
        } else {
            callbacks.onRepsDelta(dir)
        }
    }
    Column(
        modifier = Modifier.padding(FitBudDimens.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        KeypadHeaderRow(
            title = "${state.exerciseName} · Serie ${state.setOrderIndex + 1}",
            onDeleteSet = callbacks.onDeleteSet,
            onDone = callbacks.onDone,
        )
        KeypadFieldSelectorRow(
            spec = KeypadFieldSelectorSpec(state.isBodyweight, editor.activeField, shownWeight, shownReps),
            onSelectField = editor.onActiveFieldChange,
            onStep = onStep,
        )
        KeypadNumericGrid(
            allowDecimal = editor.activeField == KeypadField.WEIGHT,
            onKey = { key ->
                val next = applyBufferKey(editor.inputBuffer, key, editor.activeField == KeypadField.WEIGHT)
                editor.onInputBufferChange(next)
                dispatchBufferValue(next, editor.activeField, state.unitSystem, callbacks)
            },
        )
        KeypadTypeAndRpeRow(state.setType, state.rpe, callbacks.onSelectSetType, callbacks.onSelectRpe)
    }
}

private fun formatKeypadWeight(
    weightKg: Double?,
    unitSystem: MeasurementUnitSystem,
): String =
    weightKg?.let { kg ->
        val v = UnitConverters.kgToDisplay(kg, unitSystem)
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    } ?: "--"

private fun applyBufferKey(
    current: String,
    key: String,
    allowDecimal: Boolean,
): String =
    when (key) {
        "BACK" -> current.dropLast(1)
        "CLR" -> ""
        "." ->
            if (!allowDecimal || current.contains('.')) {
                current
            } else if (current.isEmpty()) {
                "0."
            } else {
                "$current."
            }
        else -> if (current.length < MAX_BUFFER_LEN) current + key else current
    }

private fun dispatchBufferValue(
    buffer: String,
    field: KeypadField,
    unitSystem: MeasurementUnitSystem,
    callbacks: CompactKeypadCallbacks,
) {
    if (field == KeypadField.WEIGHT) {
        val parsed = buffer.toDoubleOrNull()
        val kg =
            parsed?.let {
                if (unitSystem == MeasurementUnitSystem.IMPERIAL) UnitConverters.lbToKg(it) else it
            }
        callbacks.onSetWeightKg?.invoke(kg)
    } else {
        val parsed = buffer.toIntOrNull()
        callbacks.onSetReps?.invoke(parsed)
    }
}

@Composable
private fun KeypadHeaderRow(
    title: String,
    onDeleteSet: (() -> Unit)?,
    onDone: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ext.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        onDeleteSet?.let { delete ->
            IconButton(onClick = delete) {
                Icon(
                    imageVector = FitBudIcons.Delete,
                    contentDescription = "Eliminar serie",
                    tint = ext.danger,
                )
            }
        }
        Button(
            onClick = onDone,
            modifier = Modifier.heightIn(min = 42.dp),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = ext.mintPrimary,
                    contentColor = ext.onMintPrimary,
                ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Text("Listo", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun KeypadFieldSelectorRow(
    spec: KeypadFieldSelectorSpec,
    onSelectField: (KeypadField) -> Unit,
    onStep: (Int) -> Unit,
) {
    val minusLabel = if (spec.activeField == KeypadField.WEIGHT) "-2.5" else "-1"
    val plusLabel = if (spec.activeField == KeypadField.WEIGHT) "+2.5" else "+1"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!spec.isBodyweight) {
            KeypadValueChip(
                label = spec.weightText,
                active = spec.activeField == KeypadField.WEIGHT,
                onClick = { onSelectField(KeypadField.WEIGHT) },
                modifier = Modifier.weight(1f),
            )
        }
        KeypadValueChip(
            label = spec.repsText,
            active = spec.activeField == KeypadField.REPS,
            onClick = { onSelectField(KeypadField.REPS) },
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = { onStep(-1) },
            modifier = Modifier.heightIn(min = 42.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(minusLabel, style = MaterialTheme.typography.labelLarge.tabular())
        }
        OutlinedButton(
            onClick = { onStep(1) },
            modifier = Modifier.heightIn(min = 42.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(plusLabel, style = MaterialTheme.typography.labelLarge.tabular())
        }
    }
}

@Composable
private fun KeypadValueChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Surface(
        modifier = modifier.heightIn(min = 42.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) ext.mintPrimary.copy(alpha = 0.14f) else ext.surfaceGlass,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) ext.mintPrimary else ext.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (active) ext.mintPrimary else ext.inkPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun KeypadNumericGrid(
    allowDecimal: Boolean,
    onKey: (String) -> Unit,
) {
    val rows =
        listOf(
            listOf("1" to "1", "2" to "2", "3" to "3", "4" to "4", "5" to "5"),
            listOf("6" to "6", "7" to "7", "8" to "8", "9" to "9", "0" to "0"),
            listOf("." to ".", "00" to "00", "BACK" to "⌫", "CLR" to "Borrar"),
        )
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                row.forEach { (key, label) ->
                    val enabled = key != "." || allowDecimal
                    Surface(
                        modifier =
                            Modifier
                                .weight(if (key == "CLR") 2f else 1f)
                                .heightIn(min = 40.dp)
                                .clickable(enabled = enabled) { onKey(key) },
                        shape = RoundedCornerShape(10.dp),
                        color = FitBudThemeTokens.extended.surfaceGlass,
                        border = BorderStroke(1.dp, FitBudThemeTokens.extended.borderSubtle),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color =
                                    if (enabled) {
                                        FitBudThemeTokens.extended.inkPrimary
                                    } else {
                                        FitBudThemeTokens.extended.inkDim
                                    },
                            )
                        }
                    }
                }
            }
        }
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
            StrengthSetType.WARMUP to "Calent.",
            StrengthSetType.NORMAL to "Normal",
            StrengthSetType.DROP_SET to "Drop",
            StrengthSetType.FAILURE to "Fallo",
        )
    val rpeOptions = generateSequence(MIN_RPE) { it + RPE_STEP }.takeWhile { it <= MAX_RPE }.toList()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        types.forEach { (type, label) ->
            FilterChip(
                selected = currentType == type,
                onClick = { onSelectSetType(type) },
                modifier = Modifier.heightIn(min = 38.dp),
                label = { Text(label) },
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
                modifier = Modifier.heightIn(min = 38.dp),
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
