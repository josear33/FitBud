@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.core.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.KineticExtendedColors
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.core.ui.theme.tabular

enum class MeridianKeycapStyle {
    PARCHMENT,
    PERSIMMON,
    LICHEN,
    PINE,
    FJORD,
}

enum class MeridianStampStyle {
    PAPER,
    LICHEN,
    PERSIMMON,
    FJORD,
}

data class MeridianMetricCell(
    val value: String,
    val label: String,
    val valueColor: Color? = null,
)

data class MeridianModuleConfig(
    val headerLeft: String? = null,
    val headerRight: String? = null,
    val headerRightColor: Color? = null,
    val cornerRadius: Dp = FitBudDimens.CornerLg,
    val bodyPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
)

/**
 * Draws the Meridian `14.dp` dot-matrix field manual texture plus 4 gentle topographic elevation waves.
 */
@Composable
fun Modifier.meridianDotMatrixAndTopo(): Modifier {
    val lineTint = FitBudThemeTokens.extended.borderStrong
    return drawBehind {
        val stepPx = FitBudDimens.TechGridStep.toPx()
        val dotColor = lineTint.copy(alpha = 0.10f)
        var y = stepPx * 0.5f
        while (y < size.height) {
            var x = stepPx * 0.5f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = 0.9.dp.toPx(), center = Offset(x, y))
                x += stepPx
            }
            y += stepPx
        }
        drawTopoWaveBand(lineTint)
    }
}

private fun DrawScope.drawTopoWaveBand(tint: Color) {
    val w = size.width
    val alphas = floatArrayOf(0.09f, 0.07f, 0.055f, 0.04f)
    val baseYs = floatArrayOf(42.dp.toPx(), 78.dp.toPx(), 116.dp.toPx(), 158.dp.toPx())
    for (idx in alphas.indices) {
        val y0 = baseYs[idx]
        val path =
            Path().apply {
                moveTo(-16f, y0)
                cubicTo(w * 0.22f, y0 - 26.dp.toPx(), w * 0.44f, y0 + 34.dp.toPx(), w * 0.68f, y0 + 2.dp.toPx())
                cubicTo(w * 0.84f, y0 - 20.dp.toPx(), w * 0.95f, y0 + 14.dp.toPx(), w + 16f, y0 - 8.dp.toPx())
            }
        drawPath(path = path, color = tint.copy(alpha = alphas[idx]), style = Stroke(width = 1.2.dp.toPx()))
    }
}

/**
 * Bold editorial masthead with monospaced index kicker (`FITBUD // 01 · ...`) and oversized display title.
 */
@Composable
fun MeridianTopoMasthead(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            leading?.invoke()
            Column {
                Text(
                    text = kicker.uppercase(),
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = ext.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title.uppercase(),
                    fontFamily = DisplayFontFamily,
                    fontSize = 26.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.9).sp,
                    color = ext.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            content = actions,
        )
    }
}

/**
 * Architectural Parchment module with `1.5.dp` Pine ink frame, `+3.dp` hard bevel, optional Pine hero deck
 * or warm technical header strip, and custom body/footer content.
 */
@Composable
fun MeridianFieldModule(
    modifier: Modifier = Modifier,
    config: MeridianModuleConfig = MeridianModuleConfig(),
    pineDeck: (@Composable ColumnScope.() -> Unit)? = null,
    footerGrid: (@Composable () -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(config.cornerRadius)
    val bevelColor = ext.bevelShadow
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(bottom = FitBudDimens.BevelModule)
                .drawBehind {
                    drawRoundRect(
                        color = bevelColor,
                        topLeft = Offset(0f, FitBudDimens.BevelModule.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(config.cornerRadius.toPx(), config.cornerRadius.toPx()),
                    )
                },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = ext.surfaceParchment,
            border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
        ) {
            Column {
                MeridianModuleHeaderIfPresent(config = config, ext = ext)
                pineDeck?.let { deck ->
                    Column(
                        modifier = Modifier.fillMaxWidth().background(ext.pineInk).padding(13.dp),
                        content = deck,
                    )
                }
                content?.let { body ->
                    if (pineDeck != null) {
                        HorizontalDivider(thickness = FitBudDimens.BorderArchitectural, color = ext.borderStrong)
                    }
                    Column(modifier = Modifier.fillMaxWidth().padding(config.bodyPadding), content = body)
                }
                footerGrid?.invoke()
            }
        }
    }
}

@Composable
private fun MeridianModuleHeaderIfPresent(
    config: MeridianModuleConfig,
    ext: KineticExtendedColors,
) {
    if (config.headerLeft == null && config.headerRight == null) return
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ext.surfaceParchmentWarm)
                .padding(horizontal = 13.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = (config.headerLeft ?: "").uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        config.headerRight?.let { rightText ->
            Text(
                text = rightText.uppercase(),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = config.headerRightColor ?: ext.inkPrimary,
                maxLines = 1,
            )
        }
    }
    HorizontalDivider(thickness = FitBudDimens.BorderArchitectural, color = ext.borderStrong)
}

