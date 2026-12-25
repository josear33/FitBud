@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.feature.strengthworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.qol.SupersetEntryRef
import com.fitbud.core.domain.qol.SupersetFocusEngine
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PlateauEvaluation
import com.fitbud.core.domain.strength.PlateauStatus
import com.fitbud.core.domain.strength.ProgressiveOverloadAdvisor
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.CancelWorkoutDialog
import com.fitbud.core.ui.components.CompactKeypadCallbacks
import com.fitbud.core.ui.components.CompactKeypadState
import com.fitbud.core.ui.components.CompactWorkoutKeypad
import com.fitbud.core.ui.components.FitBudHapticEvent
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.HeartRateZonePill
import com.fitbud.core.ui.components.PlateCalculatorDialog
import com.fitbud.core.ui.components.PlateDialogInput
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.performFitBudHaptic
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
fun StrengthWorkoutScreen(
    state: StrengthWorkoutUiState,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    onToggleSetCompleted: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onUpdateSetWeightAndReps: (entryId: String, setId: String, weightKg: Double?, reps: Int?) -> Unit =
        { _, _, _, _ -> },
    onCycleSetType: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onAddSet: (entryId: String) -> Unit = {},
    onAdjustRestTimer: (Int) -> Unit = {},
    onSkipRestTimer: () -> Unit = {},
    onAddExerciseClick: () -> Unit = {},
    onFinishWorkout: () -> Unit = {},
    onCancelWorkout: (saveToHistory: Boolean) -> Unit = {},
    onHomeClick: () -> Unit = {},
    onDismissRoutinePrompt: (updateRoutine: Boolean) -> Unit = {},
    proCallbacks: StrengthProCallbacks = StrengthProCallbacks(),
    modifier: Modifier = Modifier,
    onDeleteSet: (entryId: String, setId: String) -> StrengthSetLog? = { _, _ -> null },
    onRestoreSet: (entryId: String, set: StrengthSetLog) -> Unit = { _, _ -> },
    onToggleSuperset: (entryId: String) -> Unit = {},
    recentSetsByExerciseId: Map<String, List<StrengthSetLogEntity>> = emptyMap(),
) {
    val exerciseNames = state.catalog.associate { it.exerciseId to it.name }
    val exercisesById = state.catalog.associateBy { it.exerciseId }
    var showCancelDialog by remember { mutableStateOf(false) }
    var plateTarget by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }
    var swapTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var notesTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var keypadTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var historyTargetId by remember { mutableStateOf<String?>(null) }
    var undoDeletedSet by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FitBudTopBar(
                title = state.customSessionTitle ?: state.activeRoutine?.name ?: "Entreno de fuerza",
                onHomeClick = onHomeClick,
                actions = {
                    TextButton(onClick = { showCancelDialog = true }) {
                        Text("Cancelar", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = onFinishWorkout,
                        shape = RoundedCornerShape(FitBudDimens.CornerFull),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text("Finalizar", color = MaterialTheme.colorScheme.onPrimary)
                    }
                },
            )
            StrengthLiveSummaryBar(state = state, unitSystem = unitSystem)
            StrengthEntriesLazyList(
                state = state,
                unitSystem = unitSystem,
                exerciseNames = exerciseNames,
                exercisesById = exercisesById,
                proCallbacks = proCallbacks,
                onToggleSetCompleted = onToggleSetCompleted,
                onUpdateSetWeightAndReps = onUpdateSetWeightAndReps,
                onCycleSetType = onCycleSetType,
                onAddSet = onAddSet,
                onAddExerciseClick = onAddExerciseClick,
                onOpenPlateCalc = { entryId, set -> plateTarget = entryId to set },
                onOpenSwap = { entry -> swapTarget = entry },
                onOpenNotes = { entry -> notesTarget = entry },
                onOpenKeypad = { entryId, setId -> keypadTarget = entryId to setId },
                onDeleteSet = { entryId, setId ->
                    onDeleteSet(entryId, setId)?.let { removed -> undoDeletedSet = entryId to removed }
                },
                onToggleSuperset = onToggleSuperset,
                onOpenQuickHistory = { exerciseId -> historyTargetId = exerciseId },
                modifier = Modifier.weight(1f),
            )
        }

        undoDeletedSet?.let { (entryId, removedSet) ->
            DeletedSetUndoBanner(
                onUndo = {
                    onRestoreSet(entryId, removedSet)
                    undoDeletedSet = null
                },
                onDismiss = { undoDeletedSet = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        historyTargetId?.let { exId ->
            QuickExerciseHistoryDialog(
                exerciseName = exerciseNames[exId] ?: exId,
                recentSets = recentSetsByExerciseId[exId].orEmpty(),
                unitSystem = unitSystem,
                onDismiss = { historyTargetId = null },
            )
        }

        val activeKeypad =
            keypadTarget?.let { (eId, sId) ->
                val e = state.entries.find { it.entryId == eId }
                val s = e?.sets?.find { it.setId == sId }
                if (e != null && s != null) Triple(e, s, exerciseNames[e.exerciseId] ?: e.exerciseId) else null
            }
        if (activeKeypad != null) {
            val (kEntry, kSet, kTitle) = activeKeypad
            CompactWorkoutKeypad(
                state =
                    CompactKeypadState(
                        exerciseName = kTitle,
                        setOrderIndex = kSet.orderIndex,
                        weightKg = kSet.weightKg,
                        reps = kSet.reps,
                        rpe = kSet.rpe,
                        setType = kSet.setType,
                        unitSystem = unitSystem,
                    ),
                callbacks =
                    CompactKeypadCallbacks(
                        onWeightDeltaKg = { delta ->
                            val nextKg = ((kSet.weightKg ?: 0.0) + delta).coerceAtLeast(0.0)
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, nextKg, kSet.reps)
                        },
                        onRepsDelta = { delta ->
                            val nextReps = ((kSet.reps ?: 0) + delta).coerceAtLeast(0)
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, kSet.weightKg, nextReps)
                        },
                        onSelectRpe = { rpe -> proCallbacks.onUpdateSetRpe(kEntry.entryId, kSet.setId, rpe) },
                        onSelectSetType = { _ -> onCycleSetType(kEntry.entryId, kSet.setId) },
                        onDone = { keypadTarget = null },
                    ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (state.restTimerState is RestTimerState.Running) {
            val timer = state.restTimerState
            RestTimerFloatingBar(
                timer = timer,
                onAdjust = onAdjustRestTimer,
                onSkip = onSkipRestTimer,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        StrengthProDialogsHost(
            modalState =
                StrengthProModalState(
                    plateTarget = plateTarget,
                    swapTarget = swapTarget,
                    notesTarget = notesTarget,
                    exercisesById = exercisesById,
                    onDismissPlate = { plateTarget = null },
                    onDismissSwap = { swapTarget = null },
                    onDismissNotes = { notesTarget = null },
                ),
            state = state,
            unitSystem = unitSystem,
            proCallbacks = proCallbacks,
        )

        if (showCancelDialog || state.pendingRoutineUpdatePrompt) {
            StrengthWorkoutDialogs(
                showCancelDialog = showCancelDialog,
                pendingRoutineUpdatePrompt = state.pendingRoutineUpdatePrompt,
                onDismissCancel = { showCancelDialog = false },
                onCancelWorkout = onCancelWorkout,
                onDismissRoutinePrompt = onDismissRoutinePrompt,
            )
        }
    }
}

@Composable
private fun StrengthWorkoutDialogs(
    showCancelDialog: Boolean,
    pendingRoutineUpdatePrompt: Boolean,
    onDismissCancel: () -> Unit,
    onCancelWorkout: (Boolean) -> Unit,
    onDismissRoutinePrompt: (Boolean) -> Unit,
) {
    if (showCancelDialog) {
        CancelWorkoutDialog(
            onSaveAndCancel = {
                onDismissCancel()
                onCancelWorkout(true)
            },
            onDiscard = {
                onDismissCancel()
                onCancelWorkout(false)
            },
            onKeepTraining = onDismissCancel,
        )
    }
    if (pendingRoutineUpdatePrompt) {
        RoutineDiffDialog(onDismissRoutinePrompt)
    }
}

@Composable
private fun StrengthEntriesLazyList(
    state: StrengthWorkoutUiState,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    exerciseNames: Map<String, String> = emptyMap(),
    exercisesById: Map<String, ExerciseDefinition> = emptyMap(),
    proCallbacks: StrengthProCallbacks = StrengthProCallbacks(),
    onToggleSetCompleted: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onUpdateSetWeightAndReps: (entryId: String, setId: String, weightKg: Double?, reps: Int?) -> Unit =
        { _, _, _, _ -> },
    onCycleSetType: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onAddSet: (entryId: String) -> Unit = {},
    onAddExerciseClick: () -> Unit = {},
    onOpenPlateCalc: (entryId: String, set: StrengthSetLog) -> Unit = { _, _ -> },
    onOpenSwap: (StrengthExerciseEntry) -> Unit = {},
    onOpenNotes: (StrengthExerciseEntry) -> Unit = {},
    onOpenKeypad: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onDeleteSet: (entryId: String, setId: String) -> Unit = { _, _ -> },
    onToggleSuperset: (entryId: String) -> Unit = {},
    onOpenQuickHistory: (exerciseId: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    LazyColumn(
        state = listState,
        modifier = modifier.padding(horizontal = FitBudDimens.SpaceLg),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        itemsIndexed(state.entries, key = { _, entry -> entry.entryId }) { index, entry ->
            StrengthExerciseCard(
                entry = entry,
                exerciseName = exerciseNames[entry.exerciseId] ?: entry.exerciseId,
                exerciseDef = exercisesById[entry.exerciseId],
                unitSystem = unitSystem,
                previousSets = state.previousByExerciseId[entry.exerciseId].orEmpty(),
                restBetweenRepsSec = state.restBetweenRepsByEntryId[entry.entryId] ?: 0,
                pinnedNote = proCallbacks.pinnedNotesByExerciseId[entry.exerciseId],
                plateauEvaluation = state.plateauByExerciseId[entry.exerciseId],
                canLinkSuperset = index < state.entries.lastIndex,
                onToggleSet = { setId ->
                    performFitBudHaptic(haptics, FitBudHapticEvent.SET_COMPLETED)
                    onToggleSetCompleted(entry.entryId, setId)
                    val refs =
                        state.entries.map { e ->
                            SupersetEntryRef(
                                entryId = e.entryId,
                                supersetGroupId = e.supersetGroupId,
                                hasPendingSets = e.sets.any { !it.isCompleted && it.setId != setId },
                            )
                        }
                    SupersetFocusEngine.nextPendingEntryIndex(refs, index)?.let { nextIdx ->
                        if (entry.supersetGroupId != null && nextIdx != index) {
                            scope.launch { listState.animateScrollToItem(nextIdx) }
                        }
                    }
                },
                onDeleteSet = { setId -> onDeleteSet(entry.entryId, setId) },
                onToggleSuperset = { onToggleSuperset(entry.entryId) },
                onOpenQuickHistory = { onOpenQuickHistory(entry.exerciseId) },
                onUpdateSetWeightAndReps = { setId, wKg, reps ->
                    onUpdateSetWeightAndReps(entry.entryId, setId, wKg, reps)
                },
                onCycleSetType = { setId -> onCycleSetType(entry.entryId, setId) },
                onAddSet = { onAddSet(entry.entryId) },
                onOpenPlateCalc = {
                    val targetSet = entry.sets.firstOrNull { !it.isCompleted } ?: entry.sets.firstOrNull()
                    if (targetSet != null) onOpenPlateCalc(entry.entryId, targetSet)
                },
                onGenerateWarmups = {
                    val refWeight =
                        entry.sets.firstOrNull { (it.weightKg ?: 0.0) > 0.0 }?.weightKg
                            ?: state.previousByExerciseId[entry.exerciseId]?.firstOrNull()?.weightKg
                            ?: 60.0
                    proCallbacks.onGenerateWarmups(entry.entryId, refWeight)
                },
                onOpenSwap = { onOpenSwap(entry) },
                onOpenNotes = { onOpenNotes(entry) },
                onOpenKeypad = {
                    val targetSet = entry.sets.firstOrNull { !it.isCompleted } ?: entry.sets.firstOrNull()
                    if (targetSet != null) onOpenKeypad(entry.entryId, targetSet.setId)
                },
                onOpenSetKeypad = { setId -> onOpenKeypad(entry.entryId, setId) },
                onApplyDeload = {
                    entry.sets.filter { !it.isCompleted }.forEach { set ->
                        val baseKg = set.weightKg ?: return@forEach
                        val reduced = (round((baseKg * 0.90) / 2.5) * 2.5).coerceAtLeast(2.5)
                        onUpdateSetWeightAndReps(entry.entryId, set.setId, reduced, set.reps)
                    }
                },
            )
        }
        item {
            OutlinedButton(
                onClick = onAddExerciseClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(text = "+ Añadir ejercicio")
            }
        }
    }
}

@Composable
private fun RoutineDiffDialog(onDismissRoutinePrompt: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onDismissRoutinePrompt(false) },
        title = { Text("¿Actualizar plantilla?") },
        text = { Text("Has modificado series o ejercicios respecto a la rutina original.") },
        confirmButton = {
            Button(onClick = { onDismissRoutinePrompt(true) }) {
                Text("Actualizar rutina")
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismissRoutinePrompt(false) }) {
                Text("Solo guardar sesión")
            }
        },
    )
}

@Composable
private fun StrengthLiveSummaryBar(
    state: StrengthWorkoutUiState,
    unitSystem: MeasurementUnitSystem,
) {
    val displayVolume = UnitConverters.kgToDisplay(state.totalVolumeKg, unitSystem).roundToInt()
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceXs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$displayVolume $unitLabel · ${state.completedSetCount} series · ${state.totalRepsCount} reps",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.liveHeartRateBpm != null) {
            HeartRateZonePill(
                bpm = state.liveHeartRateBpm,
                zone = state.liveHeartRateZone,
                sourceLabel = "Watch",
            )
        }
    }
}

