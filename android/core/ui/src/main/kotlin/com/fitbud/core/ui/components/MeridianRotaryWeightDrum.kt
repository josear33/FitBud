@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

private const val WEIGHT_STEP_KG = 0.5
private const val WEIGHT_STEP_LB = 1.0
private const val PX_PER_STEP = 18f

data class MeridianDrumState(
    val exerciseName: String,
    val setOrderIndex: Int,
    val weightKg: Double?,
    val reps: Int?,
    val rpe: Double?,
    val setType: StrengthSetType,
    val unitSystem: MeasurementUnitSystem,
    val isBodyweight: Boolean = false,
    val restTimerState: RestTimerState = RestTimerState.Idle,
)

data class MeridianDrumCallbacks(
    val onSetWeightKg: (Double?) -> Unit,
    val onRepsDelta: (Int) -> Unit,
    val onSelectRpe: (Double?) -> Unit,
    val onSelectSetType: (StrengthSetType) -> Unit,
    val onCompleteSet: () -> Unit,
    val onAdjustRest: (Int) -> Unit,
    val onSkipRest: () -> Unit,
    val onDeleteSet: (() -> Unit)? = null,
    val onExpandRestOverlay: (() -> Unit)? = null,
)

/**
 * Quantizes horizontal drum drag distance into snapped weight increments (`0.5 kg` / `1.0 lb`),
 * clamped safely inside `[minValue, maxValue]`.
 */
fun quantizeRotaryWeight(
    baseValue: Double,
    dragPx: Float,
    pxPerStep: Float = PX_PER_STEP,
    stepSize: Double = WEIGHT_STEP_KG,
    minValue: Double = 0.0,
    maxValue: Double = 500.0,
): Double {
    val safeStep = if (stepSize > 0.0) stepSize else WEIGHT_STEP_KG
    val safePx = if (pxPerStep > 0f) pxPerStep else PX_PER_STEP
    val steps = (-dragPx / safePx).toDouble()
    val raw = baseValue + steps * safeStep
    val snapped = round(raw / safeStep) * safeStep
    return snapped.coerceIn(minValue, maxValue)
}

/**
 * Computes the WCAG 2.1 contrast ratio between two Compose [Color] values (`1.0..21.0`).
 */
fun meridianContrastRatio(
    foreground: Color,
    background: Color,
): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val bright = maxOf(l1, l2)
    val dark = minOf(l1, l2)
    return (bright + 0.05) / (dark + 0.05)
}

