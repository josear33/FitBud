package com.fitbud.core.wearable

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.InvalidSampleDiscarded
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricSanitizer
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId

data class WearReceiveResult(
    val acceptedSamples: List<MetricSample>,
    val discardedSamples: List<InvalidSampleDiscarded>,
    val importedSequenceNumbers: List<Long>,
    val deduplicatedSequenceNumbers: List<Long>,
)

class WearOsTelemetryReceiver {
    private val processedSequences = mutableMapOf<String, MutableSet<Long>>()

    fun markProcessed(
        sessionId: String,
        sequenceNumbers: Collection<Long>,
    ) {
        processedSequences.getOrPut(sessionId) { mutableSetOf() }.addAll(sequenceNumbers)
    }

    fun processLive(
        message: TelemetryLiveMessage,
        deviceId: DeviceId,
        phoneNowMonotonicNanos: Long,
    ): WearReceiveResult =
        processSampleList(
            sessionId = message.sessionId,
            deviceId = deviceId,
            samples =
                listOf(
                    BatchSamplePayload(
                        sequenceNumber = message.sequenceNumber,
                        wallClockUtcEpochMillis = message.wallClockUtcEpochMillis,
                        heartRateBpm = message.heartRateBpm,
                        totalCaloriesKcal = message.totalCaloriesKcal,
                    ),
                ),
            timestampFor = {
                SampleTimestamp(
                    monotonicNanos = phoneNowMonotonicNanos,
                    wallClockUtcEpochMillis = it.wallClockUtcEpochMillis,
                )
            },
        )

    fun processBatch(
        message: TelemetryBatchMessage,
        deviceId: DeviceId,
        phoneNowMonotonicNanos: Long,
        phoneNowUtcMillis: Long,
    ): WearReceiveResult =
        processSampleList(
            sessionId = message.sessionId,
            deviceId = deviceId,
            samples = message.samples,
            timestampFor = { item ->
                val ageMillis = (phoneNowUtcMillis - item.wallClockUtcEpochMillis).coerceAtLeast(0L)
                SampleTimestamp(
                    monotonicNanos = phoneNowMonotonicNanos - ageMillis * NANOS_PER_MILLI,
                    wallClockUtcEpochMillis = item.wallClockUtcEpochMillis,
                )
            },
        )

    private fun processSampleList(
        sessionId: String,
        deviceId: DeviceId,
        samples: List<BatchSamplePayload>,
        timestampFor: (BatchSamplePayload) -> SampleTimestamp,
    ): WearReceiveResult {
        val seen = processedSequences.getOrPut(sessionId) { mutableSetOf() }
        val accepted = mutableListOf<MetricSample>()
        val discarded = mutableListOf<InvalidSampleDiscarded>()
        val importedSeq = mutableListOf<Long>()
        val dedupSeq = mutableListOf<Long>()
        val ctx = SampleCollectionContext(sessionId, deviceId, accepted, discarded)

        for (item in samples) {
            if (!seen.add(item.sequenceNumber)) {
                dedupSeq.add(item.sequenceNumber)
            } else {
                importedSeq.add(item.sequenceNumber)
                val ts = timestampFor(item)
                item.heartRateBpm?.let { hr ->
                    collectMetric(ctx, item.sequenceNumber, MetricType.HEART_RATE, hr.toDouble(), ts)
                }
                item.totalCaloriesKcal?.let { kcal ->
                    collectMetric(ctx, item.sequenceNumber, MetricType.ENERGY_KCAL, kcal, ts)
                }
            }
        }

        return WearReceiveResult(
            acceptedSamples = accepted,
            discardedSamples = discarded,
            importedSequenceNumbers = importedSeq,
            deduplicatedSequenceNumbers = dedupSeq,
        )
    }

    private fun collectMetric(
        ctx: SampleCollectionContext,
        sequenceNumber: Long,
        metricType: MetricType,
        value: Double,
        timestamp: SampleTimestamp,
    ) {
        val error = MetricSanitizer.validate(metricType, value)
        if (error != null) {
            ctx.discarded.add(InvalidSampleDiscarded(ctx.deviceId, metricType, value, error))
        } else {
            ctx.accepted.add(
                MetricSample(
                    sampleId = SampleId("${ctx.sessionId}-${ctx.deviceId.value}-$metricType-$sequenceNumber"),
                    sessionId = SessionId(ctx.sessionId),
                    sourceDeviceId = ctx.deviceId,
                    sourceCategory = DeviceCategory.WEARABLE_SMARTWATCH,
                    metricType = metricType,
                    numericValue = value,
                    timestamp = timestamp,
                ),
            )
        }
    }

    private class SampleCollectionContext(
        val sessionId: String,
        val deviceId: DeviceId,
        val accepted: MutableList<MetricSample>,
        val discarded: MutableList<InvalidSampleDiscarded>,
    )

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
