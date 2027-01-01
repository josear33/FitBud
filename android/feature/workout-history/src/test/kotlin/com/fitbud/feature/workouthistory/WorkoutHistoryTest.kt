package com.fitbud.feature.workouthistory

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.google.HealthBiomarkerHistory
import com.fitbud.core.data.google.TimestampedBiomarkerPoint
import com.fitbud.core.domain.model.BodyMeasurementEntry
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.StrengthSetType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WorkoutHistoryTest {
    @Test
    fun `ca01 unified history filters all machines and strength in descending order`() {
        val baseTime = 1_700_000_000_000L
        val sessions =
            listOf(
                sessionEntity("r-1", WorkoutModality.ROWING, baseTime + 1_000L),
                sessionEntity("s-1", WorkoutModality.STRENGTH, baseTime + 2_000L),
                sessionEntity("r-2", WorkoutModality.ROWING, baseTime + 3_000L),
                sessionEntity("s-2", WorkoutModality.STRENGTH, baseTime + 4_000L),
                sessionEntity("s-3", WorkoutModality.STRENGTH, baseTime + 5_000L),
            )
        val coordinator = WorkoutHistoryCoordinator()

        coordinator.loadSessions(sessions, nowUtcMillis = baseTime + 6_000L)
        assertEquals(5, coordinator.uiState.value.visibleSessions.size)
        assertEquals("s-3", coordinator.uiState.value.visibleSessions.first().sessionId)

        coordinator.selectFilter(HistoryModalityFilter.MACHINES)
        assertEquals(2, coordinator.uiState.value.visibleSessions.size)
        assertEquals(listOf("r-2", "r-1"), coordinator.uiState.value.visibleSessions.map { it.sessionId })

        coordinator.selectFilter(HistoryModalityFilter.STRENGTH)
        assertEquals(3, coordinator.uiState.value.visibleSessions.size)
        assertEquals(listOf("s-3", "s-2", "s-1"), coordinator.uiState.value.visibleSessions.map { it.sessionId })
    }

    @Test
    fun `ca02 session telemetry downsamples 3600 samples and computes heart rate zones`() {
        val coordinator = WorkoutHistoryCoordinator()
        val samples =
            (0 until 3600).flatMap { idx ->
                val ts =
                    SampleTimestamp(
                        monotonicNanos = idx * 1_000_000_000L,
                        wallClockUtcEpochMillis = 1_700_000_000_000L + idx * 1000L,
                    )
                listOf(
                    MetricSample(
                        sampleId = SampleId("p-$idx"),
                        sessionId = SessionId("row-1"),
                        sourceDeviceId = DeviceId("proform"),
                        sourceCategory = DeviceCategory.FITNESS_MACHINE_ROWER,
                        metricType = MetricType.POWER,
                        numericValue = 180.0 + (idx % 30),
                        timestamp = ts,
                    ),
                    MetricSample(
                        sampleId = SampleId("hr-$idx"),
                        sessionId = SessionId("row-1"),
                        sourceDeviceId = DeviceId("watch"),
                        sourceCategory = DeviceCategory.WEARABLE_SMARTWATCH,
                        metricType = MetricType.HEART_RATE,
                        numericValue = if (idx < 1800) 135.0 else 168.0,
                        timestamp = ts,
                    ),
                )
            }

        val telemetry = coordinator.buildSessionTelemetry(samples, maxHeartRateBpm = 190)

        assertTrue(telemetry.powerSeries.size <= 300)
        assertTrue(telemetry.heartRateSeries.size <= 300)
        assertTrue(telemetry.zoneDurationsMillis.values.sum() > 0L)
    }

    @Test
    fun `ca03 soft deleting latest pr session removes it and reverts progression best`() {
        val baseTime = 1_700_000_000_000L
        val sessions =
            listOf(
                sessionEntity("s-1", WorkoutModality.STRENGTH, baseTime + 10_000L, volumeKg = 500.0),
                sessionEntity("s-2", WorkoutModality.STRENGTH, baseTime + 20_000L, volumeKg = 600.0),
                sessionEntity("s-3", WorkoutModality.STRENGTH, baseTime + 30_000L, volumeKg = 800.0),
            )
        val sets =
            listOf(
                completedBenchSet("set-1", "s-1", 80.0, 5, baseTime + 11_000L),
                completedBenchSet("set-2", "s-2", 90.0, 5, baseTime + 21_000L),
                completedBenchSet("set-3", "s-3", 105.0, 5, baseTime + 31_000L),
            )

        val coordinator = WorkoutHistoryCoordinator()
        coordinator.loadSessions(sessions, nowUtcMillis = baseTime + 40_000L)
        coordinator.softDeleteSession("s-3", deletedAtUtcMillis = baseTime + 35_000L, nowUtcMillis = baseTime + 40_000L)

        val activeIds = coordinator.uiState.value.visibleSessions.map { it.sessionId }.toSet()
        assertEquals(setOf("s-1", "s-2"), activeIds)

        val progression =
            coordinator.computeExerciseProgression(
                exerciseId = "ex_barbell_bench_press",
                activeSessionIds = activeIds,
                sets = sets,
            )
        assertEquals(2, progression.size)
        assertEquals(90.0, progression.maxOf { it.maxWeightKg ?: 0.0 })
    }

    @Test
    fun `ca04 time window filtering narrows visible sessions and charts`() {
        val now = 1_750_000_000_000L
        val dayMs = 86_400_000L
        val sessions =
            listOf(
                sessionEntity("recent", WorkoutModality.STRENGTH, now - 2 * dayMs, volumeKg = 1000.0),
                sessionEntity("month", WorkoutModality.ROWING, now - 20 * dayMs, volumeKg = 0.0),
                sessionEntity("old", WorkoutModality.STRENGTH, now - 200 * dayMs, volumeKg = 2000.0),
            )
        val coordinator = WorkoutHistoryCoordinator()

        coordinator.loadSessions(sessions, nowUtcMillis = now)
        coordinator.selectTimeWindow(HistoryTimeWindow.WEEK_1, nowUtcMillis = now)
        assertEquals(listOf("recent"), coordinator.uiState.value.visibleSessions.map { it.sessionId })

        coordinator.selectTimeWindow(HistoryTimeWindow.MONTH_1, nowUtcMillis = now)
        assertEquals(listOf("recent", "month"), coordinator.uiState.value.visibleSessions.map { it.sessionId })

        coordinator.selectTimeWindow(HistoryTimeWindow.ALL, nowUtcMillis = now)
        assertEquals(3, coordinator.uiState.value.visibleSessions.size)
    }

    @Test
    fun `ca05 period analytics aggregates sets reps kcal and chart buckets`() {
        val now = 1_750_000_000_000L
        val dayMs = 86_400_000L
        val sessions =
            listOf(
                WorkoutSessionEntity(
                    sessionId = "s1",
                    modality = WorkoutModality.STRENGTH.name,
                    title = "Pecho",
                    startedAtUtcMillis = now - 3 * dayMs,
                    activeDurationMillis = 1_800_000L,
                    totalVolumeKg = 1500.0,
                    totalSets = 12,
                    totalReps = 120,
                    totalEnergyKcal = 240.0,
                    updatedAtUtcMillis = now - 3 * dayMs,
                ),
                WorkoutSessionEntity(
                    sessionId = "s2",
                    modality = WorkoutModality.ROWING.name,
                    title = "Fjord",
                    courseTitle = "Fiordo 2000m",
                    startedAtUtcMillis = now - 1 * dayMs,
                    activeDurationMillis = 600_000L,
                    totalDistanceMeters = 2000.0,
                    totalEnergyKcal = 110.0,
                    updatedAtUtcMillis = now - 1 * dayMs,
                ),
            )
        val coordinator = WorkoutHistoryCoordinator()
        coordinator.loadSessions(sessions, nowUtcMillis = now)

        val summary = coordinator.uiState.value.periodAnalytics
        assertEquals(2, summary.sessionCount)
        assertEquals(1500.0, summary.totalVolumeKg)
        assertEquals(12, summary.totalSets)
        assertEquals(120, summary.totalReps)
        assertEquals(2000.0, summary.totalMachineDistanceMeters)
        assertEquals(350.0, summary.totalEnergyKcal)
        assertEquals(5, summary.volumeBuckets.size)
        assertEquals(5, summary.durationBuckets.size)
    }

    private fun sessionEntity(
        id: String,
        modality: WorkoutModality,
        startedAtMillis: Long,
        volumeKg: Double = 0.0,
    ): WorkoutSessionEntity =
        WorkoutSessionEntity(
            sessionId = id,
            modality = modality.name,
            title = "Session $id",
            startedAtUtcMillis = startedAtMillis,
            totalVolumeKg = volumeKg,
            updatedAtUtcMillis = startedAtMillis,
        )

    private fun completedBenchSet(
        setId: String,
        sessionId: String,
        weightKg: Double,
        reps: Int,
        completedAtMillis: Long,
    ): StrengthSetLogEntity =
        StrengthSetLogEntity(
            setId = setId,
            sessionId = sessionId,
            exerciseId = "ex_barbell_bench_press",
            orderIndex = 0,
            setType = StrengthSetType.NORMAL.name,
            weightKg = weightKg,
            reps = reps,
            isCompleted = true,
            completedAtUtcMillis = completedAtMillis,
            updatedAtUtcMillis = completedAtMillis,
        )

    @Test
    fun `wave3 computes period delta muscle heatmap and body measurement trends`() {
        val now = 1_750_000_000_000L
        val dayMs = 86_400_000L
        val sessions =
            listOf(
                sessionEntity("prev", WorkoutModality.STRENGTH, now - 40 * dayMs, volumeKg = 1000.0),
                sessionEntity("curr-1", WorkoutModality.STRENGTH, now - 10 * dayMs, volumeKg = 750.0),
                sessionEntity("curr-2", WorkoutModality.STRENGTH, now - 2 * dayMs, volumeKg = 750.0),
            )
        val bench =
            ExerciseDefinition(
                exerciseId = "ex_barbell_bench_press",
                name = "Bench Press",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscles = setOf(MuscleGroup.TRICEPS),
                equipment = EquipmentType.BARBELL,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val sets =
            listOf(
                completedBenchSet("w1", "curr-2", 80.0, 10, now - 2 * dayMs),
                completedBenchSet("w2", "curr-2", 80.0, 10, now - 2 * dayMs),
            )
        val measurements =
            listOf(
                BodyMeasurementEntry(
                    "m1",
                    now - 20 * dayMs,
                    weightKg = 80.0,
                    measurements = BodyMeasurements(waistCm = 86.0),
                ),
                BodyMeasurementEntry(
                    "m2",
                    now - 2 * dayMs,
                    weightKg = 78.5,
                    measurements = BodyMeasurements(waistCm = 84.5),
                ),
            )

        val coordinator = WorkoutHistoryCoordinator()
        coordinator.loadSessions(sessions, nowUtcMillis = now)
        coordinator.updateMuscleHeatmapInputs(sets, listOf(bench), nowUtcMillis = now)
        coordinator.updateBodyMeasurements(measurements, nowUtcMillis = now)
        coordinator.selectTimeWindow(HistoryTimeWindow.MONTH_1, nowUtcMillis = now)

        val state = coordinator.uiState.value
        assertEquals(50, state.periodAnalytics.comparisonDelta.volumeDeltaPercent)
        assertEquals(100, state.periodAnalytics.comparisonDelta.sessionCountDeltaPercent)
        assertEquals(2.0, state.muscleHeatmap.weightedSetsByMuscle[MuscleGroup.CHEST])
        assertEquals(1.0, state.muscleHeatmap.weightedSetsByMuscle[MuscleGroup.TRICEPS])
        assertEquals(78.5, state.bodyTrendSeries.latestValue)
        assertEquals(-1.5, state.bodyTrendSeries.deltaFromStart)

        coordinator.selectBodyMetricTrend(BodyMetricTrendKind.WAIST, nowUtcMillis = now)
        assertEquals(84.5, coordinator.uiState.value.bodyTrendSeries.latestValue)
    }

    @Test
    fun `muscle heatmap updates dynamically across time windows`() {
        val now = 1_750_000_000_000L
        val coordinator = buildMultiWindowHeatmapCoordinator(now)

        coordinator.selectTimeWindow(HistoryTimeWindow.WEEK_1, nowUtcMillis = now)
        val week = coordinator.uiState.value.muscleHeatmap
        assertEquals(1.0, week.weightedSetsByMuscle[MuscleGroup.CHEST])
        assertEquals(0.1f, week.normalizedIntensityByMuscle[MuscleGroup.CHEST] ?: 0f, 0.001f)
        assertEquals(0.0, week.pullSets)

        coordinator.selectTimeWindow(HistoryTimeWindow.MONTH_1, nowUtcMillis = now)
        assertEquals(2.0, coordinator.uiState.value.muscleHeatmap.weightedSetsByMuscle[MuscleGroup.CHEST])

        coordinator.selectTimeWindow(HistoryTimeWindow.MONTH_3, nowUtcMillis = now)
        assertEquals(3.0, coordinator.uiState.value.muscleHeatmap.weightedSetsByMuscle[MuscleGroup.CHEST])

        coordinator.selectTimeWindow(HistoryTimeWindow.YEAR_1, nowUtcMillis = now)
        assertEquals(4.0, coordinator.uiState.value.muscleHeatmap.weightedSetsByMuscle[MuscleGroup.CHEST])
        assertEquals(0.0, coordinator.uiState.value.muscleHeatmap.pullSets)

        coordinator.selectTimeWindow(HistoryTimeWindow.ALL, nowUtcMillis = now)
        val all = coordinator.uiState.value.muscleHeatmap
        assertEquals(4.0, all.weightedSetsByMuscle[MuscleGroup.CHEST])
        assertEquals(1.0, all.weightedSetsByMuscle[MuscleGroup.LATS])
        assertTrue(all.pullSets > 0.0)
    }

    private fun buildMultiWindowHeatmapCoordinator(now: Long): WorkoutHistoryCoordinator {
        val dayMs = 86_400_000L
        val bench =
            ExerciseDefinition(
                exerciseId = "ex_barbell_bench_press",
                name = "Bench Press",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscles = setOf(MuscleGroup.TRICEPS),
                equipment = EquipmentType.BARBELL,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val latPull =
            ExerciseDefinition(
                exerciseId = "ex_lat_pull",
                name = "Lat Pulldown",
                primaryMuscle = MuscleGroup.LATS,
                secondaryMuscles = setOf(MuscleGroup.BICEPS),
                equipment = EquipmentType.CABLE,
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                isCustom = false,
            )
        val sessions =
            listOf(
                sessionEntity("s-week", WorkoutModality.STRENGTH, now - 2 * dayMs, volumeKg = 500.0),
                sessionEntity("s-month", WorkoutModality.STRENGTH, now - 15 * dayMs, volumeKg = 500.0),
                sessionEntity("s-quarter", WorkoutModality.STRENGTH, now - 60 * dayMs, volumeKg = 500.0),
                sessionEntity("s-year", WorkoutModality.STRENGTH, now - 200 * dayMs, volumeKg = 500.0),
                sessionEntity("s-old", WorkoutModality.STRENGTH, now - 500 * dayMs, volumeKg = 500.0),
            )
        val sets =
            listOf(
                completedBenchSet("b1", "s-week", 80.0, 10, now - 2 * dayMs),
                completedBenchSet("b2", "s-month", 80.0, 10, now - 15 * dayMs),
                completedBenchSet("b3", "s-quarter", 80.0, 10, now - 60 * dayMs),
                completedBenchSet("b4", "s-year", 80.0, 10, now - 200 * dayMs),
                StrengthSetLogEntity(
                    setId = "l-old",
                    sessionId = "s-old",
                    exerciseId = latPull.exerciseId,
                    orderIndex = 0,
                    setType = StrengthSetType.NORMAL.name,
                    weightKg = 60.0,
                    reps = 10,
                    isCompleted = true,
                    completedAtUtcMillis = now - 500 * dayMs,
                    updatedAtUtcMillis = now - 500 * dayMs,
                ),
            )
        return WorkoutHistoryCoordinator().apply {
            loadSessions(sessions, nowUtcMillis = now)
            updateMuscleHeatmapInputs(sets, listOf(bench, latPull), nowUtcMillis = now)
        }
    }

    @Test
    fun `coach summary and biomarker summaries react to time window filtering`() {
        val now = 1_750_000_000_000L
        val dayMs = 86_400_000L
        val sessions =
            listOf(
                sessionEntity("r-week", WorkoutModality.ROWING, now - 2 * dayMs, volumeKg = 0.0),
                sessionEntity("s-week", WorkoutModality.STRENGTH, now - 3 * dayMs, volumeKg = 900.0),
                sessionEntity("s-old", WorkoutModality.STRENGTH, now - 180 * dayMs, volumeKg = 1200.0),
            )
        val biomarkers =
            HealthBiomarkerHistory(
                restingHeartRate =
                    listOf(
                        TimestampedBiomarkerPoint(now - 2 * dayMs, 56.0),
                        TimestampedBiomarkerPoint(now - 5 * dayMs, 60.0),
                        TimestampedBiomarkerPoint(now - 120 * dayMs, 64.0),
                    ),
                hrvRmssdMillis =
                    listOf(
                        TimestampedBiomarkerPoint(now - 2 * dayMs, 72.0),
                        TimestampedBiomarkerPoint(now - 120 * dayMs, 48.0),
                    ),
                spo2Percent = listOf(TimestampedBiomarkerPoint(now - 2 * dayMs, 98.0)),
                sleepMinutes = listOf(TimestampedBiomarkerPoint(now - 2 * dayMs, 480.0)),
                vo2Max = listOf(TimestampedBiomarkerPoint(now - 2 * dayMs, 49.0)),
                activeCaloriesKcal = listOf(TimestampedBiomarkerPoint(now - 2 * dayMs, 520.0)),
            )

        val coordinator = WorkoutHistoryCoordinator()
        coordinator.loadSessions(sessions, nowUtcMillis = now)
        coordinator.updateHealthBiomarkers(biomarkers, nowUtcMillis = now)

        coordinator.selectTimeWindow(HistoryTimeWindow.WEEK_1, nowUtcMillis = now)
        val weekState = coordinator.uiState.value
        assertEquals(1, weekState.coachSummary.modalitySplit.rowingCount)
        assertEquals(1, weekState.coachSummary.modalitySplit.strengthCount)
        assertEquals(6, weekState.coachSummary.radarAxes.size)
        assertEquals(7, weekState.coachSummary.weekdayBuckets.size)
        assertEquals(5, weekState.coachSummary.rpeHistogramBuckets.size)
        assertEquals(56.0, weekState.biomarkerSummary.restingHeartRate.latest)
        assertEquals(58.0, weekState.biomarkerSummary.restingHeartRate.average)
        assertEquals(8.0, weekState.biomarkerSummary.sleepHours.latest)
        assertTrue(weekState.biomarkerSummary.hasAnyData)

        coordinator.selectTimeWindow(HistoryTimeWindow.ALL, nowUtcMillis = now)
        val allState = coordinator.uiState.value
        assertEquals(2, allState.coachSummary.modalitySplit.strengthCount)
        assertEquals(60.0, allState.biomarkerSummary.restingHeartRate.average)
    }
}