private fun relativeLuminance(color: Color): Double {
    fun channel(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

/**
 * 100% opaque docked FitBud Meridian hardware controller (`03 · FUERZA`, `UI-0007` §4.4):
 * integrated Pine rest strip, draggable Vernier weight drum with tap-to-type numeric fallback,
 * reps stepper, and Signal Persimmon `REGISTRAR SERIE ✓` keycap.
 */
@Composable
fun MeridianRotaryWeightDrum(
    state: MeridianDrumState,
    callbacks: MeridianDrumCallbacks,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    var showDirectKeypad by remember(state.exerciseName, state.setOrderIndex) { mutableStateOf(false) }
    val topShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(topShape)
                .background(ext.surfaceParchment)
                .border(2.dp, ext.borderStrong, topShape)
                .navigationBarsPadding(),
    ) {
        (state.restTimerState as? RestTimerState.Running)?.let { running ->
            IntegratedPineRestStrip(
                remainingSeconds = running.remainingSeconds,
                onAdjust = callbacks.onAdjustRest,
                onSkip = callbacks.onSkipRest,
                onExpand = callbacks.onExpandRestOverlay,
            )
        }
        if (showDirectKeypad) {
            DrumDirectKeypadHost(state = state, callbacks = callbacks, onDone = { showDirectKeypad = false })
        } else {
            DrumMainDeckBody(
                state = state,
                callbacks = callbacks,
                onOpenDirectKeypad = { showDirectKeypad = true },
            )
        }
    }
}

@Composable
private fun DrumDirectKeypadHost(
    state: MeridianDrumState,
    callbacks: MeridianDrumCallbacks,
    onDone: () -> Unit,
) {
    CompactWorkoutKeypad(
        state =
            CompactKeypadState(
                exerciseName = state.exerciseName,
                setOrderIndex = state.setOrderIndex,
                weightKg = state.weightKg,
                reps = state.reps,
                rpe = state.rpe,
                setType = state.setType,
                unitSystem = state.unitSystem,
                isBodyweight = state.isBodyweight,
            ),
        callbacks =
            CompactKeypadCallbacks(
                onWeightDeltaKg = { delta ->
                    callbacks.onSetWeightKg(((state.weightKg ?: 0.0) + delta).coerceAtLeast(0.0))
                },
                onRepsDelta = callbacks.onRepsDelta,
                onSelectRpe = callbacks.onSelectRpe,
                onSelectSetType = callbacks.onSelectSetType,
                onDone = onDone,
                onSetWeightKg = callbacks.onSetWeightKg,
                onSetReps = { target ->
                    val diff = (target ?: 0) - (state.reps ?: 0)
                    if (diff != 0) callbacks.onRepsDelta(diff)
                },
                onDeleteSet = callbacks.onDeleteSet,
            ),
    )
}

@Composable
private fun IntegratedPineRestStrip(
    remainingSeconds: Int,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    onExpand: (() -> Unit)? = null,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ext.pineInk)
                .clickable(enabled = onExpand != null, onClick = { onExpand?.invoke() })
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ext.electricLichen))
            Text(
                text = "DESCANSO",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB6C8C1),
            )
            Text(
                text = formatDurationSeconds(remainingSeconds.toLong()),
                fontFamily = DisplayFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
            )
            if (onExpand != null) {
                Text(
                    text = "AMPLIAR ⤢",
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RestStripChip("-15S", onClick = { onAdjust(-15) })
            RestStripChip("+15S", onClick = { onAdjust(15) })
            RestStripChip("SALTAR", highlight = true, onClick = onSkip)
        }
    }
}

@Composable
private fun RestStripChip(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(if (highlight) ext.electricLichen else Color(0xFF1B362D))
                .border(1.dp, if (highlight) ext.electricLichen else Color(0xFF3A5C50), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlight) Color(0xFF11241E) else Color.White,
        )
    }
}

@Composable
private fun DrumMainDeckBody(
    state: MeridianDrumState,
    callbacks: MeridianDrumCallbacks,
    onOpenDirectKeypad: () -> Unit,
) {
    val steps = buildWeightWellSteps(state.unitSystem)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DrumHeaderControlsRow(
            state = state,
            onCycleSetType = {
                val types = StrengthSetType.entries
                val next = types[(types.indexOf(state.setType) + 1) % types.size]
                callbacks.onSelectSetType(next)
            },
            onOpenDirectKeypad = onOpenDirectKeypad,
        )
        RotaryWeightWell(
            state = state,
            steps = steps,
            onSetWeightKg = callbacks.onSetWeightKg,
            onTapReadout = onOpenDirectKeypad,
        )
        DrumRepsAndRpeRow(
            reps = state.reps ?: 0,
            rpe = state.rpe,
            onRepsDelta = callbacks.onRepsDelta,
            onSelectRpe = callbacks.onSelectRpe,
        )
        MeridianKeycapButton(
            label = "COMPLETAR SERIE ✓",
            onClick = callbacks.onCompleteSet,
            style = MeridianKeycapStyle.PERSIMMON,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        )
    }
}

private data class WeightWellSteps(
    val coarseStepKg: Double,
    val fineStepKg: Double,
    val coarseLabel: String,
    val fineLabel: String,
    val unitLabel: String,
)

private fun buildWeightWellSteps(unitSystem: MeasurementUnitSystem): WeightWellSteps {
    val isMetric = unitSystem == MeasurementUnitSystem.METRIC
    return WeightWellSteps(
        coarseStepKg = if (isMetric) 2.5 else 2.26796,
        fineStepKg = if (isMetric) 0.5 else 0.453592,
        coarseLabel = if (isMetric) "2,5" else "5",
        fineLabel = if (isMetric) "0,5" else "1",
        unitLabel = UnitConverters.weightUnitLabel(unitSystem).uppercase(),
    )
}

