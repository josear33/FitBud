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
            )
        }
        if (showDirectKeypad) {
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
                        onDone = { showDirectKeypad = false },
                        onSetWeightKg = callbacks.onSetWeightKg,
                        onSetReps = { target ->
                            val diff = (target ?: 0) - (state.reps ?: 0)
                            if (diff != 0) callbacks.onRepsDelta(diff)
                        },
                        onDeleteSet = callbacks.onDeleteSet,
                    ),
            )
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
private fun IntegratedPineRestStrip(
    remainingSeconds: Int,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ext.pineInk)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.electricLichen))
            Text(
                text = "DESCANSO",
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA5B8B0),
            )
            Text(
                text = formatDurationSeconds(remainingSeconds.toLong()),
                fontFamily = MonoFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RestStripChip("-15S", onClick = { onAdjust(-15) })
            RestStripChip("+15S", onClick = { onAdjust(15) })
            RestStripChip("SALTAR ⏭", highlight = true, onClick = onSkip)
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RotaryWeightWell(
            state = state,
            onSetWeightKg = callbacks.onSetWeightKg,
            onTapReadout = onOpenDirectKeypad,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepsStepperKeycap(reps = state.reps ?: 0, onDelta = callbacks.onRepsDelta)
            MeridianKeycapButton(
                label = "REGISTRAR SERIE ✓",
                onClick = callbacks.onCompleteSet,
                style = MeridianKeycapStyle.PERSIMMON,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private data class RotaryReadoutSpec(
    val setOrderIndex: Int,
    val isMetric: Boolean,
    val showUnit: Boolean,
    val readoutText: String,
    val unitLabel: String,
)

@Composable
private fun RotaryWeightWell(
    state: MeridianDrumState,
    onSetWeightKg: (Double?) -> Unit,
    onTapReadout: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val isMetric = state.unitSystem == MeasurementUnitSystem.METRIC
    val stepDisplay = if (isMetric) WEIGHT_STEP_KG else WEIGHT_STEP_LB
    val currentKg = state.weightKg ?: 0.0
    val currentDisplay = UnitConverters.kgToDisplay(currentKg, state.unitSystem)
    val isFreeBodyweight = state.isBodyweight && currentKg == 0.0
    val readout = if (isFreeBodyweight) "LIBRE" else String.format(Locale("es", "ES"), "%.1f", currentDisplay)
    var dragAccumPx by remember(state.setOrderIndex) { mutableFloatStateOf(0f) }
    var dragBaseVal by remember(state.setOrderIndex) { mutableStateOf(currentDisplay) }
    val spec =
        RotaryReadoutSpec(
            setOrderIndex = state.setOrderIndex,
            isMetric = isMetric,
            showUnit = !isFreeBodyweight,
            readoutText = readout,
            unitLabel = UnitConverters.weightUnitLabel(state.unitSystem).uppercase(),
        )
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(ext.surfaceRecessedTrack)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(13.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        RotaryReadoutHeader(spec = spec, onTapReadout = onTapReadout)
        RotaryTickRuler(
            currentValue = currentDisplay,
            dragOffsetPx = dragAccumPx,
            modifier =
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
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
private fun RotaryReadoutHeader(
    spec: RotaryReadoutSpec,
    onTapReadout: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text =
                "TAMBOR DE CARGA · SERIE %02d (PASO ${if (spec.isMetric) "0,5" else "1"})"
                    .format(spec.setOrderIndex + 1),
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkSecondary,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clickable(onClick = onTapReadout),
        ) {
            Text(
                text = spec.readoutText,
                fontFamily = DisplayFontFamily,
                fontSize = 23.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
            if (spec.showUnit) {
                Text(
                    text = spec.unitLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkSecondary,
                    modifier = Modifier.padding(start = 3.dp, bottom = 2.dp),
                )
            }
        }
    }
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
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier =
            Modifier
                .height(40.dp)
                .clip(shape)
                .background(ext.surfaceParchmentWarm)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        StepperTinyButton("−") { onDelta(-1) }
        Text(
            text = "$reps REPS",
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
            modifier = Modifier.padding(horizontal = 3.dp),
        )
        StepperTinyButton("+") { onDelta(1) }
    }
}

@Composable
private fun StepperTinyButton(
    symbol: String,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier =
            Modifier
                .size(28.dp)
                .clip(shape)
                .background(Color.White)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            fontFamily = DisplayFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
    }
}
