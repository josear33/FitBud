package com.fitbud.core.domain.rowing

import kotlin.math.abs

data class CourseBuilderBlockInput(
    val startOffset: Double,
    val endOffset: Double,
    val normalizedIntensity: Double,
    val minCadenceSpm: Int,
    val maxCadenceSpm: Int,
    val label: String = "",
)

data class CourseBuilderValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
)

/**
 * Pure JVM validator enforcing contiguous interval coverage, safe intensity range `[0.15..0.95]`,
 * and valid cadence targets `[10..60]` spm for custom rowing courses.
 */
object CustomCourseBuilderValidator {
    private const val MIN_INTENSITY = 0.15
    private const val MAX_INTENSITY = 0.95
    private const val MIN_CADENCE_SPM = 10
    private const val MAX_CADENCE_SPM = 60
    private const val OFFSET_EPSILON = 1e-3

    fun validate(
        totalTargetValue: Double,
        blocks: List<CourseBuilderBlockInput>,
    ): CourseBuilderValidationResult {
        val errors = mutableListOf<String>()
        if (totalTargetValue <= 0.0) {
            errors.add("Total target value must be greater than zero.")
        }
        if (blocks.isEmpty()) {
            errors.add("At least one interval block is required.")
        } else {
            if (abs(blocks.first().startOffset) > OFFSET_EPSILON) {
                errors.add("First block must start at 0.")
            }
            if (abs(blocks.last().endOffset - totalTargetValue) > OFFSET_EPSILON) {
                errors.add("Last block must end at total target value.")
            }
            validateBlocks(blocks, errors)
        }
        return CourseBuilderValidationResult(isValid = errors.isEmpty(), errors = errors)
    }

    private fun validateBlocks(
        blocks: List<CourseBuilderBlockInput>,
        errors: MutableList<String>,
    ) {
        blocks.forEachIndexed { index, block ->
            if (block.endOffset <= block.startOffset) {
                errors.add("Block $index endOffset must be greater than startOffset.")
            }
            if (block.normalizedIntensity !in MIN_INTENSITY..MAX_INTENSITY) {
                errors.add("Block $index intensity must be between $MIN_INTENSITY and $MAX_INTENSITY.")
            }
            val invalidCadence =
                block.minCadenceSpm < MIN_CADENCE_SPM ||
                    block.maxCadenceSpm > MAX_CADENCE_SPM ||
                    block.minCadenceSpm > block.maxCadenceSpm
            if (invalidCadence) {
                errors.add("Block $index cadence range must be within $MIN_CADENCE_SPM..$MAX_CADENCE_SPM spm.")
            }
            if (index > 0) {
                val prevEnd = blocks[index - 1].endOffset
                if (abs(block.startOffset - prevEnd) > OFFSET_EPSILON) {
                    errors.add("Gap or overlap detected between block ${index - 1} and block $index.")
                }
            }
        }
    }
}
