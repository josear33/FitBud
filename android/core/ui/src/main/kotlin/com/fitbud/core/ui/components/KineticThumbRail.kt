@file:Suppress("MagicNumber", "LongParameterList")

package com.fitbud.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.BodyFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.core.ui.theme.FitBudThemeTokens

enum class KineticRailSide {
    RIGHT,
    LEFT,
}

val LocalKineticRailSide = staticCompositionLocalOf { KineticRailSide.RIGHT }
val LocalHasTopCornerRail = staticCompositionLocalOf { false }

data class KineticRailItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accentOverride: Color? = null,
)

/**
 * Adds horizontal safe padding only when an organic top-corner rail is actually mounted.
 */
@Composable
fun Modifier.kineticRailTopSafePadding(extraPadding: Dp = 0.dp): Modifier {
    if (!LocalHasTopCornerRail.current) return this
    val side = LocalKineticRailSide.current
    val railClear = FitBudDimens.ThumbRailSafePadding + extraPadding
    return if (side == KineticRailSide.RIGHT) {
        this.padding(end = railClear)
    } else {
        this.padding(start = railClear)
    }
}

/**
 * Sleek translucent glass card with crisp `1.dp` border and subtle specular top hairline.
 */
@Composable
fun KineticGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(FitBudDimens.SpaceLg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(cornerRadius)
    val bg = backgroundColor ?: ext.surfaceGlass
    val stroke = borderColor ?: ext.borderSubtle
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, stroke),
    ) {
        Column(
            modifier =
                Modifier
                    .drawBehind {
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(cornerRadius.toPx(), 0.7f),
                            end = Offset(size.width - cornerRadius.toPx(), 0.7f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            content = content,
        )
    }
}

/**
 * Organic curved vertical wave-dock thumb rail matching the Kinetic Ribbon reference silhouette.
 */
@Composable
fun KineticThumbRail(
    items: List<KineticRailItem>,
    selectedId: String,
    onSelect: (KineticRailItem) -> Unit,
    side: KineticRailSide = KineticRailSide.RIGHT,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val railWidth = if (compact) 54.dp else 62.dp
    val filletPx = if (compact) 22.dp else 28.dp

    Column(
        modifier =
            modifier
                .width(railWidth)
                .drawBehind {
                    drawOrganicRailDock(
                        side = side,
                        fillet = filletPx.toPx(),
                        fill = ext.surfaceGlassRail,
                        border = ext.borderHighlight,
                        glow = ext.mintPrimary,
                    )
                }.padding(
                    top = if (compact) 26.dp else 32.dp,
                    bottom = if (compact) 26.dp else 32.dp,
                    start = if (side == KineticRailSide.RIGHT) 8.dp else 2.dp,
                    end = if (side == KineticRailSide.RIGHT) 2.dp else 8.dp,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        items.forEach { item ->
            KineticRailNode(
                item = item,
                selected = item.id == selectedId,
                compact = compact,
                onClick = { onSelect(item) },
            )
        }
    }
}

private fun DrawScope.drawOrganicRailDock(
    side: KineticRailSide,
    fillet: Float,
    fill: Color,
    border: Color,
    glow: Color,
) {
    val w = size.width
    val h = size.height
    val innerX = if (side == KineticRailSide.RIGHT) 4.dp.toPx() else w - 4.dp.toPx()
    val edgeX = if (side == KineticRailSide.RIGHT) w else 0f
    val sign = if (side == KineticRailSide.RIGHT) 1f else -1f

    val dockPath =
        Path().apply {
            moveTo(edgeX, 0f)
            cubicTo(edgeX, fillet * 0.65f, innerX, fillet * 0.45f, innerX, fillet * 1.35f)
            lineTo(innerX, h - fillet * 1.35f)
            cubicTo(innerX, h - fillet * 0.45f, edgeX, h - fillet * 0.65f, edgeX, h)
            close()
        }
    val borderPath =
        Path().apply {
            moveTo(edgeX - sign * 0.5f, 0f)
            cubicTo(edgeX, fillet * 0.65f, innerX, fillet * 0.45f, innerX, fillet * 1.35f)
            lineTo(innerX, h - fillet * 1.35f)
            cubicTo(innerX, h - fillet * 0.45f, edgeX, h - fillet * 0.65f, edgeX - sign * 0.5f, h)
        }
    drawPath(path = dockPath, color = fill)
    drawPath(
        path = borderPath,
        color = glow.copy(alpha = 0.16f),
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        path = borderPath,
        color = border,
        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
    )
}

@Composable
private fun KineticRailNode(
    item: KineticRailItem,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "railScale",
    )
    val accent = item.accentOverride ?: ext.mintPrimary
    val iconTint = if (selected) ext.onMintPrimary else ext.inkSecondary
    val labelTint = if (selected) accent else ext.inkSecondary
    val badgeSize = if (compact) 32.dp else 38.dp

    Column(
        modifier =
            Modifier
                .size(width = 48.dp, height = if (compact) 46.dp else 54.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                        onClick()
                    },
                ).semantics { contentDescription = item.label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(badgeSize)
                    .drawBehind { if (selected) drawRailNodeGlow(accent) }
                    .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                    .background(if (selected) accent else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Text(
            text = item.label.take(if (compact) 6 else 8),
            fontFamily = BodyFontFamily,
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = labelTint,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun DrawScope.drawRailNodeGlow(accent: Color) {
    drawCircle(
        brush =
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.44f), Color.Transparent),
                center,
                size.maxDimension * 0.95f,
            ),
        radius = size.maxDimension * 0.95f,
    )
}

/**
 * Floating translucent bottom navigation dock with complete untruncated Spanish labels (Option A, `UI-0006` v1.1).
 */
@Composable
fun KineticFloatingBottomDock(
    items: List<KineticRailItem>,
    selectedId: String,
    onSelect: (KineticRailItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val dockShape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = dockShape,
        color = ext.surfaceGlassRail,
        border = BorderStroke(1.dp, ext.borderHighlight),
        tonalElevation = 6.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            color = Color.White.copy(alpha = 0.10f),
                            start = Offset(28.dp.toPx(), 0.7f),
                            end = Offset(size.width - 28.dp.toPx(), 0.7f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                FloatingDockNode(
                    item = item,
                    selected = item.id == selectedId,
                    onClick = { onSelect(item) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FloatingDockNode(
    item: KineticRailItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "dockScale",
    )
    val accent = item.accentOverride ?: ext.mintPrimary
    val contentTint = if (selected) accent else ext.inkSecondary
    val pillBg = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent

    Column(
        modifier =
            modifier
                .heightIn(min = 56.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .clip(RoundedCornerShape(20.dp))
                .background(pillBg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                        onClick()
                    },
                ).semantics { contentDescription = item.label }
                .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(item.icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(20.dp))
        Text(
            text = item.label,
            fontFamily = BodyFontFamily,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/**
 * Root shell mounting the floating bottom dock (`KineticFloatingBottomDock`) with clean content clearance.
 */
@Composable
fun KineticRibbonScaffold(
    railItems: List<KineticRailItem>,
    selectedRailId: String,
    onSelectRailItem: (KineticRailItem) -> Unit,
    railSide: KineticRailSide = KineticRailSide.RIGHT,
    showRail: Boolean = true,
    bottomBanner: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val canvasBrush = Brush.verticalGradient(colors = listOf(ext.canvasTop, ext.canvasBottom))
    val contentBottomInset = if (showRail) 86.dp else 0.dp
    val bannerBottomInset = if (showRail) 84.dp else 8.dp

    CompositionLocalProvider(
        LocalKineticRailSide provides railSide,
        LocalHasTopCornerRail provides false,
    ) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(canvasBrush)
                    .safeDrawingPadding(),
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(bottom = contentBottomInset)) {
                content()
            }
            bottomBanner?.let { banner ->
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .heightIn(min = FitBudDimens.TouchMin)
                            .padding(start = 16.dp, end = 16.dp, bottom = bannerBottomInset),
                ) {
                    banner()
                }
            }
            if (showRail) {
                KineticFloatingBottomDock(
                    items = railItems,
                    selectedId = selectedRailId,
                    onSelect = onSelectRailItem,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640, showBackground = true)
@Preview(widthDp = 412, heightDp = 915, showBackground = true)
@Composable
internal fun KineticRibbonScaffoldPreview() {
    FitBudTheme(darkTheme = true) {
        val sampleItems =
            listOf(
                KineticRailItem("home", "Inicio", FitBudIcons.RailHome),
                KineticRailItem("train", "Entrenar", FitBudIcons.RailTrain),
                KineticRailItem("health", "Salud", FitBudIcons.RailHealth),
                KineticRailItem("settings", "Ajustes", FitBudIcons.RailSettings),
            )
        KineticRibbonScaffold(
            railItems = sampleItems,
            selectedRailId = "home",
            onSelectRailItem = {},
        ) {
            KineticGlassCard(
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceLg, vertical = 120.dp),
            ) {
                Text("Full-Width Card Above Floating Dock", color = FitBudThemeTokens.extended.inkPrimary)
            }
        }
    }
}
