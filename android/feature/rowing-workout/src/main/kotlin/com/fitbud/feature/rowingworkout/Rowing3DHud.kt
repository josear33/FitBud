@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.data.preferences.AppPreferencesStore
import com.fitbud.core.data.preferences.HudDensityMode
import com.fitbud.core.domain.courses.ErgZoneLockDecision
import com.fitbud.core.domain.courses.ErgZoneLockState
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.programs.HybridWorkoutState
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudMicroLabelStyle
import com.fitbud.core.ui.theme.FitBudTheme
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

@Composable
fun Rowing3DHudOverlay(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val currentDensity = LocalDensity.current
    val cappedDensity =
        remember(currentDensity) {
            Density(
                density = currentDensity.density,
                fontScale = currentDensity.fontScale.coerceAtMost(1.15f),
            )
        }
    val glassBg = resolveHudGlassColor()
    val (densityMode, cycleDensity) = rememberHudDensityControl()
    var sweatLocked by remember { mutableStateOf(false) }
    var controlsOpen by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        BoxWithConstraints(
            modifier =
                modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            val breakpoint =
                when {
                    maxWidth >= 600.dp && maxHeight < 500.dp -> HudBreakpoint.COMPACT_LANDSCAPE
                    maxWidth >= 600.dp -> HudBreakpoint.TABLET
                    else -> HudBreakpoint.COMPACT_PORTRAIT
                }

            HudTopStrip(
                hudState = hudState,
                densityState = HudDensityControlState(densityMode, cycleDensity),
                glassBg = glassBg,
                onHomeClick = actions.onHomeClick,
                onOpenControls = { controlsOpen = true },
                onLockSweat = { sweatLocked = true },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            HudBottomDock(
                hudState = hudState,
                densityMode = densityMode,
                breakpoint = breakpoint,
                glassBg = glassBg,
                actions = actions,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (sweatLocked) {
            SweatLockOverlay(onUnlock = { sweatLocked = false })
        } else if (controlsOpen) {
            HudSessionControlsDialog(
                hudState = hudState,
                actions = actions,
                onDismiss = { controlsOpen = false },
            )
        }
    }
}

private fun resolveHudGlassColor(): Color =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        FitBudColors.HudGlassObsidian
    } else {
        FitBudColors.HudGlassFallback
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SweatLockOverlay(onUnlock: () -> Unit) {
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
            color = FitBudColors.HudGlassFallback,
            border = BorderStroke(1.dp, FitBudColors.PrimaryEmerald),
        ) {
            Text(
                text = "Bloqueo anti-sudor · Mantén pulsado para desbloquear",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge,
                color = FitBudColors.PrimaryEmerald,
            )
        }
    }
}

private data class HudDensityControlState(
    val mode: HudDensityMode,
    val onCycle: () -> Unit,
)

@Composable
private fun rememberHudDensityControl(): Pair<HudDensityMode, () -> Unit> {
    val context = LocalContext.current
    val prefsStore = remember(context) { AppPreferencesStore(context) }
    var mode by remember { mutableStateOf(prefsStore.loadPreferences().hudDensityMode) }
    val onCycle = {
        val next = nextHudDensityMode(mode)
        mode = next
        prefsStore.saveHudDensityMode(next)
    }
    return mode to onCycle
}

