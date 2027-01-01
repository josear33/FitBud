@file:Suppress("TooManyFunctions", "MagicNumber")

package com.fitbud.core.data.google

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Power
import androidx.health.connect.client.units.Velocity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Bidirectional Android Health Connect client (`PROTO-0004 v1.5.0`, `CHG-0039`).
 * Reads daily & historical biomarkers and publishes detailed workout sessions
 * (exercise segments, HR, power, speed, calories, distance) and user vitals.
 */
@Singleton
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
                HealthPermission.getReadPermission(OxygenSaturationRecord::class),
                HealthPermission.getReadPermission(Vo2MaxRecord::class),
                HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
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
                    HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
                    HealthPermission.getWritePermission(HeartRateRecord::class),
                    HealthPermission.getWritePermission(PowerRecord::class),
                    HealthPermission.getWritePermission(SpeedRecord::class),
                    HealthPermission.getWritePermission(WeightRecord::class),
                    HealthPermission.getWritePermission(HeightRecord::class),
                    HealthPermission.getWritePermission(BodyFatRecord::class),
                    HealthPermission.getWritePermission(RestingHeartRateRecord::class),
                )

        fun isAvailable(): Boolean =
            runCatching {
                HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
            }.getOrDefault(false)

        suspend fun readTodaySnapshot(): HealthConnectDailySnapshot =
            withContext(Dispatchers.IO) {
                val (client, granted) = clientAndGrantedOrNull() ?: return@withContext unavailableSnapshot()
                val readCount = readPermissions.count { it in granted }
                if (readCount == 0 && granted.none { it in requiredPermissions }) {
                    return@withContext HealthConnectDailySnapshot(isAvailable = true, hasPermissions = false)
                }
                readGrantedMetrics(client, granted, readCount)
            }

        suspend fun readBiomarkerHistory(lookbackDays: Long = BODY_LOOKBACK_DAYS): HealthBiomarkerHistory =
            withContext(Dispatchers.IO) {
                val (client, granted) = clientAndGrantedOrNull() ?: return@withContext HealthBiomarkerHistory()
                val now = Instant.now()
                val range = TimeRangeFilter.between(now.minus(Duration.ofDays(lookbackDays.coerceAtLeast(1L))), now)
                HealthBiomarkerHistory(
                    restingHeartRate =
                        readBiomarkerSeries(client, granted, range, RestingHeartRateRecord::class) {
                            TimestampedBiomarkerPoint(it.time.toEpochMilli(), it.beatsPerMinute.toDouble())
                        },
                    hrvRmssdMillis =
                        readBiomarkerSeries(client, granted, range, HeartRateVariabilityRmssdRecord::class) {
                            TimestampedBiomarkerPoint(it.time.toEpochMilli(), it.heartRateVariabilityMillis)
                        },
                    spo2Percent =
                        readBiomarkerSeries(client, granted, range, OxygenSaturationRecord::class) {
                            TimestampedBiomarkerPoint(it.time.toEpochMilli(), it.percentage.value)
                        },
                    sleepMinutes =
                        readBiomarkerSeries(client, granted, range, SleepSessionRecord::class) {
                            val secs = Duration.between(it.startTime, it.endTime).seconds.coerceAtLeast(0L)
                            TimestampedBiomarkerPoint(it.endTime.toEpochMilli(), secs / 60.0)
                        },
                    vo2Max =
                        readBiomarkerSeries(client, granted, range, Vo2MaxRecord::class) {
                            TimestampedBiomarkerPoint(it.time.toEpochMilli(), it.vo2MillilitersPerMinuteKilogram)
                        },
                    activeCaloriesKcal =
                        readBiomarkerSeries(client, granted, range, ActiveCaloriesBurnedRecord::class) {
                            TimestampedBiomarkerPoint(it.endTime.toEpochMilli(), it.energy.inKilocalories)
                        },
                )
            }

        data class HealthWorkoutWritePayload(
            val title: String,
            val isRowing: Boolean,
            val startUtcMillis: Long,
            val endUtcMillis: Long,
            val distanceMeters: Double? = null,
            val caloriesKcal: Double? = null,
            val notes: String? = null,
            val segments: List<HealthExerciseSegmentPayload> = emptyList(),
            val heartRateSamples: List<Pair<Long, Int>> = emptyList(),
            val powerSamplesWatts: List<Pair<Long, Double>> = emptyList(),
            val speedSamplesMps: List<Pair<Long, Double>> = emptyList(),
        )

        suspend fun writeWorkoutSession(payload: HealthWorkoutWritePayload): Boolean =
            withContext(Dispatchers.IO) {
                if (payload.endUtcMillis <= payload.startUtcMillis) return@withContext false
                val (client, granted) = clientAndGrantedOrNull() ?: return@withContext false
                if (HealthPermission.getWritePermission(ExerciseSessionRecord::class) !in granted) {
                    return@withContext false
                }
                val records = buildWorkoutRecords(payload, granted)
                runCatching { client.insertRecords(records) }.isSuccess
            }

        suspend fun writeUserVitals(payload: HealthUserVitalsWritePayload): Boolean =
            withContext(Dispatchers.IO) {
                val (client, granted) = clientAndGrantedOrNull() ?: return@withContext false
                val instant = Instant.ofEpochMilli(payload.recordedAtUtcMillis)
                val offset = ZoneId.systemDefault().rules.getOffset(instant)
                val records =
                    buildList<Record> {
                        payload.weightKg?.takeIf { it in 20.0..350.0 }?.let { kg ->
                            if (HealthPermission.getWritePermission(WeightRecord::class) in granted) {
                                add(WeightRecord(instant, offset, Mass.kilograms(kg), Metadata()))
                            }
                        }
                        payload.heightCm?.takeIf { it in 80.0..260.0 }?.let { cm ->
                            if (HealthPermission.getWritePermission(HeightRecord::class) in granted) {
                                add(HeightRecord(instant, offset, Length.meters(cm / CM_PER_METER), Metadata()))
                            }
                        }
                        payload.bodyFatPercent?.takeIf { it in 2.0..75.0 }?.let { pct ->
                            if (HealthPermission.getWritePermission(BodyFatRecord::class) in granted) {
                                add(BodyFatRecord(instant, offset, Percentage(pct), Metadata()))
                            }
                        }
                        payload.restingHeartRateBpm?.takeIf { it in 25..150 }?.let { bpm ->
                            if (HealthPermission.getWritePermission(RestingHeartRateRecord::class) in granted) {
                                add(RestingHeartRateRecord(instant, offset, bpm.toLong(), Metadata()))
                            }
                        }
                    }
                if (records.isEmpty()) return@withContext false
                runCatching { client.insertRecords(records) }.isSuccess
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

            val hrResult = readLatestHeartRate(client, granted, hrRange)
            val restingHr = readLatestRestingHr(client, granted, weekRange)
            val hrv = readLatestHrv(client, granted, weekRange)
            val spo2 = readLatestSpo2(client, granted, weekRange)
            val vo2 = readLatestVo2(client, granted, bodyRange)
            val sleepMinutes = readSleepMinutes(client, granted, sleepRange, now)
            val body = readBodyMetrics(client, granted, bodyRange)

            return HealthConnectDailySnapshot(
                isAvailable = true,
                hasPermissions = true,
                restingHeartRateBpm = restingHr,
                latestHeartRateBpm = hrResult?.first,
                latestHeartRateAtUtcMillis = hrResult?.second,
                hrvRmssdMillis = hrv,
                spo2Percent = spo2,
                vo2Max = vo2,
                sleepDurationMinutes = sleepMinutes,
                sleepQualityLabel = classifySleepQuality(sleepMinutes),
                weightKg = body.first,
                heightCm = body.second,
                bodyFatPercent = body.third,
                grantedPermissionCount = grantedReadCount,
                lastUpdatedUtcMillis = System.currentTimeMillis(),
            )
        }

        private fun buildWorkoutRecords(
            payload: HealthWorkoutWritePayload,
            granted: Set<String>,
        ): List<Record> {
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
            val segments =
                payload.segments
                    .filter { it.endUtcMillis > it.startUtcMillis }
                    .map { seg ->
                        val s =
                            Instant.ofEpochMilli(
                                seg.startUtcMillis.coerceIn(payload.startUtcMillis, payload.endUtcMillis),
                            )
                        val e =
                            Instant.ofEpochMilli(
                                seg.endUtcMillis.coerceIn(payload.startUtcMillis, payload.endUtcMillis),
                            )
                        val segType = HealthExerciseSegmentMapper.mapSegmentType(seg.exerciseName, payload.isRowing)
                        ExerciseSegment(s, e, segType, seg.repetitions.coerceAtLeast(0))
                    }.filter { it.endTime.isAfter(it.startTime) }
            return buildList {
                add(
                    ExerciseSessionRecord(
                        startTime = start,
                        startZoneOffset = startOffset,
                        endTime = end,
                        endZoneOffset = endOffset,
                        exerciseType = exerciseType,
                        title = payload.title,
                        notes = payload.notes,
                        metadata = Metadata(),
                        segments = segments,
                    ),
                )
                val window = SessionTimeWindow(start, end, startOffset, endOffset)
                appendScalarRecords(payload, window, granted, this)
                appendSeriesRecords(payload, window, granted, this)
            }
        }

        private data class SessionTimeWindow(
            val start: Instant,
            val end: Instant,
            val startOffset: java.time.ZoneOffset,
            val endOffset: java.time.ZoneOffset,
        )

        private fun appendScalarRecords(
            payload: HealthWorkoutWritePayload,
            window: SessionTimeWindow,
            granted: Set<String>,
            out: MutableList<Record>,
        ) {
            val distance = payload.distanceMeters ?: 0.0
            if (payload.isRowing && distance > 0.0 && hasWrite(granted, DistanceRecord::class)) {
                out.add(
                    DistanceRecord(
                        window.start,
                        window.startOffset,
                        window.end,
                        window.endOffset,
                        Length.meters(distance),
                        Metadata(),
                    ),
                )
            }
            val kcal = payload.caloriesKcal ?: 0.0
            if (kcal > 0.0) {
                val energy = Energy.kilocalories(kcal)
                if (hasWrite(granted, TotalCaloriesBurnedRecord::class)) {
                    out.add(
                        TotalCaloriesBurnedRecord(
                            window.start,
                            window.startOffset,
                            window.end,
                            window.endOffset,
                            energy,
                            Metadata(),
                        ),
                    )
                }
                if (hasWrite(granted, ActiveCaloriesBurnedRecord::class)) {
                    out.add(
                        ActiveCaloriesBurnedRecord(
                            window.start,
                            window.startOffset,
                            window.end,
                            window.endOffset,
                            energy,
                            Metadata(),
                        ),
                    )
                }
            }
        }

        private fun appendSeriesRecords(
            payload: HealthWorkoutWritePayload,
            window: SessionTimeWindow,
            granted: Set<String>,
            out: MutableList<Record>,
        ) {
            if (payload.heartRateSamples.isNotEmpty() && hasWrite(granted, HeartRateRecord::class)) {
                val samples =
                    payload.heartRateSamples
                        .filter { (ts, bpm) -> ts in payload.startUtcMillis..payload.endUtcMillis && bpm in 30..240 }
                        .sortedBy { it.first }
                        .map { (ts, bpm) -> HeartRateRecord.Sample(Instant.ofEpochMilli(ts), bpm.toLong()) }
                if (samples.isNotEmpty()) {
                    out.add(
                        HeartRateRecord(
                            window.start,
                            window.startOffset,
                            window.end,
                            window.endOffset,
                            samples,
                            Metadata(),
                        ),
                    )
                }
            }
            if (payload.powerSamplesWatts.isNotEmpty() && hasWrite(granted, PowerRecord::class)) {
                val samples =
                    payload.powerSamplesWatts
                        .filter { (ts, w) -> ts in payload.startUtcMillis..payload.endUtcMillis && w >= 0.0 }
                        .sortedBy { it.first }
                        .map { (ts, w) -> PowerRecord.Sample(Instant.ofEpochMilli(ts), Power.watts(w)) }
                if (samples.isNotEmpty()) {
                    out.add(
                        PowerRecord(
                            window.start,
                            window.startOffset,
                            window.end,
                            window.endOffset,
                            samples,
                            Metadata(),
                        ),
                    )
                }
            }
            if (payload.speedSamplesMps.isNotEmpty() && hasWrite(granted, SpeedRecord::class)) {
                val samples =
                    payload.speedSamplesMps
                        .filter { (ts, v) -> ts in payload.startUtcMillis..payload.endUtcMillis && v >= 0.0 }
                        .sortedBy { it.first }
                        .map { (ts, v) -> SpeedRecord.Sample(Instant.ofEpochMilli(ts), Velocity.metersPerSecond(v)) }
                if (samples.isNotEmpty()) {
                    out.add(
                        SpeedRecord(
                            window.start,
                            window.startOffset,
                            window.end,
                            window.endOffset,
                            samples,
                            Metadata(),
                        ),
                    )
                }
            }
        }

        private suspend fun readBodyMetrics(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Triple<Double?, Double?, Double?> {
            val weight =
                readOneIfGranted(granted, WeightRecord::class) {
                    client.readRecords(
                        ReadRecordsRequest(WeightRecord::class, range),
                    ).records.maxByOrNull { it.time }?.weight?.inKilograms
                }
            val height =
                readOneIfGranted(granted, HeightRecord::class) {
                    client.readRecords(ReadRecordsRequest(HeightRecord::class, range)).records.maxByOrNull {
                        it.time
                    }?.height?.inMeters?.times(CM_PER_METER)
                }
            val fat =
                readOneIfGranted(granted, BodyFatRecord::class) {
                    client.readRecords(
                        ReadRecordsRequest(BodyFatRecord::class, range),
                    ).records.maxByOrNull { it.time }?.percentage?.value
                }
            return Triple(weight, height, fat)
        }

        private suspend fun readLatestRestingHr(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Int? =
            readOneIfGranted(granted, RestingHeartRateRecord::class) {
                client
                    .readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, range))
                    .records
                    .maxByOrNull { it.time }
                    ?.beatsPerMinute
                    ?.toInt()
            }

        private suspend fun readLatestHeartRate(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Pair<Int, Long>? =
            readOneIfGranted(granted, HeartRateRecord::class) {
                val sample =
                    client
                        .readRecords(ReadRecordsRequest(HeartRateRecord::class, range))
                        .records
                        .flatMap { it.samples }
                        .maxByOrNull { it.time } ?: return@readOneIfGranted null
                sample.beatsPerMinute.toInt() to sample.time.toEpochMilli()
            }

        private suspend fun readLatestHrv(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Double? =
            readOneIfGranted(granted, HeartRateVariabilityRmssdRecord::class) {
                client
                    .readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, range))
                    .records
                    .maxByOrNull { it.time }
                    ?.heartRateVariabilityMillis
            }

        private suspend fun readLatestSpo2(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Double? =
            readOneIfGranted(granted, OxygenSaturationRecord::class) {
                client
                    .readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, range))
                    .records
                    .maxByOrNull { it.time }
                    ?.percentage
                    ?.value
            }

        private suspend fun readLatestVo2(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
        ): Double? =
            readOneIfGranted(granted, Vo2MaxRecord::class) {
                client
                    .readRecords(ReadRecordsRequest(Vo2MaxRecord::class, range))
                    .records
                    .maxByOrNull { it.time }
                    ?.vo2MillilitersPerMinuteKilogram
            }

        private suspend fun readSleepMinutes(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
            now: Instant,
        ): Int? =
            readOneIfGranted(granted, SleepSessionRecord::class) {
                val resp = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range))
                val recentCutoff = now.minus(Duration.ofHours(HR_LOOKBACK_HOURS))
                val target =
                    resp.records.filter { !it.endTime.isBefore(recentCutoff) }.ifEmpty {
                        listOfNotNull(resp.records.maxByOrNull { it.endTime })
                    }
                val sec = target.sumOf { Duration.between(it.startTime, it.endTime).seconds.coerceAtLeast(0L) }
                if (sec <= 0L) null else (sec / SECONDS_PER_MINUTE.toDouble()).roundToInt()
            }

        private suspend fun clientAndGrantedOrNull(): Pair<HealthConnectClient, Set<String>>? {
            val client =
                if (isAvailable()) {
                    runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
                } else {
                    null
                }
            return client?.let { hc ->
                val granted = runCatching { hc.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
                hc to granted
            }
        }

        private suspend fun <T : Record> readBiomarkerSeries(
            client: HealthConnectClient,
            granted: Set<String>,
            range: TimeRangeFilter,
            cls: kotlin.reflect.KClass<T>,
            mapper: (T) -> TimestampedBiomarkerPoint,
        ): List<TimestampedBiomarkerPoint> =
            readIfGranted(granted, cls) {
                client
                    .readRecords(ReadRecordsRequest(cls, range))
                    .records
                    .map(mapper)
                    .sortedBy { it.timestampUtcMillis }
            }

        private fun unavailableSnapshot() = HealthConnectDailySnapshot(isAvailable = false, hasPermissions = false)

        private fun <T : Record> hasWrite(
            granted: Set<String>,
            cls: kotlin.reflect.KClass<T>,
        ): Boolean = HealthPermission.getWritePermission(cls) in granted

        private suspend fun <T : Record, R> readIfGranted(
            granted: Set<String>,
            cls: kotlin.reflect.KClass<T>,
            block: suspend () -> List<R>,
        ): List<R> =
            if (HealthPermission.getReadPermission(cls) in granted) {
                runCatching { block() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

        private suspend fun <T : Record, R> readOneIfGranted(
            granted: Set<String>,
            cls: kotlin.reflect.KClass<T>,
            block: suspend () -> R?,
        ): R? =
            if (HealthPermission.getReadPermission(cls) in granted) {
                runCatching { block() }.getOrNull()
            } else {
                null
            }

        private fun classifySleepQuality(minutes: Int?): String? =
            when {
                minutes == null -> null
                minutes >= SLEEP_OPTIMAL_MIN -> "Óptimo"
                minutes >= SLEEP_GOOD_MIN -> "Bueno"
                minutes >= SLEEP_FAIR_MIN -> "Regular"
                else -> "Bajo"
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
