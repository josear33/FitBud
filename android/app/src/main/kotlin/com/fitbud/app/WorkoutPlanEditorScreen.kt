@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.hiit.HiitIntervalEngine
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.programs.PlannedStrengthSet
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import java.util.Locale
import java.util.UUID

@Composable
fun WorkoutPlanEditorScreen(
    initialPlan: SavedWorkoutPlan,
    exerciseCatalog: List<ExerciseDefinition>,
    courseCatalog: List<MachineCourse>,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onSavePlan: (SavedWorkoutPlan) -> Unit = {},
    onCancelEdit: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var plan by remember(initialPlan.planId) { mutableStateOf(initialPlan) }
    var showExercisePicker by remember { mutableStateOf(false) }
    var showCoursePicker by remember { mutableStateOf(false) }
    val exerciseNames = remember(exerciseCatalog) { exerciseCatalog.associate { it.exerciseId to it.name } }
    val courseNames = remember(courseCatalog) { courseCatalog.associate { it.courseId to it.title } }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        PlanEditorTopBar(
            onHomeClick = onHomeClick,
            onCancelEdit = onCancelEdit,
            onSaveClick = {
                val reindexed = plan.activities.mapIndexed { idx, act -> reindexActivity(act, idx) }
                onSavePlan(
                    plan.copy(
                        name = plan.name.ifBlank { "Entrenamiento personalizado" },
                        activities = reindexed,
                        updatedAtUtcEpochMillis = System.currentTimeMillis(),
                    ),
                )
            },
        )
        PlanEditorBody(
            plan = plan,
            exerciseNames = exerciseNames,
            courseNames = courseNames,
            unitSystem = unitSystem,
            onNameChange = { plan = plan.copy(name = it) },
            onUpdateActivity = { updated ->
                plan =
                    plan.copy(
                        activities =
                            plan.activities.map { act ->
                                if (act.activityId == updated.activityId) updated else act
                            },
                    )
            },
            onDeleteActivity = { activityId ->
                plan =
                    plan.copy(
                        activities = plan.activities.filterNot { it.activityId == activityId },
                    )
            },
            onAddStrengthClick = { showExercisePicker = true },
            onAddRowingClick = { showCoursePicker = true },
            modifier = Modifier.weight(1f),
        )
    }

    PlanEditorPickers(
        showExercisePicker = showExercisePicker,
        showCoursePicker = showCoursePicker,
        exerciseCatalog = exerciseCatalog,
        courseCatalog = courseCatalog,
        nextOrderIndex = plan.activities.size,
        onAddActivity = { act -> plan = plan.copy(activities = plan.activities + act) },
        onDismissExercise = { showExercisePicker = false },
        onDismissCourse = { showCoursePicker = false },
    )
}

@Composable
private fun PlanEditorTopBar(
    onHomeClick: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveClick: () -> Unit,
) {
    FitBudTopBar(
        title = "Editar entrenamiento",
        onHomeClick = onHomeClick,
        actions = {
            TextButton(onClick = onCancelEdit) { Text("Volver") }
            Button(
                onClick = onSaveClick,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Guardar", color = MaterialTheme.colorScheme.onPrimary)
            }
        },
    )
}

@Composable
private fun PlanEditorPickers(
    showExercisePicker: Boolean = false,
    showCoursePicker: Boolean = false,
    exerciseCatalog: List<ExerciseDefinition> = emptyList(),
    courseCatalog: List<MachineCourse> = emptyList(),
    nextOrderIndex: Int = 0,
    onAddActivity: (WorkoutPlanActivity) -> Unit = {},
    onDismissExercise: () -> Unit = {},
    onDismissCourse: () -> Unit = {},
) {
    if (showExercisePicker) {
        ExercisePickerDialog(
            catalog = exerciseCatalog,
            onSelect = { exercise ->
                val activityId = UUID.randomUUID().toString()
                onAddActivity(
                    WorkoutPlanActivity.StrengthActivity(
                        activityId = activityId,
                        orderIndex = nextOrderIndex,
                        exerciseId = exercise.exerciseId,
                        restBetweenSetsSeconds = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
                        restBetweenRepsSeconds = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_REPS_SECONDS,
                        sets = QuickStrengthDefaults.defaultSets(activityId),
                    ),
                )
                onDismissExercise()
            },
            onDismiss = onDismissExercise,
        )
    }

    if (showCoursePicker) {
        RowingCoursePickerDialog(
            courses = courseCatalog,
            onSelect = { course ->
                onAddActivity(
                    WorkoutPlanActivity.RowingCourseActivity(
                        activityId = UUID.randomUUID().toString(),
                        orderIndex = nextOrderIndex,
                        courseId = course.courseId,
                    ),
                )
                onDismissCourse()
            },
            onDismiss = onDismissCourse,
        )
    }
}

