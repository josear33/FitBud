@file:Suppress("TooManyFunctions")

package com.fitbud.core.data.db

import com.fitbud.core.domain.hiit.HiitIntervalEngine
import com.fitbud.core.domain.hiit.HiitIntervalPlan
import com.fitbud.core.domain.hiit.HiitProtocolType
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
import com.fitbud.core.domain.model.SegmentId
import com.fitbud.core.domain.model.SegmentMetrics
import com.fitbud.core.domain.model.SegmentTrigger
import com.fitbud.core.domain.model.SessionId
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.model.WorkoutSegment
import com.fitbud.core.domain.programs.PlannedStrengthSet
import com.fitbud.core.domain.programs.QuickStrengthDefaults
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.ExerciseTrackingType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.PersonalRecordType
import com.fitbud.core.domain.strength.StrengthSetLog
import com.fitbud.core.domain.strength.StrengthSetType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val mapperJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class ZoneConfigDto(
    val z1MinFraction: Double,
    val z2MinFraction: Double,
    val z3MinFraction: Double,
    val z4MinFraction: Double,
    val z5MinFraction: Double,
)

@Serializable
private data class BodyProfileDto(
    val displayName: String = "",
    val sex: String = BiologicalSex.UNSPECIFIED.name,
    val heightCm: Double? = null,
    val unitSystem: String = MeasurementUnitSystem.METRIC.name,
    val waistCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val leftBicepCm: Double? = null,
    val rightBicepCm: Double? = null,
    val chestCm: Double? = null,
    val forearmCm: Double? = null,
    val leftForearmCm: Double? = null,
    val rightForearmCm: Double? = null,
    val shoulderCm: Double? = null,
    val neckCm: Double? = null,
    val abdomenCm: Double? = null,
    val hipsCm: Double? = null,
    val thighCm: Double? = null,
    val leftThighCm: Double? = null,
    val rightThighCm: Double? = null,
    val calfCm: Double? = null,
    val leftCalfCm: Double? = null,
    val rightCalfCm: Double? = null,
)

@Serializable
private data class PlannedSetDto(
    val setId: String,
    val orderIndex: Int,
    val setType: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
)

@Serializable
private data class PlanActivityDto(
    val activityId: String,
    val orderIndex: Int,
    val kind: String,
    val exerciseId: String? = null,
    val courseId: String? = null,
    val restBetweenSetsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
    val restBetweenRepsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_REPS_SECONDS,
    val sets: List<PlannedSetDto> = emptyList(),
    val hiitPlan: HiitPlanDto? = null,
)

@Serializable
private data class HiitPlanDto(
    val hiitId: String,
    val name: String,
    val protocol: String,
    val warmupSeconds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
    val rounds: Int,
    val cycles: Int = 1,
    val restBetweenCyclesSeconds: Int = 0,
    val cooldownSeconds: Int = 0,
    val roundLabels: List<String> = emptyList(),
)

fun MetricSample.toEntity(updatedAtUtcMillis: Long): MetricSampleEntity =
    MetricSampleEntity(
        sampleId = sampleId.value,
        sessionId = sessionId.value,
        sourceDeviceId = sourceDeviceId.value,
        sourceCategory = sourceCategory.name,
        metricType = metricType.name,
        numericValue = numericValue,
        monotonicNanos = timestamp.monotonicNanos,
        wallClockUtcMillis = timestamp.wallClockUtcEpochMillis,
        quality = quality.name,
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
        deletedAtUtcMillis = null,
    )

fun MetricSampleEntity.toDomain(): MetricSample =
    MetricSample(
        sampleId = SampleId(sampleId),
        sessionId = SessionId(sessionId),
        sourceDeviceId = DeviceId(sourceDeviceId),
        sourceCategory = DeviceCategory.valueOf(sourceCategory),
        metricType = MetricType.valueOf(metricType),
        numericValue = numericValue,
        timestamp =
            SampleTimestamp(
                monotonicNanos = monotonicNanos,
                wallClockUtcEpochMillis = wallClockUtcMillis,
            ),
        quality = SampleQuality.valueOf(quality),
    )