private data class StrengthProModalState(
    val plateTarget: Pair<String, StrengthSetLog>?,
    val swapTarget: StrengthExerciseEntry?,
    val notesTarget: StrengthExerciseEntry?,
    val exercisesById: Map<String, ExerciseDefinition>,
    val onDismissPlate: () -> Unit,
    val onDismissSwap: () -> Unit,
    val onDismissNotes: () -> Unit,
)

@Composable
private fun StrengthProDialogsHost(
    modalState: StrengthProModalState,
    state: StrengthWorkoutUiState,
    unitSystem: MeasurementUnitSystem,
    proCallbacks: StrengthProCallbacks,
) {
    modalState.plateTarget?.let { (entryId, set) ->
        PlateCalculatorDialog(
            input =
                PlateDialogInput(
                    initialWeightKg = set.weightKg ?: 60.0,
                    inventory = proCallbacks.plateInventory,
                    unitSystem = unitSystem,
                ),
            onApplyWeightKg = { weightKg ->
                proCallbacks.onApplyPlateWeightKg(entryId, set.setId, weightKg)
                modalState.onDismissPlate()
            },
            onDismiss = modalState.onDismissPlate,
        )
    }
    modalState.swapTarget?.let { entry ->
        modalState.exercisesById[entry.exerciseId]?.let { def ->
            SwapExerciseDialog(
                current = def,
                catalog = state.catalog,
                onSwap = { replacementId, updatePlan ->
                    proCallbacks.onSwapExercise(entry.entryId, replacementId, updatePlan)
                    modalState.onDismissSwap()
                },
                onDismiss = modalState.onDismissSwap,
            )
        }
    }
    modalState.notesTarget?.let { entry ->
        ExerciseNotesDialog(
            entry = entry,
            exerciseName = modalState.exercisesById[entry.exerciseId]?.name ?: entry.exerciseId,
            pinnedNote = proCallbacks.pinnedNotesByExerciseId[entry.exerciseId],
            onSave = { sessionNote, pinnedNote ->
                proCallbacks.onSaveExerciseNotes(entry.entryId, entry.exerciseId, sessionNote, pinnedNote)
                modalState.onDismissNotes()
            },
            onDismiss = modalState.onDismissNotes,
        )
    }
}

