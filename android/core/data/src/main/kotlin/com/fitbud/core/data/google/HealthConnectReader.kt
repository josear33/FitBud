package com.fitbud.core.data.google

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
@Suppress("TooManyFunctions")
class HealthConnectReader
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        val readPermissions: Set<String> =
            setOf(
                HealthPermission.getReadPermission(HeartRateRecord::class),
                HealthPermission.getReadPermission(RestingHeartRateRecord::class),
                HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
                HealthPermission.getReadPermission(SleepSessionRecord::class),
                HealthPermission.getReadPermission(WeightRecord::class),
                HealthPermission.getReadPermission(HeightRecord::class),
                HealthPermission.getReadPermission(BodyFatRecord::class),
            )

        val requiredPermissions: Set<String> =
            readPermissions +
                setOf(
                    HealthPermission.getWritePermission(ExerciseSessionRecord::class),
                    HealthPermission.getWritePermission(DistanceRecord::class),
                    HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
                )

        fun isAvailable(): Boolean =
            runCatching {
                HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
            }.getOrDefault(false)

        suspend fun readTodaySnapshot(): HealthConnectDailySnapshot =
            withContext(Dispatchers.IO) {
                if (!isAvailable()) {
                    return@withContext HealthConnectDailySnapshot(isAvailable = false, hasPermissions = false)
                }
                val client =
                    runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
                        ?: return@withContext HealthConnectDailySnapshot(isAvailable = false)
                val granted =
                    runCatching { client.permissionController.getGrantedPermissions() }
                        .getOrDefault(emptySet())
                val grantedReadCount = readPermissions.count { it in granted }
                if (grantedReadCount == 0 && granted.none { it in requiredPermissions }) {
                    return@withContext HealthConnectDailySnapshot(
                        isAvailable = true,
                        hasPermissions = false,
                        grantedPermissionCount = 0,
                    )
                }
                readGrantedMetrics(client, granted, grantedReadCount)
            }

        private suspend fun readGrantedMetrics(
            client: HealthConnectClient,
            granted: Set<String>,
            grantedReadCount: Int,
        ): HealthConnectDailySnapshot {
            val now = Instant.now()
            val hrRange = TimeRangeFilter.between(now.minus(Duration.ofHours(HR_LOOKBACK_HOURS)), now)
            val weekRange = TimeRangeFilter.between(now.minus(Duration.ofDays(VITALS_LOOKBACK_DAYS)), now)
            val sleepRange = TimeRangeFilter.between(now.minus(Duration.ofHours(SLEEP_LOOKBACK_HOURS)), now)
            val bodyRange = TimeRangeFilter.between(now.minus(Duration.ofDays(BODY_LOOKBACK_DAYS)), now)

            val hrResult =
                if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                    readLatestHeartRate(client, hrRange)
                } else {
                    null
                }
            val restingHr =
                if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
                    readRestingHeartRate(client, weekRange)
                } else {
                    null
                }
            val hrv =
                if (HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) in granted) {
                    readLatestHrv(client, weekRange)
                } else {
                    null
                }
            val sleepMinutes =
                if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
                    readSleepMinutes(client, sleepRange, now)
                } else {
                    null
                }
            val bodyMetrics = readBodyMetrics(client, granted, bodyRange)

            return HealthConnectDailySnapshot(
                isAvailable = true,
                hasPermissions = true,
                restingHeartRateBpm = restingHr,
                latestHeartRateBpm = hrResult?.first,
                latestHeartRateAtUtcMillis = hrResult?.second,
                hrvRmssdMillis = hrv,
                sleepDurationMinutes = sleepMinutes,
                sleepQualityLabel = classifySleepQuality(sleepMinutes),
                weightKg = bodyMetrics.first,
                heightCm = bodyMetrics.second,
                bodyFatPercent = bodyMetrics.third,
                grantedPermissionCount = grantedReadCount,
                lastUpdatedUtcMillis = System.currentTimeMillis(),
            )
        }

        private suspend fun readBodyMetrics(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Triple<Double?, Double?, Double?> {
            val weight =
                if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
                    readLatestWeightKg(client, range)
                } else {
                    null
                }
            val height =
                if (HealthPermission.getReadPermission(HeightRecord::class) in granted) {
                    readLatestHeightCm(client, range)
                } else {
                    null
                }
            val bodyFat =
                if (HealthPermission.getReadPermission(BodyFatRecord::class) in granted) {
                    readLatestBodyFatPercent(client, range)
                } else {
                    null
                }
            return Triple(weight, height, bodyFat)
        }

        private suspend fun readRestingHeartRate(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Int? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(RestingHeartRateRecord::class, timeRangeFilter = range),
                    )
                resp.records.maxByOrNull { it.time }?.beatsPerMinute?.toInt()
            }.getOrNull()

        private suspend fun readLatestHeartRate(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Pair<Int, Long>? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(HeartRateRecord::class, timeRangeFilter = range),
                    )
                val latestSample =
                    resp.records
                        .flatMap { it.samples }
                        .maxByOrNull { it.time }
                        ?: return@runCatching null
                latestSample.beatsPerMinute.toInt() to latestSample.time.toEpochMilli()
            }.getOrNull()

        private suspend fun readLatestHrv(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Double? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, timeRangeFilter = range),
                    )
                resp.records.maxByOrNull { it.time }?.heartRateVariabilityMillis
            }.getOrNull()

        private suspend fun readSleepMinutes(
            client: HealthConnectClient,
            range: TimeRangeFilter,
            now: Instant,
        ): Int? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(SleepSessionRecord::class, timeRangeFilter = range),
                    )
                val recentCutoff = now.minus(Duration.ofHours(HR_LOOKBACK_HOURS))
                val lastDaySessions = resp.records.filter { !it.endTime.isBefore(recentCutoff) }
                val targetSessions =
                    lastDaySessions.ifEmpty {
                        listOfNotNull(resp.records.maxByOrNull { it.endTime })
                    }
                val totalSeconds =
                    targetSessions.sumOf { session ->
                        Duration.between(session.startTime, session.endTime).seconds.coerceAtLeast(0L)
                    }
                if (totalSeconds <= 0L) null else (totalSeconds / SECONDS_PER_MINUTE.toDouble()).roundToInt()
            }.getOrNull()

        private suspend fun readLatestWeightKg(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Double? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(WeightRecord::class, timeRangeFilter = range),
                    )
                resp.records.maxByOrNull { it.time }?.weight?.inKilograms
            }.getOrNull()

        private suspend fun readLatestHeightCm(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Double? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(HeightRecord::class, timeRangeFilter = range),
                    )
                resp.records.maxByOrNull { it.time }?.height?.inMeters?.times(CM_PER_METER)
            }.getOrNull()

        private suspend fun readLatestBodyFatPercent(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Double? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(BodyFatRecord::class, timeRangeFilter = range),
                    )
                resp.records.maxByOrNull { it.time }?.percentage?.value
            }.getOrNull()

        private fun classifySleepQuality(minutes: Int?): String? =
            when {
                minutes == null -> null
                minutes >= SLEEP_OPTIMAL_MIN -> "Óptimo"
                minutes >= SLEEP_GOOD_MIN -> "Bueno"
                minutes >= SLEEP_FAIR_MIN -> "Regular"
                else -> "Bajo"
            }

        data class HealthWorkoutWritePayload(
            val title: String,
            val isRowing: Boolean,
            val startUtcMillis: Long,
            val endUtcMillis: Long,
            val distanceMeters: Double? = null,
            val caloriesKcal: Double? = null,
        )

        suspend fun writeWorkoutSession(payload: HealthWorkoutWritePayload): Boolean =
            withContext(Dispatchers.IO) {
                if (!isAvailable() || payload.endUtcMillis <= payload.startUtcMillis) return@withContext false
                val client =
                    runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
                        ?: return@withContext false
                val granted =
                    runCatching { client.permissionController.getGrantedPermissions() }
                        .getOrDefault(emptySet())
                val exerciseWritePerm = HealthPermission.getWritePermission(ExerciseSessionRecord::class)
                if (exerciseWritePerm !in granted) return@withContext false
                val records = buildWorkoutRecords(payload, granted)
                runCatching { client.insertRecords(records) }.isSuccess
            }

        private fun buildWorkoutRecords(
            payload: HealthWorkoutWritePayload,
            granted: Set<String>,
        ): List<androidx.health.connect.client.records.Record> {
            val start = Instant.ofEpochMilli(payload.startUtcMillis)
            val end = Instant.ofEpochMilli(payload.endUtcMillis)
            val zone = ZoneId.systemDefault()
            val startOffset = zone.rules.getOffset(start)
            val endOffset = zone.rules.getOffset(end)
            val exerciseType =
                if (payload.isRowing) {
                    ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE
                } else {
                    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
                }
            val distanceMeters = payload.distanceMeters ?: 0.0
            val caloriesKcal = payload.caloriesKcal ?: 0.0
            return buildList {
                add(
                    ExerciseSessionRecord(
                        startTime = start,
                        startZoneOffset = startOffset,
                        endTime = end,
                        endZoneOffset = endOffset,
                        exerciseType = exerciseType,
                        title = payload.title,
                        metadata = Metadata(),
                    ),
                )
                if (payload.isRowing &&
                    distanceMeters > 0.0 &&
                    HealthPermission.getWritePermission(DistanceRecord::class) in granted
                ) {
                    add(
                        DistanceRecord(
                            startTime = start,
                            startZoneOffset = startOffset,
                            endTime = end,
                            endZoneOffset = endOffset,
                            distance = Length.meters(distanceMeters),
                            metadata = Metadata(),
                        ),
                    )
                }
                if (caloriesKcal > 0.0 &&
                    HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class) in granted
                ) {
                    add(
                        TotalCaloriesBurnedRecord(
                            startTime = start,
                            startZoneOffset = startOffset,
                            endTime = end,
                            endZoneOffset = endOffset,
                            energy = Energy.kilocalories(caloriesKcal),
                            metadata = Metadata(),
                        ),
                    )
                }
            }
        }

        companion object {
            private const val HR_LOOKBACK_HOURS = 24L
            private const val SLEEP_LOOKBACK_HOURS = 36L
            private const val VITALS_LOOKBACK_DAYS = 7L
            private const val BODY_LOOKBACK_DAYS = 365L
            private const val SECONDS_PER_MINUTE = 60
            private const val CM_PER_METER = 100.0
            private const val SLEEP_OPTIMAL_MIN = 450
            private const val SLEEP_GOOD_MIN = 390
            private const val SLEEP_FAIR_MIN = 300
        }
    }
