@file:Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.fitbud.core.ui.components.MeridianHatchedGauge
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.components.formatPaceSecondsPer500m
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudMicroLabelStyle
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.feature.rowingworkout.engine3d.BoatPhysicsController
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val POWER_RING_SIZE = 24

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

/**
 * Pure helper normalizing a stroke-power history buffer into `[0f, 1f]` values for rendering.
 */
fun normalizeStrokePowerSeries(
    samples: FloatArray,
    count: Int,
): FloatArray {
    val safeCount = count.coerceIn(0, samples.size)
    if (safeCount == 0) return FloatArray(0)
    var maxVal = 1f
    for (i in 0 until safeCount) {
        if (samples[i] > maxVal) maxVal = samples[i]
    }
    val out = FloatArray(safeCount)
    for (i in 0 until safeCount) {
        out[i] = (samples[i] / maxVal).coerceIn(0f, 1f)
    }
    return out
}

/**
 * FitBud Meridian 2D cockpit HUD (`05 · REMO 3D`, `UI-0007` §4.4).
 * Removes side wings and lateral rails, keeping the central river viewport 100% clear.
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
    val powerBuffer = remember { FloatArray(POWER_RING_SIZE) }
    var powerVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(hudState.workoutState.powerWatts) {
        val nextW = (hudState.workoutState.powerWatts ?: 0.0).toFloat().coerceAtLeast(0f)
        for (i in 0 until POWER_RING_SIZE - 1) {
            powerBuffer[i] = powerBuffer[i + 1]
        }
        powerBuffer[POWER_RING_SIZE - 1] = nextW
        powerVersion++
    }

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        BoxWithConstraints(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
            val isLandscape = maxWidth >= 600.dp
            MeridianTopHudPods(
                hudState = hudState,
                densityMode = densityMode,
                onCycleDensity = cycleDensity,
                onLockSweat = { sweatLocked = true },
                onOpenControls = { controlsOpen = true },
                actions = actions,
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 14.dp, vertical = 10.dp),
            )
            if (densityMode != HudDensityMode.IMMERSIVE) {
                MeridianBottomCockpit(
                    hudState = hudState,
                    phaseProgress = phaseProgress,
                    powerBuffer = powerBuffer,
                    powerVersion = powerVersion,
                    isLandscape = isLandscape,
                    actions = actions,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = if (isLandscape) 32.dp else 12.dp, vertical = 10.dp),
                )
            }
        }
        if (sweatLocked) {
            SweatLockOverlay(onUnlock = { sweatLocked = false })
        } else if (controlsOpen) {
            HudSessionControlsDialog(hudState, actions, onDismiss = { controlsOpen = false })
        }
    }
}

@Composable
private fun MeridianTopHudPods(
    hudState: RowingHudOverlayState,
    densityMode: HudDensityMode,
    onCycleDensity: () -> Unit,
    onLockSweat: () -> Unit,
    onOpenControls: () -> Unit,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val state = hudState.workoutState
    val targetMeters = state.activeCourse?.totalTargetValue?.takeIf { it > 0.0 } ?: 5000.0
    val progress = (state.distanceMeters / targetMeters).toFloat().coerceIn(0f, 1f)
    val hrText = state.heartRateBpm?.let { "$it PPM" } ?: "-- PPM"

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BiomeSelectorHudPod(
                selectedBiome = hudState.selectedBiome,
                onHomeClick = actions.onHomeClick,
                onSelectBiome = actions.onSelectBiome,
            )
            RouteProgressHudPod(
                activeDurationMillis = state.activeDurationMillis,
                progress = progress,
                distanceMeters = state.distanceMeters,
                onOpenControls = onOpenControls,
            )
            HeartRateHudPod(
                hrText = hrText,
                densityMode = densityMode,
                onCycleDensity = onCycleDensity,
                onLockSweat = onLockSweat,
            )
        }
        TopStatusFlagsRow(hudState = hudState)
    }
}

@Composable
private fun BiomeSelectorHudPod(
    selectedBiome: Rowing3DBiome,
    onHomeClick: () -> Unit,
    onSelectBiome: (Rowing3DBiome) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    var biomeMenuOpen by remember { mutableStateOf(false) }
    Box {
        MeridianHudPod(
            background = ext.surfaceParchment.copy(alpha = 0.92f),
            onClick = { biomeMenuOpen = true },
        ) {
            Icon(
                imageVector = FitBudIcons.RailHome,
                contentDescription = "Inicio",
                tint = ext.inkPrimary,
                modifier = Modifier.size(16.dp).clickable(onClick = onHomeClick),
            )
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.glacierFjord))
            Text(
                text = selectedBiome.shortLabel,
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        }
        DropdownMenu(expanded = biomeMenuOpen, onDismissRequest = { biomeMenuOpen = false }) {
            Rowing3DBiome.entries.forEach { biomeOption ->
                DropdownMenuItem(
                    text = { Text(biomeOption.shortLabel) },
                    onClick = {
                        biomeMenuOpen = false
                        onSelectBiome(biomeOption)
                    },
                )
            }
        }
    }
}

@Composable
private fun RouteProgressHudPod(
    activeDurationMillis: Long,
    progress: Float,
    distanceMeters: Double,
    onOpenControls: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    MeridianHudPod(
        background = ext.surfaceParchment.copy(alpha = 0.92f),
        onClick = onOpenControls,
        modifier = Modifier.padding(horizontal = 6.dp),
    ) {
        Text(
            text = formatElapsedMmSs(activeDurationMillis),
            fontFamily = MonoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
        MeridianHatchedGauge(
            primaryFraction = progress,
            primaryColor = ext.glacierFjord,
            modifier = Modifier.width(86.dp).height(8.dp),
        )
        Text(
            text = "${distanceMeters.roundToInt()} M",
            fontFamily = MonoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
    }
}

@Composable
private fun HeartRateHudPod(
    hrText: String,
    densityMode: HudDensityMode,
    onCycleDensity: () -> Unit,
    onLockSweat: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    MeridianHudPod(
        background = ext.pineInk.copy(alpha = 0.94f),
        onClick = onCycleDensity,
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ext.signalPersimmon))
        Text(
            text = hrText,
            fontFamily = MonoFontFamily,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
        MeridianStampBadge(
            text = if (densityMode == HudDensityMode.IMMERSIVE) "INM" else "VIVO",
            style = MeridianStampStyle.LICHEN,
            modifier = Modifier.clickable(onClick = onLockSweat),
        )
    }
}

@Composable
private fun TopStatusFlagsRow(hudState: RowingHudOverlayState) {
    val ext = FitBudThemeTokens.extended
    val ghost = hudState.workoutState.ghostPacerState
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hudState.zoneLockDecision?.state == ErgZoneLockState.HR_SIGNAL_LOST) {
            MeridianStampBadge(text = "FC PERDIDA · NIV FIJO", style = MeridianStampStyle.PERSIMMON)
        }
        hudState.hybridState?.let { hState ->
            MeridianStampBadge(text = "HÍBRIDO · ${hState.name}", style = MeridianStampStyle.FJORD)
        }
        ghost?.let { g ->
            val sign = if (g.isAhead) "+" else ""
            MeridianStampBadge(
                text = "GHOST $sign${g.deltaMeters.roundToInt()} M",
                style = if (g.isAhead) MeridianStampStyle.LICHEN else MeridianStampStyle.PERSIMMON,
            )
        }
        if (ext.borderStrong == Color.Transparent) Unit
    }
}

@Composable
private fun MeridianHudPod(
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier =
            modifier
                .padding(bottom = 2.5.dp)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, 2.5.dp.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                    )
                },
    ) {
        Row(
            modifier =
                Modifier
                    .height(38.dp)
                    .clip(shape)
                    .background(background)
                    .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            content = content,
        )
    }
}

@Composable
private fun MeridianBottomCockpit(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    powerBuffer: FloatArray,
    powerVersion: Int,
    isLandscape: Boolean,
    actions: RowingHudActions,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .drawBehind {
                    drawRoundRect(
                        color = ext.bevelShadow,
                        topLeft = Offset(0f, 4.dp.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    )
                },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = ext.surfaceParchment.copy(alpha = 0.94f),
            border = BorderStroke(2.dp, ext.borderStrong),
        ) {
            if (isLandscape) {
                LandscapeCockpitStrip(hudState, phaseProgress, powerBuffer, powerVersion, actions)
            } else {
                PortraitCockpitFold(hudState, phaseProgress, powerBuffer, powerVersion, actions)
            }
        }
    }
}

@Composable
private fun LandscapeCockpitStrip(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    powerBuffer: FloatArray,
    powerVersion: Int,
    actions: RowingHudActions,
) {
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isPaused = state.sessionState is SessionState.Paused
    val ext = FitBudThemeTokens.extended

    Row(modifier = Modifier.fillMaxWidth().height(74.dp)) {
        PacePineCell(
            paceText = formatPaceSecondsPer500m(state.paceSecondsPer500m),
            phaseProgress = phaseProgress,
            modifier = Modifier.width(154.dp).fillMaxHeight(),
        )
        CockpitDividerV()
        MetricValueCell(
            value = hudState.effectiveCadenceSpm.roundToInt().toString(),
            label = "SPM",
            modifier = Modifier.width(78.dp).fillMaxHeight(),
        )
        CockpitDividerV()
        MetricValueCell(
            value = (state.powerWatts ?: 0.0).roundToInt().toString(),
            label = "VATIOS",
            modifier = Modifier.width(84.dp).fillMaxHeight(),
        )
        CockpitDividerV()
        StrokePowerCurveCell(
            powerBuffer = powerBuffer,
            powerVersion = powerVersion,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        CockpitDividerV()
        ResistanceAdjustCell(
            level = level,
            onAdjust = actions.onAdjustResistance,
            modifier = Modifier.width(122.dp).fillMaxHeight(),
        )
        CockpitDividerV()
        Row(
            modifier =
                Modifier
                    .width(124.dp)
                    .fillMaxHeight()
                    .background(ext.surfaceParchmentWarm)
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            MeridianKeycapButton(
                label = if (isPaused) "▶" else "⏸",
                onClick = actions.onTogglePause,
            )
            MeridianKeycapButton(
                label = "FIN",
                onClick = actions.onFinishWorkout,
                style = MeridianKeycapStyle.PERSIMMON,
            )
        }
    }
}

@Composable
private fun PortraitCockpitFold(
    hudState: RowingHudOverlayState,
    phaseProgress: Float,
    powerBuffer: FloatArray,
    powerVersion: Int,
    actions: RowingHudActions,
) {
    val state = hudState.workoutState
    val level = state.resistanceState?.effectiveLevel ?: state.manualResistanceLevel
    val isPaused = state.sessionState is SessionState.Paused
    val ext = FitBudThemeTokens.extended

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            PacePineCell(
                paceText = formatPaceSecondsPer500m(state.paceSecondsPer500m),
                phaseProgress = phaseProgress,
                modifier = Modifier.weight(1.3f).fillMaxHeight(),
            )
            CockpitDividerV()
            MetricValueCell(
                value = hudState.effectiveCadenceSpm.roundToInt().toString(),
                label = "SPM",
                modifier = Modifier.weight(0.75f).fillMaxHeight(),
            )
            CockpitDividerV()
            MetricValueCell(
                value = (state.powerWatts ?: 0.0).roundToInt().toString(),
                label = "VATIOS",
                modifier = Modifier.weight(0.85f).fillMaxHeight(),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(ext.borderStrong))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(ext.surfaceParchmentWarm)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ResistanceAdjustCell(level = level, onAdjust = actions.onAdjustResistance)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MeridianKeycapButton(
                    label = if (isPaused) "▶" else "⏸",
                    onClick = actions.onTogglePause,
                )
                MeridianKeycapButton(
                    label = "FIN",
                    onClick = actions.onFinishWorkout,
                    style = MeridianKeycapStyle.PERSIMMON,
                )
            }
        }
        StrokePowerCurveCell(
            powerBuffer = powerBuffer,
            powerVersion = powerVersion,
            modifier = Modifier.fillMaxWidth().height(42.dp),
        )
    }
}

@Composable
private fun PacePineCell(
    paceText: String,
    phaseProgress: Float,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val isDrive = phaseProgress < BoatPhysicsController.DRIVE_END_PHASE
    Column(
        modifier = modifier.background(ext.pineInk).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = paceText,
                fontFamily = DisplayFontFamily,
                fontSize = 28.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
            )
            Text(
                text = "/500M",
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9BB0A8),
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Row(
            modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (isDrive) "● ATAQUE" else "● RECOBRO",
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDrive) ext.signalPersimmon else ext.electricLichen,
            )
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF254238)),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(phaseProgress.coerceIn(0.08f, 1f))
                            .fillMaxHeight()
                            .background(if (isDrive) ext.signalPersimmon else ext.electricLichen),
                )
            }
        }
    }
}

@Composable
private fun MetricValueCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            fontFamily = DisplayFontFamily,
            fontSize = 23.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
        )
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkSecondary,
        )
    }
}

@Composable
private fun StrokePowerCurveCell(
    powerBuffer: FloatArray,
    powerVersion: Int,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val normalized = remember(powerVersion) { normalizeStrokePowerSeries(powerBuffer, POWER_RING_SIZE) }
    val peakWatts = remember(powerVersion) { powerBuffer.maxOrNull()?.roundToInt() ?: 0 }

    Column(
        modifier = modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "CURVA DE PALADA",
                fontFamily = MonoFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkSecondary,
            )
            Text(
                text = "PICO $peakWatts W",
                fontFamily = MonoFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.glacierFjord,
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 2.dp)) {
            drawLine(
                color = ext.borderStrong.copy(alpha = 0.2f),
                start = Offset(0f, size.height - 2f),
                end = Offset(size.width, size.height - 2f),
                strokeWidth = 1.dp.toPx(),
            )
            if (normalized.size >= 2) {
                val path = Path()
                val step = size.width / (normalized.size - 1).toFloat()
                var peakX = 0f
                var peakY = size.height
                for (i in normalized.indices) {
                    val x = i * step
                    val y = size.height - 3f - normalized[i] * (size.height - 7f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    if (y < peakY) {
                        peakY = y
                        peakX = x
                    }
                }
                drawPath(path, ext.glacierFjord, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(ext.signalPersimmon, radius = 3.5.dp.toPx(), center = Offset(peakX, peakY))
                drawCircle(
                    ext.borderStrong,
                    radius = 3.5.dp.toPx(),
                    center = Offset(peakX, peakY),
                    style = Stroke(1.2.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun ResistanceAdjustCell(
    level: Int,
    onAdjust: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = modifier.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        TinyHudKey("−") { onAdjust(-1) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "NIV $level",
                fontFamily = DisplayFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
            Text(
                text = "FTMS",
                fontFamily = MonoFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = ext.inkSecondary,
            )
        }
        TinyHudKey("+") { onAdjust(1) }
    }
}

@Composable
private fun TinyHudKey(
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

@Composable
private fun CockpitDividerV() {
    Box(modifier = Modifier.width(1.5.dp).fillMaxHeight().background(FitBudThemeTokens.extended.borderStrong))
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
            color = ext.pineInk,
            border = BorderStroke(1.5.dp, ext.electricLichen),
        ) {
            Text(
                text = "Bloqueo anti-sudor · Mantén pulsado para desbloquear",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge,
                color = ext.electricLichen,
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
        containerColor = ext.surfaceParchment,
        title = {
            Text(
                text = "Control de sesión",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        },
        text = { HudSessionControlsContent(hudState, actions, onDismiss) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar", color = ext.inkPrimary) } },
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
        Text(text = "ENTORNO 3D", style = FitBudMicroLabelStyle, color = ext.inkSecondary)
        BiomeSelectorChipRow(
            selectedBiome = hudState.selectedBiome,
            onSelectBiome = actions.onSelectBiome,
        )
        SessionResistanceControlsRow(
            level = level,
            onAdjustResistance = actions.onAdjustResistance,
        )
        SessionActionButtonsRows(
            isPaused = isPaused,
            actions = actions,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun BiomeSelectorChipRow(
    selectedBiome: Rowing3DBiome,
    onSelectBiome: (Rowing3DBiome) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Rowing3DBiome.entries.forEach { biome ->
            FilterChip(
                selected = selectedBiome == biome,
                onClick = { onSelectBiome(biome) },
                label = { Text(biome.shortLabel, maxLines = 1) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.pineInk,
                        selectedLabelColor = ext.electricLichen,
                    ),
            )
        }
    }
}

@Composable
private fun SessionResistanceControlsRow(
    level: Int,
    onAdjustResistance: (Int) -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Resistencia: Nivel $level",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.inkPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onAdjustResistance(-1) }) { Text("-") }
            OutlinedButton(onClick = { onAdjustResistance(1) }) { Text("+") }
        }
    }
}

@Composable
private fun SessionActionButtonsRows(
    isPaused: Boolean,
    actions: RowingHudActions,
    onDismiss: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = actions.onRecordSplit, modifier = Modifier.weight(1f)) { Text("Parcial") }
        OutlinedButton(onClick = actions.onTogglePause, modifier = Modifier.weight(1f)) {
            Text(if (isPaused) "Reanudar" else "Pausar")
        }
    }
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
            colors = ButtonDefaults.buttonColors(containerColor = ext.signalPersimmon),
            modifier = Modifier.weight(1f),
        ) {
            Text("Finalizar", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatElapsedMmSs(durationMillis: Long): String {
    val totalSec = (durationMillis.coerceAtLeast(0L)) / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

private fun previewHudState(): RowingHudOverlayState =
    RowingHudOverlayState(
        workoutState =
            RowingWorkoutUiState(
                activeDurationMillis = 7 * 60_000L + 42_500L,
                distanceMeters = 1840.0,
                paceSecondsPer500m = 112.0,
                powerWatts = 245.0,
                cadenceSpm = 28.0,
                heartRateBpm = 148,
                manualResistanceLevel = 8,
            ),
        selectedBiome = Rowing3DBiome.ALPINE_LAKE,
        effectiveCadenceSpm = 28.0,
    )

private fun previewHudActions(): RowingHudActions = RowingHudActions({}, {}, {}, {}, {}, {}, {}, {})

@Preview(name = "Meridian Cockpit 800x360", widthDp = 800, heightDp = 360, showBackground = true)
@Composable
internal fun Rowing3DHudCompactLandscapePreview() {
    FitBudTheme(darkTheme = false) {
        Box(modifier = Modifier.fillMaxSize().background(FitBudThemeTokens.extended.canvasLimestone)) {
            Rowing3DHudOverlay(hudState = previewHudState(), actions = previewHudActions())
        }
    }
}
