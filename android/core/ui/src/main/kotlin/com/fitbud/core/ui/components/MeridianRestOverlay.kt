@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val DIAL_TICKS = 60
private const val START_ANGLE_DEG = -90f
private const val FULL_SWEEP_DEG = 360f
private const val URGENT_THRESHOLD_SEC = 10
private const val FINAL_PULSE_SEC = 3
private const val ADJUST_STEP_SEC = 15

/**
 * Full-screen Meridian rest chronometer overlay with a 60-tick animated radial dial,
 * color transition into urgent Signal Persimmon, concentric final-3s pulse, and oversized
 * glove/sweat-friendly controls (`CHG-0039`).
 */
data class MeridianRestOverlayState(
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val restKindLabel: String,
    val nextSetSummary: String? = null,
)

@Composable
fun MeridianFullScreenRestOverlay(
    state: MeridianRestOverlayState,
    onAdjustSeconds: (Int) -> Unit,
    onSkip: () -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val safeTotal = state.totalSeconds.coerceAtLeast(1)
    val clampedRem = state.remainingSeconds.coerceIn(0, safeTotal)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedRem.toFloat() / safeTotal.toFloat(),
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "restDialProgress",
    )
    val isUrgent = clampedRem <= URGENT_THRESHOLD_SEC
    val accentColor by animateColorAsState(
        targetValue = if (isUrgent) ext.signalPersimmon else ext.electricLichen,
        animationSpec = tween(durationMillis = 320),
        label = "restDialAccent",
    )
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(ext.pineInk.copy(alpha = 0.90f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        RestOverlayHeader(state.restKindLabel, accentColor, onMinimize, Modifier.align(Alignment.TopCenter))
        RestOverlayCenterBlock(
            progress = animatedProgress,
            remainingSeconds = clampedRem,
            totalSeconds = safeTotal,
            accentColor = accentColor,
            nextSetSummary = state.nextSetSummary,
            modifier = Modifier.align(Alignment.Center),
        )
        RestOverlayActionDeck(
            isUrgent = isUrgent,
            onMinus15 = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAdjustSeconds(-ADJUST_STEP_SEC)
            },
            onPlus15 = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAdjustSeconds(ADJUST_STEP_SEC)
            },
            onSkip = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSkip()
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun RestOverlayCenterBlock(
    progress: Float,
    remainingSeconds: Int,
    totalSeconds: Int,
    accentColor: Color,
    nextSetSummary: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        RestChronometerDial(
            progress = progress,
            remainingSeconds = remainingSeconds,
            totalSeconds = totalSeconds,
            accentColor = accentColor,
            pulseActive = remainingSeconds in 1..FINAL_PULSE_SEC,
        )
        nextSetSummary?.takeIf { it.isNotBlank() }?.let { summary ->
            Surface(
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                color = Color(0xFF1A342B),
                border = BorderStroke(1.5.dp, Color(0xFF3E6356)),
            ) {
                Text(
                    text = summary,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RestOverlayHeader(
    restKindLabel: String,
    accentColor: Color,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DESCANSO ACTIVO",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                color = accentColor,
            )
            Text(
                text = restKindLabel,
                fontFamily = DisplayFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
        Surface(
            modifier = Modifier.clickable(onClick = onMinimize),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            color = Color(0xFF1A342B),
            border = BorderStroke(1.5.dp, Color(0xFF476D5F)),
        ) {
            Text(
                text = "MINIMIZAR",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun RestChronometerDial(
    progress: Float,
    remainingSeconds: Int,
    totalSeconds: Int,
    accentColor: Color,
    pulseActive: Boolean,
) {
    val infinite = rememberInfiniteTransition(label = "restFinalPulse")
    val pulseFrac by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "restPulseRing",
    )
    val palette = RestDialPalette(accent = accentColor, track = Color(0xFF234237), tick = Color(0xFF4F7265))
    Box(modifier = Modifier.size(260.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRestDialFace(progress, pulseActive, pulseFrac, palette)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatDurationSeconds(remainingSeconds.toLong()),
                fontFamily = DisplayFontFamily,
                fontSize = 58.sp,
                lineHeight = 58.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "DE ${formatDurationSeconds(totalSeconds.toLong())}",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9EB4AC),
            )
        }
    }
}

private data class RestDialPalette(
    val accent: Color,
    val track: Color,
    val tick: Color,
)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRestDialFace(
    progress: Float,
    pulseActive: Boolean,
    pulseFrac: Float,
    palette: RestDialPalette,
) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val dialRadius = size.minDimension * 0.43f
    if (pulseActive) {
        val pulseRadius = dialRadius + pulseFrac * 24.dp.toPx()
        drawCircle(
            color = palette.accent.copy(alpha = (1f - pulseFrac) * 0.45f),
            radius = pulseRadius,
            center = center,
            style = Stroke(width = 6.dp.toPx()),
        )
    }
    drawCircle(color = Color(0xFF132A22), radius = dialRadius, center = center)
    val strokeW = 14.dp.toPx()
    drawCircle(
        color = palette.track,
        radius = dialRadius - strokeW * 0.5f,
        center = center,
        style = Stroke(width = strokeW),
    )
    val arcRadius = dialRadius - strokeW * 0.5f
    drawArc(
        color = palette.accent,
        startAngle = START_ANGLE_DEG,
        sweepAngle = FULL_SWEEP_DEG * progress.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    drawRestDialTicks(center, dialRadius, progress, palette.accent, palette.tick)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRestDialTicks(
    center: Offset,
    dialRadius: Float,
    progress: Float,
    accentColor: Color,
    tickColor: Color,
) {
    val tickOuter = dialRadius + 10.dp.toPx()
    for (i in 0 until DIAL_TICKS) {
        val isMajor = i % 5 == 0
        val angle = ((i.toFloat() / DIAL_TICKS) * 2.0 * PI) - (PI / 2.0)
        val inner = dialRadius + if (isMajor) 2.dp.toPx() else 5.dp.toPx()
        val start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat())
        val end = Offset(center.x + (cos(angle) * tickOuter).toFloat(), center.y + (sin(angle) * tickOuter).toFloat())
        val lit = (i.toFloat() / DIAL_TICKS) <= progress
        drawLine(
            color = if (lit) accentColor.copy(alpha = 0.85f) else tickColor.copy(alpha = 0.45f),
            start = start,
            end = end,
            strokeWidth = if (isMajor) 2.8.dp.toPx() else 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun RestOverlayActionDeck(
    isUrgent: Boolean,
    onMinus15: () -> Unit,
    onPlus15: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RestBigAdjustButton(label = "−15 S", onClick = onMinus15, modifier = Modifier.weight(1f))
            RestBigAdjustButton(label = "+15 S", onClick = onPlus15, modifier = Modifier.weight(1f))
        }
        Surface(
            modifier = Modifier.fillMaxWidth().height(58.dp).clickable(onClick = onSkip),
            shape = RoundedCornerShape(16.dp),
            color = if (isUrgent) ext.signalPersimmon else ext.electricLichen,
            border = BorderStroke(2.dp, Color(0xFF0A1713)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "SALTAR DESCANSO ⏭",
                    fontFamily = DisplayFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isUrgent) Color.White else Color(0xFF11241E),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RestBigAdjustButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(56.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1C382F),
        border = BorderStroke(2.dp, Color(0xFF567D6F)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}
