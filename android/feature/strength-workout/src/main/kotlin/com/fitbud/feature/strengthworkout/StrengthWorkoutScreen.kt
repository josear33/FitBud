@file:Suppress("MagicNumber", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.feature.strengthworkout

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.qol.SupersetEntryRef
import com.fitbud.core.domain.qol.SupersetFocusEngine
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.CancelWorkoutDialog
import com.fitbud.core.ui.components.FitBudHapticEvent
import com.fitbud.core.ui.components.MeridianDrumCallbacks
import com.fitbud.core.ui.components.MeridianDrumState
import com.fitbud.core.ui.components.MeridianFullScreenRestOverlay
import com.fitbud.core.ui.components.MeridianIconKeycap
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianRotaryWeightDrum
import com.fitbud.core.ui.components.MeridianTopoMasthead
import com.fitbud.core.ui.components.PlateCalculatorDialog
import com.fitbud.core.ui.components.PlateDialogInput
import com.fitbud.core.ui.components.performFitBudHaptic
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.round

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
) {
    val ext = FitBudThemeTokens.extended
    val exerciseNames = remember(state.catalog) { state.catalog.associate { it.exerciseId to it.name } }
    val exercisesById = remember(state.catalog) { state.catalog.associateBy { it.exerciseId } }
    val liveIntensities =
        remember(state.entries, exercisesById) {
            computeLiveMuscleIntensities(state.entries, exercisesById)
        }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeEntryIndex by remember { mutableStateOf(0) }
    var stageExpanded by remember { mutableStateOf(true) }
    var restOverlayMinimized by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    val runningRest = state.restTimerState as? RestTimerState.Running
    LaunchedEffect(runningRest?.exerciseId, runningRest?.totalSeconds) {
        if (runningRest != null) {
            restOverlayMinimized = false
        }
    }
    val showFullRestOverlay = runningRest != null && !restOverlayMinimized
    val blurModifier =
        if (showFullRestOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(10.dp)
        } else {
            Modifier
        }
    var plateTarget by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }
    var swapTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var notesTarget by remember { mutableStateOf<StrengthExerciseEntry?>(null) }
    var keypadTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var historyTargetId by remember { mutableStateOf<String?>(null) }
    var undoDeletedSet by remember { mutableStateOf<Pair<String, StrengthSetLog>?>(null) }
    val canvasBrush = Brush.verticalGradient(listOf(ext.canvasTop, ext.canvasBottom))
    val activeEntry = state.entries.getOrNull(activeEntryIndex)
    val activeDef = activeEntry?.let { exercisesById[it.exerciseId] }
    val defaultTargetSet =
        activeEntry?.sets?.firstOrNull { !it.isCompleted } ?: activeEntry?.sets?.firstOrNull()
    val drumTargetPair =
        remember(keypadTarget, activeEntry, defaultTargetSet) {
            keypadTarget?.let { (eId, sId) ->
                val e = state.entries.find { it.entryId == eId }
                val s = e?.sets?.find { it.setId == sId }
                if (e != null && s != null) e to s else null
            } ?: if (activeEntry != null && defaultTargetSet != null) activeEntry to defaultTargetSet else null
        }

    LaunchedEffect(listState, state.entries.size) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstIdx ->
                if (state.entries.isNotEmpty() && firstIdx in state.entries.indices) {
                    activeEntryIndex = firstIdx
                }
            }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(canvasBrush)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize().then(blurModifier)) {
            MeridianTopoMasthead(
                kicker =
                    if (state.entries.isNotEmpty()) {
                        "EJERCICIO %d DE %d".format(activeEntryIndex + 1, state.entries.size)
                    } else {
                        "SESIÓN DE FUERZA"
                    },
                title = state.customSessionTitle ?: state.activeRoutine?.name ?: "FUERZA",
                leading = {
                    MeridianIconKeycap(
                        icon = FitBudIcons.BackChevron,
                        contentDescription = "Volver",
                        onClick = onHomeClick,
                    )
                },
                actions = {
                    MeridianKeycapButton(
                        label = "${state.completedSetCount} SER",
                        onClick = { showCancelDialog = true },
                        style = MeridianKeycapStyle.PINE,
                        leadingDotColor = ext.electricLichen,
                    )
                    MeridianKeycapButton(
                        label = "FIN",
                        onClick = onFinishWorkout,
                        style = MeridianKeycapStyle.PERSIMMON,
                    )
                },
            )
            if (state.entries.isNotEmpty()) {
                MeridianExerciseSegmentsBar(
                    totalCount = state.entries.size,
                    activeIndex = activeEntryIndex,
                    completedFlags = state.entries.map { e -> e.sets.isNotEmpty() && e.sets.all { it.isCompleted } },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                )
            }
            SplitHorizonStageCard(
                liveIntensities = liveIntensities,
                activeExercise = activeDef,
                targetLabel = activeEntry?.let { "OBJ ${it.sets.size} SER" } ?: "SESIÓN ACTIVA",
                liveHeartRateBpm = state.liveHeartRateBpm,
                liveCaloriesKcal = state.liveCaloriesKcal,
                expanded = stageExpanded,
                onToggleExpanded = { stageExpanded = !stageExpanded },
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
            if (state.entries.size > 1) {
                ExerciseThreadRow(
                    entries = state.entries,
                    exercisesById = exercisesById,
                    activeIndex = activeEntryIndex,
                    onSelectIndex = { idx ->
                        activeEntryIndex = idx
                        scope.launch { listState.animateScrollToItem(idx) }
                    },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                )
            }
            StrengthEntriesLazyList(
                listState = listState,
                state = state,
                unitSystem = unitSystem,
                exerciseNames = exerciseNames,
                exercisesById = exercisesById,
                proCallbacks = proCallbacks,
                onToggleSetCompleted = { entryId, setId ->
                    val tappedIdx = state.entries.indexOfFirst { it.entryId == entryId }
                    if (tappedIdx >= 0) activeEntryIndex = tappedIdx
                    onToggleSetCompleted(entryId, setId)
                },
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

        AnimatedVisibility(
            visible = undoDeletedSet != null,
            enter = slideInVertically { it / 2 } + fadeIn(tween(180)),
            exit = slideOutVertically { it / 2 } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 178.dp),
        ) {
            undoDeletedSet?.let { (entryId, removedSet) ->
                DeletedSetUndoBanner(
                    onUndo = {
                        onRestoreSet(entryId, removedSet)
                        undoDeletedSet = null
                    },
                    onDismiss = { undoDeletedSet = null },
                )
            }
        }

        historyTargetId?.let { exId ->
            QuickExerciseHistoryDialog(
                exerciseName = exerciseNames[exId] ?: exId,
                recentSets = recentSetsByExerciseId[exId].orEmpty(),
                unitSystem = unitSystem,
                onDismiss = { historyTargetId = null },
            )
        }

        if (drumTargetPair != null) {
            val (kEntry, kSet) = drumTargetPair
            val kDef = exercisesById[kEntry.exerciseId]
            val kTitle = exerciseNames[kEntry.exerciseId] ?: kEntry.exerciseId
            val kIsBodyweight =
                kDef?.equipment == EquipmentType.BODYWEIGHT ||
                    kDef?.trackingType == ExerciseTrackingType.BODYWEIGHT_REPS
            MeridianRotaryWeightDrum(
                state =
                    MeridianDrumState(
                        exerciseName = kTitle,
                        setOrderIndex = kSet.orderIndex,
                        weightKg = kSet.weightKg,
                        reps = kSet.reps,
                        rpe = kSet.rpe,
                        setType = kSet.setType,
                        unitSystem = unitSystem,
                        isBodyweight = kIsBodyweight,
                        restTimerState = state.restTimerState,
                    ),
                callbacks =
                    MeridianDrumCallbacks(
                        onSetWeightKg = { weightKg ->
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, weightKg, kSet.reps)
                        },
                        onRepsDelta = { delta ->
                            val nextReps = ((kSet.reps ?: 0) + delta).coerceAtLeast(0)
                            onUpdateSetWeightAndReps(kEntry.entryId, kSet.setId, kSet.weightKg, nextReps)
                        },
                        onSelectRpe = { rpe -> proCallbacks.onUpdateSetRpe(kEntry.entryId, kSet.setId, rpe) },
                        onSelectSetType = { type -> onSelectSetType(kEntry.entryId, kSet.setId, type) },
                        onCompleteSet = {
                            onToggleSetCompleted(kEntry.entryId, kSet.setId)
                            keypadTarget = null
                        },
                        onAdjustRest = onAdjustRestTimer,
                        onSkipRest = onSkipRestTimer,
                        onExpandRestOverlay = { restOverlayMinimized = false },
                        onDeleteSet = {
                            onDeleteSet(kEntry.entryId, kSet.setId)?.let { removed ->
                                undoDeletedSet = kEntry.entryId to removed
                            }
                            keypadTarget = null
                        },
                    ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            AnimatedVisibility(
                visible = state.restTimerState is RestTimerState.Running,
                enter = slideInVertically { it } + fadeIn(tween(180)),
                exit = slideOutVertically { it } + fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            ) {
                StrengthRestFloatingPill(
                    restTimerState = state.restTimerState,
                    onAdjustRest = onAdjustRestTimer,
                    onSkipRest = onSkipRestTimer,
                )
            }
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

        AnimatedVisibility(
            visible = showFullRestOverlay,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            runningRest?.let { running ->
                val restTitle =
                    if (running.restKind == com.fitbud.core.domain.strength.RestTimerKind.BETWEEN_EXERCISES) {
                        "Entre ejercicios"
                    } else {
                        exerciseNames[running.exerciseId] ?: "Entre series"
                    }
                val nextSummary =
                    defaultTargetSet?.let { nextSet ->
                        val nextName = activeDef?.name ?: "Siguiente serie"
                        val weightPart =
                            nextSet.weightKg?.let { kg ->
                                val displayWeight =
                                    com.fitbud.core.domain.model.UnitConverters.kgToDisplay(kg, unitSystem)
                                val unitLabel =
                                    com.fitbud.core.domain.model.UnitConverters.weightUnitLabel(unitSystem)
                                "${formatNumeric(displayWeight)} $unitLabel × "
                            } ?: ""
                        "Siguiente: $nextName · $weightPart${nextSet.reps ?: 0} reps"
                    }
                MeridianFullScreenRestOverlay(
                    state =
                        com.fitbud.core.ui.components.MeridianRestOverlayState(
                            remainingSeconds = running.remainingSeconds,
                            totalSeconds = running.totalSeconds,
                            restKindLabel = restTitle,
                            nextSetSummary = nextSummary,
                        ),
                    onAdjustSeconds = onAdjustRestTimer,
                    onSkip = onSkipRestTimer,
                    onMinimize = { restOverlayMinimized = true },
                )
            }
        }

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
    listState: LazyListState,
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
            MeridianKeycapButton(
                label = "+ AÑADIR EJERCICIO",
                onClick = onAddExerciseClick,
                style = MeridianKeycapStyle.PARCHMENT,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Box(modifier = Modifier.fillMaxWidth().height(210.dp))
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
