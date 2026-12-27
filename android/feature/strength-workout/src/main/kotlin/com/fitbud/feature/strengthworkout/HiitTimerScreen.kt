package com.fitbud.feature.strengthworkout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.audio.AudioCueEvent
import com.fitbud.core.domain.hiit.HiitIntervalEngine
import com.fitbud.core.domain.hiit.HiitIntervalPlan
import com.fitbud.core.domain.hiit.HiitPhaseType
import com.fitbud.core.domain.hiit.HiitTimerSnapshot
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 1_000L
private const val COUNTDOWN_RED_THRESHOLD = 3
private const val TIMER_HERO_SP = 92
private const val PHASE_BADGE_ALPHA = 0.16f
private const val PLAY_BUTTON_WEIGHT = 1.4f

@Composable
fun HiitTimerScreen(
    initialPlan: HiitIntervalPlan = HiitIntervalEngine.presetTabata(),
    onAudioCue: (AudioCueEvent) -> Unit = {},
    onCompleteSession: (HiitIntervalPlan, elapsedSeconds: Int) -> Unit = { _, _ -> },
    onExit: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activePlan by remember(initialPlan) { mutableStateOf(initialPlan) }
    var elapsedSeconds by remember(initialPlan) { mutableIntStateOf(0) }
    var isRunning by remember(initialPlan) { mutableStateOf(false) }
    var lastSnapshot by remember(initialPlan) { mutableStateOf<HiitTimerSnapshot?>(null) }

    val totalSeconds = remember(activePlan) { HiitIntervalEngine.totalDurationSeconds(activePlan) }
    val snapshot = remember(activePlan, elapsedSeconds) { HiitIntervalEngine.evaluateAt(activePlan, elapsedSeconds) }

    LaunchedEffect(snapshot) {
        HiitIntervalEngine.cueForTransition(lastSnapshot, snapshot)?.let(onAudioCue)
        lastSnapshot = snapshot
    }

    LaunchedEffect(isRunning, activePlan) {
        while (isRunning && elapsedSeconds < totalSeconds) {
            delay(TICK_MILLIS)
            elapsedSeconds += 1
        }
        if (elapsedSeconds >= totalSeconds) {
            isRunning = false
        }
    }

    val ext = FitBudThemeTokens.extended
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(ext.canvasTop, ext.canvasBottom)),
                ).statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            HiitHeaderAndPresets(
                activePlan = activePlan,
                isRunning = isRunning,
                onSelectPlan = { next ->
                    activePlan = next
                    elapsedSeconds = 0
                    isRunning = false
                    lastSnapshot = null
                },
                onExit = onExit,
            )
            HiitHeroClockPanel(snapshot = snapshot)
            HiitTransportControls(
                isRunning = isRunning,
                isCompleted = snapshot.phase == HiitPhaseType.COMPLETED,
                onTogglePlay = { isRunning = !isRunning },
                onSkipPhase = {
                    elapsedSeconds = (elapsedSeconds + snapshot.phaseRemainingSeconds).coerceAtMost(totalSeconds)
                },
                onFinish = { onCompleteSession(activePlan, elapsedSeconds) },
            )
        }
    }
}

@Composable
private fun HiitHeaderAndPresets(
    activePlan: HiitIntervalPlan,
    isRunning: Boolean,
    onSelectPlan: (HiitIntervalPlan) -> Unit,
    onExit: () -> Unit,
) {
    val presets =
        remember {
            listOf(
                HiitIntervalEngine.presetTabata(),
                HiitIntervalEngine.presetEmom(),
                HiitIntervalEngine.presetAmrap(),
            )
        }
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        FitBudTopBar(title = activePlan.name, onHomeClick = onExit)
        if (!isRunning) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = activePlan.hiitId == preset.hiitId,
                        onClick = { onSelectPlan(preset) },
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                        label = { Text(preset.name) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HiitHeroClockPanel(snapshot: HiitTimerSnapshot) {
    val accent = hiitPhaseAccent(snapshot)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        color = accent.copy(alpha = PHASE_BADGE_ALPHA),
        border = BorderStroke(2.dp, accent),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceXl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
        ) {
            Text(
                text = snapshot.activeLabel.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                text = formatDurationSeconds(snapshot.phaseRemainingSeconds.toLong()),
                fontSize = TIMER_HERO_SP.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.displayLarge.tabular(),
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                text =
                    "Ronda ${snapshot.currentRound}/${snapshot.totalRounds} · " +
                        "Restante total ${formatDurationSeconds(snapshot.totalRemainingSeconds.toLong())}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun HiitTransportControls(
    isRunning: Boolean,
    isCompleted: Boolean,
    onTogglePlay: () -> Unit,
    onSkipPhase: () -> Unit,
    onFinish: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = FitBudDimens.SpaceLg),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
    ) {
        if (!isCompleted) {
            Button(
                onClick = onTogglePlay,
                modifier = Modifier.weight(PLAY_BUTTON_WEIGHT).heightIn(min = FitBudDimens.TouchWorkout),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(
                    text = if (isRunning) "Pausar" else "Iniciar",
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            OutlinedButton(
                onClick = onSkipPhase,
                modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchWorkout),
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
            ) {
                Text("Saltar fase")
            }
        }
        OutlinedButton(
            onClick = onFinish,
            modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchWorkout),
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
        ) {
            Text("Finalizar")
        }
    }
}

@Composable
private fun hiitPhaseAccent(snapshot: HiitTimerSnapshot): Color =
    when {
        snapshot.phase != HiitPhaseType.COMPLETED &&
            snapshot.phaseRemainingSeconds in 1..COUNTDOWN_RED_THRESHOLD -> MaterialTheme.colorScheme.tertiary
        snapshot.phase == HiitPhaseType.WORK -> MaterialTheme.colorScheme.primary
        snapshot.phase == HiitPhaseType.REST ||
            snapshot.phase == HiitPhaseType.CYCLE_REST -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurface
    }
