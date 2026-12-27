@file:Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.data.preferences.AppPreferencesStore
import com.fitbud.core.data.preferences.HudDensityMode
import com.fitbud.core.domain.courses.ErgZoneLockDecision
import com.fitbud.core.domain.courses.ErgZoneLockState
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.programs.HybridWorkoutState
import com.fitbud.core.ui.components.KineticRailItem
import com.fitbud.core.ui.components.KineticRailSide
import com.fitbud.core.ui.components.KineticThumbRail
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudMicroLabelStyle
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import com.fitbud.feature.rowingworkout.engine3d.BoatPhysicsController
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class RowingHudOverlayState(
    val workoutState: RowingWorkoutUiState,
    val selectedBiome: Rowing3DBiome,
    val effectiveCadenceSpm: Double,
    val zoneLockDecision: ErgZoneLockDecision? = null,
    val hybridState: HybridWorkoutState? = null,
)

data class RowingHudActions(
    val onSelectBiome: (Rowing3DBiome) -> Unit,
    val onAdjustResistance: (Int) -> Unit,
    val onResetSmartAdjust: () -> Unit,
    val onTogglePause: () -> Unit,
    val onRecordSplit: () -> Unit,
    val onFinishWorkout: () -> Unit,
    val onCancelWorkout: () -> Unit,
    val onHomeClick: () -> Unit,
)

private enum class HudBreakpoint {
    COMPACT_PORTRAIT,
    COMPACT_LANDSCAPE,
    TABLET,
}

/**
 * Kinetic Ribbon sculpted aerodynamic Wings HUD (`UI-0006`).
 * Keeps the central river viewport 100% unobstructed without modifying `engine3d/`.
 */
@Composable
fun Rowing3DHudOverlay(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val currentDensity = LocalDensity.current
    val cappedDensity =
        remember(currentDensity) {
            Density(currentDensity.density, currentDensity.fontScale.coerceAtMost(1.15f))
        }
    val (densityMode, cycleDensity) = rememberHudDensityControl()
    var sweatLocked by remember { mutableStateOf(false) }
    var controlsOpen by remember { mutableStateOf(false) }
    val phaseProgress = rememberAnimatedStrokePhase(hudState.effectiveCadenceSpm, hudState.workoutState.sessionState)

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        WingsHudViewport(
            hudState = hudState,
            densityMode = densityMode,
            phaseProgress = phaseProgress,
            onCycleDensity = cycleDensity,
            onLockSweat = { sweatLocked = true },
            onOpenControls = { controlsOpen = true },
            actions = actions,
            modifier = modifier,
        )
        if (sweatLocked) {
            SweatLockOverlay(onUnlock = { sweatLocked = false })
        } else if (controlsOpen) {
            HudSessionControlsDialog(hudState, actions, onDismiss = { controlsOpen = false })
        }
    }
}

@Composable
private fun WingsHudViewport(
    hudState: RowingHudOverlayState,
    densityMode: HudDensityMode,
    phaseProgress: Float,
    onCycleDensity: () -> Unit,
    onLockSweat: () -> Unit,
    onOpenControls: () -> Unit,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
        val breakpoint =
            when {
                maxWidth >= 600.dp && maxHeight < 500.dp -> HudBreakpoint.COMPACT_LANDSCAPE
                maxWidth >= 600.dp -> HudBreakpoint.TABLET
                else -> HudBreakpoint.COMPACT_PORTRAIT
            }
        val landscape = breakpoint == HudBreakpoint.COMPACT_LANDSCAPE
        val wingWidth = if (landscape) 104.dp else 116.dp
        val wingBottomPad = if (landscape) 40.dp else 88.dp

        WingsTopHeader(
            hudState = hudState,
            densityMode = densityMode,
            onCycleDensity = onCycleDensity,
            onLockSweat = onLockSweat,
            onOpenControls = onOpenControls,
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        if (densityMode != HudDensityMode.IMMERSIVE) {
            AerodynamicWing(
                isLeft = true,
                width = wingWidth,
                hudState = hudState,
                onClick = onOpenControls,
                modifier = Modifier.align(Alignment.CenterStart).padding(bottom = wingBottomPad),
            )
            AerodynamicWing(
                isLeft = false,
                width = wingWidth,
                hudState = hudState,
                onClick = onOpenControls,
                modifier = Modifier.align(Alignment.CenterEnd).padding(bottom = wingBottomPad),
            )
        }
        CurvedHorizonBottomDock(
            hudState = hudState,
            phaseProgress = phaseProgress,
            landscape = landscape,
            actions = actions,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        RowingCompactRail(
            onHomeClick = actions.onHomeClick,
            onOpenControls = onOpenControls,
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = if (landscape) 6.dp else 14.dp),
        )
    }
}