@Composable
private fun StrengthExerciseCard(
    entry: StrengthExerciseEntry,
    exerciseName: String,
    exerciseDef: ExerciseDefinition? = null,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    previousSets: List<PreviousSetRecord> = emptyList(),
    restBetweenRepsSec: Int = 0,
    pinnedNote: String? = null,
    plateauEvaluation: PlateauEvaluation? = null,
    canLinkSuperset: Boolean = false,
    onToggleSet: (String) -> Unit = {},
    onDeleteSet: (String) -> Unit = {},
    onToggleSuperset: () -> Unit = {},
    onOpenQuickHistory: () -> Unit = {},
    onUpdateSetWeightAndReps: (setId: String, weightKg: Double?, reps: Int?) -> Unit = { _, _, _ -> },
    onCycleSetType: (String) -> Unit = {},
    onAddSet: () -> Unit = {},
    onOpenPlateCalc: () -> Unit = {},
    onGenerateWarmups: () -> Unit = {},
    onOpenSwap: () -> Unit = {},
    onOpenNotes: () -> Unit = {},
    onOpenKeypad: () -> Unit = {},
    onOpenSetKeypad: (String) -> Unit = {},
    onApplyDeload: () -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (entry.supersetGroupId != null) {
                Box(
                    modifier =
                        Modifier
                            .width(FitBudDimens.SupersetBarWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.secondary),
                )
            }
            Column(
                modifier = Modifier.weight(1f).padding(FitBudDimens.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            ) {
                ExerciseCardHeader(
                    exerciseName = exerciseName,
                    restTimerSeconds = entry.restTimerSeconds,
                    restBetweenRepsSec = restBetweenRepsSec,
                    onTitleClick = onOpenQuickHistory,
                    canLinkSuperset = canLinkSuperset,
                    isSuperset = entry.supersetGroupId != null,
                    onToggleSuperset = onToggleSuperset,
                )
                plateauEvaluation?.takeIf { it.status != PlateauStatus.PROGRESSING }?.let { eval ->
                    PlateauStatusBadge(
                        evaluation = eval,
                        onSwapClick = onOpenSwap,
                        onDeloadClick = onApplyDeload,
                    )
                }
                ExerciseProActionRow(
                    exercise = exerciseDef,
                    hasPinnedOrSessionNote = !entry.notes.isNullOrBlank() || !pinnedNote.isNullOrBlank(),
                    actions =
                        ExerciseProRowActions(
                            onOpenPlates = onOpenPlateCalc,
                            onGenerateWarmup = onGenerateWarmups,
                            onOpenSwap = onOpenSwap,
                            onOpenNotes = onOpenNotes,
                            onOpenKeypad = onOpenKeypad,
                        ),
                )
                if (!pinnedNote.isNullOrBlank()) {
                    Text(
                        text = "Nota fija: $pinnedNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                OverloadSuggestionBanner(previousSets = previousSets, unitSystem = unitSystem)
                SetTableHeaderRow(unitLabel = UnitConverters.weightUnitLabel(unitSystem))
                entry.sets.forEachIndexed { idx, set ->
                    SetTableRow(
                        set = set,
                        unitSystem = unitSystem,
                        previous = previousSets.getOrNull(idx),
                        onToggleCompleted = { onToggleSet(set.setId) },
                        onDelete = { onDeleteSet(set.setId) },
                        onCycleType = { onCycleSetType(set.setId) },
                        onUpdateValues = { wKg, reps -> onUpdateSetWeightAndReps(set.setId, wKg, reps) },
                        onOpenKeypad = { onOpenSetKeypad(set.setId) },
                    )
                }
                TextButton(
                    onClick = onAddSet,
                    modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(text = "+ Añadir serie")
                }
            }
        }
    }
}

@Composable
private fun ExerciseCardHeader(
    exerciseName: String,
    restTimerSeconds: Int?,
    restBetweenRepsSec: Int,
    onTitleClick: () -> Unit = {},
    canLinkSuperset: Boolean = false,
    isSuperset: Boolean = false,
    onToggleSuperset: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exerciseName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).clickable(onClick = onTitleClick),
        )
        if (canLinkSuperset) {
            TextButton(onClick = onToggleSuperset) {
                Text(
                    text = if (isSuperset) "Quitar SS" else "Superserie",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        val restParts =
            buildList {
                restTimerSeconds?.let { add("Serie ${it}s") }
                if (restBetweenRepsSec > 0) add("Rep ${restBetweenRepsSec}s")
            }
        if (restParts.isNotEmpty()) {
            Text(
                text = restParts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun DeletedSetUndoBanner(
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, FitBudColors.WarmupAmber),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceXs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Serie eliminada", style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = onUndo) {
                    Text("Deshacer", color = FitBudColors.PrimaryEmerald, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        }
    }
}

@Composable
private fun QuickExerciseHistoryDialog(
    exerciseName: String,
    recentSets: List<StrengthSetLogEntity>,
    unitSystem: MeasurementUnitSystem,
    onDismiss: () -> Unit,
) {
    val sessions =
        remember(recentSets) {
            recentSets
                .filter { it.isCompleted && (it.weightKg ?: 0.0) > 0.0 && (it.reps ?: 0) > 0 }
                .groupBy { it.sessionId }
                .values
                .sortedByDescending { list -> list.maxOfOrNull { it.completedAtUtcMillis ?: 0L } ?: 0L }
                .take(3)
        }
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Historial: $exerciseName", color = FitBudColors.PrimaryEmerald) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                if (sessions.isEmpty()) {
                    Text("Aún no hay sesiones previas para este ejercicio.")
                } else {
                    sessions.forEachIndexed { idx, sets ->
                        val best = sets.maxByOrNull { (it.weightKg ?: 0.0) * (1.0 + (it.reps ?: 0) / 30.0) }
                        val w =
                            best?.weightKg
                                ?.let { formatNumeric(UnitConverters.kgToDisplay(it, unitSystem)) }
                                ?: "-"
                        val r = best?.reps ?: 0
                        val e1rm = best?.let { (it.weightKg ?: 0.0) * (1.0 + r / 30.0) } ?: 0.0
                        val e1rmDisp = formatNumeric(UnitConverters.kgToDisplay(e1rm, unitSystem))
                        Text("Sesión ${idx + 1}: mejor $w $unitLabel × $r · 1RM est. $e1rmDisp $unitLabel")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun SetTableHeaderRow(unitLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Tipo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Anterior",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(unitLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Reps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("✓", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlateauStatusBadge(
    evaluation: PlateauEvaluation,
    onSwapClick: () -> Unit,
    onDeloadClick: () -> Unit,
) {
    val isDeload = evaluation.status == PlateauStatus.DELOAD_RECOMMENDED
    val accent = if (isDeload) FitBudColors.WarmupAmber else FitBudColors.SecondaryTeal
    val label = if (isDeload) "Descarga sugerida · Aplicar -10%" else "Estancado (3 ses.) · Variar ejercicio"
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = FitBudDimens.TouchMin)
                .clickable { if (isDeload) onDeloadClick() else onSwapClick() },
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd, vertical = FitBudDimens.SpaceXs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SetTableRow(
    set: StrengthSetLog,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    previous: PreviousSetRecord? = null,
    onToggleCompleted: () -> Unit = {},
    onDelete: () -> Unit = {},
    onCycleType: () -> Unit = {},
    onUpdateValues: (weightKg: Double?, reps: Int?) -> Unit = { _, _ -> },
    onOpenKeypad: () -> Unit = {},
) {
    var dragAccumulatedPx by remember(set.setId) { mutableFloatStateOf(0f) }
    val bgColor =
        if (set.isCompleted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val weightText =
        set.weightKg?.let { kg -> formatNumeric(UnitConverters.kgToDisplay(kg, unitSystem)) } ?: "—"
    val repsText = set.reps?.toString() ?: "—"
    val prevText =
        previous?.let { rec ->
            val disp = rec.weightKg?.let { formatNumeric(UnitConverters.kgToDisplay(it, unitSystem)) } ?: "-"
            "$disp×${rec.reps ?: 0}"
        } ?: "--"

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .pointerInput(set.setId) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount -> dragAccumulatedPx += dragAmount },
                        onDragCancel = { dragAccumulatedPx = 0f },
                        onDragEnd = {
                            if (dragAccumulatedPx >= 96f) {
                                onToggleCompleted()
                            } else if (dragAccumulatedPx <= -96f) {
                                onDelete()
                            }
                            dragAccumulatedPx = 0f
                        },
                    )
                },
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = bgColor,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (set.isCompleted) {
                    Box(
                        modifier =
                            Modifier
                                .width(FitBudDimens.SupersetBarWidth)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Row(
                    modifier = Modifier.weight(1f).padding(horizontal = FitBudDimens.SpaceXs, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
                ) {
                    SetTypeBadge(set = set, onCycleType = onCycleType)
                    Text(
                        text = prevText,
                        modifier = Modifier.weight(0.9f),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SetNumericInputsRow(
                        weightText = weightText,
                        repsText = repsText,
                        onOpenKeypad = onOpenKeypad,
                        modifier = Modifier.weight(1.85f),
                    )
                    if (set.achievedPrTypes.isNotEmpty()) {
                        Text(
                            text = "PR",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    SetCompletionButton(set = set, onToggleCompleted = onToggleCompleted)
                }
            }
            if (previous?.weightKg != null && previous.reps != null && !set.isCompleted) {
                OneTapPreviousSetActionsRow(
                    previous = previous,
                    unitSystem = unitSystem,
                    onApply = onUpdateValues,
                )
            }
        }
    }
}

@Composable
private fun OneTapPreviousSetActionsRow(
    previous: PreviousSetRecord,
    unitSystem: MeasurementUnitSystem,
    onApply: (weightKg: Double, reps: Int) -> Unit,
) {
    val prevWeightKg = previous.weightKg ?: return
    val prevReps = previous.reps ?: return
    val haptics = LocalHapticFeedback.current
    val stepKg = if (unitSystem == MeasurementUnitSystem.IMPERIAL) 2.26796 else 2.5
    val overload =
        ProgressiveOverloadAdvisor.computeOneTapOverload(
            targetRepRange = prevReps.coerceAtMost(8)..prevReps.coerceAtLeast(8),
            lastWeightKg = prevWeightKg,
            lastReps = prevReps,
            lastRpe = null,
            weightIncrementKg = stepKg,
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXs),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneTapActionChip(
            label = "= Igualar",
            accent = FitBudColors.SecondaryTeal,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onApply(prevWeightKg, prevReps)
            },
        )
        OneTapActionChip(
            label = "+ Progresar",
            accent = FitBudColors.PrimaryEmerald,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onApply(overload.weightKg, overload.reps)
            },
        )
    }
}

@Composable
private fun OneTapActionChip(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.heightIn(min = FitBudDimens.TouchMin).clickable(onClick = onClick),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = FitBudDimens.SpaceMd),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SetNumericInputsRow(
    weightText: String,
    repsText: String,
    onOpenKeypad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TactileNumericCell(
            text = weightText,
            contentDescription = "Peso $weightText, abrir teclado deportivo",
            onClick = onOpenKeypad,
            modifier = Modifier.weight(1f),
        )
        TactileNumericCell(
            text = repsText,
            contentDescription = "Repeticiones $repsText, abrir teclado deportivo",
            onClick = onOpenKeypad,
            modifier = Modifier.weight(0.85f),
        )
    }
}

@Composable
private fun TactileNumericCell(
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier
                .heightIn(min = FitBudDimens.TouchMin)
                .semantics { this.contentDescription = contentDescription }
                .clickable(onClick = onClick),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = FitBudDimens.SpaceXs)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SetTypeBadge(
    set: StrengthSetLog,
    onCycleType: () -> Unit,
) {
    val label =
        when (set.setType) {
            StrengthSetType.WARMUP -> "W"
            StrengthSetType.DROP_SET -> "D"
            StrengthSetType.FAILURE -> "F"
            StrengthSetType.NORMAL -> "${set.orderIndex + 1}"
        }
    val color =
        when (set.setType) {
            StrengthSetType.WARMUP -> FitBudColors.Zone3Amber
            StrengthSetType.DROP_SET -> MaterialTheme.colorScheme.secondary
            StrengthSetType.FAILURE -> MaterialTheme.colorScheme.error
            StrengthSetType.NORMAL -> MaterialTheme.colorScheme.onSurface
        }
    Surface(
        modifier =
            Modifier
                .width(40.dp)
                .heightIn(min = FitBudDimens.TouchMin)
                .clickable(onClick = onCycleType)
                .semantics { contentDescription = "Tipo de serie: ${set.setType.name}. Toca para cambiar" },
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = color,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SetCompletionButton(
    set: StrengthSetLog,
    onToggleCompleted: () -> Unit,
) {
    val bgColor =
        if (set.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor =
        if (set.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val contentColor =
        if (set.isCompleted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier =
            Modifier
                .size(FitBudDimens.IconButtonSize)
                .clickable(onClick = onToggleCompleted)
                .semantics {
                    contentDescription =
                        if (set.isCompleted) "Completada" else "Marcar serie ${set.orderIndex + 1} como hecha"
                },
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (set.isCompleted) "✓" else "○",
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RestTimerFloatingBar(
    timer: RestTimerState.Running,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotal = timer.totalSeconds.coerceAtLeast(1).toFloat()
    val progress = (timer.remainingSeconds.toFloat() / safeTotal).coerceIn(0f, 1f)
    Surface(
        modifier = modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        tonalElevation = FitBudDimens.SpaceXs,
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val restLabel =
                    if (timer.restKind == com.fitbud.core.domain.strength.RestTimerKind.BETWEEN_EXERCISES) {
                        "Descanso entre ejercicios"
                    } else {
                        "Descanso entre series"
                    }
                Text(
                    text = "$restLabel ${formatDurationSeconds(timer.remainingSeconds.toLong())}",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                    OutlinedButton(
                        onClick = { onAdjust(-15) },
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchWorkout),
                    ) {
                        Text("-15s")
                    }
                    OutlinedButton(
                        onClick = { onAdjust(15) },
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchWorkout),
                    ) {
                        Text("+15s")
                    }
                    Button(
                        onClick = onSkip,
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchWorkout),
                    ) {
                        Text("Saltar")
                    }
                }
            }
        }
    }
}

@Composable
fun ExerciseCatalogSection(
    state: StrengthWorkoutUiState,
    unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    allStrengthSets: List<StrengthSetLogEntity> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onSelectMuscle: (MuscleGroup?) -> Unit = {},
    onSelectEquipment: (EquipmentType?) -> Unit = {},
    onQuickStartExercise: (ExerciseDefinition) -> Unit = {},
    onAddExerciseToPlan: (ExerciseDefinition) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var inspectedExercise by remember { mutableStateOf<ExerciseDefinition?>(null) }
    val preview = remember(state.filteredCatalog) { state.filteredCatalog.take(50) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        ExerciseCatalogFiltersHeader(
            state = state,
            visibleCount = preview.size,
            onQueryChange = onQueryChange,
            onSelectMuscle = onSelectMuscle,
            onSelectEquipment = onSelectEquipment,
        )
        preview.forEach { exercise ->
            ExerciseCatalogItemCard(
                exercise = exercise,
                onInspect = { inspectedExercise = exercise },
                onQuickStart = { onQuickStartExercise(exercise) },
                onAddToPlan = { onAddExerciseToPlan(exercise) },
            )
        }
    }

    inspectedExercise?.let { exercise ->
        ExerciseDetailDialogHost(
            exercise = exercise,
            unitSystem = unitSystem,
            allStrengthSets = allStrengthSets,
            onQuickStart = {
                inspectedExercise = null
                onQuickStartExercise(exercise)
            },
            onAddToPlan = {
                inspectedExercise = null
                onAddExerciseToPlan(exercise)
            },
            onDismiss = { inspectedExercise = null },
        )
    }
}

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
                    label = { Text(muscleLabel(muscle)) },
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
                    label = { Text(equipmentLabel(eq)) },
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
                        text = "${exercise.primaryMuscle.name} · ${exercise.equipment.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onInspect) { Text("Detalle") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                Button(
                    onClick = onQuickStart,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(
                        text =
                            "Iniciar ${QuickStrengthDefaults.DEFAULT_SETS}×${QuickStrengthDefaults.DEFAULT_REPS} " +
                                "(${QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS}s)",
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                OutlinedButton(
                    onClick = onAddToPlan,
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text("+ Entrenamiento")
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
                    text = "${exercise.primaryMuscle.name} · ${exercise.equipment.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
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

internal fun formatNumeric(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

private fun muscleLabel(muscle: MuscleGroup?): String =
    when (muscle) {
        null -> "Todos"
        MuscleGroup.CHEST -> "Pecho"
        MuscleGroup.UPPER_BACK -> "Espalda alta"
        MuscleGroup.LATS -> "Dorsales"
        MuscleGroup.LOWER_BACK -> "Lumbar"
        MuscleGroup.SHOULDERS -> "Hombros"
        MuscleGroup.BICEPS -> "Bíceps"
        MuscleGroup.TRICEPS -> "Tríceps"
        MuscleGroup.FOREARMS -> "Antebrazos"
        MuscleGroup.QUADRICEPS -> "Cuádriceps"
        MuscleGroup.HAMSTRINGS -> "Isquios"
        MuscleGroup.GLUTES -> "Glúteos"
        MuscleGroup.CALVES -> "Gemelos"
        MuscleGroup.ADDUCTORS -> "Aductores"
        MuscleGroup.ABDUCTORS -> "Abductores"
        MuscleGroup.CORE -> "Core"
        MuscleGroup.FULL_BODY -> "Full Body"
        MuscleGroup.CARDIO -> "Cardio"
    }

private fun equipmentLabel(equipment: EquipmentType?): String =
    when (equipment) {
        null -> "Todo equipo"
        EquipmentType.BARBELL -> "Barra"
        EquipmentType.DUMBBELL -> "Mancuernas"
        EquipmentType.MACHINE -> "Máquina"
        EquipmentType.CABLE -> "Polea"
        EquipmentType.BODYWEIGHT -> "Peso corporal"
        EquipmentType.KETTLEBELL -> "Kettlebell"
        EquipmentType.RESISTANCE_BAND -> "Banda elástica"
        EquipmentType.SMITH_MACHINE -> "Multipower"
        EquipmentType.EZ_BAR -> "Barra Z"
        EquipmentType.PLATE -> "Discos"
        EquipmentType.BENCH -> "Banco"
        EquipmentType.OTHER -> "Otros"
    }