@Suppress("LongParameterList")
@Composable
private fun HudTopStrip(
    hudState: RowingHudOverlayState,
    densityState: HudDensityControlState,
    glassBg: Color,
    onHomeClick: () -> Unit,
    onOpenControls: () -> Unit,
    onLockSweat: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isImmersive = densityState.mode == HudDensityMode.IMMERSIVE
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudCompactIconButton(glassBg = glassBg, onClick = onHomeClick)
            if (!isImmersive) {
                HudTimerHeartRateCapsule(
                    durationMillis = state.activeDurationMillis,
                    heartRateBpm = state.heartRateBpm,
                    isPaused = state.sessionState is SessionState.Paused,
                    glassBg = glassBg,
                    onClick = onOpenControls,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudSweatLockButton(glassBg = glassBg, onLongPressLock = onLockSweat)
                HudDensityChip(mode = densityState.mode, glassBg = glassBg, onClick = densityState.onCycle)
                if (!isImmersive) {
                    HudResistancePill(level = level, glassBg = glassBg, onClick = onOpenControls)
                }
            }
        }
        if (!isImmersive) {
            state.resistanceState?.upcomingChange?.let { upcoming ->
                CountdownPill(upcoming.nextEffectiveLevel, upcoming.secondsRemaining.roundToInt())
            }
            if (hudState.zoneLockDecision?.state == ErgZoneLockState.HR_SIGNAL_LOST) {
                HudStatusBannerPill(
                    text = "FC perdida · Resistencia fijada",
                    accent = FitBudColors.WarmupAmber,
                    glassBg = glassBg,
                )
            }
            hudState.hybridState?.let { hState ->
                HudStatusBannerPill(
                    text = "HÍBRIDO · ${hState.name}",
                    accent = FitBudColors.SecondaryTeal,
                    glassBg = glassBg,
                )
            }
            if (state.ghostPacerState != null || state.powerZone != null) {
                GhostAndPowerZoneRow(state = state, glassBg = glassBg)
            }
        }
    }
}

@Composable
private fun HudStatusBannerPill(
    text: String,
    accent: Color,
    glassBg: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = glassBg,
        border = BorderStroke(1.dp, accent),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = FitBudMicroLabelStyle,
            color = accent,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HudSweatLockButton(
    glassBg: Color,
    onLongPressLock: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongPressLock),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = glassBg,
            border = BorderStroke(1.dp, FitBudColors.BorderDark),
            modifier = Modifier.height(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = "🔒",
                    style = FitBudMicroLabelStyle,
                    color = FitBudColors.TextSecondaryDark,
                )
            }
        }
    }
}