@Composable
private fun RowingCompactRail(
    onHomeClick: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items =
        remember {
            listOf(
                KineticRailItem("home", "Inicio", FitBudIcons.RailHome),
                KineticRailItem("row", "Remo", FitBudIcons.RailRowing),
                KineticRailItem("bio", "Ajustes", FitBudIcons.RailSettings),
            )
        }
    KineticThumbRail(
        items = items,
        selectedId = "row",
        onSelect = { item ->
            when (item.id) {
                "home" -> onHomeClick()
                "bio" -> onOpenControls()
            }
        },
        side = KineticRailSide.RIGHT,
        compact = true,
        modifier = modifier,
    )
}

@Composable
private fun WingsTopHeader(
    hudState: RowingHudOverlayState,
    densityMode: HudDensityMode,
    onCycleDensity: () -> Unit,
    onLockSweat: () -> Unit,
    onOpenControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val state = hudState.workoutState
    val title = (state.activeCourse?.title ?: hudState.selectedBiome.shortLabel).uppercase()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.align(Alignment.Center).clickable(onClick = onOpenControls),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "REMO 3D",
                    style =
                        TextStyle(
                            fontFamily = DisplayFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = Color.White,
                            shadow = Shadow(Color(0x99000000), Offset(0f, 2f), 8f),
                        ),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "$title · ${formatElapsedMmSsTenth(state.activeDurationMillis)}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudSweatLockButton(onLongPressLock = onLockSweat)
                HudDensityChip(mode = densityMode, onClick = onCycleDensity)
            }
        }
        if (hudState.zoneLockDecision?.state == ErgZoneLockState.HR_SIGNAL_LOST) {
            WingStatusPill("FC perdida · Resistencia fijada", ext.coralSoftText)
        }
        hudState.hybridState?.let { hState ->
            WingStatusPill("HÍBRIDO · ${hState.name}", ext.violetSecondary)
        }
        state.ghostPacerState?.let { ghost ->
            val sign = if (ghost.isAhead) "+" else ""
            WingStatusPill(
                "GHOST $sign${ghost.deltaMeters.roundToInt()} m",
                if (ghost.isAhead) ext.mintPrimary else ext.coralEffort,
            )
        }
    }
}

@Composable
private fun WingStatusPill(
    text: String,
    accent: Color,
) {
    val ext = FitBudThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        color = ext.surfaceWing,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = FitBudMicroLabelStyle.tabular(),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun AerodynamicWing(
    isLeft: Boolean,
    width: Dp,
    hudState: RowingHudOverlayState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val state = hudState.workoutState
    val topGlow = ext.mintPrimary
    val bottomGlow = if (isLeft) ext.cyanMid else ext.coralEffort
    Box(
        modifier =
            modifier
                .width(width)
                .height(148.dp)
                .drawBehind { drawTaperedWingShape(isLeft, ext.surfaceWing, topGlow, bottomGlow) }
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End,
        ) {
            if (isLeft) {
                WingMetricBlock(
                    formatPaceSecondsPer500m(state.paceSecondsPer500m),
                    "",
                    "RITMO /500M",
                    Color.White,
                    false,
                )
                HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.16f))
                WingMetricBlock("${state.powerWatts.roundToInt()}", "W", "POTENCIA", Color.White, false)
            } else {
                WingMetricBlock(
                    "${hudState.effectiveCadenceSpm.roundToInt()}",
                    "SPM",
                    "CADENCIA",
                    ext.mintPrimary,
                    true,
                )
                HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.16f))
                WingMetricBlock(state.heartRateBpm?.toString() ?: "--", "BPM", "PULSO", ext.coralEffort, true)
            }
        }
    }
}

