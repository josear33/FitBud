package com.fitbud.core.domain.courses

import kotlin.math.roundToInt

data class UpcomingResistanceChange(
    val nextBlockIndex: Int,
    val nextBaseLevel: Int,
    val nextEffectiveLevel: Int,
    val secondsRemaining: Double,
)

data class ResistanceControllerState(
    val currentBlockIndex: Int,
    val baseLevel: Int,
    val userOffsetSteps: Int,
    val effectiveLevel: Int,
    val upcomingChange: UpcomingResistanceChange?,
)

data class CountdownInput(
    val progressionType: CourseProgressionType,
    val blockEndOffset: Double,
    val currentProgress: Double,
    val currentSpeedMps: Double?,
    val currentEffectiveLevel: Int,
    val nextBlockIndex: Int,
    val nextBaseLevel: Int,
    val nextEffectiveLevel: Int,
)

class CourseResistanceController(
    private val minLevel: Int,
    private val maxLevel: Int,
) {
    init {
        require(minLevel <= maxLevel) { "minLevel must be <= maxLevel." }
    }

    private var userOffsetSteps: Int = 0

    fun currentOffsetSteps(): Int = userOffsetSteps

    fun mapNormalizedIntensity(normalizedIntensity: Double): Int {
        val clamped = normalizedIntensity.coerceIn(0.0, 1.0)
        return (minLevel + clamped * (maxLevel - minLevel)).roundToInt().coerceIn(minLevel, maxLevel)
    }

    fun adjustOffset(deltaSteps: Int) {
        userOffsetSteps += deltaSteps
    }

    fun resetOffset() {
        userOffsetSteps = 0
    }

    fun evaluate(
        course: MachineCourse,
        progressValue: Double,
        currentSpeedMps: Double? = null,
    ): ResistanceControllerState {
        val currentIdx = findBlockIndex(course.blocks, progressValue)
        val currentBlock = course.blocks[currentIdx]
        val baseLevel = mapNormalizedIntensity(currentBlock.normalizedIntensity)
        val effectiveLevel = (baseLevel + userOffsetSteps).coerceIn(minLevel, maxLevel)

        val upcoming =
            if (currentIdx + 1 < course.blocks.size) {
                val nextBlock = course.blocks[currentIdx + 1]
                val nextBase = mapNormalizedIntensity(nextBlock.normalizedIntensity)
                val nextEffective = (nextBase + userOffsetSteps).coerceIn(minLevel, maxLevel)
                evaluateCountdown(
                    CountdownInput(
                        progressionType = course.progressionType,
                        blockEndOffset = currentBlock.endOffset,
                        currentProgress = progressValue,
                        currentSpeedMps = currentSpeedMps,
                        currentEffectiveLevel = effectiveLevel,
                        nextBlockIndex = nextBlock.blockIndex,
                        nextBaseLevel = nextBase,
                        nextEffectiveLevel = nextEffective,
                    ),
                )
            } else {
                null
            }

        return ResistanceControllerState(
            currentBlockIndex = currentBlock.blockIndex,
            baseLevel = baseLevel,
            userOffsetSteps = userOffsetSteps,
            effectiveLevel = effectiveLevel,
            upcomingChange = upcoming,
        )
    }

    fun evaluateCountdown(input: CountdownInput): UpcomingResistanceChange? {
        if (input.nextEffectiveLevel == input.currentEffectiveLevel) {
            return null
        }

        val remaining = (input.blockEndOffset - input.currentProgress).coerceAtLeast(0.0)
        val secondsRemaining =
            when (input.progressionType) {
                CourseProgressionType.TIME_BASED -> remaining
                CourseProgressionType.DISTANCE_BASED -> {
                    val speed = input.currentSpeedMps
                    if (speed == null || !speed.isFinite() || speed <= MIN_MOVING_SPEED_MPS) {
                        null
                    } else {
                        remaining / speed
                    }
                }
            }

        return if (secondsRemaining != null && secondsRemaining <= COUNTDOWN_WINDOW_SECONDS) {
            UpcomingResistanceChange(
                nextBlockIndex = input.nextBlockIndex,
                nextBaseLevel = input.nextBaseLevel,
                nextEffectiveLevel = input.nextEffectiveLevel,
                secondsRemaining = secondsRemaining,
            )
        } else {
            null
        }
    }

    private fun findBlockIndex(
        blocks: List<CourseBlock>,
        progressValue: Double,
    ): Int {
        val clamped = progressValue.coerceIn(0.0, blocks.last().endOffset)
        val found =
            blocks.indexOfFirst { block ->
                clamped >= block.startOffset && clamped < block.endOffset
            }
        return if (found >= 0) found else blocks.lastIndex
    }

    companion object {
        const val COUNTDOWN_WINDOW_SECONDS = 5.0
        private const val MIN_MOVING_SPEED_MPS = 0.05
    }
}
