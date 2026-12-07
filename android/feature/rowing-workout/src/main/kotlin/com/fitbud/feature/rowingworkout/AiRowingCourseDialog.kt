@file:Suppress("MagicNumber", "LongMethod", "TooManyFunctions")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.ai.RowingAiGoal
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.ui.theme.FitBudDimens

@Composable
fun AiRowingCourseDialog(
    isGenerating: Boolean,
    onGenerate: (request: AiRowingCourseRequest, autoStart: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var goal by rememberSaveable { mutableStateOf(RowingAiGoal.INTERVALS_HIIT) }
    var progressionType by rememberSaveable { mutableStateOf(CourseProgressionType.DISTANCE_BASED) }
    var distanceTargetMeters by rememberSaveable { mutableDoubleStateOf(2000.0) }
    var timeTargetSeconds by rememberSaveable { mutableDoubleStateOf(900.0) }
    var difficulty by rememberSaveable { mutableStateOf(CourseDifficulty.INTERMEDIATE) }
    var scenery by rememberSaveable { mutableStateOf(SceneryTheme.ALPINE_LAKE) }
    var notes by rememberSaveable { mutableStateOf("") }

    val buildRequest = {
        AiRowingCourseRequest(
            goal = goal,
            progressionType = progressionType,
            targetValue =
                if (progressionType == CourseProgressionType.DISTANCE_BASED) {
                    distanceTargetMeters
                } else {
                    timeTargetSeconds
                },
            difficulty = difficulty,
            sceneryTheme = scenery,
            customNotes = notes,
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Generar recorrido de remo con IA") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                Text(
                    text = "Ajusta automáticamente la resistencia por tramos en tiempo real.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AiGoalChipsSection(selectedGoal = goal, onSelectGoal = { goal = it })
                AiModalityChipsSection(
                    progressionType = progressionType,
                    selectedTarget =
                        if (progressionType == CourseProgressionType.DISTANCE_BASED) {
                            distanceTargetMeters
                        } else {
                            timeTargetSeconds
                        },
                    onSelectProgression = { progressionType = it },
                    onSelectTarget = { target ->
                        if (progressionType == CourseProgressionType.DISTANCE_BASED) {
                            distanceTargetMeters = target
                        } else {
                            timeTargetSeconds = target
                        }
                    },
                )
                AiDifficultyChipsSection(selectedDifficulty = difficulty, onSelectDifficulty = { difficulty = it })
                AiSceneryChipsSection(selectedScenery = scenery, onSelectScenery = { scenery = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Preferencia opcional (ej. sprint final)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(buildRequest(), true) },
                enabled = !isGenerating,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    text = if (isGenerating) "Generando..." else "Generar e iniciar",
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                TextButton(
                    onClick = { onGenerate(buildRequest(), false) },
                    enabled = !isGenerating,
                ) {
                    Text("Solo añadir")
                }
                TextButton(onClick = onDismiss, enabled = !isGenerating) { Text("Cancelar") }
            }
        },
    )
}

@Composable
private fun AiGoalChipsSection(
    selectedGoal: RowingAiGoal,
    onSelectGoal: (RowingAiGoal) -> Unit,
) {
    val options =
        listOf(
            RowingAiGoal.INTERVALS_HIIT to "Intervalos HIIT",
            RowingAiGoal.AEROBIC_ENDURANCE to "Resistencia",
            RowingAiGoal.POWER_THRESHOLD to "Umbral",
            RowingAiGoal.PYRAMID_FARTLEK to "Pirámide",
            RowingAiGoal.ACTIVE_RECOVERY to "Recuperación",
        )
    Text("Objetivo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    AiChipRow(
        items = options,
        isSelected = { it == selectedGoal },
        onSelect = onSelectGoal,
    )
}

@Composable
private fun AiModalityChipsSection(
    progressionType: CourseProgressionType,
    selectedTarget: Double,
    onSelectProgression: (CourseProgressionType) -> Unit,
    onSelectTarget: (Double) -> Unit,
) {
    Text("Formato y meta", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    AiChipRow(
        items =
            listOf(
                CourseProgressionType.DISTANCE_BASED to "Distancia",
                CourseProgressionType.TIME_BASED to "Tiempo",
            ),
        isSelected = { it == progressionType },
        onSelect = onSelectProgression,
    )
    val targetOptions =
        if (progressionType == CourseProgressionType.DISTANCE_BASED) {
            listOf(1000.0 to "1000 m", 2000.0 to "2000 m", 3000.0 to "3000 m", 5000.0 to "5000 m")
        } else {
            listOf(600.0 to "10 min", 900.0 to "15 min", 1200.0 to "20 min", 1800.0 to "30 min")
        }
    AiChipRow(items = targetOptions, isSelected = { it == selectedTarget }, onSelect = onSelectTarget)
}

@Composable
private fun AiDifficultyChipsSection(
    selectedDifficulty: CourseDifficulty,
    onSelectDifficulty: (CourseDifficulty) -> Unit,
) {
    Text("Dificultad", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    AiChipRow(
        items =
            listOf(
                CourseDifficulty.BEGINNER to "Principiante",
                CourseDifficulty.INTERMEDIATE to "Intermedio",
                CourseDifficulty.ADVANCED to "Avanzado",
            ),
        isSelected = { it == selectedDifficulty },
        onSelect = onSelectDifficulty,
    )
}

@Composable
private fun AiSceneryChipsSection(
    selectedScenery: SceneryTheme,
    onSelectScenery: (SceneryTheme) -> Unit,
) {
    Text("Escenario 3D", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    AiChipRow(
        items =
            listOf(
                SceneryTheme.ALPINE_LAKE to "Lago Alpino",
                SceneryTheme.NORDIC_FJORD to "Fiordo Nórdico",
                SceneryTheme.CITY_RIVER to "Río Urbano",
                SceneryTheme.SUNSET_BAY to "Bahía Atardecer",
            ),
        isSelected = { it == selectedScenery },
        onSelect = onSelectScenery,
    )
}

@Composable
private fun <T> AiChipRow(
    items: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        items.forEach { (value, label) ->
            FilterChip(
                selected = isSelected(value),
                onClick = { onSelect(value) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(7.dp),
                label = { Text(label) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            )
        }
    }
}