@Composable
private fun HudDensityChip(
    mode: HudDensityMode,
    glassBg: Color,
    onClick: () -> Unit,
) {
    val label =
        when (mode) {
            HudDensityMode.IMMERSIVE -> "INM"
            HudDensityMode.STANDARD -> "STD"
            HudDensityMode.PRO -> "PRO"
        }
    val accent =
        if (mode == HudDensityMode.STANDARD) FitBudColors.TextSecondaryDark else FitBudColors.PrimaryEmerald
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = glassBg,
            border = BorderStroke(1.dp, accent),
            modifier = Modifier.height(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = label,
                    style = FitBudMicroLabelStyle,
                    color = accent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private fun nextHudDensityMode(current: HudDensityMode): HudDensityMode =
    when (current) {
        HudDensityMode.IMMERSIVE -> HudDensityMode.STANDARD
        HudDensityMode.STANDARD -> HudDensityMode.PRO
        HudDensityMode.PRO -> HudDensityMode.IMMERSIVE
    }

@Composable
private fun GhostAndPowerZoneRow(
    state: RowingWorkoutUiState,
    glassBg: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.powerZone?.let { zone ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = glassBg,
                border = BorderStroke(1.dp, FitBudColors.SecondaryTeal),
            ) {
                Text(
                    text = zone.name,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = FitBudMicroLabelStyle,
                    color = FitBudColors.SecondaryTeal,
                )
            }
        }
        state.ghostPacerState?.let { ghost ->
            val sign = if (ghost.isAhead) "+" else ""
            val label = "GHOST $sign${ghost.deltaMeters.roundToInt()}m"
            val accent = if (ghost.isAhead) FitBudColors.PrimaryEmerald else FitBudColors.AlertDark
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = glassBg,
                border = BorderStroke(1.dp, accent),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = FitBudMicroLabelStyle.tabular(),
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun HudCompactIconButton(
    glassBg: Color,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = glassBg,
            border = BorderStroke(1.dp, FitBudColors.BorderDark),
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = FitBudIcons.Home,
                    contentDescription = "Inicio",
                    tint = FitBudColors.TextPrimaryDark,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HudTimerHeartRateCapsule(
    durationMillis: Long,
    heartRateBpm: Int?,
    isPaused: Boolean,
    glassBg: Color,
    onClick: () -> Unit,
) {
    val borderColor = if (isPaused) FitBudColors.WarmupAmber else FitBudColors.OutlineDark
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = glassBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.height(34.dp).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatElapsedMmSs(durationMillis),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPaused) FitBudColors.WarmupAmber else FitBudColors.TextPrimaryDark,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.titleSmall.tabular(),
            )
            if (heartRateBpm != null) {
                Text(
                    text = "$heartRateBpm BPM",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = FitBudColors.Zone5Coral,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                )
            }
            if (isPaused) {
                Text(
                    text = "PAUSA",
                    style = FitBudMicroLabelStyle,
                    color = FitBudColors.WarmupAmber,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun HudResistancePill(
    level: Int,
    glassBg: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = glassBg,
        border = BorderStroke(1.dp, FitBudColors.BorderDark),
        modifier = Modifier.height(34.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = "Niv $level",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.PrimaryEmerald,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium.tabular(),
            )
        }
    }
}

@Composable
private fun HudBottomDock(
    hudState: RowingHudOverlayState,
    densityMode: HudDensityMode,
    breakpoint: HudBreakpoint,
    glassBg: Color,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val maxDockWidth =
        when (breakpoint) {
            HudBreakpoint.COMPACT_PORTRAIT -> 420.dp
            HudBreakpoint.COMPACT_LANDSCAPE -> 720.dp
            HudBreakpoint.TABLET -> 560.dp
        }
    val phaseProgress = rememberAnimatedStrokePhase(hudState.effectiveCadenceSpm, hudState.workoutState.sessionState)
    val vertPad = if (breakpoint == HudBreakpoint.COMPACT_LANDSCAPE) 5.dp else 7.dp

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = glassBg,
        border = BorderStroke(1.dp, FitBudColors.BorderDark),
        modifier = modifier.widthIn(max = maxDockWidth).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = vertPad),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (breakpoint != HudBreakpoint.COMPACT_LANDSCAPE || densityMode == HudDensityMode.IMMERSIVE) {
                hudState.workoutState.activeCourse?.let { course ->
                    CourseBlockIntensityBar(
                        course = course,
                        activeBlockIndex = hudState.workoutState.resistanceState?.currentBlockIndex ?: 0,
                        barHeight = 6.dp,
                    )
                }
            }
            if (densityMode == HudDensityMode.IMMERSIVE) {
                HudImmersivePaceRow(paceSec = hudState.workoutState.paceSecondsPer500m)
            } else if (breakpoint == HudBreakpoint.COMPACT_LANDSCAPE) {
                HudLandscapeTelemetryRow(hudState, phaseProgress, actions)
            } else {
                HudStandardTelemetryRow(hudState, phaseProgress, compact = breakpoint == HudBreakpoint.COMPACT_PORTRAIT)
                if (densityMode == HudDensityMode.PRO) {
                    HudProTelemetryStrip(hudState)
                }
                if (breakpoint == HudBreakpoint.TABLET) {
                    HudInlineControlRow(hudState.workoutState, actions)
                }
            }
        }
    }
}

@Composable
private fun HudImmersivePaceRow(paceSec: Double?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudPaceZone(paceSec = paceSec, compact = false)
    }
}

@Composable
private fun HudProTelemetryStrip(hudState: RowingHudOverlayState) {
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val hrLabel = state.heartRateBpm?.let { "$it BPM" } ?: "-- BPM"
    val zoneLabel = state.powerZone?.name ?: "Z-"
    val ghostLabel =
        state.ghostPacerState?.let { g ->
            val sign = if (g.isAhead) "+" else ""
            "$sign${g.deltaMeters.roundToInt()}m"
        } ?: "--"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${state.powerWatts.roundToInt()}W · $zoneLabel",
            style = FitBudMicroLabelStyle.tabular(),
            color = FitBudColors.SecondaryTeal,
        )
        Text(
            text = "${hudState.effectiveCadenceSpm.roundToInt()} SPM · $hrLabel",
            style = FitBudMicroLabelStyle.tabular(),
            color = FitBudColors.Zone5Coral,
        )
        Text(
            text = "R$level · GHOST $ghostLabel",
            style = FitBudMicroLabelStyle.tabular(),
            color = FitBudColors.PrimaryEmerald,
        )
    }
}

