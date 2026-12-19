package com.fitbud.core.domain.hiit

import com.fitbud.core.domain.audio.AudioCueEvent
import com.fitbud.core.domain.audio.AudioCueType
import kotlin.math.max

enum class HiitProtocolType {
    TABATA,
    EMOM,
    AMRAP,
    CUSTOM_INTERVALS,
}

enum class HiitPhaseType {
    WARMUP,
    WORK,
    REST,
    CYCLE_REST,
    COOLDOWN,
    COMPLETED,
}

data class HiitIntervalPlan(
    val hiitId: String,
    val name: String,
    val protocol: HiitProtocolType,
    val warmupSeconds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
    val rounds: Int,
    val cycles: Int = 1,
    val restBetweenCyclesSeconds: Int = 0,
    val cooldownSeconds: Int = 0,
    val roundLabels: List<String> = emptyList(),
)

data class HiitTimerSnapshot(
    val phase: HiitPhaseType,
    val currentRound: Int,
    val totalRounds: Int,
    val currentCycle: Int,
    val totalCycles: Int,
    val phaseRemainingSeconds: Int,
    val totalRemainingSeconds: Int,
    val activeLabel: String,
)

object HiitIntervalEngine {
    private const val TABATA_WARMUP_SEC = 10
    private const val TABATA_WORK_SEC = 20
    private const val TABATA_REST_SEC = 10
    private const val TABATA_ROUNDS = 8
    private const val EMOM_WORK_SEC = 60
    private const val DEFAULT_EMOM_ROUNDS = 10
    private const val SECONDS_PER_MINUTE = 60
    private const val DEFAULT_AMRAP_MINUTES = 12
    private const val COUNTDOWN_THRESHOLD_SEC = 3

    fun presetTabata(
        hiitId: String = "hiit_tabata_classic",
        name: String = "Tabata Clásico 20/10",
    ): HiitIntervalPlan =
        HiitIntervalPlan(
            hiitId = hiitId,
            name = name,
            protocol = HiitProtocolType.TABATA,
            warmupSeconds = TABATA_WARMUP_SEC,
            workSeconds = TABATA_WORK_SEC,
            restSeconds = TABATA_REST_SEC,
            rounds = TABATA_ROUNDS,
        )

    fun presetEmom(
        rounds: Int = DEFAULT_EMOM_ROUNDS,
        hiitId: String = "hiit_emom_10m",
        name: String = "EMOM $rounds min",
    ): HiitIntervalPlan =
        HiitIntervalPlan(
            hiitId = hiitId,
            name = name,
            protocol = HiitProtocolType.EMOM,
            warmupSeconds = 0,
            workSeconds = EMOM_WORK_SEC,
            restSeconds = 0,
            rounds = max(1, rounds),
        )

    fun presetAmrap(
        minutes: Int = DEFAULT_AMRAP_MINUTES,
        hiitId: String = "hiit_amrap_12m",
        name: String = "AMRAP $minutes min",
    ): HiitIntervalPlan =
        HiitIntervalPlan(
            hiitId = hiitId,
            name = name,
            protocol = HiitProtocolType.AMRAP,
            warmupSeconds = 0,
            workSeconds = max(1, minutes) * SECONDS_PER_MINUTE,
            restSeconds = 0,
            rounds = 1,
        )

    fun totalDurationSeconds(plan: HiitIntervalPlan): Int {
        val safeRounds = max(1, plan.rounds)
        val safeCycles = max(1, plan.cycles)
        val singleCycleWorkRest =
            safeRounds * (max(1, plan.workSeconds) + max(0, plan.restSeconds))
        val cycleRests = (safeCycles - 1) * max(0, plan.restBetweenCyclesSeconds)
        return max(0, plan.warmupSeconds) +
            safeCycles * singleCycleWorkRest +
            cycleRests +
            max(0, plan.cooldownSeconds)
    }

    fun evaluateAt(
        plan: HiitIntervalPlan,
        elapsedSeconds: Int,
    ): HiitTimerSnapshot {
        val total = totalDurationSeconds(plan)
        val safeRounds = max(1, plan.rounds)
        val safeCycles = max(1, plan.cycles)
        val clamped = elapsedSeconds.coerceAtLeast(0)
        val warmup = max(0, plan.warmupSeconds)
        return when {
            clamped >= total ->
                HiitTimerSnapshot(
                    phase = HiitPhaseType.COMPLETED,
                    currentRound = safeRounds,
                    totalRounds = safeRounds,
                    currentCycle = safeCycles,
                    totalCycles = safeCycles,
                    phaseRemainingSeconds = 0,
                    totalRemainingSeconds = 0,
                    activeLabel = "Completado",
                )
            clamped < warmup ->
                HiitTimerSnapshot(
                    phase = HiitPhaseType.WARMUP,
                    currentRound = 1,
                    totalRounds = safeRounds,
                    currentCycle = 1,
                    totalCycles = safeCycles,
                    phaseRemainingSeconds = warmup - clamped,
                    totalRemainingSeconds = total - clamped,
                    activeLabel = "Calentamiento",
                )
            else -> evaluateCyclesOrCooldown(plan, clamped, total)
        }
    }

