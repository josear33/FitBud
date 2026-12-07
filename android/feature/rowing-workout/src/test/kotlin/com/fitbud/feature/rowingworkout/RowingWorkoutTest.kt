package com.fitbud.feature.rowingworkout

import com.fitbud.core.domain.courses.CourseBlock
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SegmentTrigger
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.WorkoutModality
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RowingWorkoutTest {
    @Test
    fun `ca01 time based course triggers 5s resistance countdown and changes level at boundary`() {
        val course =
            MachineCourse(
                courseId = "time-test",
                title = "Time Intervals",
                description = "Test interval change at 120s",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.TIME_BASED,
                totalTargetValue = 240.0,
                difficulty = CourseDifficulty.INTERMEDIATE,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.NORDIC_FJORD),
                blocks =
                    listOf(
                        CourseBlock(0, "Warmup", 0.0, 120.0, 0.25),
                        CourseBlock(1, "Work", 120.0, 240.0, 0.50),
                    ),
            )
        val coordinator = RowingSessionCoordinator(courses = listOf(course))
        coordinator.startSession(course)

        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.SPEED, 3.0, 115),
            nowMonotonicNanos = 115_000_000_000L,
            activeDurationMillis = 115_000L,
        )

        val upcoming = coordinator.uiState.value.resistanceState?.upcomingChange
        assertNotNull(upcoming)
        assertEquals(13, upcoming?.nextEffectiveLevel)
        assertEquals(5.0, upcoming?.secondsRemaining)

        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.SPEED, 3.0, 120),
            nowMonotonicNanos = 120_000_000_000L,
            activeDurationMillis = 120_000L,
        )

        assertEquals(13, coordinator.uiState.value.resistanceState?.effectiveLevel)
    }

    @Test
    fun `ca02 smart adjust carries relative offset across blocks and resets cleanly`() {
        val course =
            MachineCourse(
                courseId = "smart-adjust-test",
                title = "SmartAdjust Test",
                description = "Tests offset persistence",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.TIME_BASED,
                totalTargetValue = 120.0,
                difficulty = CourseDifficulty.INTERMEDIATE,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.ALPINE_LAKE),
                blocks =
                    listOf(
                        CourseBlock(0, "Block 1", 0.0, 60.0, 12.0 / 23.0),
                        CourseBlock(1, "Block 2", 60.0, 120.0, 15.0 / 23.0),
                    ),
            )
        val coordinator = RowingSessionCoordinator(courses = listOf(course))
        coordinator.startSession(course)
        assertEquals(13, coordinator.uiState.value.resistanceState?.baseLevel)

        val adjusted = coordinator.adjustResistance(2)
        assertEquals(15, adjusted)

        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.SPEED, 3.2, 65),
            nowMonotonicNanos = 65_000_000_000L,
            activeDurationMillis = 65_000L,
        )
        assertEquals(16, coordinator.uiState.value.resistanceState?.baseLevel)
        assertEquals(18, coordinator.uiState.value.resistanceState?.effectiveLevel)

        coordinator.resetSmartAdjust()
        assertEquals(16, coordinator.uiState.value.resistanceState?.effectiveLevel)
    }

    @Test
    fun `auto 500m splits trigger and pixel watch heart rate takes priority over machine`() {
        val coordinator = RowingSessionCoordinator()
        coordinator.startSession(coordinator.uiState.value.allCourses.first())

        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.DISTANCE, 0.0, 0),
            nowMonotonicNanos = 0L,
            activeDurationMillis = 0L,
        )
        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.DISTANCE, 510.0, 100),
            nowMonotonicNanos = 100_000_000_000L,
            activeDurationMillis = 100_000L,
        )
        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.HEART_RATE, 130.0, 199),
            nowMonotonicNanos = 199_000_000_000L,
            activeDurationMillis = 199_000L,
        )
        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.WEARABLE_SMARTWATCH, MetricType.HEART_RATE, 154.0, 200),
            nowMonotonicNanos = 200_000_000_000L,
            activeDurationMillis = 200_000L,
        )
        coordinator.onTelemetrySample(
            sample = sample(DeviceCategory.FITNESS_MACHINE_ROWER, MetricType.DISTANCE, 1020.0, 200),
            nowMonotonicNanos = 200_000_000_000L,
            activeDurationMillis = 200_000L,
        )

        val state = coordinator.uiState.value
        assertEquals(154, state.heartRateBpm)
        assertEquals(DeviceCategory.WEARABLE_SMARTWATCH, state.heartRateSourceCategory)
        assertEquals(2, state.splits.size)
        assertTrue(state.splits.all { it.trigger == SegmentTrigger.AUTO_DISTANCE })
    }

    @Test
    fun `addGeneratedCourse prepends AI course to catalog and filtered list`() {
        val coordinator = RowingSessionCoordinator()
        val initialCount = coordinator.uiState.value.allCourses.size
        val aiCourse =
            MachineCourse(
                courseId = "course_ai_unit01",
                title = "HIIT IA · 2000 m",
                description = "Auto resistance AI workout",
                modality = WorkoutModality.ROWING,
                progressionType = CourseProgressionType.DISTANCE_BASED,
                totalTargetValue = 2000.0,
                difficulty = CourseDifficulty.ADVANCED,
                mediaSource = SceneryMediaSource.Procedural2D(SceneryTheme.SUNSET_BAY),
                blocks =
                    listOf(
                        CourseBlock(0, "Calentamiento", 0.0, 500.0, 0.25),
                        CourseBlock(1, "Sprint", 500.0, 1500.0, 0.85),
                        CourseBlock(2, "Enfriamiento", 1500.0, 2000.0, 0.20),
                    ),
            )

        coordinator.addGeneratedCourse(aiCourse)

        val state = coordinator.uiState.value
        assertEquals(initialCount + 1, state.allCourses.size)
        assertEquals("course_ai_unit01", state.allCourses.first().courseId)
        assertEquals("course_ai_unit01", state.filteredCourses.first().courseId)
    }

    private fun sample(
        category: DeviceCategory,
        type: MetricType,
        value: Double,
        seconds: Long,
    ): MetricSample =
        MetricSample(
            sampleId = SampleId("$type-$seconds"),
            sessionId = SessionId("row-sess-1"),
            sourceDeviceId = DeviceId("dev-$category"),
            sourceCategory = category,
            metricType = type,
            numericValue = value,
            timestamp =
                SampleTimestamp(
                    monotonicNanos = seconds * 1_000_000_000L,
                    wallClockUtcEpochMillis = 1_700_000_000_000L + seconds * 1000L,
                ),
        )
}