@Composable
private fun DrumHeaderControlsRow(
    state: MeridianDrumState,
    onCycleSetType: () -> Unit,
    onOpenDirectKeypad: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val setTypeLabel =
        when (state.setType) {
            StrengthSetType.WARMUP -> "CALENT."
            StrengthSetType.DROP_SET -> "DROP SET"
            StrengthSetType.FAILURE -> "FALLO"
            StrengthSetType.NORMAL -> "NORMAL"
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ext.pineInk)
                    .clickable(onClick = onCycleSetType)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Text(
                text = "SERIE %02d · $setTypeLabel".format(state.setOrderIndex + 1),
                fontFamily = MonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
            )
        }
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenDirectKeypad)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Text(
                text = "TECLADO",
                fontFamily = MonoFontFamily,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        }
    }
}

@Composable
private fun DrumRepsAndRpeRow(
    reps: Int,
    rpe: Double?,
    onRepsDelta: (Int) -> Unit,
    onSelectRpe: (Double?) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RepsStepperKeycap(reps = reps, onDelta = onRepsDelta, modifier = Modifier.weight(1f))
        val rpeText = rpe?.let { "RPE ${formatRpeShort(it)}" } ?: "RPE —"
        Box(
            modifier =
                Modifier
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(12.dp))
                    .clickable {
                        val rpeOptions = listOf(null, 6.0, 7.0, 8.0, 9.0, 10.0)
                        val idx = rpeOptions.indexOfFirst { it == rpe }
                        onSelectRpe(rpeOptions[(idx + 1) % rpeOptions.size])
                    }.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = rpeText,
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        }
    }
}

private fun formatRpeShort(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

@Composable
private fun RotaryWeightWell(
    state: MeridianDrumState,
    steps: WeightWellSteps,
    onSetWeightKg: (Double?) -> Unit,
    onTapReadout: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val currentKg = state.weightKg ?: 0.0
    val currentDisplay = UnitConverters.kgToDisplay(currentKg, state.unitSystem)
    val isFreeBodyweight = state.isBodyweight && currentKg == 0.0
    val readout = if (isFreeBodyweight) "LIBRE" else String.format(Locale("es", "ES"), "%.1f", currentDisplay)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ext.surfaceRecessedTrack)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WeightCoarseRow(
            readout = readout,
            isFreeBodyweight = isFreeBodyweight,
            steps = steps,
            onTapReadout = onTapReadout,
            onDelta = { delta ->
                performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                onSetWeightKg((currentKg + delta).coerceAtLeast(0.0))
            },
        )
        WeightFineScrubRow(
            state = state,
            currentDisplay = currentDisplay,
            currentKg = currentKg,
            steps = steps,
            onSetWeightKg = onSetWeightKg,
        )
    }
}

@Composable
private fun WeightCoarseRow(
    readout: String,
    isFreeBodyweight: Boolean,
    steps: WeightWellSteps,
    onTapReadout: () -> Unit,
    onDelta: (Double) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperBigButton("−") { onDelta(-steps.coarseStepKg) }
        Column(
            modifier = Modifier.weight(1f).clickable(onClick = onTapReadout),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = readout,
                    fontFamily = DisplayFontFamily,
                    fontSize = 28.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkPrimary,
                )
                if (!isFreeBodyweight) {
                    Text(
                        text = steps.unitLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.inkSecondary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                    )
                }
            }
            Text(
                text = "±${steps.coarseLabel} ${steps.unitLabel} · desliza ajuste fino",
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
        }
        StepperBigButton("+") { onDelta(steps.coarseStepKg) }
    }
}

