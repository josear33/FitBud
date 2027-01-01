@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.feature.strengthworkout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.PlateauEvaluation
import com.fitbud.core.domain.strength.PlateauStatus
import com.fitbud.core.domain.strength.ProgressiveOverloadAdvisor
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.LocalIsObsidianTheme
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.core.ui.theme.tabular
import java.util.Locale

@Composable
internal fun StrengthExerciseCard(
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
    val isBodyweight =
        exerciseDef?.equipment == EquipmentType.BODYWEIGHT ||
            exerciseDef?.trackingType == ExerciseTrackingType.BODYWEIGHT_REPS
    val nextIncompleteIndex = entry.sets.indexOfFirst { !it.isCompleted }
    val bestE1rmKg =
        entry.sets
            .filter { it.isCompleted && (it.weightKg ?: 0.0) > 0.0 && (it.reps ?: 0) > 0 }
            .maxOfOrNull { (it.weightKg ?: 0.0) * (1.0 + (it.reps ?: 0) / 30.0) }
            ?: previousSets.maxOfOrNull { (it.weightKg ?: 0.0) * (1.0 + (it.reps ?: 0) / 30.0) }
    val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
    val e1rmText =
        bestE1rmKg?.takeIf { it > 0.0 }?.let {
            "${formatNumeric(UnitConverters.kgToDisplay(it, unitSystem))} $unitLabel"
        }

    MeridianFieldModule(
        modifier =
            Modifier.animateContentSize(
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            ),
        config =
            MeridianModuleConfig(
                headerLeft = exerciseName.uppercase(),
                headerRight = e1rmText?.let { "1RM $it" } ?: entry.restTimerSeconds?.let { "${it}S" },
                headerRightColor = ext.glacierFjord,
                bodyPadding = PaddingValues(12.dp),
            ),
    ) {
        if (entry.supersetGroupId != null) {
            MeridianStampBadge(text = "SUPERSERIE ACTIVA", style = MeridianStampStyle.FJORD)
        }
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
                color = ext.glacierFjord,
            )
        }
        if (restBetweenRepsSec > 0) {
            Text(
                text = "Pausa entre reps: ${restBetweenRepsSec}s",
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                color = ext.inkSecondary,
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
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        ) {
            Text(
                text = "+ AÑADIR SERIE",
                fontFamily = MonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        }
    }
}

