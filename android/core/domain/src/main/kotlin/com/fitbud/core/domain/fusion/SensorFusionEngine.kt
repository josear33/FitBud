package com.fitbud.core.domain.fusion

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.InvalidSampleDiscarded
import com.fitbud.core.domain.model.MetricFreshness
import com.fitbud.core.domain.model.MetricNature
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricSanitizer
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.ResolvedMetric
import com.fitbud.core.domain.model.SessionState

data class StalenessConfig(
    val instantFreshMillis: Long = DEFAULT_INSTANT_FRESH_MS,
    val instantStaleMillis: Long = DEFAULT_INSTANT_STALE_MS,
    val slowFreshMillis: Long = DEFAULT_SLOW_FRESH_MS,
    val slowStaleMillis: Long = DEFAULT_SLOW_STALE_MS,
) {
    companion object {
        private const val DEFAULT_INSTANT_FRESH_MS = 5_000L
        private const val DEFAULT_INSTANT_STALE_MS = 30_000L
        private const val DEFAULT_SLOW_FRESH_MS = 10_000L
        private const val DEFAULT_SLOW_STALE_MS = 60_000L
    }
}

data class IngestResult(
    val accepted: Boolean,
    val discarded: InvalidSampleDiscarded? = null,
    val counterReset: CounterResetDetected? = null,
)

class SensorFusionEngine(
    private val stalenessConfig: StalenessConfig = StalenessConfig(),
) {
    private val connectionStates = mutableMapOf<DeviceId, DeviceConnectionState>()
    private val latestSamples = mutableMapOf<Pair<DeviceId, MetricType>, MetricSample>()
    private val accumulators =
        MetricType.entries
            .filter { it.nature == MetricNature.CUMULATIVE }
            .associateWith { MonotonicCounterAccumulator(it) }

    fun updateConnectionState(
        deviceId: DeviceId,
        state: DeviceConnectionState,
    ) {
        connectionStates[deviceId] = state
    }

    fun ingestSample(
        sample: MetricSample,
        sessionState: SessionState,
        nowMonotonicNanos: Long,
    ): IngestResult {
        val validationError = MetricSanitizer.validate(sample.metricType, sample.numericValue)
        if (validationError != null) {
            return IngestResult(
                accepted = false,
                discarded =
                    InvalidSampleDiscarded(
                        sourceDeviceId = sample.sourceDeviceId,
                        metricType = sample.metricType,
                        rawValue = sample.numericValue,
                        reason = validationError,
                    ),
            )
        }

        if (sample.sourceDeviceId !in connectionStates) {
            connectionStates[sample.sourceDeviceId] = DeviceConnectionState.Connected
        }

        latestSamples[sample.sourceDeviceId to sample.metricType] = sample

        val resetEvent =
            if (sample.metricType.nature == MetricNature.CUMULATIVE) {
                val accumulator = accumulators.getValue(sample.metricType)
                val titularId = resolveTitularDeviceId(sample.metricType, nowMonotonicNanos)
                val isTitular = titularId == null || titularId == sample.sourceDeviceId
                accumulator
                    .recordSample(
                        sourceDeviceId = sample.sourceDeviceId,
                        rawValue = sample.numericValue,
                        sessionState = sessionState,
                        timestamp = sample.timestamp,
                        isTitularSource = isTitular,
                    ).resetEvent
            } else {
                null
            }

        return IngestResult(accepted = true, counterReset = resetEvent)
    }

    fun resolveMetric(
        metricType: MetricType,
        nowMonotonicNanos: Long,
    ): ResolvedMetric<Double>? {
        val candidates =
            latestSamples.entries
                .filter { it.key.second == metricType }
                .mapNotNull { (_, sample) ->
                    val freshness =
                        FusionPriority.computeFreshness(
                            stalenessConfig,
                            metricType,
                            sample,
                            nowMonotonicNanos,
                        )
                    if (freshness == MetricFreshness.EXPIRED) {
                        null
                    } else {
                        RankedCandidate(
                            sample = sample,
                            freshness = freshness,
                            connected = isConnected(sample.sourceDeviceId),
                            priorityRank = priorityRankFor(sample, nowMonotonicNanos),
                        )
                    }
                }

        val freshConnected = candidates.filter { it.freshness == MetricFreshness.FRESH && it.connected }
        val winner =
            if (freshConnected.isNotEmpty()) {
                freshConnected.minWith(CANDIDATE_COMPARATOR)
            } else {
                candidates.minWithOrNull(CANDIDATE_COMPARATOR)
            }

        return winner?.let {
            ResolvedMetric(
                value = it.sample.numericValue,
                activeSourceId = it.sample.sourceDeviceId,
                activeSourceCategory = it.sample.sourceCategory,
                freshness = it.freshness,
                updatedAtMonotonicNanos = it.sample.timestamp.monotonicNanos,
            )
        }
    }

    fun currentCumulativeTotal(metricType: MetricType): Double = accumulators[metricType]?.currentTotal() ?: 0.0

    private fun resolveTitularDeviceId(
        metricType: MetricType,
        nowMonotonicNanos: Long,
    ): DeviceId? =
        latestSamples.entries
            .filter { it.key.second == metricType }
            .map { it.value }
            .filter {
                FusionPriority.computeFreshness(stalenessConfig, metricType, it, nowMonotonicNanos) ==
                    MetricFreshness.FRESH && isConnected(it.sourceDeviceId)
            }.minWithOrNull(
                compareBy<MetricSample> { priorityRankFor(it, nowMonotonicNanos) }
                    .thenByDescending { it.timestamp.monotonicNanos }
                    .thenBy { it.sourceDeviceId.value },
            )?.sourceDeviceId

    private fun isConnected(deviceId: DeviceId): Boolean = connectionStates[deviceId] == DeviceConnectionState.Connected

    private fun priorityRankFor(
        sample: MetricSample,
        nowMonotonicNanos: Long,
    ): Int =
        FusionPriority.priorityRankFor(
            sample = sample,
            hasFreshHeartRate = { deviceId ->
                val hr = latestSamples[deviceId to MetricType.HEART_RATE]
                hr != null &&
                    isConnected(deviceId) &&
                    FusionPriority.computeFreshness(stalenessConfig, MetricType.HEART_RATE, hr, nowMonotonicNanos) ==
                    MetricFreshness.FRESH
            },
        )

    private data class RankedCandidate(
        val sample: MetricSample,
        val freshness: MetricFreshness,
        val connected: Boolean,
        val priorityRank: Int,
    )

    private companion object {
        val CANDIDATE_COMPARATOR =
            compareBy<RankedCandidate> { it.priorityRank }
                .thenByDescending { it.sample.timestamp.monotonicNanos }
                .thenBy { it.sample.sourceDeviceId.value }
    }
}

