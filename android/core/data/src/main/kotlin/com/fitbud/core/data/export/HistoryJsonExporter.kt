package com.fitbud.core.data.export

import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSegmentEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.UserPhysiologyProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportedBodyMeasurementsDto(
    val waistCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val leftBicepCm: Double? = null,
    val rightBicepCm: Double? = null,
    val chestCm: Double? = null,
    val forearmCm: Double? = null,
    val shoulderCm: Double? = null,
    val neckCm: Double? = null,
    val thighCm: Double? = null,
    val calfCm: Double? = null,
)

@Serializable
data class ExportedProfileDto(
    val displayName: String = "",
    val birthYear: Int? = null,
    val sex: String = "UNSPECIFIED",
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val unitSystem: String = "METRIC",
    val measurements: ExportedBodyMeasurementsDto = ExportedBodyMeasurementsDto(),
)

@Serializable
data class ExportedSegmentDto(
    val segmentId: String,
    val index: Int,
    val trigger: String,
    val activeDurationMillis: Long,
    val distanceMeters: Double,
    val energyKcal: Double,
    val averagePowerWatts: Double? = null,
    val averageHeartRateBpm: Int? = null,
)

@Serializable
data class ExportedStrengthSetDto(
    val setId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val setType: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val rpe: Double? = null,
    val isCompleted: Boolean,
)

@Serializable
data class ExportedSessionDto(
    val sessionId: String,
    val modality: String,
    val title: String,
    val courseId: String? = null,
    val courseTitle: String? = null,
    val routineId: String? = null,
    val startedAtUtcMillis: Long,
    val endedAtUtcMillis: Long? = null,
    val activeDurationMillis: Long,
    val totalDistanceMeters: Double,
    val totalEnergyKcal: Double,
    val totalVolumeKg: Double,
    val totalSets: Int,
    val totalReps: Int,
    val minHeartRateBpm: Int? = null,
    val averageHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val notes: String? = null,
    val segments: List<ExportedSegmentDto> = emptyList(),
    val strengthSets: List<ExportedStrengthSetDto> = emptyList(),
)

@Serializable
data class FitBudHistoryExportV1(
    val schemaVersion: Int = SCHEMA_VERSION,
    val exportedAtUtcMillis: Long,
    val profile: ExportedProfileDto? = null,
    val sessions: List<ExportedSessionDto>,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/**
 * Serializes the complete workout history (sessions, metrics, splits, sets, and body profile)
 * into indented JSON so users can analyze their training logs with external tools.
 */
object HistoryJsonExporter {
    private val exportJson =
        Json {
            prettyPrint = true
            encodeDefaults = true
        }

    fun exportToJson(
        exportedAtUtcMillis: Long,
        profile: UserPhysiologyProfile?,
        sessions: List<WorkoutSessionEntity>,
        segmentsBySessionId: Map<String, List<WorkoutSegmentEntity>>,
        setsBySessionId: Map<String, List<StrengthSetLogEntity>>,
    ): String {
        val activeSessions =
            sessions
                .filter { it.deletedAtUtcMillis == null }
                .sortedByDescending { it.startedAtUtcMillis }

        val exportedSessions =
            activeSessions.map { session ->
                toExportedSessionDto(
                    session = session,
                    segments = segmentsBySessionId[session.sessionId].orEmpty(),
                    sets = setsBySessionId[session.sessionId].orEmpty(),
                )
            }

        val payload =
            FitBudHistoryExportV1(
                exportedAtUtcMillis = exportedAtUtcMillis,
                profile = profile?.toExportDto(),
                sessions = exportedSessions,
            )
        return exportJson.encodeToString(payload)
    }

    private fun UserPhysiologyProfile.toExportDto(): ExportedProfileDto =
        ExportedProfileDto(
            displayName = displayName,
            birthYear = birthYear,
            sex = sex.name,
            weightKg = weightKg,
            heightCm = heightCm,
            unitSystem = unitSystem.name,
            measurements =
                ExportedBodyMeasurementsDto(
                    waistCm = bodyMeasurements.waistCm,
                    bodyFatPercent = bodyMeasurements.bodyFatPercent,
                    leftBicepCm = bodyMeasurements.leftBicepCm,
                    rightBicepCm = bodyMeasurements.rightBicepCm,
                    chestCm = bodyMeasurements.chestCm,
                    forearmCm = bodyMeasurements.forearmCm,
                    shoulderCm = bodyMeasurements.shoulderCm,
                    neckCm = bodyMeasurements.neckCm,
                    thighCm = bodyMeasurements.thighCm,
                    calfCm = bodyMeasurements.calfCm,
                ),
        )

    private fun toExportedSessionDto(
        session: WorkoutSessionEntity,
        segments: List<WorkoutSegmentEntity>,
        sets: List<StrengthSetLogEntity>,
    ): ExportedSessionDto =
        ExportedSessionDto(
            sessionId = session.sessionId,
            modality = session.modality,
            title = session.title,
            courseId = session.courseId,
            courseTitle = session.courseTitle,
            routineId = session.routineId,
            startedAtUtcMillis = session.startedAtUtcMillis,
            endedAtUtcMillis = session.endedAtUtcMillis,
            activeDurationMillis = session.activeDurationMillis,
            totalDistanceMeters = session.totalDistanceMeters,
            totalEnergyKcal = session.totalEnergyKcal,
            totalVolumeKg = session.totalVolumeKg,
            totalSets = session.totalSets,
            totalReps = session.totalReps,
            minHeartRateBpm = session.minHeartRateBpm,
            averageHeartRateBpm = session.averageHeartRateBpm,
            maxHeartRateBpm = session.maxHeartRateBpm,
            notes = session.notes,
            segments =
                segments.map { seg ->
                    ExportedSegmentDto(
                        segmentId = seg.segmentId,
                        index = seg.segmentIndex,
                        trigger = seg.trigger,
                        activeDurationMillis = seg.activeDurationMillis,
                        distanceMeters = seg.distanceMeters,
                        energyKcal = seg.energyKcal,
                        averagePowerWatts = seg.averagePowerWatts,
                        averageHeartRateBpm = seg.averageHeartRateBpm,
                    )
                },
            strengthSets =
                sets.map { set ->
                    ExportedStrengthSetDto(
                        setId = set.setId,
                        exerciseId = set.exerciseId,
                        orderIndex = set.orderIndex,
                        setType = set.setType,
                        weightKg = set.weightKg,
                        reps = set.reps,
                        durationSeconds = set.durationSeconds,
                        rpe = set.rpe,
                        isCompleted = set.isCompleted,
                    )
                },
        )
}