@Composable
internal fun DeletedSetUndoBanner(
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
internal fun QuickExerciseHistoryDialog(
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

private data class SetRowVisualSpec(
    val bgColor: Color,
    val borderColor: Color,
    val borderWidthDp: Float,
    val barColor: Color,
    val barWidthDp: Float,
    val textColor: Color,
    val checkBg: Color,
    val checkBorder: Color,
    val checkIconTint: Color,
)

@Composable
private fun resolveSetRowVisualSpec(
    isCompleted: Boolean,
    isActive: Boolean,
): SetRowVisualSpec {
    val ext = FitBudThemeTokens.extended
    val isDark = LocalIsObsidianTheme.current
    val doneFill = if (isDark) Color(0xFF143528) else Color(0xFFD8F0E2)
    val doneAccent = if (isDark) Color(0xFF2EC27E) else Color(0xFF15804E)
    val activeFill = if (isDark) Color(0xFF3A1E15) else Color(0xFFFFEFE6)
    val pendingFill = if (isDark) Color(0xFF162620) else Color(0xFFF2EEE3)
    val targetBg =
        when {
            isCompleted -> doneFill
            isActive -> activeFill
            else -> pendingFill
        }
    val targetBorder =
        when {
            isCompleted -> doneAccent
            isActive -> ext.signalPersimmon
            else -> ext.borderSubtle
        }
    val targetBar =
        when {
            isCompleted -> doneAccent
            isActive -> ext.signalPersimmon
            else -> ext.borderSubtle
        }
    val targetCheckBg =
        when {
            isCompleted -> doneAccent
            isActive -> if (isDark) ext.pineContainerMid else Color.White
            else -> Color.Transparent
        }
    val targetCheckBorder =
        when {
            isCompleted -> doneAccent
            isActive -> ext.signalPersimmon
            else -> ext.borderSubtle
        }
    val targetCheckIcon =
        when {
            isCompleted -> Color.White
            isActive -> ext.signalPersimmon
            else -> ext.inkDim
        }
    val bg by animateColorAsState(targetBg, tween(220), label = "setBg")
    val border by animateColorAsState(targetBorder, tween(220), label = "setBorder")
    val bar by animateColorAsState(targetBar, tween(220), label = "setBar")
    val checkBg by animateColorAsState(targetCheckBg, tween(200), label = "setCheckBg")
    val checkBorder by animateColorAsState(targetCheckBorder, tween(200), label = "setCheckBorder")
    val checkIcon by animateColorAsState(targetCheckIcon, tween(200), label = "setCheckIcon")
    return SetRowVisualSpec(
        bgColor = bg,
        borderColor = border,
        borderWidthDp =
            if (isActive) {
                2f
            } else if (isCompleted) {
                1.5f
            } else {
                1f
            },
        barColor = bar,
        barWidthDp = if (isCompleted || isActive) 5f else 3f,
        textColor = if (!isCompleted && !isActive) ext.inkSecondary else ext.inkPrimary,
        checkBg = checkBg,
        checkBorder = checkBorder,
        checkIconTint = checkIcon,
    )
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
    val isActive = showQuickHints && !set.isCompleted
    val visual = resolveSetRowVisualSpec(isCompleted = set.isCompleted, isActive = isActive)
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
                .animateContentSize(
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ).pointerInput(set.setId) {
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
        color = visual.bgColor,
        border = BorderStroke(visual.borderWidthDp.dp, visual.borderColor),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            color = visual.barColor,
                            topLeft = Offset.Zero,
                            size = Size(visual.barWidthDp.dp.toPx(), size.height),
                        )
                    }.padding(start = visual.barWidthDp.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (set.setType == StrengthSetType.NORMAL) {
                                    Color.White.copy(alpha = 0.65f)
                                } else {
                                    ext.persimmonTint
                                },
                            ).border(1.2.dp, visual.borderColor, RoundedCornerShape(9.dp))
                            .clickable(onClick = onCycleType),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = setTypeCode,
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (set.setType == StrengthSetType.NORMAL) visual.textColor else ext.coralSoftText,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenKeypad),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = if (isActive || set.isCompleted) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = visual.textColor,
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
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = ext.signalPersimmon,
                        ) {
                            Text(
                                text = "EN CURSO",
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                    if (hasValidPr) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ext.electricLichen,
                            border = BorderStroke(1.dp, Color(0xFF11241E)),
                        ) {
                            Text(
                                text = "✓ PR",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontFamily = MonoFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF11241E),
                                maxLines = 1,
                            )
                        }
                    }
                }
                SetCompletionButton(
                    set = set,
                    visual = visual,
                    onToggleCompleted = onToggleCompleted,
                )
            }
            val hasPrevLoad = (previous?.weightKg ?: 0.0) > 0.0 && previous?.reps != null
            val showOneTap = isActive && !isBodyweight && hasPrevLoad
            AnimatedVisibility(
                visible = showOneTap,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
            ) {
                previous?.let { prev ->
                    OneTapPreviousSetActionsRow(
                        previous = prev,
                        unitSystem = unitSystem,
                        onApply = onUpdateValues,
                    )
                }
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
    val ext = FitBudThemeTokens.extended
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
                .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Ant: $prevLabel",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = ext.inkSecondary,
            modifier = Modifier.weight(1f),
        )
        OneTapActionChip(
            label = "= Igualar",
            containerColor = ext.fjordTint,
            contentColor = ext.glacierFjord,
            borderColor = ext.glacierFjord,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onApply(prevWeightKg, prevReps)
            },
        )
        OneTapActionChip(
            label = "+2.5 kg",
            containerColor = ext.electricLichen,
            contentColor = Color(0xFF11241E),
            borderColor = Color(0xFF11241E),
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
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.heightIn(min = 32.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(FitBudDimens.CornerSm),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                color = contentColor,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun SetCompletionButton(
    set: StrengthSetLog,
    visual: SetRowVisualSpec,
    onToggleCompleted: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (set.isCompleted) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "checkScale",
    )
    Box(
        modifier =
            Modifier
                .size(52.dp)
                .clickable(onClick = onToggleCompleted)
                .semantics {
                    contentDescription =
                        if (set.isCompleted) "Completada" else "Marcar serie ${set.orderIndex + 1} como hecha"
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .clip(RoundedCornerShape(11.dp))
                    .background(visual.checkBg)
                    .border(2.dp, visual.checkBorder, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FitBudIcons.ActionDone,
                contentDescription = null,
                tint = visual.checkIconTint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

internal fun formatNumeric(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
