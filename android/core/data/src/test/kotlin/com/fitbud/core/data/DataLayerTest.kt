package com.fitbud.core.data

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.db.toDomain
import com.fitbud.core.data.db.toEntity
import com.fitbud.core.data.export.HistoryJsonExporter
import com.fitbud.core.data.performance.MetricSampleBatchBuffer
import com.fitbud.core.data.performance.TelemetryDownsampler
import com.fitbud.core.data.seed.OfflineCourseCatalog
import com.fitbud.core.data.seed.OfflineExerciseCatalog
import com.fitbud.core.domain.model.BiologicalSex
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.HeartRateZoneConfig
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleQuality
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.PersonalRecordType
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

class DataLayerTest {
    @Test
    fun `batch buffer flushes cleanly at batch threshold and on manual flush`() =
        runTest {
            val flushedBatches = mutableListOf<List<MetricSample>>()
            val buffer =
                MetricSampleBatchBuffer(batchSize = 20) { batch ->
                    flushedBatches.add(batch)
                }

            repeat(25) { idx ->
                buffer.append(sampleAt(idx, idx.toDouble()))
            }

            assertEquals(1, flushedBatches.size)
            assertEquals(20, flushedBatches.first().size)
            assertEquals(5, buffer.pendingCount())

            val remainingFlushed = buffer.flush()
            assertEquals(5, remainingFlushed)
            assertEquals(2, flushedBatches.size)
            assertEquals(0, buffer.pendingCount())
        }

    @Test
    fun `downsampler reduces 3600 points within budget while preserving endpoints and peaks`() {
        val samples =
            (0 until 3600).map { idx ->
                val value =
                    when (idx) {
                        1234 -> 420.0
                        2345 -> 12.0
                        else -> 150.0 + (idx % 20)
                    }
                sampleAt(idx, value)
            }

        val reduced = TelemetryDownsampler.downsample(samples, maxPoints = 300)

        assertTrue(reduced.size <= 300)
        assertEquals(samples.first(), reduced.first())
        assertEquals(samples.last(), reduced.last())
        assertTrue(reduced.any { it.numericValue == 420.0 })
        assertTrue(reduced.any { it.numericValue == 12.0 })
    }

    @Test
    fun `offline course and exercise catalogs are valid and include instructions`() {
        val courses = OfflineCourseCatalog.defaultRowingCourses()
        assertEquals(4, courses.size)
        assertEquals(4, courses.map { it.courseId }.toSet().size)
        courses.forEach { course ->
            assertTrue(course.blocks.isNotEmpty())
            assertEquals(0.0, course.blocks.first().startOffset)
            assertEquals(course.totalTargetValue, course.blocks.last().endOffset)
        }

        val exercises = OfflineExerciseCatalog.defaultExercises()
        assertTrue(exercises.size >= 800) { "Expected >= 800 exercises, got ${exercises.size}" }
        assertEquals(exercises.size, exercises.map { it.exerciseId }.toSet().size)
        assertTrue(exercises.all { !it.instructions.isNullOrBlank() })
        assertTrue(exercises.map { it.trackingType }.toSet().containsAll(ExerciseTrackingType.entries))
        assertTrue(exercises.map { it.equipment }.toSet().containsAll(EquipmentType.entries))
        val expectedSortedNames = exercises.map { it.name }.sortedBy { it.lowercase(Locale.ROOT) }
        assertEquals(expectedSortedNames, exercises.map { it.name })
    }

    @Test
    fun `entity mappers round trip samples sets extended body profile and mixed workout plan`() {
        val sample = sampleAt(42, 168.0)
        assertEquals(sample, sample.toEntity(updatedAtUtcMillis = 1000L).toDomain())

        val setLog =
            StrengthSetLog(
                setId = "set-1",
                orderIndex = 0,
                setType = StrengthSetType.NORMAL,
                weightKg = 100.0,
                reps = 5,
                rpe = 8.5,
                isCompleted = true,
                completedAtUtcEpochMillis = 9999L,
                achievedPrTypes = setOf(PersonalRecordType.MAX_WEIGHT, PersonalRecordType.MAX_ESTIMATED_1RM),
            )
        assertEquals(setLog, setLog.toEntity("sess-1", "ex_barbell_bench_press", 10000L).toDomain())

        val profile =
            UserPhysiologyProfile(
                birthYear = 1990,
                weightKg = 76.5,
                customMaxHeartRateBpm = 190,
                restingHeartRateBpm = 52,
                customZones = HeartRateZoneConfig(0.50, 0.60, 0.70, 0.80, 0.90),
                displayName = "Alex",
                sex = BiologicalSex.MALE,
                heightCm = 179.0,
                unitSystem = MeasurementUnitSystem.IMPERIAL,
                bodyMeasurements =
                    BodyMeasurements(
                        waistCm = 81.0,
                        bodyFatPercent = 14.2,
                        leftBicepCm = 37.5,
                        rightBicepCm = 38.0,
                        chestCm = 104.0,
                        forearmCm = 29.0,
                        shoulderCm = 118.0,
                        neckCm = 39.5,
                        thighCm = 57.0,
                        calfCm = 38.5,
                    ),
            )
        assertEquals(profile, profile.toEntity(700L).toDomain())
    }