    fun cueForTransition(
        previous: HiitTimerSnapshot?,
        current: HiitTimerSnapshot,
    ): AudioCueEvent? =
        when {
            previous != null && previous.phase != current.phase -> phaseStartCue(current)
            current.phase != HiitPhaseType.COMPLETED &&
                current.phaseRemainingSeconds in 1..COUNTDOWN_THRESHOLD_SEC &&
                previous?.phaseRemainingSeconds != current.phaseRemainingSeconds ->
                AudioCueEvent(
                    type = AudioCueType.COUNTDOWN_3_2_1,
                    spokenText = current.phaseRemainingSeconds.toString(),
                )
            else -> null
        }

    private fun phaseStartCue(current: HiitTimerSnapshot): AudioCueEvent? =
        when (current.phase) {
            HiitPhaseType.WORK -> AudioCueEvent(AudioCueType.WORK_START, "Trabajo: ${current.activeLabel}")
            HiitPhaseType.REST, HiitPhaseType.CYCLE_REST -> AudioCueEvent(AudioCueType.REST_START, "Descanso")
            HiitPhaseType.COOLDOWN -> AudioCueEvent(AudioCueType.REST_START, "Vuelta a la calma")
            HiitPhaseType.COMPLETED -> AudioCueEvent(AudioCueType.SESSION_COMPLETE, "Sesión completada")
            HiitPhaseType.WARMUP -> null
        }

    private fun evaluateCyclesOrCooldown(
        plan: HiitIntervalPlan,
        elapsed: Int,
        total: Int,
    ): HiitTimerSnapshot {
        val safeRounds = max(1, plan.rounds)
        val safeCycles = max(1, plan.cycles)
        val cooldown = max(0, plan.cooldownSeconds)
        val remaining = total - elapsed
        if (cooldown > 0 && remaining <= cooldown) {
            return HiitTimerSnapshot(
                phase = HiitPhaseType.COOLDOWN,
                currentRound = safeRounds,
                totalRounds = safeRounds,
                currentCycle = safeCycles,
                totalCycles = safeCycles,
                phaseRemainingSeconds = remaining,
                totalRemainingSeconds = remaining,
                activeLabel = "Vuelta a la calma",
            )
        }
        return locateInCycle(plan, elapsed - max(0, plan.warmupSeconds), remaining, safeRounds, safeCycles)
    }

    private fun locateInCycle(
        plan: HiitIntervalPlan,
        inWorkoutOffset: Int,
        totalRemaining: Int,
        safeRounds: Int,
        safeCycles: Int,
    ): HiitTimerSnapshot {
        val work = max(1, plan.workSeconds)
        val rest = max(0, plan.restSeconds)
        val cycleRest = max(0, plan.restBetweenCyclesSeconds)
        val cycleActive = safeRounds * (work + rest)
        val cycleSpan = cycleActive + cycleRest
        val cycleIndex = (inWorkoutOffset / cycleSpan).coerceAtMost(safeCycles - 1)
        val inCycle = inWorkoutOffset - cycleIndex * cycleSpan
        if (inCycle >= cycleActive) {
            return HiitTimerSnapshot(
                phase = HiitPhaseType.CYCLE_REST,
                currentRound = safeRounds,
                totalRounds = safeRounds,
                currentCycle = cycleIndex + 1,
                totalCycles = safeCycles,
                phaseRemainingSeconds = cycleSpan - inCycle,
                totalRemainingSeconds = totalRemaining,
                activeLabel = "Descanso entre ciclos",
            )
        }
        return locateRoundInCycle(plan, inCycle, totalRemaining, cycleIndex + 1)
    }

    private fun locateRoundInCycle(
        plan: HiitIntervalPlan,
        inCycle: Int,
        totalRemaining: Int,
        cycleNumber: Int,
    ): HiitTimerSnapshot {
        val safeRounds = max(1, plan.rounds)
        val safeCycles = max(1, plan.cycles)
        val work = max(1, plan.workSeconds)
        val rest = max(0, plan.restSeconds)
        val stepSpan = work + rest
        val roundIndex = (inCycle / stepSpan).coerceAtMost(safeRounds - 1)
        val inRound = inCycle - roundIndex * stepSpan
        val isWork = inRound < work
        val label =
            plan.roundLabels.getOrNull(roundIndex)?.takeIf { it.isNotBlank() }
                ?: "Ronda ${roundIndex + 1}"
        return HiitTimerSnapshot(
            phase = if (isWork) HiitPhaseType.WORK else HiitPhaseType.REST,
            currentRound = roundIndex + 1,
            totalRounds = safeRounds,
            currentCycle = cycleNumber,
            totalCycles = safeCycles,
            phaseRemainingSeconds = if (isWork) work - inRound else stepSpan - inRound,
            totalRemainingSeconds = totalRemaining,
            activeLabel = if (isWork) label else "Descanso",
        )
    }
}
