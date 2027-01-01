@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens

/**
 * Signature FitBud Meridian floating navigation dock:
 * Deep Pine `#11241E` 4-tab capsule (active tab lit in solid Electric Lichen `#C9F23A`)
 * paired with a pressable `56.dp` Signal Persimmon `#FF521B` `+` quick-launch keycap (`UI-0007` §4.3).
 */
@Composable
fun MeridianFieldDock(
    items: List<KineticRailItem>,
    selectedId: String,
    onSelect: (KineticRailItem) -> Unit,
    onQuickAddClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val dockShape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .height(58.dp)
                    .clip(dockShape)
                    .background(ext.pineInk)
                    .border(1.5.dp, Color(0xFF08130F), dockShape)
                    .padding(horizontal = 5.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                MeridianDockTab(
                    item = item,
                    selected = item.id == selectedId,
                    onClick = { onSelect(item) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (onQuickAddClick != null) {
            MeridianQuickAddKeycap(onClick = onQuickAddClick)
        }
    }
}

@Composable
private fun MeridianDockTab(
    item: KineticRailItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessHigh),
        label = "meridianTabScale",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "meridianTabIconScale",
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) ext.electricLichen else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "meridianTabBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color(0xFF11241E) else Color(0xFF9BB0A8),
        animationSpec = tween(durationMillis = 180),
        label = "meridianTabFg",
    )
    Column(
        modifier =
            modifier
                .height(46.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .clip(RoundedCornerShape(13.dp))
                .background(pillBg)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                        onClick()
                    },
                ).semantics { contentDescription = item.label }
                .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MeridianDockTabContent(item = item, selected = selected, fg = fg, iconScale = iconScale)
    }
}

@Composable
private fun MeridianDockTabContent(
    item: KineticRailItem,
    selected: Boolean,
    fg: Color,
    iconScale: Float,
) {
    Icon(
        imageVector = item.icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(18.dp).graphicsLayer(scaleX = iconScale, scaleY = iconScale),
    )
    Text(
        text = item.label.uppercase(),
        fontFamily = DisplayFontFamily,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
        letterSpacing = 0.2.sp,
        color = fg,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun MeridianQuickAddKeycap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val travel by animateDpAsState(
        targetValue = if (pressed) 2.5.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessHigh),
        label = "plusTravel",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessHigh),
        label = "plusScale",
    )
    val radius = 18.dp
    val bevel = 3.5.dp

    Box(
        modifier =
            modifier
                .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
                .padding(bottom = bevel)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, bevel.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    )
                },
    ) {
        Box(
            modifier =
                Modifier
                    .offset(y = travel)
                    .size(56.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(ext.signalPersimmon)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, RoundedCornerShape(radius))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                            performFitBudHaptic(haptics, FitBudHapticEvent.NUMERIC_TICK)
                            onClick()
                        },
                    ).semantics { contentDescription = "Acción rápida" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FitBudIcons.ActionAdd,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