@Composable
private fun PlanEditorBody(
    plan: SavedWorkoutPlan,
    exerciseNames: Map<String, String> = emptyMap(),
    courseNames: Map<String, String> = emptyMap(),
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onNameChange: (String) -> Unit = {},
    onUpdateActivity: (WorkoutPlanActivity) -> Unit = {},
    onDeleteActivity: (String) -> Unit = {},
    onAddStrengthClick: () -> Unit = {},
    onAddRowingClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item {
            OutlinedTextField(
                value = plan.name,
                onValueChange = onNameChange,
                label = { Text("Nombre del entrenamiento") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
        items(plan.activities, key = { it.activityId }) { activity ->
            when (activity) {
                is WorkoutPlanActivity.StrengthActivity ->
                    StrengthActivityEditorCard(
                        activity = activity,
                        exerciseTitle = exerciseNames[activity.exerciseId] ?: activity.exerciseId,
                        unitSystem = unitSystem,
                        onUpdate = onUpdateActivity,
                        onDelete = { onDeleteActivity(activity.activityId) },
                    )
                is WorkoutPlanActivity.RowingCourseActivity ->
                    RowingActivityEditorCard(
                        courseTitle = courseNames[activity.courseId] ?: activity.courseId,
                        onDelete = { onDeleteActivity(activity.activityId) },
                    )
                is WorkoutPlanActivity.HiitIntervalActivity ->
                    RowingActivityEditorCard(
                        courseTitle = "HIIT · ${activity.hiitPlan.name}",
                        onDelete = { onDeleteActivity(activity.activityId) },
                    )
            }
        }
        item {
            PlanEditorActionsRow(
                onAddStrengthClick = onAddStrengthClick,
                onAddRowingClick = onAddRowingClick,
                onAddHiitClick = {
                    onUpdateActivity(
                        WorkoutPlanActivity.HiitIntervalActivity(
                            activityId = UUID.randomUUID().toString(),
                            orderIndex = plan.activities.size,
                            hiitPlan = HiitIntervalEngine.presetTabata(),
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun PlanEditorActionsRow(
    onAddStrengthClick: () -> Unit,
    onAddRowingClick: () -> Unit,
    onAddHiitClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = FitBudDimens.SpaceLg),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        OutlinedButton(
            onClick = onAddStrengthClick,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("+ Fuerza")
        }
        OutlinedButton(
            onClick = onAddRowingClick,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("+ Remo")
        }
        OutlinedButton(
            onClick = onAddHiitClick,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("+ HIIT")
        }
    }
}

@Composable
private fun StrengthActivityEditorCard(
    activity: WorkoutPlanActivity.StrengthActivity,
    exerciseTitle: String,
    unitSystem: MeasurementUnitSystem,
    onUpdate: (WorkoutPlanActivity.StrengthActivity) -> Unit,
    onDelete: () -> Unit,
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
            StrengthActivityHeader(exerciseTitle = exerciseTitle, onDelete = onDelete)
            RestDurationsEditorRow(activity = activity, onUpdate = onUpdate)
            activity.sets.forEach { set ->
                PlannedSetEditorRow(
                    set = set,
                    unitSystem = unitSystem,
                    onUpdateSet = { updated ->
                        val nextSets = activity.sets.map { if (it.setId == updated.setId) updated else it }
                        onUpdate(activity.copy(sets = nextSets))
                    },
                    onDeleteSet = {
                        val remaining =
                            activity.sets
                                .filterNot { it.setId == set.setId }
                                .mapIndexed { idx, s -> s.copy(orderIndex = idx) }
                        onUpdate(activity.copy(sets = remaining))
                    },
                )
            }
            AddPlannedSetButton(activity = activity, onUpdate = onUpdate)
        }
    }
}

@Composable
private fun StrengthActivityHeader(
    exerciseTitle: String,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exerciseTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = FitBudIcons.Delete,
                contentDescription = "Quitar ejercicio",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun AddPlannedSetButton(
    activity: WorkoutPlanActivity.StrengthActivity,
    onUpdate: (WorkoutPlanActivity.StrengthActivity) -> Unit,
) {
    TextButton(
        onClick = {
            val last = activity.sets.lastOrNull()
            val nextSet =
                PlannedStrengthSet(
                    setId = UUID.randomUUID().toString(),
                    orderIndex = activity.sets.size,
                    setType = last?.setType ?: StrengthSetType.NORMAL,
                    weightKg = last?.weightKg,
                    reps = last?.reps ?: QuickStrengthDefaults.DEFAULT_REPS,
                )
            onUpdate(activity.copy(sets = activity.sets + nextSet))
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
    ) {
        Text("+ Añadir serie")
    }
}

@Composable
private fun RestDurationsEditorRow(
    activity: WorkoutPlanActivity.StrengthActivity,
    onUpdate: (WorkoutPlanActivity.StrengthActivity) -> Unit,
) {
    var restSetsText by remember(activity.activityId) { mutableStateOf(activity.restBetweenSetsSeconds.toString()) }
    var restRepsText by remember(activity.activityId) { mutableStateOf(activity.restBetweenRepsSeconds.toString()) }
    var restAfterText by remember(activity.activityId) {
        mutableStateOf(activity.restAfterExerciseSeconds.toString())
    }
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
            OutlinedTextField(
                value = restSetsText,
                onValueChange = { raw ->
                    restSetsText = raw.filter { it.isDigit() }
                    onUpdate(activity.copy(restBetweenSetsSeconds = restSetsText.toIntOrNull() ?: 0))
                },
                label = { Text("Descanso series (s)") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = restRepsText,
                onValueChange = { raw ->
                    restRepsText = raw.filter { it.isDigit() }
                    onUpdate(activity.copy(restBetweenRepsSeconds = restRepsText.toIntOrNull() ?: 0))
                },
                label = { Text("Descanso reps (s)") },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        OutlinedTextField(
            value = restAfterText,
            onValueChange = { raw ->
                restAfterText = raw.filter { it.isDigit() }
                onUpdate(activity.copy(restAfterExerciseSeconds = restAfterText.toIntOrNull() ?: 0))
            },
            label = { Text("Descanso al terminar ejercicio (s)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@Composable
private fun PlannedSetEditorRow(
    set: PlannedStrengthSet,
    unitSystem: MeasurementUnitSystem,
    onUpdateSet: (PlannedStrengthSet) -> Unit,
    onDeleteSet: () -> Unit,
) {
    val initialWeight =
        set.weightKg?.let { kg -> formatEditorNumber(UnitConverters.kgToDisplay(kg, unitSystem)) }.orEmpty()
    var weightText by remember(set.setId, unitSystem) { mutableStateOf(initialWeight) }
    var repsText by remember(set.setId) { mutableStateOf(set.reps?.toString().orEmpty()) }
    val weightUnit = UnitConverters.weightUnitLabel(unitSystem)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        Surface(
            modifier =
                Modifier
                    .width(42.dp)
                    .heightIn(min = FitBudDimens.TouchMin)
                    .clickable { onUpdateSet(set.copy(setType = nextSetType(set.setType))) },
            shape = RoundedCornerShape(FitBudDimens.CornerSm),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = setTypeLabel(set),
                    color = setTypeColor(set.setType),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                )
            }
        }
        OutlinedTextField(
            value = weightText,
            onValueChange = { next ->
                weightText = next
                val display = next.replace(',', '.').toDoubleOrNull()
                onUpdateSet(set.copy(weightKg = display?.let { UnitConverters.displayToKg(it, unitSystem) }))
            },
            label = { Text(weightUnit) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            value = repsText,
            onValueChange = { next ->
                repsText = next.filter { it.isDigit() }
                onUpdateSet(set.copy(reps = repsText.toIntOrNull()))
            },
            label = { Text("Reps") },
            modifier = Modifier.weight(0.9f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        TextButton(onClick = onDeleteSet) {
            Text("✕", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RowingActivityEditorCard(
    courseTitle: String,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = courseTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Recorrido de remo en máquina",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = FitBudIcons.Delete,
                    contentDescription = "Quitar recorrido",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ExercisePickerDialog(
    catalog: List<ExerciseDefinition>,
    onSelect: (ExerciseDefinition) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered =
        remember(query, catalog) {
            val q = query.trim().lowercase()
            catalog
                .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir ejercicio de fuerza (${filtered.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar ejercicio") },
                    singleLine = true,
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(filtered, key = { it.exerciseId }) { exercise ->
                        TextButton(onClick = { onSelect(exercise) }, modifier = Modifier.fillMaxWidth()) {
                            Text(text = exercise.name, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun RowingCoursePickerDialog(
    courses: List<MachineCourse>,
    onSelect: (MachineCourse) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir recorrido de remo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                courses.forEach { course ->
                    TextButton(onClick = { onSelect(course) }, modifier = Modifier.fillMaxWidth()) {
                        Text(text = course.title, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun nextSetType(current: StrengthSetType): StrengthSetType {
    val order =
        listOf(
            StrengthSetType.NORMAL,
            StrengthSetType.WARMUP,
            StrengthSetType.DROP_SET,
            StrengthSetType.FAILURE,
        )
    return order[(order.indexOf(current) + 1) % order.size]
}

private fun setTypeLabel(set: PlannedStrengthSet): String =
    when (set.setType) {
        StrengthSetType.WARMUP -> "W"
        StrengthSetType.DROP_SET -> "D"
        StrengthSetType.FAILURE -> "F"
        StrengthSetType.NORMAL -> "${set.orderIndex + 1}"
    }

@Composable
private fun setTypeColor(type: StrengthSetType) =
    when (type) {
        StrengthSetType.WARMUP -> FitBudColors.Zone3Amber
        StrengthSetType.DROP_SET -> MaterialTheme.colorScheme.secondary
        StrengthSetType.FAILURE -> MaterialTheme.colorScheme.error
        StrengthSetType.NORMAL -> MaterialTheme.colorScheme.onSurface
    }

private fun reindexActivity(
    activity: WorkoutPlanActivity,
    orderIndex: Int,
): WorkoutPlanActivity =
    when (activity) {
        is WorkoutPlanActivity.StrengthActivity -> activity.copy(orderIndex = orderIndex)
        is WorkoutPlanActivity.RowingCourseActivity -> activity.copy(orderIndex = orderIndex)
        is WorkoutPlanActivity.HiitIntervalActivity -> activity.copy(orderIndex = orderIndex)
    }

private fun formatEditorNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