private object FusionPriority {
    private const val NANOS_PER_MILLI = 1_000_000L
    private const val RANK_PRIMARY = 1
    private const val RANK_SECONDARY = 2
    private const val RANK_TERTIARY = 3
    private const val RANK_QUATERNARY = 4
    private const val RANK_FALLBACK = 5

    fun computeFreshness(
        config: StalenessConfig,
        metricType: MetricType,
        sample: MetricSample,
        nowMonotonicNanos: Long,
    ): MetricFreshness {
        val ageMillis = ((nowMonotonicNanos - sample.timestamp.monotonicNanos) / NANOS_PER_MILLI).coerceAtLeast(0L)
        val isSlow =
            metricType.nature == MetricNature.CUMULATIVE ||
                metricType == MetricType.SPO2 ||
                metricType == MetricType.HRV_RMSSD
        val (freshLimit, staleLimit) =
            if (isSlow) {
                config.slowFreshMillis to config.slowStaleMillis
            } else {
                config.instantFreshMillis to config.instantStaleMillis
            }
        return when {
            ageMillis <= freshLimit -> MetricFreshness.FRESH
            ageMillis <= staleLimit -> MetricFreshness.STALE
            else -> MetricFreshness.EXPIRED
        }
    }

    fun priorityRankFor(
        sample: MetricSample,
        hasFreshHeartRate: (DeviceId) -> Boolean,
    ): Int =
        when (sample.metricType) {
            MetricType.HEART_RATE, MetricType.SPO2, MetricType.HRV_RMSSD -> vitalRank(sample.sourceCategory)
            MetricType.ENERGY_KCAL -> energyRank(sample.sourceCategory, hasFreshHeartRate(sample.sourceDeviceId))
            else -> mechanicalRank(sample.sourceCategory)
        }

    private fun vitalRank(category: DeviceCategory): Int =
        when (category) {
            DeviceCategory.SENSOR_HEART_RATE_STRAP -> RANK_PRIMARY
            DeviceCategory.WEARABLE_SMARTWATCH -> RANK_SECONDARY
            DeviceCategory.WEARABLE_SMART_BAND -> RANK_TERTIARY
            DeviceCategory.FITNESS_MACHINE_ROWER,
            DeviceCategory.FITNESS_MACHINE_TREADMILL,
            DeviceCategory.FITNESS_MACHINE_INDOOR_BIKE,
            DeviceCategory.FITNESS_MACHINE_ELLIPTICAL,
            -> RANK_QUATERNARY

            DeviceCategory.SENSOR_CADENCE_POWER -> RANK_FALLBACK
        }

    private fun mechanicalRank(category: DeviceCategory): Int =
        when (category) {
            DeviceCategory.FITNESS_MACHINE_ROWER,
            DeviceCategory.FITNESS_MACHINE_TREADMILL,
            DeviceCategory.FITNESS_MACHINE_INDOOR_BIKE,
            DeviceCategory.FITNESS_MACHINE_ELLIPTICAL,
            -> RANK_PRIMARY

            DeviceCategory.SENSOR_CADENCE_POWER -> RANK_SECONDARY
            DeviceCategory.WEARABLE_SMARTWATCH -> RANK_TERTIARY
            DeviceCategory.WEARABLE_SMART_BAND -> RANK_QUATERNARY
            DeviceCategory.SENSOR_HEART_RATE_STRAP -> RANK_FALLBACK
        }

    private fun energyRank(
        category: DeviceCategory,
        wearableHasFreshHr: Boolean,
    ): Int =
        when (category) {
            DeviceCategory.WEARABLE_SMARTWATCH -> if (wearableHasFreshHr) RANK_PRIMARY else RANK_QUATERNARY
            DeviceCategory.WEARABLE_SMART_BAND -> if (wearableHasFreshHr) RANK_SECONDARY else RANK_FALLBACK
            DeviceCategory.FITNESS_MACHINE_ROWER,
            DeviceCategory.FITNESS_MACHINE_TREADMILL,
            DeviceCategory.FITNESS_MACHINE_INDOOR_BIKE,
            DeviceCategory.FITNESS_MACHINE_ELLIPTICAL,
            -> RANK_TERTIARY

            else -> RANK_FALLBACK
        }
}
