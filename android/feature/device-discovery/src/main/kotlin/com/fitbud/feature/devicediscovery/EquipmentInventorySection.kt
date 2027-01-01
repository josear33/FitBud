@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.devicediscovery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.strength.DEFAULT_STANDARD_PLATES_KG
import com.fitbud.core.domain.strength.UserEquipmentInventory
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.MonoFontFamily

/**
 * Full gear inventory section rendered inside `Perfil → Equipo` (`CHG-0039`).
 * Includes barbells, plates, resistance bands, pulley systems, dumbbells, kettlebells, and machines.
 */
@Composable
internal fun EquipmentInventorySection(
    inventory: UserEquipmentInventory,
    onUpdateInventory: (UserEquipmentInventory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        Text(
            text = "Material de Entrenamiento",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        BarbellsAndPlatesCard(inventory = inventory, onUpdate = onUpdateInventory)
        ResistanceBandsCard(inventory = inventory, onUpdate = onUpdateInventory)
        PulleyAndFreeWeightsCard(inventory = inventory, onUpdate = onUpdateInventory)
        GymMachinesCard(inventory = inventory, onUpdate = onUpdateInventory)
    }
}

@Composable
private fun BarbellsAndPlatesCard(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    GearCardSurface(title = "BARRAS Y DISCOS") {
        BarbellSelectionSection(inventory = inventory, onUpdate = onUpdate)
        PlateSelectionSection(inventory = inventory, onUpdate = onUpdate)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarbellSelectionSection(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    var newBarName by remember { mutableStateOf("") }
    var newBarWeight by remember { mutableStateOf("") }
    Text(
        text = "Barra por defecto",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        inventory.barbells.forEach { bar ->
            FilterChip(
                selected = inventory.defaultBarId == bar.barId,
                onClick = { onUpdate(inventory.copy(defaultBarId = bar.barId)) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text("${bar.name} (${formatWeight(bar.weightKg)} kg)") },
                colors = gearChipColors(),
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = newBarName,
            onValueChange = { newBarName = it },
            label = { Text("Nueva barra") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = newBarWeight,
            onValueChange = { newBarWeight = it },
            label = { Text("kg") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(0.45f),
        )
    }
    OutlinedButton(
        onClick = {
            val w = newBarWeight.replace(',', '.').toDoubleOrNull()
            if (newBarName.isNotBlank() && w != null && w > 0.0) {
                onUpdate(inventory.withAddedBarbell(newBarName, w))
                newBarName = ""
                newBarWeight = ""
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
    ) {
        Text("Añadir barra")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlateSelectionSection(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    Text(
        text = "Discos disponibles (kg)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    val plateSet = (DEFAULT_STANDARD_PLATES_KG + inventory.availablePlatesKg).distinct().sortedDescending()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        plateSet.forEach { plate ->
            FilterChip(
                selected = plate in inventory.availablePlatesKg,
                onClick = { onUpdate(inventory.withToggledPlate(plate)) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text("${formatWeight(plate)} kg") },
                colors = gearChipColors(),
            )
        }
    }
}

@Composable
private fun ResistanceBandsCard(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    GearCardSurface(title = "CINTAS ELÁSTICAS") {
        ResistanceBandsChips(inventory = inventory, onUpdate = onUpdate)
        AddResistanceBandForm(inventory = inventory, onUpdate = onUpdate)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResistanceBandsChips(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        inventory.bands.forEach { band ->
            FilterChip(
                selected = band.owned,
                onClick = {
                    val updated =
                        inventory.bands.map {
                            if (it.bandId == band.bandId) it.copy(owned = !it.owned) else it
                        }
                    onUpdate(inventory.copy(bands = updated))
                },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = {
                    Text(
                        "${band.label} (${formatWeight(
                            band.minResistanceKg,
                        )}–${formatWeight(band.maxResistanceKg)} kg)",
                    )
                },
                colors = gearChipColors(),
            )
        }
    }
}

@Composable
private fun AddResistanceBandForm(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    var bandName by remember { mutableStateOf("") }
    var bandMin by remember { mutableStateOf("") }
    var bandMax by remember { mutableStateOf("") }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        OutlinedTextField(
            value = bandName,
            onValueChange = { bandName = it },
            label = { Text("Color / cinta") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = bandMin,
            onValueChange = { bandMin = it },
            label = { Text("Mín kg") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(0.45f),
        )
        OutlinedTextField(
            value = bandMax,
            onValueChange = { bandMax = it },
            label = { Text("Máx kg") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(0.45f),
        )
    }
    OutlinedButton(
        onClick = {
            val min = bandMin.replace(',', '.').toDoubleOrNull() ?: 0.0
            val max = bandMax.replace(',', '.').toDoubleOrNull()
            if (bandName.isNotBlank() && max != null && max > 0.0) {
                onUpdate(inventory.withAddedBand(bandName, min, max))
                bandName = ""
                bandMin = ""
                bandMax = ""
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
    ) {
        Text("Añadir cinta")
    }
}

@Composable
private fun PulleyAndFreeWeightsCard(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    GearCardSurface(title = "POLEAS Y PESO LIBRE") {
        GearToggleRow(
            label = "Poleas / cables disponibles",
            checked = inventory.pulley.available,
            onCheckedChange = { onUpdate(inventory.copy(pulley = inventory.pulley.copy(available = it))) },
        )
        if (inventory.pulley.available) {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                listOf("1:1", "2:1").forEach { ratio ->
                    FilterChip(
                        selected = inventory.pulley.ratioLabel == ratio,
                        onClick = { onUpdate(inventory.copy(pulley = inventory.pulley.copy(ratioLabel = ratio))) },
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                        label = { Text("Ratio $ratio") },
                        colors = gearChipColors(),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                OutlinedTextField(
                    value = formatWeight(inventory.pulley.maxStackKg),
                    onValueChange = { raw ->
                        raw.replace(',', '.').toDoubleOrNull()?.let { maxKg ->
                            onUpdate(inventory.copy(pulley = inventory.pulley.copy(maxStackKg = maxKg)))
                        }
                    },
                    label = { Text("Torre máx (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = formatWeight(inventory.pulley.stepKg),
                    onValueChange = { raw ->
                        raw.replace(',', '.').toDoubleOrNull()?.let { stepKg ->
                            onUpdate(inventory.copy(pulley = inventory.pulley.copy(stepKg = stepKg)))
                        }
                    },
                    label = { Text("Salto (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
            }
        }
        GearToggleRow(
            label = "Mancuernas (hasta ${formatWeight(inventory.maxDumbbellKg)} kg)",
            checked = inventory.hasDumbbells,
            onCheckedChange = { onUpdate(inventory.copy(hasDumbbells = it)) },
        )
        GearToggleRow(
            label = "Kettlebells (hasta ${formatWeight(inventory.maxKettlebellKg)} kg)",
            checked = inventory.hasKettlebells,
            onCheckedChange = { onUpdate(inventory.copy(hasKettlebells = it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GymMachinesCard(
    inventory: UserEquipmentInventory,
    onUpdate: (UserEquipmentInventory) -> Unit,
) {
    var machineName by remember { mutableStateOf("") }
    GearCardSurface(title = "MÁQUINAS") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            inventory.machines.forEach { machine ->
                FilterChip(
                    selected = machine.owned,
                    onClick = {
                        val updated =
                            inventory.machines.map {
                                if (it.machineId == machine.machineId) it.copy(owned = !it.owned) else it
                            }
                        onUpdate(inventory.copy(machines = updated))
                    },
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                    label = { Text(machine.label) },
                    colors = gearChipColors(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = machineName,
                onValueChange = { machineName = it },
                label = { Text("Otra máquina") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (machineName.isNotBlank()) {
                        onUpdate(inventory.withAddedMachine(machineName))
                        machineName = ""
                    }
                },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerMd),
            ) {
                Text("Añadir")
            }
        }
    }
}

@Composable
private fun GearCardSurface(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = title,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.secondary,
            )
            content()
        }
    }
}

@Composable
private fun GearToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun gearChipColors() =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    )

private fun formatWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else "%.2f".format(value).trimEnd('0').trimEnd('.')
