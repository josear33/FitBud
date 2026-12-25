@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.courses.CourseBlock
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.rowing.CourseBuilderBlockInput
import com.fitbud.core.domain.rowing.CustomCourseBuilderValidator
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.util.UUID

/**
 * Visual rowing interval course builder and FTP test preset screen (`TASK-0004` / `SPEC-0002`).
 */
@Composable
fun CourseBuilderScreen(
    onSaveCourse: (MachineCourse) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var title by remember { mutableStateOf("Mi Entreno de Intervalos") }
    var totalMeters by remember { mutableDoubleStateOf(2000.0) }
    val blocks =
        remember {
            mutableStateListOf(
                CourseBuilderBlockInput(0.0, 500.0, 0.35, 18, 22, "Calentamiento"),
                CourseBuilderBlockInput(500.0, 1500.0, 0.72, 24, 28, "Bloque principal"),
                CourseBuilderBlockInput(1500.0, 2000.0, 0.30, 18, 20, "Enfriamiento"),
            )
        }
    val validation = CustomCourseBuilderValidator.validate(totalMeters, blocks)

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        FitBudTopBar(title = "Constructor de Recorridos", onHomeClick = onCancel)
        CourseBuilderBodyList(
            state =
                CourseBuilderFormState(
                    title = title,
                    blocks = blocks,
                    validationError = validation.errors.firstOrNull(),
                    canSave = validation.isValid && title.isNotBlank(),
                ),
            callbacks =
                CourseBuilderCallbacks(
                    onTitleChange = { title = it },
                    onApplyPreset = { presetTitle, presetMeters, presetBlocks ->
                        title = presetTitle
                        totalMeters = presetMeters
                        blocks.clear()
                        blocks.addAll(presetBlocks)
                    },
                    onCancel = onCancel,
                    onSave = { onSaveCourse(buildMachineCourse(title.trim(), totalMeters, blocks)) },
                ),
            modifier = Modifier.weight(1f),
        )
    }
}

private data class CourseBuilderFormState(
    val title: String,
    val blocks: MutableList<CourseBuilderBlockInput>,
    val validationError: String?,
    val canSave: Boolean,
)

private data class CourseBuilderCallbacks(
    val onTitleChange: (String) -> Unit,
    val onApplyPreset: (String, Double, List<CourseBuilderBlockInput>) -> Unit,
    val onCancel: () -> Unit,
    val onSave: () -> Unit,
)

@Composable
private fun CourseBuilderBodyList(
    state: CourseBuilderFormState,
    callbacks: CourseBuilderCallbacks,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(horizontal = FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item {
            OutlinedTextField(
                value = state.title,
                onValueChange = callbacks.onTitleChange,
                label = { Text("Nombre del recorrido") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            FtpPresetsRow(
                onSelect2000m = {
                    callbacks.onApplyPreset(
                        "Test FTP 2000m",
                        2000.0,
                        listOf(CourseBuilderBlockInput(0.0, 2000.0, 0.85, 26, 32, "Esfuerzo máximo 2K")),
                    )
                },
                onSelectRamp = { callbacks.onApplyPreset("Ramp Test FTP", 2000.0, buildRampBlocks()) },
            )
        }
        itemsIndexed(state.blocks) { index, block ->
            IntervalBlockEditorCard(
                index = index,
                block = block,
                onIntensityChange = { next ->
                    state.blocks[index] = block.copy(normalizedIntensity = next.toDouble())
                },
                onRemove = { if (state.blocks.size > 1) state.blocks.removeAt(index) },
            )
        }
        state.validationError?.let { msg ->
            item {
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        item {
            CourseBuilderFooterActions(
                canSave = state.canSave,
                onCancel = callbacks.onCancel,
                onSave = callbacks.onSave,
            )
        }
    }
}

@Composable
private fun FtpPresetsRow(
    onSelect2000m: () -> Unit,
    onSelectRamp: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        OutlinedButton(
            onClick = onSelect2000m,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("Test FTP 2000m")
        }
        OutlinedButton(
            onClick = onSelectRamp,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("Ramp Test")
        }
    }
}

@Composable
private fun IntervalBlockEditorCard(
    index: Int,
    block: CourseBuilderBlockInput,
    onIntensityChange: (Float) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${index + 1}. ${block.label.ifBlank { "Bloque" }}",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onRemove) { Text("Quitar") }
            }
            Text(
                text =
                    "${block.startOffset.toInt()}-${block.endOffset.toInt()} m · " +
                        "Intensidad ${(block.normalizedIntensity * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.secondary,
            )
            Slider(
                value = block.normalizedIntensity.toFloat(),
                onValueChange = onIntensityChange,
                valueRange = 0.15f..0.95f,
            )
        }
    }
}

@Composable
private fun CourseBuilderFooterActions(
    canSave: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = FitBudDimens.SpaceMd),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchWorkout),
        ) {
            Text("Cancelar")
        }
        Button(
            onClick = onSave,
            enabled = canSave,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchWorkout),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Text("Guardar", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

private fun buildRampBlocks(): List<CourseBuilderBlockInput> =
    listOf(
        CourseBuilderBlockInput(0.0, 500.0, 0.30, 18, 22, "Rampa 1"),
        CourseBuilderBlockInput(500.0, 1000.0, 0.50, 22, 24, "Rampa 2"),
        CourseBuilderBlockInput(1000.0, 1500.0, 0.72, 25, 28, "Rampa 3"),
        CourseBuilderBlockInput(1500.0, 2000.0, 0.92, 28, 34, "Pico final"),
    )

private fun buildMachineCourse(
    title: String,
    totalMeters: Double,
    blocks: List<CourseBuilderBlockInput>,
): MachineCourse =
    MachineCourse(
        courseId = "custom_${UUID.randomUUID()}",
        title = title,
        description = "Recorrido personalizado creado en FitBud",
        modality = WorkoutModality.ROWING,
        progressionType = CourseProgressionType.DISTANCE_BASED,
        totalTargetValue = totalMeters,
        difficulty = CourseDifficulty.INTERMEDIATE,
        mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.ALPINE_LAKE),
        blocks =
            blocks.mapIndexed { idx, b ->
                CourseBlock(
                    blockIndex = idx,
                    label = b.label.ifBlank { "Bloque ${idx + 1}" },
                    startOffset = b.startOffset,
                    endOffset = b.endOffset,
                    normalizedIntensity = b.normalizedIntensity,
                    targetCadenceSpmRange = b.minCadenceSpm.toDouble()..b.maxCadenceSpm.toDouble(),
                )
            },
    )