@Composable
private fun WeightFineScrubRow(
    state: MeridianDrumState,
    currentDisplay: Double,
    currentKg: Double,
    steps: WeightWellSteps,
    onSetWeightKg: (Double?) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val isMetric = state.unitSystem == MeasurementUnitSystem.METRIC
    val stepDisplay = if (isMetric) WEIGHT_STEP_KG else WEIGHT_STEP_LB
    var dragAccumPx by remember(state.setOrderIndex) { mutableFloatStateOf(0f) }
    var dragBaseVal by remember(state.setOrderIndex) { mutableStateOf(currentDisplay) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MicroStepChip("−${steps.fineLabel}") {
            performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
            onSetWeightKg((currentKg - steps.fineStepKg).coerceAtLeast(0.0))
        }
        RotaryTickRuler(
            currentValue = currentDisplay,
            dragOffsetPx = dragAccumPx,
            modifier =
                Modifier
                    .weight(1f)
                    .height(26.dp)
                    .rotaryWeightDrag(
                        key = state.setOrderIndex to isMetric,
                        onDragStart = {
                            dragBaseVal = UnitConverters.kgToDisplay(state.weightKg ?: 0.0, state.unitSystem)
                            dragAccumPx = 0f
                        },
                        onDragDelta = { delta ->
                            dragAccumPx += delta
                            val nextDisp = quantizeRotaryWeight(dragBaseVal, dragAccumPx, PX_PER_STEP, stepDisplay)
                            val nextKg = if (isMetric) nextDisp else nextDisp / 2.2046226218
                            if (kotlin.math.abs(nextKg - currentKg) >= 0.05) {
                                performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                                onSetWeightKg(nextKg)
                            }
                        },
                        onDragFinish = { dragAccumPx = 0f },
                    ),
        )
        MicroStepChip("+${steps.fineLabel}") {
            performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
            onSetWeightKg((currentKg + steps.fineStepKg).coerceAtLeast(0.0))
        }
    }
}

@Composable
private fun MicroStepChip(
    label: String,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier =
            Modifier
                .height(34.dp)
                .clip(shape)
                .background(Color.White)
                .border(1.5.dp, ext.borderStrong, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
    }
}

private fun Modifier.rotaryWeightDrag(
    key: Any,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragFinish: () -> Unit,
): Modifier =
    pointerInput(key) {
        detectHorizontalDragGestures(
            onDragStart = { onDragStart() },
            onHorizontalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
            onDragEnd = onDragFinish,
            onDragCancel = onDragFinish,
        )
    }

@Composable
private fun RotaryTickRuler(
    currentValue: Double,
    dragOffsetPx: Float,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Canvas(modifier = modifier) {
        val spacing = 12.dp.toPx()
        val midX = size.width * 0.5f
        val shift = ((currentValue * 2.0) % 1.0).toFloat() * spacing - (dragOffsetPx % spacing)
        val count = (size.width / spacing).toInt() + 2
        for (i in -count / 2..count / 2) {
            val x = midX + i * spacing + shift
            if (x in 0f..size.width) {
                val mod = kotlin.math.abs(i) % 5
                val tickH =
                    if (mod == 0) {
                        20.dp.toPx()
                    } else if (mod == 2) {
                        13.dp.toPx()
                    } else {
                        9.dp.toPx()
                    }
                val col = if (mod == 0) ext.inkPrimary else ext.inkPrimary.copy(alpha = 0.35f)
                drawLine(
                    col,
                    Offset(x, size.height - tickH),
                    Offset(x, size.height),
                    if (mod == 0) 2.dp.toPx() else 1.4.dp.toPx(),
                )
            }
        }
        drawLine(ext.signalPersimmon, Offset(midX, 0f), Offset(midX, size.height), 3.dp.toPx())
        drawCircle(ext.signalPersimmon, radius = 4.dp.toPx(), center = Offset(midX, 2.dp.toPx()))
    }
}

@Composable
private fun RepsStepperKeycap(
    reps: Int,
    onDelta: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier =
            modifier
                .height(52.dp)
                .clip(shape)
                .background(ext.surfaceParchmentWarm)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        StepperBigButton("−", sizeDp = 42) { onDelta(-1) }
        Text(
            text = "$reps REPS",
            fontFamily = DisplayFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        StepperBigButton("+", sizeDp = 42) { onDelta(1) }
    }
}

@Composable
private fun StepperBigButton(
    symbol: String,
    sizeDp: Int = 52,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier =
            Modifier
                .size(sizeDp.dp)
                .clip(shape)
                .background(Color.White)
                .border(2.dp, ext.borderStrong, shape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontFamily = DisplayFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
    }
}
