package com.fitbud.core.domain.courses

import com.fitbud.core.domain.model.WorkoutModality

enum class CourseProgressionType {
    DISTANCE_BASED,
    TIME_BASED,
}

enum class CourseDifficulty {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED,
}

enum class SceneryTheme {
    ALPINE_LAKE,
    NORDIC_FJORD,
    CITY_RIVER,
    SUNSET_BAY,
}

sealed interface SceneryMediaSource {
    data class Procedural2D(
        val theme: SceneryTheme,
    ) : SceneryMediaSource

    data class LocalVideo(
        val uri: String,
        val referenceSpeedMps: Double,
    ) : SceneryMediaSource

    data class RemoteVideo(
        val url: String,
        val referenceSpeedMps: Double,
    ) : SceneryMediaSource
}

data class CourseBlock(
    val blockIndex: Int,
    val label: String,
    val startOffset: Double,
    val endOffset: Double,
    val normalizedIntensity: Double,
    val targetCadenceSpmRange: ClosedRange<Double>? = null,
    val cueText: String? = null,
) {
    init {
        require(blockIndex >= 0) { "blockIndex must be >= 0." }
        require(endOffset > startOffset) { "endOffset must be strictly greater than startOffset." }
        require(normalizedIntensity in 0.0..1.0) { "normalizedIntensity must be within [0.0, 1.0]." }
    }
}

data class MachineCourse(
    val courseId: String,
    val title: String,
    val description: String,
    val modality: WorkoutModality,
    val progressionType: CourseProgressionType,
    val totalTargetValue: Double,
    val difficulty: CourseDifficulty,
    val mediaSource: SceneryMediaSource,
    val blocks: List<CourseBlock>,
) {
    init {
        require(blocks.isNotEmpty()) { "MachineCourse must have at least one CourseBlock." }
        require(totalTargetValue > 0.0) { "totalTargetValue must be > 0." }
        require(blocks.first().startOffset == 0.0) { "First block must start at 0.0." }
        require(blocks.last().endOffset == totalTargetValue) { "Last block must end at totalTargetValue." }
        for (i in 0 until blocks.size - 1) {
            require(blocks[i].endOffset == blocks[i + 1].startOffset) {
                "Blocks must be contiguous without gaps or overlaps."
            }
        }
    }
}
