package com.fitbud.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.feature.devicediscovery.WeightUnit

/**
 * 3-step 60-second first-launch onboarding flow (`CHG-0029` / `TASK-0017`).
 */
@Composable
fun OnboardingFlowDialog(
    onPreviewVoice: () -> Unit,
    onFinish: (goal: String, unit: WeightUnit, importHevyNow: Boolean) -> Unit,
    onSkip: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedGoal by remember { mutableStateOf("HYBRID") }
    var selectedUnit by remember { mutableStateOf(WeightUnit.KG) }
    var wantHevyImport by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onSkip,
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "Bienvenido a FitBud (${step + 1}/3)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.PrimaryEmerald,
            )
        },
        text = {
            when (step) {
                0 -> OnboardingGoalStep(selectedGoal) { selectedGoal = it }
                1 -> OnboardingImportStep(wantHevyImport) { wantHevyImport = it }
                else ->
                    OnboardingUnitsStep(
                        selectedUnit = selectedUnit,
                        onSelectUnit = { selectedUnit = it },
                        onPreviewVoice = onPreviewVoice,
                    )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step < 2) {
                        step += 1
                    } else {
                        onFinish(selectedGoal, selectedUnit, wantHevyImport)
                    }
                },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text(
                    text = if (step < 2) "Siguiente" else "Empezar",
                    color = FitBudColors.BackgroundDark,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text("Omitir") }
        },
    )
}

@Composable
private fun OnboardingGoalStep(
    selectedGoal: String,
    onSelect: (String) -> Unit,
) {
    val options = listOf("ROWING" to "Remo", "STRENGTH" to "Fuerza", "HYBRID" to "Híbrido")
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Text("¿Cuál es tu foco principal?", style = MaterialTheme.typography.bodyMedium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            options.forEach { (id, label) ->
                FilterChip(selected = selectedGoal == id, onClick = { onSelect(id) }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun OnboardingImportStep(
    wantHevyImport: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Text(
            "¿Tienes historial en Hevy CSV o prefieres empezar desde cero?",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            FilterChip(selected = !wantHevyImport, onClick = { onToggle(false) }, label = { Text("Desde cero") })
            FilterChip(selected = wantHevyImport, onClick = { onToggle(true) }, label = { Text("Importar Hevy") })
        }
    }
}

@Composable
private fun OnboardingUnitsStep(
    selectedUnit: WeightUnit,
    onSelectUnit: (WeightUnit) -> Unit,
    onPreviewVoice: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Text("Unidades y prueba del Coach de audio", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            FilterChip(
                selected = selectedUnit == WeightUnit.KG,
                onClick = { onSelectUnit(WeightUnit.KG) },
                label = { Text("kg / cm") },
            )
            FilterChip(
                selected = selectedUnit == WeightUnit.LB,
                onClick = { onSelectUnit(WeightUnit.LB) },
                label = { Text("lb / in") },
            )
        }
        OutlinedButton(
            onClick = onPreviewVoice,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("Probar voz del Coach")
        }
    }
}