fun WorkoutSegment.toEntity(updatedAtUtcMillis: Long): WorkoutSegmentEntity =
    WorkoutSegmentEntity(
        segmentId = segmentId.value,
        sessionId = sessionId.value,
        segmentIndex = index,
        trigger = trigger.name,
        startMonotonicNanos = startTimestamp.monotonicNanos,
        startWallClockUtcMillis = startTimestamp.wallClockUtcEpochMillis,
        endMonotonicNanos = endTimestamp?.monotonicNanos,
        endWallClockUtcMillis = endTimestamp?.wallClockUtcEpochMillis,
        activeDurationMillis = activeDurationMillis,
        distanceMeters = metrics.distanceMeters,
        energyKcal = metrics.energyKcal,
        strokeCount = metrics.strokeCount,
        averagePowerWatts = metrics.averagePowerWatts,
        averageSpeedMps = metrics.averageSpeedMps,
        averageCadence = metrics.averageCadence,
        averageHeartRateBpm = metrics.averageHeartRateBpm,
        maxHeartRateBpm = metrics.maxHeartRateBpm,
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
        deletedAtUtcMillis = null,
    )

fun WorkoutSegmentEntity.toDomain(): WorkoutSegment {
    val endTs =
        if (endMonotonicNanos != null && endWallClockUtcMillis != null) {
            SampleTimestamp(
                monotonicNanos = endMonotonicNanos,
                wallClockUtcEpochMillis = endWallClockUtcMillis,
            )
        } else {
            null
        }
    return WorkoutSegment(
        segmentId = SegmentId(segmentId),
        sessionId = SessionId(sessionId),
        index = segmentIndex,
        trigger = SegmentTrigger.valueOf(trigger),
        startTimestamp =
            SampleTimestamp(
                monotonicNanos = startMonotonicNanos,
                wallClockUtcEpochMillis = startWallClockUtcMillis,
            ),
        endTimestamp = endTs,
        activeDurationMillis = activeDurationMillis,
        metrics =
            SegmentMetrics(
                distanceMeters = distanceMeters,
                energyKcal = energyKcal,
                strokeCount = strokeCount,
                averagePowerWatts = averagePowerWatts,
                averageSpeedMps = averageSpeedMps,
                averageCadence = averageCadence,
                averageHeartRateBpm = averageHeartRateBpm,
                maxHeartRateBpm = maxHeartRateBpm,
            ),
    )
}

fun UserPhysiologyProfile.toEntity(updatedAtUtcMillis: Long): UserPhysiologyProfileEntity =
    UserPhysiologyProfileEntity(
        profileId = UserPhysiologyProfileEntity.DEFAULT_PROFILE_ID,
        birthYear = birthYear,
        weightKg = weightKg,
        customMaxHeartRateBpm = customMaxHeartRateBpm,
        restingHeartRateBpm = restingHeartRateBpm,
        customZonesJson =
            customZones?.let { zones ->
                mapperJson.encodeToString(
                    ZoneConfigDto(
                        z1MinFraction = zones.z1MinFraction,
                        z2MinFraction = zones.z2MinFraction,
                        z3MinFraction = zones.z3MinFraction,
                        z4MinFraction = zones.z4MinFraction,
                        z5MinFraction = zones.z5MinFraction,
                    ),
                )
            },
        bodyProfileJson =
            mapperJson.encodeToString(
                BodyProfileDto(
                    displayName = displayName,
                    sex = sex.name,
                    heightCm = heightCm,
                    unitSystem = unitSystem.name,
                    waistCm = bodyMeasurements.waistCm,
                    bodyFatPercent = bodyMeasurements.bodyFatPercent,
                    leftBicepCm = bodyMeasurements.leftBicepCm,
                    rightBicepCm = bodyMeasurements.rightBicepCm,
                    chestCm = bodyMeasurements.chestCm,
                    forearmCm = bodyMeasurements.forearmCm,
                    leftForearmCm = bodyMeasurements.leftForearmCm,
                    rightForearmCm = bodyMeasurements.rightForearmCm,
                    shoulderCm = bodyMeasurements.shoulderCm,
                    neckCm = bodyMeasurements.neckCm,
                    abdomenCm = bodyMeasurements.abdomenCm,
                    hipsCm = bodyMeasurements.hipsCm,
                    thighCm = bodyMeasurements.thighCm,
                    leftThighCm = bodyMeasurements.leftThighCm,
                    rightThighCm = bodyMeasurements.rightThighCm,
                    calfCm = bodyMeasurements.calfCm,
                    leftCalfCm = bodyMeasurements.leftCalfCm,
                    rightCalfCm = bodyMeasurements.rightCalfCm,
                ),
            ),
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
    )

