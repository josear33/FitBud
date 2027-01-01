@file:Suppress("MagicNumber", "LongParameterList", "MatchingDeclarationName")

package com.fitbud.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.core.ui.theme.FitBudThemeTokens

data class KineticRailItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accentOverride: Color? = null,
)

/**
 * Architectural Meridian Parchment card with crisp `1.5.dp` Pine frame and `+2.5.dp` tactile bevel.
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
    val bg = backgroundColor ?: ext.surfaceParchment
    val stroke = borderColor ?: ext.borderStrong
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(bottom = 2.5.dp)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, 2.5.dp.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                    )
                },
        shape = shape,
        color = bg,
        border = BorderStroke(FitBudDimens.BorderArchitectural, stroke),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
            content = content,
        )
    }
}

/**
 * Root Meridian shell mounting `MeridianFieldDock` over the dot-matrix & topographic canvas (`UI-0007`).
 */
@Composable
fun KineticRibbonScaffold(
    railItems: List<KineticRailItem>,
    selectedRailId: String,
    onSelectRailItem: (KineticRailItem) -> Unit,
    showRail: Boolean = true,
    onQuickAddClick: (() -> Unit)? = null,
    bottomBanner: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val canvasBrush = Brush.verticalGradient(colors = listOf(ext.canvasTop, ext.canvasBottom))
    val contentBottomInset = if (showRail) 84.dp else 0.dp
    val bannerBottomInset = if (showRail) 82.dp else 8.dp

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(canvasBrush)
                .meridianDotMatrixAndTopo()
                .safeDrawingPadding(),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(bottom = contentBottomInset)) {
            content()
        }
        AnimatedVisibility(
            visible = bottomBanner != null,
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(min = FitBudDimens.TouchMin)
                    .padding(start = 16.dp, end = 16.dp, bottom = bannerBottomInset),
        ) {
            bottomBanner?.invoke()
        }
        if (showRail) {
            MeridianFieldDock(
                items = railItems,
                selectedId = selectedRailId,
                onSelect = onSelectRailItem,
                onQuickAddClick = onQuickAddClick,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
            )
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
