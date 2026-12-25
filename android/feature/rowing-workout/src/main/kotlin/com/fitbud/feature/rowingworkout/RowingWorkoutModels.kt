package com.fitbud.feature.rowingworkout

import com.fitbud.core.domain.courses.CourseDifficulty
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.ResistanceControllerState
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.SegmentTrigger
import com.fitbud.core.domain.model.SessionState
import com.fitbud.core.domain.rowing.GhostPacerConfig
import com.fitbud.core.domain.rowing.GhostPacerState
import com.fitbud.core.domain.rowing.RowingFtpEngine
import com.fitbud.core.domain.rowing.RowingPowerZone

enum class RowingCourseFilter {
    ALL,
    DISTANCE,
    TIME,
    FREE_ROW,
}

data class RowingSplit(
    val splitNumber: Int,
    val trigger: SegmentTrigger,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePowerWatts: Double?,
    val averageHeartRateBpm: Int?,
)

data class RowingCourseThreeMonthStats(
    val timesCompleted: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val averagePaceSecondsPer500m: Double? = null,
    val averageHeartRateBpm: Int? = null,
)

data class RowingWorkoutUiState(
    val allCourses: List<MachineCourse> = emptyList(),
    val filteredCourses: List<MachineCourse> = emptyList(),
    val selectedFilter: RowingCourseFilter = RowingCourseFilter.ALL,
    val selectedDifficulty: CourseDifficulty? = null,
    val activeCourse: MachineCourse? = null,
    val sessionState: SessionState = SessionState.Preparing,
    val activeDurationMillis: Long = 0L,
    val distanceMeters: Double = 0.0,
    val speedMps: Double = 0.0,
    val paceSecondsPer500m: Double? = null,
    val powerWatts: Double = 0.0,
    val cadenceSpm: Double = 0.0,
    val energyKcal: Double = 0.0,
    val heartRateBpm: Int? = null,
    val minHeartRateBpm: Int? = null,
    val averageHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val heartRateZone: HeartRateZone? = null,
    val heartRateSourceCategory: DeviceCategory? = null,
    val resistanceState: ResistanceControllerState? = null,
    val manualResistanceLevel: Int = 1,
    val consoleManualOverrideWarning: Boolean = false,
    val machineReconnecting: Boolean = false,
    val wearableReconnecting: Boolean = false,
    val splits: List<RowingSplit> = emptyList(),
    val scenerySpeedFactor: Double = 0.0,
    val ghostPacerConfig: GhostPacerConfig = GhostPacerConfig(),
    val ghostPacerState: GhostPacerState? = null,
    val ftpWatts: Double = RowingFtpEngine.DEFAULT_FTP_WATTS,
    val powerZone: RowingPowerZone? = null,
)