fun UserPhysiologyProfileEntity.toDomain(): UserPhysiologyProfile {
    val parsedZones =
        customZonesJson?.let { raw ->
            val dto = mapperJson.decodeFromString<ZoneConfigDto>(raw)
            HeartRateZoneConfig(
                z1MinFraction = dto.z1MinFraction,
                z2MinFraction = dto.z2MinFraction,
                z3MinFraction = dto.z3MinFraction,
                z4MinFraction = dto.z4MinFraction,
                z5MinFraction = dto.z5MinFraction,
            )
        }
    val bodyDto = bodyProfileJson?.let { raw -> mapperJson.decodeFromString<BodyProfileDto>(raw) }
    return UserPhysiologyProfile(
        birthYear = birthYear,
        weightKg = weightKg,
        customMaxHeartRateBpm = customMaxHeartRateBpm,
        restingHeartRateBpm = restingHeartRateBpm,
        customZones = parsedZones,
        displayName = bodyDto?.displayName.orEmpty(),
        sex = bodyDto?.let { BiologicalSex.valueOf(it.sex) } ?: BiologicalSex.UNSPECIFIED,
        heightCm = bodyDto?.heightCm,
        unitSystem = bodyDto?.let { MeasurementUnitSystem.valueOf(it.unitSystem) } ?: MeasurementUnitSystem.METRIC,
        bodyMeasurements =
            BodyMeasurements(
                waistCm = bodyDto?.waistCm,
                bodyFatPercent = bodyDto?.bodyFatPercent,
                leftBicepCm = bodyDto?.leftBicepCm,
                rightBicepCm = bodyDto?.rightBicepCm,
                chestCm = bodyDto?.chestCm,
                forearmCm = bodyDto?.forearmCm,
                leftForearmCm = bodyDto?.leftForearmCm,
                rightForearmCm = bodyDto?.rightForearmCm,
                shoulderCm = bodyDto?.shoulderCm,
                neckCm = bodyDto?.neckCm,
                abdomenCm = bodyDto?.abdomenCm,
                hipsCm = bodyDto?.hipsCm,
                thighCm = bodyDto?.thighCm,
                leftThighCm = bodyDto?.leftThighCm,
                rightThighCm = bodyDto?.rightThighCm,
                calfCm = bodyDto?.calfCm,
                leftCalfCm = bodyDto?.leftCalfCm,
                rightCalfCm = bodyDto?.rightCalfCm,
            ),
    )
}

fun SavedWorkoutPlan.toEntity(updatedAtUtcMillis: Long): SavedWorkoutPlanEntity {
    val dtos =
        activities.map { activity ->
            when (activity) {
                is WorkoutPlanActivity.StrengthActivity ->
                    PlanActivityDto(
                        activityId = activity.activityId,
                        orderIndex = activity.orderIndex,
                        kind = "STRENGTH",
                        exerciseId = activity.exerciseId,
                        restBetweenSetsSeconds = activity.restBetweenSetsSeconds,
                        restBetweenRepsSeconds = activity.restBetweenRepsSeconds,
                        sets =
                            activity.sets.map { set ->
                                PlannedSetDto(
                                    setId = set.setId,
                                    orderIndex = set.orderIndex,
                                    setType = set.setType.name,
                                    weightKg = set.weightKg,
                                    reps = set.reps,
                                )
                            },
                    )

                is WorkoutPlanActivity.RowingCourseActivity ->
                    PlanActivityDto(
                        activityId = activity.activityId,
                        orderIndex = activity.orderIndex,
                        kind = "ROWING",
                        courseId = activity.courseId,
                    )

                is WorkoutPlanActivity.HiitIntervalActivity ->
                    PlanActivityDto(
                        activityId = activity.activityId,
                        orderIndex = activity.orderIndex,
                        kind = "HIIT",
                        hiitPlan = activity.hiitPlan.toDto(),
                    )
            }
        }
    return SavedWorkoutPlanEntity(
        planId = planId,
        name = name,
        activitiesJson = mapperJson.encodeToString(dtos),
        createdAtUtcMillis = createdAtUtcEpochMillis,
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
        deletedAtUtcMillis = null,
    )
}