/**
 * Edge-to-edge 3-column architectural KPI strip divided by `1.5.dp` structural hairlines.
 */
@Composable
fun MeridianCellGrid3(
    cells: List<MeridianMetricCell>,
    modifier: Modifier = Modifier,
    drawTopBorder: Boolean = true,
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = modifier.fillMaxWidth().background(ext.surfaceParchment)) {
        if (drawTopBorder) {
            HorizontalDivider(thickness = FitBudDimens.BorderArchitectural, color = ext.borderStrong)
        }
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            cells.forEachIndexed { index, cell ->
                if (index > 0) {
                    Box(
                        modifier =
                            Modifier
                                .width(FitBudDimens.BorderArchitectural)
                                .fillMaxHeight()
                                .background(ext.borderStrong),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = cell.value,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = cell.valueColor ?: ext.inkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = cell.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Pressable physical keycap button with animated vertical travel, `2.5.dp` bevel, and haptic feedback.
 */
@Composable
fun MeridianKeycapButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: MeridianKeycapStyle = MeridianKeycapStyle.PARCHMENT,
    leadingDotColor: Color? = null,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val travel by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh),
        label = "keycapTravel",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh),
        label = "keycapScale",
    )
    val (bg, fg) = resolveKeycapColors(style, ext)
    val radius = 10.dp
    Box(
        modifier =
            modifier
                .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
                .padding(bottom = FitBudDimens.BevelKeycap)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, FitBudDimens.BevelKeycap.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    )
                },
    ) {
        Row(
            modifier =
                Modifier
                    .offset(y = travel)
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(bg)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(radius))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                            onClick()
                        },
                    ).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            KeycapLabelContent(label = label, fg = fg, leadingDotColor = leadingDotColor)
        }
    }
}

@Composable
private fun KeycapLabelContent(
    label: String,
    fg: Color,
    leadingDotColor: Color?,
) {
    leadingDotColor?.let { dot ->
        Box(modifier = Modifier.padding(end = 6.dp).size(7.dp).clip(CircleShape).background(dot))
    }
    Text(
        text = label,
        fontFamily = DisplayFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.3.sp,
        color = fg,
        maxLines = 1,
        softWrap = false,
    )
}

/**
 * Square physical icon keycap (`34.dp` default) matching Meridian hardware switches.
 */
@Composable
fun MeridianIconKeycap(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: MeridianKeycapStyle = MeridianKeycapStyle.PARCHMENT,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val travel by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh),
        label = "iconTravel",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh),
        label = "iconScale",
    )
    val (bg, fg) = resolveKeycapColors(style, ext)
    val radius = 10.dp
    Box(
        modifier =
            modifier
                .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
                .padding(bottom = FitBudDimens.BevelKeycap)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, FitBudDimens.BevelKeycap.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    )
                },
    ) {
        Box(
            modifier =
                Modifier
                    .offset(y = travel)
                    .size(34.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(bg)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(radius))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                            onClick()
                        },
                    ).semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
        }
    }
}

/**
 * Monospaced technical stamp pill (`LICHEN`, `PERSIMMON`, `FJORD`, `PAPER`).
 */
@Composable
fun MeridianStampBadge(
    text: String,
    modifier: Modifier = Modifier,
    style: MeridianStampStyle = MeridianStampStyle.PAPER,
) {
    val ext = FitBudThemeTokens.extended
    val (bg, fg, borderCol) =
        when (style) {
            MeridianStampStyle.LICHEN -> Triple(ext.electricLichen, Color(0xFF11241E), Color(0xFF11241E))
            MeridianStampStyle.PERSIMMON -> Triple(ext.persimmonTint, ext.coralSoftText, ext.coralSoftText)
            MeridianStampStyle.FJORD -> Triple(ext.fjordTint, ext.glacierFjord, ext.glacierFjord)
            MeridianStampStyle.PAPER -> Triple(Color.White, Color(0xFF11241E), ext.borderStrong)
        }
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(bg)
                .border(1.2.dp, borderCol, shape)
                .padding(horizontal = 7.dp, vertical = 2.5.dp),
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
            color = fg,
            maxLines = 1,
        )
    }
}

private fun resolveKeycapColors(
    style: MeridianKeycapStyle,
    ext: KineticExtendedColors,
): Pair<Color, Color> =
    when (style) {
        MeridianKeycapStyle.PARCHMENT -> ext.surfaceParchment to ext.inkPrimary
        MeridianKeycapStyle.PERSIMMON -> ext.signalPersimmon to Color.White
        MeridianKeycapStyle.LICHEN -> ext.electricLichen to Color(0xFF11241E)
        MeridianKeycapStyle.PINE -> ext.pineInk to Color.White
        MeridianKeycapStyle.FJORD -> ext.glacierFjord to Color.White
    }
