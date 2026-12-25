package com.fitbud.feature.rowingworkout

import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.data.seed.OfflineCourseCatalog
import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.CourseProgressionType
import com.fitbud.core.domain.courses.CourseResistanceController
import com.fitbud.core.domain.courses.ErgZoneLockConfig
import com.fitbud.core.domain.courses.ErgZoneLockController
import com.fitbud.core.domain.courses.ErgZoneLockDecision
import com.fitbud.core.domain.courses.ErgZoneLockInput
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.TimedHrSample
import com.fitbud.core.domain.fusion.SensorFusionEngine
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.HeartRateZoneCalculator
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.PauseReason
import com.fitbud.core.domain.model.SegmentTrigger
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.rowing.GhostPacerConfig
import com.fitbud.core.domain.rowing.GhostPacerEngine
import com.fitbud.core.domain.rowing.RowingFtpEngine
import com.fitbud.feature.rowingworkout.engine3d.WorkoutSkyPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

/**
 * Coordinates guided and free rowing sessions: sensor fusion,
 * dynamic resistance blocks with SmartAdjust, 500 m auto-splits, and 2D scenery speed.
 */
@Suppress("TooManyFunctions")
class RowingSessionCoordinator(
    courses: List<MachineCourse> = OfflineCourseCatalog.defaultRowingCourses(),
    private val minResistanceLevel: Int = DEFAULT_MIN_LEVEL,
    private val maxResistanceLevel: Int = DEFAULT_MAX_LEVEL,
    private val maxHeartRateBpm: Int = DEFAULT_MAX_HR_BPM,
) {
    private var fusionEngine = SensorFusionEngine()
    private var resistanceController = CourseResistanceController(minResistanceLevel, maxResistanceLevel)
    private var nextAutoSplitThresholdMeters = SPLIT_INTERVAL_METERS
    private var lastSplitDistanceMeters = 0.0
    private var lastSplitDurationMillis = 0L
    private var hrSampleSum = 0L
    private var hrSampleCount = 0
    private var zoneLockConfig: ErgZoneLockConfig? = null
    private val recentHrSamples = ArrayDeque<TimedHrSample>()
    private var lastHrSampleSec: Long? = null
    private var lastZoneLockChangeSec: Long = -ErgZoneLockConfig.DEFAULT_COOLDOWN_SECONDS.toLong()

    private val mutableZoneLockState = MutableStateFlow<ErgZoneLockDecision?>(null)
    val zoneLockState: StateFlow<ErgZoneLockDecision?> = mutableZoneLockState.asStateFlow()

    private val mutableSkyPhase = MutableStateFlow(WorkoutSkyPhase.WARMUP)
    val skyPhase: StateFlow<WorkoutSkyPhase> = mutableSkyPhase.asStateFlow()

    private val mutableState =
        MutableStateFlow(
            RowingWorkoutUiState(
                allCourses = courses,
                filteredCourses = courses,
                manualResistanceLevel = minResistanceLevel,
            ),
        )
    val uiState: StateFlow<RowingWorkoutUiState> = mutableState.asStateFlow()

    fun selectFilter(
        filter: RowingCourseFilter,
        difficulty: CourseDifficulty? = null,
    ) {
        mutableState.update { current ->
            current.copy(
                selectedFilter = filter,
                selectedDifficulty = difficulty,
                filteredCourses = filterCourseList(current.allCourses, filter, difficulty),
            )
        }
    }

    fun addGeneratedCourse(course: MachineCourse) {
        mutableState.update { current ->
            val updated = listOf(course) + current.allCourses.filterNot { it.courseId == course.courseId }
            current.copy(
                allCourses = updated,
                filteredCourses = filterCourseList(updated, current.selectedFilter, current.selectedDifficulty),
            )
        }
    }

    fun restoreCustomCourses(customCourses: List<MachineCourse>) {
        if (customCourses.isEmpty()) return
        mutableState.update { current ->
            val customIds = customCourses.map { it.courseId }.toSet()
            val merged = customCourses + current.allCourses.filterNot { it.courseId in customIds }
            current.copy(
                allCourses = merged,
                filteredCourses = filterCourseList(merged, current.selectedFilter, current.selectedDifficulty),
            )
        }
    }

    fun startSession(course: MachineCourse?) {
        fusionEngine = SensorFusionEngine()
        resistanceController = CourseResistanceController(minResistanceLevel, maxResistanceLevel)
        nextAutoSplitThresholdMeters = SPLIT_INTERVAL_METERS
        lastSplitDistanceMeters = 0.0
        lastSplitDurationMillis = 0L
        hrSampleSum = 0L
        hrSampleCount = 0

        val initialResistance = course?.let { resistanceController.evaluate(it, 0.0, null) }
        mutableState.update { current ->
            current.copy(
                activeCourse = course,
                sessionState = SessionState.Active,
                activeDurationMillis = 0L,
                distanceMeters = 0.0,
                speedMps = 0.0,
                paceSecondsPer500m = null,
                powerWatts = 0.0,
                cadenceSpm = 0.0,
                energyKcal = 0.0,
                heartRateBpm = null,
                minHeartRateBpm = null,
                averageHeartRateBpm = null,
                maxHeartRateBpm = null,
                heartRateZone = null,
                heartRateSourceCategory = null,
                resistanceState = initialResistance,
                manualResistanceLevel = initialResistance?.effectiveLevel ?: minResistanceLevel,
                consoleManualOverrideWarning = false,
                splits = emptyList(),
                scenerySpeedFactor = 0.0,
            )
        }
    }

    fun cancelSession() {
        mutableState.update { current ->
            current.copy(
                activeCourse = null,
                sessionState = SessionState.Discarded,
                scenerySpeedFactor = 0.0,
            )
        }
    }

    fun computeCourseThreeMonthStats(
        courseId: String,
        sessions: List<WorkoutSessionEntity>,
        nowUtcMillis: Long,
    ): RowingCourseThreeMonthStats {
        val cutoffMillis = nowUtcMillis - THREE_MONTHS_MILLIS
        val matching =
            sessions.filter {
                it.deletedAtUtcMillis == null &&
                    it.courseId == courseId &&
                    it.startedAtUtcMillis >= cutoffMillis
            }
        val totalDistance = matching.sumOf { it.totalDistanceMeters }
        val totalDurationSec = matching.sumOf { it.activeDurationMillis } / MILLIS_PER_SECOND
        val avgPace =
            if (totalDistance > MIN_DISTANCE_FOR_PACE) {
                totalDurationSec / (totalDistance / SPLIT_INTERVAL_METERS)
            } else {
                null
            }
        val hrs = matching.mapNotNull { it.averageHeartRateBpm }
        return RowingCourseThreeMonthStats(
            timesCompleted = matching.size,
            totalDistanceMeters = totalDistance,
            averagePaceSecondsPer500m = avgPace,
            averageHeartRateBpm = if (hrs.isNotEmpty()) hrs.average().roundToInt() else null,
        )
    }

    fun onTelemetrySample(
        sample: MetricSample,
        nowMonotonicNanos: Long,
        activeDurationMillis: Long,
    ) {
        val currentState = mutableState.value
        fusionEngine.ingestSample(sample, currentState.sessionState, nowMonotonicNanos)
        refreshSnapshot(nowMonotonicNanos, activeDurationMillis)
    }

    fun updateDeviceConnection(
        deviceId: DeviceId,
        isMachine: Boolean,
        connectionState: DeviceConnectionState,
    ) {
        fusionEngine.updateConnectionState(deviceId, connectionState)
        val reconnecting = connectionState is DeviceConnectionState.Reconnecting
        mutableState.update { current ->
            current.copy(
                machineReconnecting = if (isMachine) reconnecting else current.machineReconnecting,
                wearableReconnecting = if (!isMachine) reconnecting else current.wearableReconnecting,
            )
        }
    }

    fun adjustResistance(deltaSteps: Int): Int {
        val current = mutableState.value
        val activeCourse = current.activeCourse
        return if (activeCourse != null) {
            resistanceController.adjustOffset(deltaSteps)
            val progress = progressForCourse(activeCourse, current.distanceMeters, current.activeDurationMillis)
            val updated = resistanceController.evaluate(activeCourse, progress, current.speedMps)
            mutableState.update {
                it.copy(
                    resistanceState = updated,
                    manualResistanceLevel = updated.effectiveLevel,
                )
            }
            updated.effectiveLevel
        } else {
            val nextLevel =
                (current.manualResistanceLevel + deltaSteps)
                    .coerceIn(minResistanceLevel, maxResistanceLevel)
            mutableState.update { it.copy(manualResistanceLevel = nextLevel) }
            nextLevel
        }
    }

    fun resetSmartAdjust() {
        resistanceController.resetOffset()
        val current = mutableState.value
        val activeCourse = current.activeCourse ?: return
        val progress = progressForCourse(activeCourse, current.distanceMeters, current.activeDurationMillis)
        val updated = resistanceController.evaluate(activeCourse, progress, current.speedMps)
        mutableState.update {
            it.copy(
                resistanceState = updated,
                manualResistanceLevel = updated.effectiveLevel,
            )
        }
    }

    fun recordManualSplit() {
        mutableState.update { current ->
            val split =
                SplitCalculationResult(
                    split =
                        RowingSplit(
                            splitNumber = current.splits.size + 1,
                            trigger = SegmentTrigger.MANUAL,
                            distanceMeters = current.distanceMeters,
                            durationMillis = current.activeDurationMillis,
                            averagePowerWatts = if (current.powerWatts > 0.0) current.powerWatts else null,
                            averageHeartRateBpm = current.heartRateBpm,
                        ),
                )
            val deltaDist = (current.distanceMeters - lastSplitDistanceMeters).coerceAtLeast(0.0)
            val deltaDur = (current.activeDurationMillis - lastSplitDurationMillis).coerceAtLeast(0L)
            lastSplitDistanceMeters = current.distanceMeters
            lastSplitDurationMillis = current.activeDurationMillis
            val finalSplit = split.split.copy(distanceMeters = deltaDist, durationMillis = deltaDur)
            current.copy(splits = current.splits + finalSplit)
        }
    }

    fun pauseSession(reason: PauseReason = PauseReason.MANUAL) {
        mutableState.update { current ->
            current.copy(
                sessionState = SessionState.Paused(reason),
                scenerySpeedFactor = 0.0,
            )
        }
    }

    fun resumeSession() {
        mutableState.update { it.copy(sessionState = SessionState.Active) }
    }

    fun setConsoleManualOverrideWarning(showWarning: Boolean) {
        mutableState.update { it.copy(consoleManualOverrideWarning = showWarning) }
    }

    fun setGhostPacerConfig(config: GhostPacerConfig) {
        mutableState.update { it.copy(ghostPacerConfig = config) }
    }

    fun setErgZoneLockConfig(config: ErgZoneLockConfig?) {
        zoneLockConfig = config
        if (config == null) {
            mutableZoneLockState.value = null
        }
    }

    fun setFtpWatts(ftpWatts: Double) {
        val safeFtp = ftpWatts.coerceAtLeast(MIN_FTP_WATTS)
        mutableState.update { current ->
            val zone =
                if (current.powerWatts > 0.0) {
                    RowingFtpEngine.zoneForWatts(current.powerWatts, safeFtp)
                } else {
                    null
                }
            current.copy(ftpWatts = safeFtp, powerZone = zone)
        }
    }

    private fun refreshSnapshot(
        nowMonotonicNanos: Long,
        activeDurationMillis: Long,
    ) {
        val current = mutableState.value
        val speed = fusionEngine.resolveMetric(MetricType.SPEED, nowMonotonicNanos)?.value ?: 0.0
        val power = fusionEngine.resolveMetric(MetricType.POWER, nowMonotonicNanos)?.value ?: 0.0
        val cadence = fusionEngine.resolveMetric(MetricType.CADENCE, nowMonotonicNanos)?.value ?: 0.0
        val distance = fusionEngine.currentCumulativeTotal(MetricType.DISTANCE)
        val energy = fusionEngine.currentCumulativeTotal(MetricType.ENERGY_KCAL)
        val hrMetric = fusionEngine.resolveMetric(MetricType.HEART_RATE, nowMonotonicNanos)
        val hrBpm = hrMetric?.value?.roundToInt()
        val hrSummary = updateHeartRateStats(current, hrBpm)
        val nowSeconds = activeDurationMillis / MILLIS_PER_SECOND.toLong()
        recordHrSample(nowSeconds, hrBpm)
        val zoneLockDecision = evaluateZoneLock(nowSeconds, current.manualResistanceLevel)
        mutableZoneLockState.value = zoneLockDecision
        val updatedSplits = appendAutoSplits(current.splits, distance, activeDurationMillis, power, hrBpm)
        val resistance = evaluateCourseResistance(current.activeCourse, distance, activeDurationMillis, speed)
        mutableSkyPhase.value =
            deriveWorkoutSkyPhase(
                intensity = resistance?.effectiveLevel?.toDouble()?.div(maxResistanceLevel.coerceAtLeast(1)),
                activeDurationMillis = activeDurationMillis,
            )
        val sceneryFactor = computeSceneryFactor(current.sessionState, speed)
        val ghostState =
            GhostPacerEngine.evaluate(
                config = current.ghostPacerConfig,
                elapsedSeconds = activeDurationMillis / 1000.0,
                athleteDistanceMeters = distance,
            )
        val zone = if (power > 0.0) RowingFtpEngine.zoneForWatts(power, current.ftpWatts) else null

        mutableState.update {
            it.copy(
                activeDurationMillis = activeDurationMillis,
                distanceMeters = distance,
                speedMps = speed,
                paceSecondsPer500m = if (speed > MIN_MOVING_SPEED_MPS) SPLIT_INTERVAL_METERS / speed else null,
                powerWatts = power,
                cadenceSpm = cadence,
                energyKcal = energy,
                heartRateBpm = hrBpm,
                minHeartRateBpm = hrSummary.minHr,
                averageHeartRateBpm = hrSummary.avgHr,
                maxHeartRateBpm = hrSummary.maxHr,
                heartRateZone = hrBpm?.let { bpm -> HeartRateZoneCalculator.zoneForHeartRate(bpm, maxHeartRateBpm) },
                heartRateSourceCategory = hrMetric?.activeSourceCategory,
                resistanceState = resistance,
                manualResistanceLevel =
                    zoneLockDecision?.nextResistance
                        ?: resistance?.effectiveLevel
                        ?: it.manualResistanceLevel,
                splits = updatedSplits,
                scenerySpeedFactor = sceneryFactor,
                ghostPacerState = ghostState,
                powerZone = zone,
            )
        }
    }

    private fun recordHrSample(
        nowSeconds: Long,
        hrBpm: Int?,
    ) {
        if (hrBpm == null || hrBpm <= 0) return
        lastHrSampleSec = nowSeconds
        recentHrSamples.addLast(TimedHrSample(nowSeconds, hrBpm))
        while (recentHrSamples.size > MAX_RECENT_HR_SAMPLES) {
            recentHrSamples.removeFirst()
        }
    }

    private fun evaluateZoneLock(
        nowSeconds: Long,
        currentResistance: Int,
    ): ErgZoneLockDecision? {
        val cfg = zoneLockConfig ?: return null
        val avgHr = ErgZoneLockController.movingAverage10s(recentHrSamples, nowSeconds)
        val ageSeconds = lastHrSampleSec?.let { (nowSeconds - it).toInt().coerceAtLeast(0) } ?: Int.MAX_VALUE
        val sinceChange = (nowSeconds - lastZoneLockChangeSec).toInt().coerceAtLeast(0)
        val decision =
            ErgZoneLockController.evaluate(
                cfg,
                ErgZoneLockInput(
                    currentResistance = currentResistance,
                    secondsSinceLastChange = sinceChange,
                    avgHrBpm10s = avgHr,
                    hrSampleAgeSeconds = ageSeconds,
                ),
            )
        if (decision.deltaSteps != 0) {
            lastZoneLockChangeSec = nowSeconds
        }
        return decision
    }

    private fun updateHeartRateStats(
        current: RowingWorkoutUiState,
        hrBpm: Int?,
    ): HrSnapshotStats {
        if (hrBpm != null && current.sessionState == SessionState.Active) {
            hrSampleSum += hrBpm
            hrSampleCount += 1
        }
        val minHr =
            hrBpm?.let { bpm -> current.minHeartRateBpm?.let { minOf(it, bpm) } ?: bpm }
                ?: current.minHeartRateBpm
        val maxHr =
            hrBpm?.let { bpm -> current.maxHeartRateBpm?.let { maxOf(it, bpm) } ?: bpm }
                ?: current.maxHeartRateBpm
        val avgHr = if (hrSampleCount > 0) (hrSampleSum.toDouble() / hrSampleCount).roundToInt() else null
        return HrSnapshotStats(minHr = minHr, avgHr = avgHr, maxHr = maxHr)
    }

    private fun appendAutoSplits(
        existing: List<RowingSplit>,
        distance: Double,
        activeDurationMillis: Long,
        power: Double,
        hrBpm: Int?,
    ): List<RowingSplit> {
        val updatedSplits = existing.toMutableList()
        while (distance >= nextAutoSplitThresholdMeters) {
            val deltaDist = (nextAutoSplitThresholdMeters - lastSplitDistanceMeters).coerceAtLeast(0.0)
            val deltaDur = (activeDurationMillis - lastSplitDurationMillis).coerceAtLeast(0L)
            lastSplitDistanceMeters = nextAutoSplitThresholdMeters
            lastSplitDurationMillis = activeDurationMillis
            updatedSplits.add(
                RowingSplit(
                    splitNumber = updatedSplits.size + 1,
                    trigger = SegmentTrigger.AUTO_DISTANCE,
                    distanceMeters = deltaDist,
                    durationMillis = deltaDur,
                    averagePowerWatts = if (power > 0.0) power else null,
                    averageHeartRateBpm = hrBpm,
                ),
            )
            nextAutoSplitThresholdMeters += SPLIT_INTERVAL_METERS
        }
        return updatedSplits
    }

    private fun evaluateCourseResistance(
        course: MachineCourse?,
        distance: Double,
        activeDurationMillis: Long,
        speed: Double,
    ) = course?.let { active ->
        resistanceController.evaluate(
            active,
            progressForCourse(active, distance, activeDurationMillis),
            speed,
        )
    }

    private fun computeSceneryFactor(
        sessionState: SessionState,
        speed: Double,
    ): Double =
        if (sessionState == SessionState.Active && speed > MIN_MOVING_SPEED_MPS) {
            (speed / REFERENCE_ROW_SPEED_MPS).coerceIn(0.0, MAX_SCENERY_FACTOR)
        } else {
            0.0
        }

    private data class HrSnapshotStats(
        val minHr: Int?,
        val avgHr: Int?,
        val maxHr: Int?,
    )

    private data class SplitCalculationResult(val split: RowingSplit)

    companion object {
        const val DEFAULT_MIN_LEVEL = 1
        const val DEFAULT_MAX_LEVEL = 24
        const val DEFAULT_MAX_HR_BPM = 190
        internal const val MILLIS_PER_SECOND = 1000.0
        private const val SPLIT_INTERVAL_METERS = 500.0
        private const val MIN_FTP_WATTS = 50.0
        private const val MIN_DISTANCE_FOR_PACE = 1.0
        private const val THREE_MONTHS_MILLIS = 90L * 86_400_000L
        private const val MIN_MOVING_SPEED_MPS = 0.1
        private const val REFERENCE_ROW_SPEED_MPS = 4.0
        private const val MAX_SCENERY_FACTOR = 2.5
        private const val MAX_RECENT_HR_SAMPLES = 30
    }
}