fun SavedWorkoutPlanEntity.toDomain(): SavedWorkoutPlan {
    val dtos = mapperJson.decodeFromString<List<PlanActivityDto>>(activitiesJson)
    val activities =
        dtos.sortedBy { it.orderIndex }.map { dto ->
            when (dto.kind) {
                "ROWING" ->
                    WorkoutPlanActivity.RowingCourseActivity(
                        activityId = dto.activityId,
                        orderIndex = dto.orderIndex,
                        courseId = dto.courseId.orEmpty(),
                    )

                "HIIT" ->
                    WorkoutPlanActivity.HiitIntervalActivity(
                        activityId = dto.activityId,
                        orderIndex = dto.orderIndex,
                        hiitPlan = dto.hiitPlan?.toDomainOrDefault() ?: HiitIntervalEngine.presetTabata(),
                    )

                else ->
                    WorkoutPlanActivity.StrengthActivity(
                        activityId = dto.activityId,
                        orderIndex = dto.orderIndex,
                        exerciseId = dto.exerciseId.orEmpty(),
                        restBetweenSetsSeconds = dto.restBetweenSetsSeconds,
                        restBetweenRepsSeconds = dto.restBetweenRepsSeconds,
                        sets =
                            dto.sets.sortedBy { it.orderIndex }.map { setDto ->
                                PlannedStrengthSet(
                                    setId = setDto.setId,
                                    orderIndex = setDto.orderIndex,
                                    setType = StrengthSetType.valueOf(setDto.setType),
                                    weightKg = setDto.weightKg,
                                    reps = setDto.reps,
                                )
                            },
                    )
            }
        }
    return SavedWorkoutPlan(
        planId = planId,
        name = name,
        activities = activities,
        createdAtUtcEpochMillis = createdAtUtcMillis,
        updatedAtUtcEpochMillis = updatedAtUtcMillis,
    )
}

fun ExerciseDefinition.toEntity(updatedAtUtcMillis: Long): ExerciseDefinitionEntity =
    ExerciseDefinitionEntity(
        exerciseId = exerciseId,
        name = name,
        primaryMuscle = primaryMuscle.name,
        secondaryMusclesJson = mapperJson.encodeToString(secondaryMuscles.map { it.name }),
        equipment = equipment.name,
        trackingType = trackingType.name,
        isCustom = isCustom,
        instructions = instructions,
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
        deletedAtUtcMillis = null,
    )

fun ExerciseDefinitionEntity.toDomain(): ExerciseDefinition {
    val secondary =
        mapperJson.decodeFromString<List<String>>(secondaryMusclesJson)
            .map { MuscleGroup.valueOf(it) }
            .toSet()
    return ExerciseDefinition(
        exerciseId = exerciseId,
        name = name,
        primaryMuscle = MuscleGroup.valueOf(primaryMuscle),
        secondaryMuscles = secondary,
        equipment = EquipmentType.valueOf(equipment),
        trackingType = ExerciseTrackingType.valueOf(trackingType),
        isCustom = isCustom,
        instructions = instructions,
    )
}

fun StrengthSetLog.toEntity(
    sessionId: String,
    exerciseId: String,
    updatedAtUtcMillis: Long,
): StrengthSetLogEntity =
    StrengthSetLogEntity(
        setId = setId,
        sessionId = sessionId,
        exerciseId = exerciseId,
        orderIndex = orderIndex,
        setType = setType.name,
        weightKg = weightKg,
        reps = reps,
        durationSeconds = durationSeconds,
        rpe = rpe,
        isCompleted = isCompleted,
        completedAtUtcMillis = completedAtUtcEpochMillis,
        achievedPrTypesJson = mapperJson.encodeToString(achievedPrTypes.map { it.name }),
        syncState = SyncState.PENDING.name,
        updatedAtUtcMillis = updatedAtUtcMillis,
        deletedAtUtcMillis = null,
    )