private fun DrawScope.drawTaperedWingShape(
    isLeft: Boolean,
    fill: Color,
    topGlow: Color,
    bottomGlow: Color,
) {
    val w = size.width
    val h = size.height
    val edgeX = if (isLeft) 0f else w
    val tipX = if (isLeft) w else 0f
    val path =
        Path().apply {
            moveTo(edgeX, 0f)
            cubicTo(if (isLeft) w * 0.4f else w * 0.6f, h * 0.16f, tipX, h * 0.24f, tipX, h * 0.50f)
            cubicTo(tipX, h * 0.76f, if (isLeft) w * 0.4f else w * 0.6f, h * 0.84f, edgeX, h)
            close()
        }
    val rimBrush =
        Brush.verticalGradient(
            listOf(topGlow.copy(alpha = 0.85f), Color.White.copy(alpha = 0.22f), bottomGlow.copy(alpha = 0.90f)),
        )
    drawPath(path = path, color = fill.copy(alpha = 0.76f))
    drawPath(
        path = path,
        brush = Brush.verticalGradient(listOf(topGlow.copy(alpha = 0.26f), bottomGlow.copy(alpha = 0.26f))),
        style = Stroke(5.dp.toPx()),
    )
    drawPath(path = path, brush = rimBrush, style = Stroke(1.4.dp.toPx()))
}

@Composable
private fun WingMetricBlock(
    value: String,
    unit: String,
    label: String,
    unitColor: Color,
    alignEnd: Boolean,
) {
    val ext = FitBudThemeTokens.extended
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.tabular(),
                fontSize = 24.sp,
                lineHeight = 24.sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = FitBudMicroLabelStyle,
                    color = unitColor,
                    modifier = Modifier.padding(bottom = 3.dp),
                    maxLines = 1,
                )
            }
        }
        Text(text = label, style = FitBudMicroLabelStyle, fontSize = 8.5.sp, color = ext.inkSecondary, maxLines = 1)
    }
}

@Composable
private fun CurvedHorizonBottomDock(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    landscape: Boolean,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val state = hudState.workoutState
    val isPaused = state.sessionState is SessionState.Paused
    val dockH = if (landscape) 108.dp else 156.dp

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(dockH)
                .drawBehind { drawHorizonDomeBackdrop(ext.violetSecondary, ext.mintPrimary, ext.coralEffort) },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 64.dp, bottom = if (landscape) 8.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(if (landscape) 4.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizonPhaseSliderBar(phaseProgress = phaseProgress)
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DockStatChip(FitBudIcons.DistanceWave, "${state.distanceMeters.roundToInt()} m", ext.mintPrimary)
                DockStatChip(FitBudIcons.FlameKcal, "${state.energyKcal.roundToInt()} kcal", ext.coralEffort)
            }
            WingsDockActionButtons(isPaused = isPaused, actions = actions)
        }
    }
}

