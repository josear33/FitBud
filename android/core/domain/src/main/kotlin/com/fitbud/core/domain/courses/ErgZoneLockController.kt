package com.fitbud.core.domain.courses

enum class ErgZoneLockState {
    LOCKED,
    COOLDOWN,
    HR_SIGNAL_LOST,
}

data class ErgZoneLockConfig(
    val minBpm: Int = DEFAULT_MIN_BPM,
    val maxBpm: Int = DEFAULT_MAX_BPM,
    val hysteresisBpm: Int = DEFAULT_HYSTERESIS_BPM,
    val cooldownSeconds: Int = DEFAULT_COOLDOWN_SECONDS,
    val minLevel: Int = DEFAULT_MIN_LEVEL,
    val maxLevel: Int = DEFAULT_MAX_LEVEL,
    val staleHrThresholdSeconds: Int = DEFAULT_STALE_HR_SECONDS,
) {
    companion object {
        const val DEFAULT_MIN_BPM = 135
        const val DEFAULT_MAX_BPM = 145
        const val DEFAULT_HYSTERESIS_BPM = 3
        const val DEFAULT_COOLDOWN_SECONDS = 15
        const val DEFAULT_MIN_LEVEL = 1
        const val DEFAULT_MAX_LEVEL = 24
        const val DEFAULT_STALE_HR_SECONDS = 10
    }
}

data class ErgZoneLockInput(
    val currentResistance: Int,
    val secondsSinceLastChange: Int,
    val avgHrBpm10s: Double?,
    val hrSampleAgeSeconds: Int,
)

data class ErgZoneLockDecision(
    val nextResistance: Int,
    val deltaSteps: Int,
    val state: ErgZoneLockState,
)

data class TimedHrSample(
    val timestampSeconds: Long,
    val bpm: Int,
)

/**
 * Pure JVM deterministic ERG Zone Lock controller (`CHG-0027` / `TASK-0010`).
 * Adjusts resistance by at most `±1` using a 10 s moving HR average, `±3 bpm` hysteresis,
 * `15 s` cooldown, and safe freeze (`HR_SIGNAL_LOST`) when HR is stale (`> 10 s`).
 */
object ErgZoneLockController {
    private const val MOVING_WINDOW_SECONDS = 10L

    fun movingAverage10s(
        samples: List<TimedHrSample>,
        nowSeconds: Long,
    ): Double? {
        val windowStart = nowSeconds - MOVING_WINDOW_SECONDS
        val inWindow = samples.filter { it.timestampSeconds in windowStart..nowSeconds && it.bpm > 0 }
        return if (inWindow.isEmpty()) null else inWindow.map { it.bpm }.average()
    }

    fun evaluate(
        config: ErgZoneLockConfig,
        input: ErgZoneLockInput,
    ): ErgZoneLockDecision {
        val safeCurrent = input.currentResistance.coerceIn(config.minLevel, config.maxLevel)
        val avgHr = input.avgHrBpm10s
        return when {
            avgHr == null || !avgHr.isFinite() || input.hrSampleAgeSeconds > config.staleHrThresholdSeconds ->
                ErgZoneLockDecision(
                    nextResistance = safeCurrent,
                    deltaSteps = 0,
                    state = ErgZoneLockState.HR_SIGNAL_LOST,
                )
            input.secondsSinceLastChange < config.cooldownSeconds ->
                ErgZoneLockDecision(
                    nextResistance = safeCurrent,
                    deltaSteps = 0,
                    state = ErgZoneLockState.COOLDOWN,
                )
            else -> {
                val rawDelta =
                    when {
                        avgHr > (config.maxBpm + config.hysteresisBpm) -> -1
                        avgHr < (config.minBpm - config.hysteresisBpm) -> 1
                        else -> 0
                    }
                val nextResistance = (safeCurrent + rawDelta).coerceIn(config.minLevel, config.maxLevel)
                ErgZoneLockDecision(
                    nextResistance = nextResistance,
                    deltaSteps = nextResistance - safeCurrent,
                    state = ErgZoneLockState.LOCKED,
                )
            }
        }
    }
}