private fun deriveWorkoutSkyPhase(
    intensity: Double?,
    activeDurationMillis: Long,
): WorkoutSkyPhase =
    when {
        activeDurationMillis < WARMUP_MILLIS -> WorkoutSkyPhase.WARMUP
        intensity != null && intensity >= PEAK_INTENSITY_RATIO -> WorkoutSkyPhase.PEAK_INTERVAL
        intensity != null && intensity <= COOLDOWN_INTENSITY_RATIO -> WorkoutSkyPhase.COOLDOWN
        else -> WorkoutSkyPhase.MAIN_WORK
    }

private const val WARMUP_MILLIS = 120_000L
private const val PEAK_INTENSITY_RATIO = 0.78
private const val COOLDOWN_INTENSITY_RATIO = 0.30

private fun filterCourseList(
    courses: List<MachineCourse>,
    filter: RowingCourseFilter,
    difficulty: CourseDifficulty?,
): List<MachineCourse> =
    courses.filter { course ->
        val matchesType =
            when (filter) {
                RowingCourseFilter.ALL -> true
                RowingCourseFilter.DISTANCE -> course.progressionType == CourseProgressionType.DISTANCE_BASED
                RowingCourseFilter.TIME -> course.progressionType == CourseProgressionType.TIME_BASED
                RowingCourseFilter.FREE_ROW -> false
            }
        val matchesDifficulty = difficulty == null || course.difficulty == difficulty
        matchesType && matchesDifficulty
    }

private fun progressForCourse(
    course: MachineCourse,
    distanceMeters: Double,
    activeDurationMillis: Long,
): Double =
    when (course.progressionType) {
        CourseProgressionType.DISTANCE_BASED -> distanceMeters
        CourseProgressionType.TIME_BASED -> activeDurationMillis / RowingSessionCoordinator.MILLIS_PER_SECOND
    }