    @Test
    fun `body measurement entry round trips cleanly`() {
        val entry =
            BodyMeasurementEntry(
                entryId = "hevy-m-1700000000000",
                recordedAtUtcMillis = 1_700_000_000_000L,
                weightKg = 79.8,
                source = "hevy",
                measurements =
                    BodyMeasurements(
                        waistCm = 86.0,
                        bodyFatPercent = 14.5,
                        leftForearmCm = 29.0,
                        rightForearmCm = 29.5,
                        forearmCm = 29.0,
                        abdomenCm = 88.0,
                        hipsCm = 98.0,
                        leftThighCm = 57.5,
                        rightThighCm = 58.0,
                        thighCm = 57.5,
                        leftCalfCm = 38.0,
                        rightCalfCm = 38.2,
                        calfCm = 38.0,
                    ),
            )
        assertEquals(entry, entry.toEntity(700L).toDomain())
    }

    @Test
    fun `saved mixed workout plan round trips cleanly`() {
        val mixedPlan =
            SavedWorkoutPlan(
                planId = "plan-1",
                name = "Fuerza + Remo",
                activities =
                    listOf(
                        WorkoutPlanActivity.StrengthActivity(
                            activityId = "act-1",
                            orderIndex = 0,
                            exerciseId = "ex_barbell_bench_press",
                            restBetweenSetsSeconds = 90,
                            restBetweenRepsSeconds = 5,
                            sets = QuickStrengthDefaults.defaultSets("quick"),
                        ),
                        WorkoutPlanActivity.RowingCourseActivity(
                            activityId = "act-2",
                            orderIndex = 1,
                            courseId = "course_rowing_nordic_2k",
                        ),
                    ),
                createdAtUtcEpochMillis = 100L,
                updatedAtUtcEpochMillis = 200L,
            )
        assertEquals(mixedPlan, mixedPlan.toEntity(200L).toDomain())
    }

    @Test
    fun `history json exporter emits complete schema with detailed session metrics`() {
        val json =
            HistoryJsonExporter.exportToJson(
                exportedAtUtcMillis = 5000L,
                profile = UserPhysiologyProfile(displayName = "Alex", weightKg = 78.0),
                sessions =
                    listOf(
                        WorkoutSessionEntity(
                            sessionId = "s-export",
                            modality = WorkoutModality.ROWING.name,
                            title = "Nordic Fjord 2K Classic",
                            courseId = "course_rowing_nordic_2k",
                            courseTitle = "Nordic Fjord 2K Classic",
                            startedAtUtcMillis = 1000L,
                            activeDurationMillis = 480_000L,
                            totalDistanceMeters = 2000.0,
                            totalEnergyKcal = 185.0,
                            totalSets = 0,
                            totalReps = 0,
                            minHeartRateBpm = 118,
                            averageHeartRateBpm = 152,
                            maxHeartRateBpm = 176,
                            updatedAtUtcMillis = 2000L,
                        ),
                    ),
                segmentsBySessionId = emptyMap(),
                setsBySessionId =
                    mapOf(
                        "s-export" to
                            listOf(
                                StrengthSetLogEntity(
                                    setId = "set-x",
                                    sessionId = "s-export",
                                    exerciseId = "ex_barbell_bench_press",
                                    orderIndex = 0,
                                    setType = StrengthSetType.NORMAL.name,
                                    weightKg = 80.0,
                                    reps = 8,
                                    isCompleted = true,
                                    updatedAtUtcMillis = 2000L,
                                ),
                            ),
                    ),
            )

        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertTrue(json.contains("Nordic Fjord 2K Classic"))
        assertTrue(json.contains("\"minHeartRateBpm\": 118"))
        assertTrue(json.contains("\"totalEnergyKcal\": 185.0"))
        assertTrue(json.contains("ex_barbell_bench_press"))
    }

    private fun sampleAt(
        index: Int,
        value: Double,
    ): MetricSample =
        MetricSample(
            sampleId = SampleId("s-$index"),
            sessionId = SessionId("sess-1"),
            sourceDeviceId = DeviceId("dev-1"),
            sourceCategory = DeviceCategory.FITNESS_MACHINE_ROWER,
            metricType = MetricType.POWER,
            numericValue = value,
            timestamp =
                SampleTimestamp(
                    monotonicNanos = index * 1_000_000_000L,
                    wallClockUtcEpochMillis = 1_700_000_000_000L + index * 1000L,
                ),
            quality = SampleQuality.VALID,
        )
}
