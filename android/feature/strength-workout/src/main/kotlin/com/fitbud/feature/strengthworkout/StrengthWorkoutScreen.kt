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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.fitbud.core.domain.strength.ExerciseTrackingType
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
import com.fitbud.core.ui.components.KineticRailSide
import com.fitbud.core.ui.components.PlateCalculatorDialog
import com.fitbud.core.ui.components.PlateDialogInput
import com.fitbud.core.ui.components.equipmentLabelEs
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.muscleLabelEs
import com.fitbud.core.ui.components.performFitBudHaptic
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlinx.coroutines.flow.distinctUntilChanged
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
    onSelectSetType: (entryId: String, setId: String, setType: StrengthSetType) -> Unit = { _, _, _ -> },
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
    railSide: KineticRailSide = KineticRailSide.RIGHT,
) {
    val ext = FitBudThemeTokens.extended
    val exerciseNames = state.catalog.associate { it.exerciseId to it.name }
    val exercisesById = state.catalog.associateBy { it.exerciseId }
    val liveIntensities =
        remember(state.entries, exercisesById) {
            computeLiveMuscleIntensities(state.entries, exercisesById)
        }
    val dominantSummary =
        remember(state.entries, exercisesById) {
            computeDominantMuscleSets(state.entries, exercisesById)?.let { (muscle, sets) ->
                "${muscleLabelEs(muscle)} · $sets ser."
            }
        }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeEntryIndex by remember { mutableStateOf(0) }
    var stageExpanded by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var plateTarget by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }
    var swapTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var notesTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var keypadTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var historyTargetId by remember { mutableStateOf<String?>(null) }
    var undoDeletedSet by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }
    val canvasBrush = Brush.verticalGradient(listOf(ext.canvasTop, ext.canvasBottom))

    LaunchedEffect(listState, state.entries.size) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstIdx ->
                if (state.entries.isNotEmpty() && firstIdx in state.entries.indices) {
                    activeEntryIndex = firstIdx
                }
            }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80 }
            .distinctUntilChanged()
            .collect { scrolled ->
                if (scrolled) stageExpanded = false
            }
    }
    LaunchedEffect(keypadTarget) {
        if (keypadTarget != null) stageExpanded = false
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(canvasBrush)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FitBudTopBar(
                title = state.customSessionTitle ?: state.activeRoutine?.name ?: "Fuerza",
                onHomeClick = onHomeClick,
                actions = {
                    TextButton(onClick = { showCancelDialog = true }) {
                        Text("Cancelar", color = ext.danger)
                    }
                    Button(
                        onClick = onFinishWorkout,
                        shape = RoundedCornerShape(FitBudDimens.CornerFull),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = ext.mintPrimary,
                                contentColor = ext.onMintPrimary,
                            ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Text("Finalizar", fontWeight = FontWeight.Bold)
                    }
                },
            )
            StrengthLiveSummaryBar(
                state = state,
                unitSystem = unitSystem,
                compactRestTimer = if (keypadTarget != null) state.restTimerState as? RestTimerState.Running else null,
                onSkipRest = onSkipRestTimer,
            )
            if (state.entries.isNotEmpty()) {
                ExerciseThreadRow(
                    entries = state.entries,
                    exercisesById = exercisesById,
                    activeIndex = activeEntryIndex,
                    onSelectIndex = { idx ->
                        activeEntryIndex = idx
                        scope.launch { listState.animateScrollToItem(idx) }
                    },
                    modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceXs),
                )
            }
            SplitHorizonStageCard(
                liveIntensities = liveIntensities,
                dominantSummary = dominantSummary,
                expanded = stageExpanded,
                onToggleExpanded = { stageExpanded = !stageExpanded },
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceXs),
            )
            StrengthEntriesLazyList(
                listState = listState,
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
            val kDef = exercisesById[kEntry.exerciseId]
            val kIsBodyweight =
                kDef?.equipment == EquipmentType.BODYWEIGHT ||
                    kDef?.trackingType == ExerciseTrackingType.BODYWEIGHT_REPS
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
                        isBodyweight = kIsBodyweight,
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
                        onSelectSetType = { type -> onSelectSetType(kEntry.entryId, kSet.setId, type) },
                        onDone = { keypadTarget = null },
                        onSetWeightKg = { weightKg ->
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, weightKg, kSet.reps)
                        },
                        onSetReps = { reps ->
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, kSet.weightKg, reps)
                        },
                        onDeleteSet = {
                            onDeleteSet(kEntry.entryId, kSet.setId)?.let { removed ->
                                undoDeletedSet = kEntry.entryId to removed
                            }
                            keypadTarget = null
                        },
                    ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else if (state.restTimerState is RestTimerState.Running) {
            StrengthRestFloatingPill(
                restTimerState = state.restTimerState,
                onAdjustRest = onAdjustRestTimer,
                onSkipRest = onSkipRestTimer,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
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
        // Keep railSide referenced gracefully for caller compatibility while Option A dock removes rail occlusion.
        @Suppress("UNUSED_EXPRESSION")
        railSide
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
    listState: androidx.compose.foundation.lazy.LazyListState,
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
                exerciseName = "${index + 1}. ${exerciseNames[entry.exerciseId] ?: entry.exerciseId}",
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
        item {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp))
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
    compactRestTimer: RestTimerState.Running? = null,
    onSkipRest: () -> Unit = {},
) {
    val ext = FitBudThemeTokens.extended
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
        if (compactRestTimer != null) {
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = ext.mintPrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ext.mintPrimary.copy(alpha = 0.55f)),
                modifier = Modifier.clickable(onClick = onSkipRest),
            ) {
                Text(
                    text = "Descanso ${formatDurationSeconds(compactRestTimer.remainingSeconds.toLong())}",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = ext.mintPrimary,
                )
            }
        } else if (state.liveHeartRateBpm != null) {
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
    val ext = FitBudThemeTokens.extended
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF111A2A),
        border = BorderStroke(1.dp, ext.borderSubtle),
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
                val isBodyweight =
                    exerciseDef?.equipment == EquipmentType.BODYWEIGHT ||
                        exerciseDef?.trackingType == ExerciseTrackingType.BODYWEIGHT_REPS
                val nextIncompleteIndex = entry.sets.indexOfFirst { !it.isCompleted }
                ExerciseCardHeader(
                    exerciseName = exerciseName,
                    restTimerSeconds = entry.restTimerSeconds,
                    restBetweenRepsSec = restBetweenRepsSec,
                    onTitleClick = onOpenQuickHistory,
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
                            onOpenHistory = onOpenQuickHistory,
                            onToggleSuperset = onToggleSuperset,
                            canLinkSuperset = canLinkSuperset,
                            isSuperset = entry.supersetGroupId != null,
                        ),
                )
                if (!pinnedNote.isNullOrBlank()) {
                    Text(
                        text = "Nota fija: $pinnedNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                OverloadSuggestionBanner(
                    previousSets = previousSets,
                    unitSystem = unitSystem,
                    onApplyTarget =
                        if (nextIncompleteIndex >= 0 && !isBodyweight) {
                            val nextSet = entry.sets[nextIncompleteIndex]
                            { wKg, reps -> onUpdateSetWeightAndReps(nextSet.setId, wKg, reps) }
                        } else {
                            null
                        },
                )
                entry.sets.forEachIndexed { idx, set ->
                    SetTableRow(
                        set = set,
                        unitSystem = unitSystem,
                        isBodyweight = isBodyweight,
                        showQuickHints = idx == nextIncompleteIndex,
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
                    modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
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
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exerciseName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).clickable(onClick = onTitleClick),
        )
        val restParts =
            buildList {
                restTimerSeconds?.let { add("${it}s") }
                if (restBetweenRepsSec > 0) add("rep ${restBetweenRepsSec}s")
            }
        if (restParts.isNotEmpty()) {
            Text(
                text = restParts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium.tabular(),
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
    isBodyweight: Boolean = false,
    showQuickHints: Boolean = false,
    previous: PreviousSetRecord? = null,
    onToggleCompleted: () -> Unit = {},
    onDelete: () -> Unit = {},
    onCycleType: () -> Unit = {},
    onUpdateValues: (weightKg: Double?, reps: Int?) -> Unit = { _, _ -> },
    onOpenKeypad: () -> Unit = {},
) {
    var dragAccumulatedPx by remember(set.setId) { mutableFloatStateOf(0f) }
    val ext = FitBudThemeTokens.extended
    val completedBrush =
        Brush.horizontalGradient(listOf(ext.coralEffort.copy(alpha = 0.14f), Color(0xFF1A2436)))
    val rowBg = if (set.isCompleted) Color.Transparent else Color(0xFF1A2436)
    val rowBorder = if (set.isCompleted) ext.coralEffort.copy(alpha = 0.50f) else ext.borderSubtle
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    val weightText =
        set.weightKg?.let { kg -> formatNumeric(UnitConverters.kgToDisplay(kg, unitSystem)) } ?: "—"
    val repsText = set.reps?.toString() ?: "—"
    val readoutText =
        if (isBodyweight && (set.weightKg == null || set.weightKg == 0.0)) {
            "Peso corporal × $repsText"
        } else {
            "$weightText $unitLabel × $repsText"
        }
    val hasValidPr =
        set.achievedPrTypes.isNotEmpty() &&
            ((set.weightKg ?: 0.0) > 0.0 || (isBodyweight && (set.reps ?: 0) > 0))
    val setTypeCode =
        when (set.setType) {
            StrengthSetType.WARMUP -> "C"
            StrengthSetType.DROP_SET -> "D"
            StrengthSetType.FAILURE -> "F"
            StrengthSetType.NORMAL -> "${set.orderIndex + 1}"
        }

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
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
        border = BorderStroke(1.dp, rowBorder),
    ) {
        Column(
            modifier =
                if (set.isCompleted) {
                    Modifier.fillMaxWidth().background(completedBrush)
                } else {
                    Modifier.fillMaxWidth()
                },
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = setTypeCode,
                    modifier = Modifier.width(22.dp).clickable(onClick = onCycleType),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = if (set.setType == StrengthSetType.NORMAL) ext.inkDim else ext.coralSoftText,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenKeypad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = ext.inkPrimary,
                        maxLines = 1,
                    )
                    set.rpe?.let { rpeVal ->
                        Text(
                            text = "· RPE ${formatNumeric(rpeVal)}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = ext.inkSecondary,
                            maxLines = 1,
                        )
                    }
                    if (hasValidPr) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ext.coralEffort.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ext.coralEffort.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = "✓ NUEVO PR",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.coralSoftText,
                                maxLines = 1,
                            )
                        }
                    }
                }
                SetCompletionButton(set = set, onToggleCompleted = onToggleCompleted)
            }
            val hasPrevLoad = (previous?.weightKg ?: 0.0) > 0.0 && previous?.reps != null
            val showOneTap = showQuickHints && !isBodyweight && !set.isCompleted && hasPrevLoad
            if (showOneTap && previous != null) {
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
    val prevLabel = "${formatNumeric(UnitConverters.kgToDisplay(prevWeightKg, unitSystem))}×$prevReps"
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
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Ant: $prevLabel",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = FitBudThemeTokens.extended.inkSecondary,
            modifier = Modifier.weight(1f),
        )
        OneTapActionChip(
            label = "= Igualar",
            accent = FitBudColors.SecondaryTeal,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onApply(prevWeightKg, prevReps)
            },
        )
        OneTapActionChip(
            label = "+2.5 kg",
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
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.heightIn(min = 32.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SetCompletionButton(
    set: StrengthSetLog,
    onToggleCompleted: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val bgColor = if (set.isCompleted) ext.coralEffort.copy(alpha = 0.14f) else Color.Transparent
    val contentColor = if (set.isCompleted) ext.coralEffort else ext.inkDim
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .clickable(onClick = onToggleCompleted)
                .semantics {
                    contentDescription =
                        if (set.isCompleted) "Completada" else "Marcar serie ${set.orderIndex + 1} como hecha"
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FitBudIcons.ActionDone,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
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
    val ext = FitBudThemeTokens.extended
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
                        text = "${muscleLabelEs(exercise.primaryMuscle)} · ${equipmentLabelEs(exercise.equipment)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.inkSecondary,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onQuickStart,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    border = BorderStroke(1.dp, ext.mintPrimary.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                ) {
                    Text(
                        text = "Iniciar ${QuickStrengthDefaults.DEFAULT_SETS}×${QuickStrengthDefaults.DEFAULT_REPS}",
                        color = ext.mintPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(
                    onClick = onAddToPlan,
                    modifier = Modifier.heightIn(min = 42.dp),
                ) {
                    Text("+ Plan", color = ext.inkPrimary)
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
                    text = "${muscleLabelEs(exercise.primaryMuscle)} · ${equipmentLabelEs(exercise.equipment)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Técnica y ejecución",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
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
