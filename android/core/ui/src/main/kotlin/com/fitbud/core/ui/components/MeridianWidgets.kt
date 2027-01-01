@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.fitbud.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily

data class MeridianTicketStubSpec(
    val topLabel: String,
    val bigValue: String,
    val unitLabel: String,
    val stampText: String? = null,
)

/**
 * Recessed 2- or 3-position mechanical toggle switch (`UI-0007` §4.3).
 */
@Composable
fun MeridianMechanicalSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val trackShape = RoundedCornerShape(12.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(trackShape)
                .background(ext.surfaceRecessedTrack)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, trackShape)
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { idx, label ->
            MeridianSwitchSegment(
                idx = idx,
                label = label,
                active = idx == selectedIndex,
                onClick = {
                    if (idx != selectedIndex) {
                        performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                        onSelect(idx)
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MeridianSwitchSegment(
    idx: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val optShape = RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessHigh),
        label = "switchScale_$idx",
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) ext.surfaceParchment else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "switchBg_$idx",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) ext.borderStrong else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "switchBorder_$idx",
    )
    val textColor by animateColorAsState(
        targetValue = if (active) ext.inkPrimary else ext.inkSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "switchText_$idx",
    )
    Box(
        modifier =
            modifier
                .height(31.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .clip(optShape)
                .background(bgColor)
                .border(FitBudDimens.BorderArchitectural, borderColor, optShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = MonoFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Technical gauge bar combining solid fills with `-45°` diagonal hatch on remaining capacity (`UI-0007` §4.3).
 */
@Composable
fun MeridianHatchedGauge(
    primaryFraction: Float,
    modifier: Modifier = Modifier,
    secondaryFraction: Float = 0f,
    primaryColor: Color? = null,
    secondaryColor: Color? = null,
) {
    val ext = FitBudThemeTokens.extended
    val pCol = primaryColor ?: ext.signalPersimmon
    val sCol = secondaryColor ?: ext.glacierFjord
    val trackBg = ext.surfaceParchmentWarm
    val borderCol = ext.borderStrong
    val animPrimary by animateFloatAsState(
        targetValue = primaryFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "gaugePrimary",
    )
    val animSecondary by animateFloatAsState(
        targetValue = secondaryFraction.coerceIn(0f, 1f - primaryFraction.coerceIn(0f, 1f)),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "gaugeSecondary",
    )
    val shape = RoundedCornerShape(6.dp)

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(shape)
                .border(FitBudDimens.BorderArchitectural, borderCol, shape),
    ) {
        drawRect(color = trackBg)
        drawDiagonalHatch(color = borderCol.copy(alpha = 0.16f), spacingPx = 7.dp.toPx(), strokePx = 1.6.dp.toPx())
        val pWidth = size.width * animPrimary
        val sWidth = size.width * animSecondary
        if (pWidth > 0f) {
            drawRect(color = pCol, size = Size(pWidth, size.height))
            if (pWidth < size.width - 1f) {
                drawLine(
                    color = borderCol,
                    start = Offset(pWidth, 0f),
                    end = Offset(pWidth, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }
        if (sWidth > 0f) {
            drawRect(color = sCol, topLeft = Offset(pWidth, 0f), size = Size(sWidth, size.height))
            val endX = pWidth + sWidth
            if (endX < size.width - 1f) {
                drawLine(
                    color = borderCol,
                    start = Offset(endX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }
    }
}

internal fun DrawScope.drawDiagonalHatch(
    color: Color,
    spacingPx: Float,
    strokePx: Float,
) {
    clipRect {
        val total = size.width + size.height
        var offset = -size.height
        while (offset <= total) {
            drawLine(
                color = color,
                start = Offset(offset, size.height),
                end = Offset(offset + size.height, 0f),
                strokeWidth = strokePx,
            )
            offset += spacingPx
        }
    }
}

/**
 * Die-cut Perforated Expedition Pass with semicircular side notches and dashed tear-off stub (`UI-0007` §4.4).
 */
@Composable
fun MeridianPerforatedTicket(
    stub: MeridianTicketStubSpec,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val radius = FitBudDimens.CornerLg
    val shape = RoundedCornerShape(radius)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(bottom = FitBudDimens.BevelModule)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, FitBudDimens.BevelModule.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    )
                },
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            shape = shape,
            color = ext.surfaceParchment,
            border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
        ) {
            TicketInnerBody(stub = stub, content = content)
        }
        TicketSideNotches(canvasColor = ext.canvasLimestone, borderColor = ext.borderStrong)
    }
}

@Composable
private fun TicketInnerBody(
    stub: MeridianTicketStubSpec,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(
            modifier =
                Modifier
                    .width(78.dp)
                    .fillMaxHeight()
                    .background(ext.persimmonTint)
                    .drawBehind {
                        drawLine(
                            color = ext.borderStrong,
                            start = Offset(size.width - 0.8f, 4.dp.toPx()),
                            end = Offset(size.width - 0.8f, size.height - 4.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                        )
                    }.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stub.topLabel.uppercase(),
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.coralSoftText,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stub.bigValue,
                fontFamily = DisplayFontFamily,
                fontSize = 22.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
            Text(
                text = stub.unitLabel.uppercase(),
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
            stub.stampText?.let { badge ->
                MeridianStampBadge(
                    text = badge,
                    style = MeridianStampStyle.PAPER,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            content = content,
        )
    }
}

@Composable
private fun BoxScope.TicketSideNotches(
    canvasColor: Color,
    borderColor: Color,
) {
    Canvas(modifier = Modifier.matchParentSize()) {
        val r = 7.dp.toPx()
        val cy = size.height * 0.5f
        val stroke = Stroke(width = 1.5.dp.toPx())
        drawCircle(color = canvasColor, radius = r, center = Offset(0f, cy))
        drawArc(
            color = borderColor,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(-r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = stroke,
        )
        drawCircle(color = canvasColor, radius = r, center = Offset(size.width, cy))
        drawArc(
            color = borderColor,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = stroke,
        )
    }
}

/**
 * Framed `#FFFFFF` viewport with 4 corner calibration reticles (`⌜ ⌝ ⌞ ⌟`) for 3D anatomy & alpine previews.
 */
@Composable
fun MeridianViewfinderBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 13.dp,
    backgroundColor: Color = Color.White,
    reticleColor: Color = Color(0xFF11241E),
    content: @Composable BoxScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(backgroundColor)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                .drawWithContent {
                    drawContent()
                    drawCornerReticles(reticleColor.copy(alpha = 0.55f))
                },
        content = content,
    )
}

private fun DrawScope.drawCornerReticles(color: Color) {
    val inset = 6.dp.toPx()
    val arm = 7.dp.toPx()
    val sw = 1.5.dp.toPx()
    val right = size.width - inset
    val bottom = size.height - inset
    drawLine(color, Offset(inset, inset), Offset(inset + arm, inset), sw)
    drawLine(color, Offset(inset, inset), Offset(inset, inset + arm), sw)
    drawLine(color, Offset(right, inset), Offset(right - arm, inset), sw)
    drawLine(color, Offset(right, inset), Offset(right, inset + arm), sw)
    drawLine(color, Offset(inset, bottom), Offset(inset + arm, bottom), sw)
    drawLine(color, Offset(inset, bottom), Offset(inset, bottom - arm), sw)
    drawLine(color, Offset(right, bottom), Offset(right - arm, bottom), sw)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - arm), sw)
}
