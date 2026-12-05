package com.fitbud.core.data.google

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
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
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class HealthConnectReader
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        val requiredPermissions: Set<String> =
            setOf(
                HealthPermission.getReadPermission(HeartRateRecord::class),
                HealthPermission.getReadPermission(RestingHeartRateRecord::class),
                HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
                HealthPermission.getReadPermission(SleepSessionRecord::class),
                HealthPermission.getReadPermission(WeightRecord::class),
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
                val hasPerms = granted.any { it in requiredPermissions }
                if (!hasPerms) {
                    return@withContext HealthConnectDailySnapshot(
                        isAvailable = true,
                        hasPermissions = false,
                    )
                }

                val now = Instant.now()
                val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
                val sleepWindowStart = startOfDay.minus(Duration.ofHours(SLEEP_LOOKBACK_HOURS))
                val dayRange = TimeRangeFilter.between(startOfDay, now)
                val sleepRange = TimeRangeFilter.between(sleepWindowStart, now)

                val restingHr = readRestingHeartRate(client, dayRange)
                val latestHr = readLatestHeartRate(client, dayRange)
                val hrv = readLatestHrv(client, dayRange)
                val sleepMinutes = readSleepMinutes(client, sleepRange)

                HealthConnectDailySnapshot(
                    isAvailable = true,
                    hasPermissions = true,
                    restingHeartRateBpm = restingHr,
                    latestHeartRateBpm = latestHr,
                    hrvRmssdMillis = hrv,
                    sleepDurationMinutes = sleepMinutes,
                    sleepQualityLabel = classifySleepQuality(sleepMinutes),
                    lastUpdatedUtcMillis = System.currentTimeMillis(),
                )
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
                resp.records.lastOrNull()?.beatsPerMinute?.toInt()
            }.getOrNull()

        private suspend fun readLatestHeartRate(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Int? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(HeartRateRecord::class, timeRangeFilter = range),
                    )
                resp.records
                    .lastOrNull()
                    ?.samples
                    ?.lastOrNull()
                    ?.beatsPerMinute
                    ?.toInt()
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
                resp.records.lastOrNull()?.heartRateVariabilityMillis
            }.getOrNull()

        private suspend fun readSleepMinutes(
            client: HealthConnectClient,
            range: TimeRangeFilter,
        ): Int? =
            runCatching {
                val resp =
                    client.readRecords(
                        ReadRecordsRequest(SleepSessionRecord::class, timeRangeFilter = range),
                    )
                val totalSeconds =
                    resp.records.sumOf { session ->
                        Duration.between(session.startTime, session.endTime).seconds.coerceAtLeast(0L)
                    }
                if (totalSeconds <= 0L) null else (totalSeconds / SECONDS_PER_MINUTE.toDouble()).roundToInt()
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
            private const val SLEEP_LOOKBACK_HOURS = 12L
            private const val SECONDS_PER_MINUTE = 60
            private const val SLEEP_OPTIMAL_MIN = 450
            private const val SLEEP_GOOD_MIN = 390
            private const val SLEEP_FAIR_MIN = 300
        }
    }