@Composable
private fun rememberAnimatedStrokePhase(
    cadenceSpm: Double,
    sessionState: SessionState,
): Float {
    var phaseProgress by remember { mutableFloatStateOf(0f) }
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
private fun HudStandardTelemetryRow(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    compact: Boolean,
) {
    val state = hudState.workoutState
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudPaceZone(paceSec = state.paceSecondsPer500m, compact = compact)
        HudStrokeZone(
            cadenceSpm = hudState.effectiveCadenceSpm,
            phaseProgress = phaseProgress,
            compact = compact,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        HudPowerDistanceZone(
            watts = state.powerWatts.roundToInt(),
            meters = state.distanceMeters.roundToInt(),
            compact = compact,
        )
    }
}

@Composable
private fun HudLandscapeTelemetryRow(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    actions: RowingHudActions,
) {
    val state = hudState.workoutState
    val isPaused = state.sessionState is SessionState.Paused
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudPaceZone(paceSec = state.paceSecondsPer500m, compact = true)
        HudStrokeZone(
            cadenceSpm = hudState.effectiveCadenceSpm,
            phaseProgress = phaseProgress,
            compact = true,
            modifier = Modifier.weight(1f),
        )
        HudPowerDistanceZone(
            watts = state.powerWatts.roundToInt(),
            meters = state.distanceMeters.roundToInt(),
            compact = true,
        )
        HudActionChip(label = "-", onClick = { actions.onAdjustResistance(-1) })
        HudActionChip(label = "+", onClick = { actions.onAdjustResistance(1) })
        HudActionChip(
            label = if (isPaused) "Seguir" else "Pausa",
            highlighted = isPaused,
            onClick = actions.onTogglePause,
        )
        HudActionChip(label = "Fin", primaryAccent = true, onClick = actions.onFinishWorkout)
    }
}

@Composable
private fun HudPaceZone(
    paceSec: Double?,
    compact: Boolean,
) {
    Column {
        Text(
            text = formatPaceSecondsPer500m(paceSec),
            fontSize = if (compact) 21.sp else 25.sp,
            lineHeight = if (compact) 23.sp else 27.sp,
            fontWeight = FontWeight.Black,
            color = FitBudColors.PrimaryEmerald,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.titleLarge.tabular(),
        )
        Text(
            text = "/500M",
            style = FitBudMicroLabelStyle,
            color = FitBudColors.TextSecondaryDark,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun HudStrokeZone(
    cadenceSpm: Double,
    phaseProgress: Float,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDrive = phaseProgress < BoatPhysicsController.DRIVE_END_PHASE
    val phaseLabel = if (isDrive) "ATAQUE" else "RECUP."
    val phaseColor = if (isDrive) FitBudColors.PrimaryEmerald else FitBudColors.SecondaryTeal
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${cadenceSpm.roundToInt()} SPM",
                fontSize = if (compact) 14.sp else 17.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = FitBudColors.TextPrimaryDark,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.titleMedium.tabular(),
            )
            Text(
                text = phaseLabel,
                style = FitBudMicroLabelStyle,
                color = phaseColor,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(FitBudColors.SurfaceElevatedDark),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(phaseProgress.coerceIn(0.06f, 1f))
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(phaseColor),
            )
        }
    }
}

@Composable
private fun HudPowerDistanceZone(
    watts: Int,
    meters: Int,
    compact: Boolean,
) {
    val size = if (compact) 13.sp else 15.sp
    val height = if (compact) 15.sp else 17.sp
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = "$watts W",
            fontSize = size,
            lineHeight = height,
            fontWeight = FontWeight.Bold,
            color = FitBudColors.TextPrimaryDark,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.titleSmall.tabular(),
        )
        Text(
            text = "$meters m",
            fontSize = size,
            lineHeight = height,
            fontWeight = FontWeight.Bold,
            color = FitBudColors.SecondaryTeal,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.titleSmall.tabular(),
        )
    }
}

@Composable
private fun HudInlineControlRow(
    state: RowingWorkoutUiState,
    actions: RowingHudActions,
) {
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isPaused = state.sessionState is SessionState.Paused
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudActionChip(label = "-", onClick = { actions.onAdjustResistance(-1) })
        Text(
            text = "Niv $level",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = FitBudColors.TextPrimaryDark,
            style = MaterialTheme.typography.labelSmall.tabular(),
        )
        HudActionChip(label = "+", onClick = { actions.onAdjustResistance(1) })
        Spacer(modifier = Modifier.weight(1f))
        HudActionChip(label = "Parcial", onClick = actions.onRecordSplit)
        HudActionChip(
            label = if (isPaused) "Seguir" else "Pausa",
            highlighted = isPaused,
            onClick = actions.onTogglePause,
        )
        HudActionChip(label = "Fin", primaryAccent = true, onClick = actions.onFinishWorkout)
    }
}

