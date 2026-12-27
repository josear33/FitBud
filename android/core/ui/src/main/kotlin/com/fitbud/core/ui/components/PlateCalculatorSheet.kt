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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import com.fitbud.core.domain.strength.BarbellProfile
import com.fitbud.core.domain.strength.PlateBreakdown
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import java.util.Locale

private const val DEFAULT_TARGET_KG = 60.0
private const val STEP_LARGE_KG = 5.0
private const val STEP_SMALL_KG = 2.5
private const val ONE_DECIMAL_SCALE = 10.0

data class PlateDialogInput(
    val initialWeightKg: Double,
    val inventory: PlateInventory,
    val unitSystem: MeasurementUnitSystem,
)

@Composable
fun PlateCalculatorDialog(
    input: PlateDialogInput,
    onApplyWeightKg: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultBar =
        PlateCalculatorEngine.DEFAULT_BARBELLS.find { it.barId == input.inventory.defaultBarId }
            ?: PlateCalculatorEngine.DEFAULT_BARBELLS.first()
    var selectedBar by remember(input.inventory) { mutableStateOf(defaultBar) }
    var targetKg by remember(input.initialWeightKg) {
        mutableStateOf(if (input.initialWeightKg > 0.0) input.initialWeightKg else DEFAULT_TARGET_KG)
    }
    val breakdown =
        PlateCalculatorEngine.calculatePlatesPerSide(
            targetWeightKg = targetKg,
            barWeightKg = selectedBar.weightKg,
            availablePlatesKg = input.inventory.availablePlatesKg,
        )

    val ext = FitBudThemeTokens.extended
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceGlassRail,
        title = {
            Text(
                text = "Calculadora de discos",
                style = MaterialTheme.typography.titleLarge,
                color = ext.mintPrimary,
            )
        },
        text = {
            PlateCalculatorBody(
                selectedBar = selectedBar,
                breakdown = breakdown,
                unitSystem = input.unitSystem,
                onSelectBar = { selectedBar = it },
                onDeltaKg = { delta -> targetKg = (targetKg + delta).coerceAtLeast(selectedBar.weightKg) },
            )
        },
        confirmButton = {
            Button(
                onClick = { onApplyWeightKg(breakdown.achievedTotalKg) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = ext.coralEffort),
            ) {
                Text("Aplicar", color = androidx.compose.ui.graphics.Color.White)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text("Cerrar")
            }
        },
    )
}

@Composable
private fun PlateCalculatorBody(
    selectedBar: BarbellProfile,
    breakdown: PlateBreakdown,
    unitSystem: MeasurementUnitSystem,
    onSelectBar: (BarbellProfile) -> Unit,
    onDeltaKg: (Double) -> Unit,
) {
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    val achievedDisplay = formatPlateWeight(UnitConverters.kgToDisplay(breakdown.achievedTotalKg, unitSystem))

    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd)) {
        Text(
            text = "Barra seleccionada",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BarbellSelectorRow(selectedBar = selectedBar, onSelectBar = onSelectBar)
        WeightStepAdjustRow(achievedText = "$achievedDisplay $unitLabel", onDeltaKg = onDeltaKg)
        PlatesPerSideSummary(
            breakdown = breakdown,
            unitSystem = unitSystem,
            unitLabel = unitLabel,
        )
    }
}

@Composable
private fun BarbellSelectorRow(
    selectedBar: BarbellProfile,
    onSelectBar: (BarbellProfile) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        PlateCalculatorEngine.DEFAULT_BARBELLS.forEach { bar ->
            val selected = bar.barId == selectedBar.barId
            FilterChip(
                selected = selected,
                onClick = { onSelectBar(bar) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text(bar.name) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
    }
}

@Composable
private fun WeightStepAdjustRow(
    achievedText: String,
    onDeltaKg: (Double) -> Unit,
) {
    val steps =
        listOf(
            -STEP_LARGE_KG to "-5",
            -STEP_SMALL_KG to "-2.5",
            STEP_SMALL_KG to "+2.5",
            STEP_LARGE_KG to "+5",
        )
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
        Text(
            text = "Carga real: $achievedText",
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            steps.forEach { (delta, label) ->
                TextButton(
                    onClick = { onDeltaKg(delta) },
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge.tabular())
                }
            }
        }
    }
}

@Composable
private fun PlatesPerSideSummary(
    breakdown: PlateBreakdown,
    unitSystem: MeasurementUnitSystem,
    unitLabel: String,
) {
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
                text = "DISCOS POR CADA LADO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (breakdown.perSidePlatesKg.isEmpty()) {
                Text(
                    text = "Solo barra sin discos adicionales",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val labels =
                    breakdown.perSidePlatesKg.map { plateKg ->
                        val disp = formatPlateWeight(UnitConverters.kgToDisplay(plateKg, unitSystem))
                        "$disp $unitLabel"
                    }
                Text(
                    text = labels.joinToString(" + "),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (breakdown.remainderKg > 0.0) {
                val remDisp = formatPlateWeight(UnitConverters.kgToDisplay(breakdown.remainderKg, unitSystem))
                Text(
                    text = "Diferencia con tu inventario: $remDisp $unitLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

private fun formatPlateWeight(value: Double): String =
    when {
        value % 1.0 == 0.0 -> value.toInt().toString()
        (value * ONE_DECIMAL_SCALE) % 1.0 == 0.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