private fun DrawScope.drawHorizonDomeBackdrop(
    violet: Color,
    mint: Color,
    coral: Color,
) {
    val w = size.width
    val h = size.height
    val domePath =
        Path().apply {
            moveTo(0f, h * 0.28f)
            quadraticTo(w * 0.5f, -h * 0.08f, w, h * 0.28f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
    val horizonLine =
        Path().apply {
            moveTo(0f, h * 0.28f)
            quadraticTo(w * 0.5f, -h * 0.08f, w, h * 0.28f)
        }
    val domeFill = Brush.verticalGradient(listOf(Color(0xD90E1728), Color(0xF5070B14)))
    val horizonBrush = Brush.horizontalGradient(listOf(violet, mint, coral))
    drawPath(path = domePath, brush = domeFill)
    drawPath(
        path = horizonLine,
        brush = horizonBrush,
        alpha = 0.34f,
        style = Stroke(10.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(path = horizonLine, brush = horizonBrush, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
}

@Composable
private fun DockStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
    }
}

@Composable
private fun HorizonPhaseSliderBar(phaseProgress: Float) {
    val ext = FitBudThemeTokens.extended
    val isDrive = phaseProgress < BoatPhysicsController.DRIVE_END_PHASE
    Canvas(modifier = Modifier.fillMaxWidth(0.78f).height(18.dp)) {
        val cy = size.height * 0.5f
        val brush = Brush.horizontalGradient(listOf(ext.violetSecondary, ext.mintPrimary, ext.coralEffort))
        drawLine(brush, Offset(0f, cy), Offset(size.width, cy), 4.5.dp.toPx(), StrokeCap.Round)
        val x = (phaseProgress.coerceIn(0.04f, 0.96f)) * size.width
        val glow = if (isDrive) ext.coralEffort else ext.mintPrimary
        drawCircle(
            Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent), Offset(x, cy), 12.dp.toPx()),
            12.dp.toPx(),
            Offset(x, cy),
        )
        drawLine(Color.White, Offset(x, cy - 7.dp.toPx()), Offset(x, cy + 7.dp.toPx()), 2.8.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun WingsDockActionButtons(
    isPaused: Boolean,
    actions: RowingHudActions,
) {
    val ext = FitBudThemeTokens.extended
    val finishBrush = Brush.horizontalGradient(listOf(ext.coralEffort, ext.coralDeep))
    val pillShape = RoundedCornerShape(FitBudDimens.CornerFull)
    Row(modifier = Modifier.fillMaxWidth(0.86f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = FitBudDimens.TouchMin)
                    .clip(pillShape)
                    .background(Color(0xE0172234))
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)), pillShape)
                    .clickable(onClick = actions.onTogglePause),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isPaused) "REANUDAR" else "PAUSAR",
                style = MaterialTheme.typography.labelLarge,
                color = if (isPaused) ext.mintPrimary else Color.White,
            )
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = FitBudDimens.TouchMin)
                    .drawBehind {
                        drawRoundRect(
                            brush =
                                Brush.radialGradient(
                                    listOf(ext.coralEffort.copy(alpha = 0.52f), Color.Transparent),
                                ),
                            cornerRadius = CornerRadius(48f, 48f),
                        )
                    }.clip(pillShape)
                    .background(finishBrush)
                    .clickable(onClick = actions.onFinishWorkout),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "FINALIZAR", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SweatLockOverlay(onUnlock: () -> Unit) {
    val ext = FitBudThemeTokens.extended
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxSize()
                .background(FitBudColors.ScrimDark.copy(alpha = 0.55f))
                .combinedClickable(onClick = {}, onLongClick = onUnlock),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ext.surfaceGlassRail,
            border = BorderStroke(1.dp, ext.mintPrimary),
        ) {
            Text(
                text = "Bloqueo anti-sudor · Mantén pulsado para desbloquear",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge,
                color = ext.mintPrimary,
            )
        }
    }
}

@Composable
private fun rememberHudDensityControl(): Pair<HudDensityMode, () -> Unit> {
    val context = LocalContext.current
    val prefsStore = remember(context) { AppPreferencesStore(context) }
    var mode by remember { mutableStateOf(prefsStore.loadPreferences().hudDensityMode) }
    val onCycle = {
        val next =
            when (mode) {
                HudDensityMode.IMMERSIVE -> HudDensityMode.STANDARD
                HudDensityMode.STANDARD -> HudDensityMode.PRO
                HudDensityMode.PRO -> HudDensityMode.IMMERSIVE
            }
        mode = next
        prefsStore.saveHudDensityMode(next)
    }
    return mode to onCycle
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HudSweatLockButton(onLongPressLock: () -> Unit) {
    val ext = FitBudThemeTokens.extended
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .defaultMinSize(minWidth = 42.dp, minHeight = 42.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongPressLock),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ext.surfaceWing,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.height(30.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp)) {
                Text(text = "🔒", style = FitBudMicroLabelStyle, color = Color.White)
            }
        }
    }
}

@Composable
private fun HudDensityChip(
    mode: HudDensityMode,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val label =
        when (mode) {
            HudDensityMode.IMMERSIVE -> "INM"
            HudDensityMode.STANDARD -> "STD"
            HudDensityMode.PRO -> "PRO"
        }
    val accent = if (mode == HudDensityMode.STANDARD) Color.White else ext.mintPrimary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.defaultMinSize(minWidth = 42.dp, minHeight = 42.dp).clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ext.surfaceWing,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier.height(30.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp)) {
                Text(text = label, style = FitBudMicroLabelStyle, color = accent, maxLines = 1)
            }
        }
    }
}