@Composable
private fun HudActionChip(
    label: String,
    highlighted: Boolean = false,
    primaryAccent: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "hudChipScale",
    )
    val bgColor =
        when {
            primaryAccent -> FitBudColors.PrimaryEmerald
            highlighted -> FitBudColors.SurfaceDark
            else -> FitBudColors.SurfaceElevatedDark
        }
    val borderColor = if (primaryAccent || highlighted) FitBudColors.PrimaryEmerald else FitBudColors.OutlineDark
    val textColor =
        when {
            primaryAccent -> FitBudColors.BackgroundDark
            highlighted -> FitBudColors.PrimaryEmerald
            else -> FitBudColors.TextPrimaryDark
        }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier =
            Modifier
                .defaultMinSize(minHeight = 28.dp)
                .graphicsLayer(scaleX = scale, scaleY = scale)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HudSessionControlsDialog(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Control de sesión", style = MaterialTheme.typography.titleMedium) },
        text = { HudSessionControlsContent(hudState = hudState, actions = actions, onDismiss = onDismiss) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

@Composable
private fun HudSessionControlsContent(
    hudState: RowingHudOverlayState,
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isPaused = state.sessionState is SessionState.Paused
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = "Entorno 3D", style = FitBudMicroLabelStyle, color = FitBudColors.TextSecondaryDark)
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
        HudDialogFinishCancelRow(actions = actions, onDismiss = onDismiss)
    }
}

@Composable
private fun HudBiomeSelectorRow(
    selectedBiome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Rowing3DBiome.entries.forEach { biome ->
            FilterChip(
                selected = selectedBiome == biome,
                onClick = { onSelectBiome(biome) },
                label = { Text(biome.shortLabel, maxLines = 1) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FitBudColors.PrimaryEmerald,
                        selectedLabelColor = FitBudColors.BackgroundDark,
                    ),
            )
        }
    }
}

@Composable
private fun HudDialogFinishCancelRow(
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(
            onClick = {
                onDismiss()
                actions.onCancelWorkout()
            },
            modifier = Modifier.weight(1f),
        ) {
            Text("Descartar", color = FitBudColors.DangerDark)
        }
        Button(
            onClick = {
                onDismiss()
                actions.onFinishWorkout()
            },
            colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            modifier = Modifier.weight(1f),
        ) {
            Text("Finalizar", color = FitBudColors.BackgroundDark)
        }
    }
}

private fun formatElapsedMmSs(durationMillis: Long): String {
    val totalSec = (durationMillis / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

private fun previewHudState(): RowingHudOverlayState =
    RowingHudOverlayState(
        workoutState =
            RowingWorkoutUiState(
                activeDurationMillis = 12 * 60_000L + 34_000L,
                distanceMeters = 3120.0,
                paceSecondsPer500m = 114.0,
                powerWatts = 218.0,
                cadenceSpm = 24.0,
                heartRateBpm = 148,
                manualResistanceLevel = 9,
            ),
        selectedBiome = Rowing3DBiome.ALPINE_LAKE,
        effectiveCadenceSpm = 24.0,
    )

private fun previewHudActions(): RowingHudActions = RowingHudActions({}, {}, {}, {}, {}, {}, {}, {})

@Preview(name = "HUD Compact Portrait", widthDp = 360, heightDp = 640, showBackground = true)
@Composable
internal fun Rowing3DHudCompactPortraitPreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudColors.BackgroundDark)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}

@Preview(name = "HUD Compact Landscape", widthDp = 800, heightDp = 360, showBackground = true)
@Composable
internal fun Rowing3DHudCompactLandscapePreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudColors.BackgroundDark)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}

@Preview(name = "HUD Tablet", widthDp = 1024, heightDp = 768, showBackground = true)
@Composable
internal fun Rowing3DHudTabletPreview() {
    FitBudTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudColors.BackgroundDark)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}
