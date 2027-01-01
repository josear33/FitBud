package com.fitbud.feature.strengthworkout

import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseHistoricalBest
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PlateauEvaluation
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthRoutine

data class PreviousSetRecord(
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
)

data class ExerciseThreeMonthStats(
    val totalVolumeKg: Double = 0.0,
    val totalReps: Int = 0,
    val completedSets: Int = 0,
    val sessionCount: Int = 0,
    val bestWeightKg: Double? = null,
)

data class StrengthWorkoutUiState(
    val sessionId: SessionId? = null,
    val customSessionTitle: String? = null,
    val catalog: List<ExerciseDefinition> = emptyList(),
    val filteredCatalog: List<ExerciseDefinition> = emptyList(),
    val searchQuery: String = "",
    val selectedMuscle: MuscleGroup? = null,
    val selectedEquipment: EquipmentType? = null,
    val activeRoutine: StrengthRoutine? = null,
    val entries: List<StrengthExerciseEntry> = emptyList(),
    val restBetweenRepsByEntryId: Map<String, Int> = emptyMap(),
    val restAfterExerciseByEntryId: Map<String, Int> = emptyMap(),
    val previousByExerciseId: Map<String, List<PreviousSetRecord>> = emptyMap(),
    val historicalBestByExerciseId: Map<String, ExerciseHistoricalBest> = emptyMap(),
    val totalVolumeKg: Double = 0.0,
    val completedSetCount: Int = 0,
    val totalRepsCount: Int = 0,
    val restTimerState: RestTimerState = RestTimerState.Idle,
    val liveHeartRateBpm: Int? = null,
    val liveHeartRateZone: HeartRateZone? = null,
    val liveCaloriesKcal: Double = 0.0,
    val pendingRoutineUpdatePrompt: Boolean = false,
    val sessionFinished: Boolean = false,
    val plateauByExerciseId: Map<String, PlateauEvaluation> = emptyMap(),
)