@Composable
private fun rememberAnimatedStrokePhase(
    cadenceSpm: Double,
    sessionState: SessionState,
): Float {
    var phaseProgress by remember { mutableFloatStateOf(0.28f) }
    val safeCadence = cadenceSpm.coerceAtLeast(12.0)
    LaunchedEffect(safeCadence, sessionState) {
        if (sessionState is SessionState.Paused) return@LaunchedEffect
        while (true) {
            delay(33L)
            val cycleSec = (60.0 / safeCadence).toFloat().coerceIn(1.2f, 5.0f)
            phaseProgress = (phaseProgress + 0.033f / cycleSec) % 1.0f
        }
    }
    return phaseProgress
}

@Composable
private fun HudSessionControlsDialog(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surfaceGlassRail,
        title = { Text(text = "Control de sesión", style = MaterialTheme.typography.titleMedium) },
        text = { HudSessionControlsContent(hudState, actions, onDismiss) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun HudSessionControlsContent(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isPaused = state.sessionState is SessionState.Paused
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = "Entorno 3D", style = FitBudMicroLabelStyle, color = ext.inkSecondary)
        HudBiomeSelectorRow(selectedBiome = hudState.selectedBiome, onSelectBiome = actions.onSelectBiome)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Resistencia: Nivel $level", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { actions.onAdjustResistance(-1) }) { Text("-") }
                OutlinedButton(onClick = { actions.onAdjustResistance(1) }) { Text("+") }
            }
        }
        SmartAdjustBannerIfActive(state = state, onResetSmartAdjust = actions.onResetSmartAdjust)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = actions.onRecordSplit, modifier = Modifier.weight(1f)) { Text("Parcial") }
            OutlinedButton(onClick = actions.onTogglePause, modifier = Modifier.weight(1f)) {
                Text(if (isPaused) "Reanudar" else "Pausar")
            }
        }
        HudDialogFinishRow(actions = actions, onDismiss = onDismiss)
    }
}

@Composable
private fun HudBiomeSelectorRow(
    selectedBiome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Rowing3DBiome.entries.forEach { biome ->
            FilterChip(
                selected = selectedBiome == biome,
                onClick = { onSelectBiome(biome) },
                label = { Text(biome.shortLabel, maxLines = 1) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.mintPrimary,
                        selectedLabelColor = ext.onMintPrimary,
                    ),
            )
        }
    }
}

@Composable
private fun HudDialogFinishRow(
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(
            onClick = {
                onDismiss()
                actions.onCancelWorkout()
            },
            modifier = Modifier.weight(1f),
        ) {
            Text("Descartar", color = ext.danger)
        }
        Button(
            onClick = {
                onDismiss()
                actions.onFinishWorkout()
            },
            colors = ButtonDefaults.buttonColors(containerColor = ext.coralEffort),
            modifier = Modifier.weight(1f),
        ) {
            Text("Finalizar", color = Color.White)
        }
    }
}

private fun formatElapsedMmSsTenth(durationMillis: Long): String {
    val safe = durationMillis.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val tenths = (safe % 1000L) / 100L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.$tenths"
}

private fun previewHudState(): RowingHudOverlayState =
    RowingHudOverlayState(
        workoutState =
            RowingWorkoutUiState(
                activeDurationMillis = 7 * 60_000L + 42_500L,
                distanceMeters = 1840.0,
                paceSecondsPer500m = 124.0,
                powerWatts = 218.0,
                cadenceSpm = 24.0,
                heartRateBpm = 154,
                manualResistanceLevel = 9,
            ),
        selectedBiome = Rowing3DBiome.ALPINE_LAKE,
        effectiveCadenceSpm = 24.0,
    )

private fun previewHudActions(): RowingHudActions = RowingHudActions({}, {}, {}, {}, {}, {}, {}, {})

@Preview(name = "HUD Wings 360x640", widthDp = 360, heightDp = 640, showBackground = true)
@Composable
internal fun Rowing3DHudCompactPortraitPreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudThemeTokens.extended.canvasBottom)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}

@Preview(name = "HUD Wings 800x360", widthDp = 800, heightDp = 360, showBackground = true)
@Composable
internal fun Rowing3DHudCompactLandscapePreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudThemeTokens.extended.canvasBottom)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}

@Preview(name = "HUD Wings 412x915", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
internal fun Rowing3DHudPhonePreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudThemeTokens.extended.canvasBottom)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}