fun StrengthSetLogEntity.toDomain(): StrengthSetLog {
    val prTypes =
        mapperJson.decodeFromString<List<String>>(achievedPrTypesJson)
            .map { PersonalRecordType.valueOf(it) }
            .toSet()
    return StrengthSetLog(
        setId = setId,
        orderIndex = orderIndex,
        setType = StrengthSetType.valueOf(setType),
        weightKg = weightKg,
        reps = reps,
        durationSeconds = durationSeconds,
        rpe = rpe,
        isCompleted = isCompleted,
        completedAtUtcEpochMillis = completedAtUtcMillis,
        achievedPrTypes = prTypes,
    )
}

fun BodyMeasurementEntry.toEntity(updatedAtUtcMillis: Long): BodyMeasurementEntryEntity =
    BodyMeasurementEntryEntity(
        entryId = entryId,
        recordedAtUtcMillis = recordedAtUtcMillis,
        weightKg = weightKg,
        bodyFatPercent = measurements.bodyFatPercent,
        neckCm = measurements.neckCm,
        shoulderCm = measurements.shoulderCm,
        chestCm = measurements.chestCm,
        leftBicepCm = measurements.leftBicepCm,
        rightBicepCm = measurements.rightBicepCm,
        leftForearmCm = measurements.leftForearmCm ?: measurements.forearmCm,
        rightForearmCm = measurements.rightForearmCm ?: measurements.forearmCm,
        abdomenCm = measurements.abdomenCm,
        waistCm = measurements.waistCm,
        hipsCm = measurements.hipsCm,
        leftThighCm = measurements.leftThighCm ?: measurements.thighCm,
        rightThighCm = measurements.rightThighCm ?: measurements.thighCm,
        leftCalfCm = measurements.leftCalfCm ?: measurements.calfCm,
        rightCalfCm = measurements.rightCalfCm ?: measurements.calfCm,
        source = source,
        updatedAtUtcMillis = updatedAtUtcMillis,
    )

fun BodyMeasurementEntryEntity.toDomain(): BodyMeasurementEntry =
    BodyMeasurementEntry(
        entryId = entryId,
        recordedAtUtcMillis = recordedAtUtcMillis,
        weightKg = weightKg,
        source = source,
        measurements =
            BodyMeasurements(
                waistCm = waistCm,
                bodyFatPercent = bodyFatPercent,
                leftBicepCm = leftBicepCm,
                rightBicepCm = rightBicepCm,
                chestCm = chestCm,
                forearmCm = leftForearmCm ?: rightForearmCm,
                leftForearmCm = leftForearmCm,
                rightForearmCm = rightForearmCm,
                shoulderCm = shoulderCm,
                neckCm = neckCm,
                abdomenCm = abdomenCm,
                hipsCm = hipsCm,
                thighCm = leftThighCm ?: rightThighCm,
                leftThighCm = leftThighCm,
                rightThighCm = rightThighCm,
                calfCm = leftCalfCm ?: rightCalfCm,
                leftCalfCm = leftCalfCm,
                rightCalfCm = rightCalfCm,
            ),
    )

private fun HiitIntervalPlan.toDto(): HiitPlanDto =
    HiitPlanDto(
        hiitId = hiitId,
        name = name,
        protocol = protocol.name,
        warmupSeconds = warmupSeconds,
        workSeconds = workSeconds,
        restSeconds = restSeconds,
        rounds = rounds,
        cycles = cycles,
        restBetweenCyclesSeconds = restBetweenCyclesSeconds,
        cooldownSeconds = cooldownSeconds,
        roundLabels = roundLabels,
    )

private fun HiitPlanDto.toDomainOrDefault(): HiitIntervalPlan =
    runCatching {
        HiitIntervalPlan(
            hiitId = hiitId,
            name = name,
            protocol = HiitProtocolType.valueOf(protocol),
            warmupSeconds = warmupSeconds,
            workSeconds = workSeconds,
            restSeconds = restSeconds,
            rounds = rounds,
            cycles = cycles,
            restBetweenCyclesSeconds = restBetweenCyclesSeconds,
            cooldownSeconds = cooldownSeconds,
            roundLabels = roundLabels,
        )
    }.getOrElse { HiitIntervalEngine.presetTabata() }
