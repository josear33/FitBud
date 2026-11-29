package com.fitbud.core.wearable

import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleValidationError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

class WearOsTelemetryReceiverTest {
    private val fixturesRoot = File(System.getProperty("fitbud.fixtures.dir"))
    private val vectors =
        Json
            .parseToJsonElement(
                File(fixturesRoot, "wearos-pixel-watch/wearos-vectors.json").readText(),
            ).jsonObject
            .getValue("vectors")
            .jsonArray
            .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    private val watchDeviceId = DeviceId("pixel-watch-1")

    @Test
    fun `wear live batch status and invalid vectors pass against PROTO-0003`() {
        val receiver = WearOsTelemetryReceiver()

        val liveObj = vectors.getValue("WEAR-LIVE-01").jsonObject
        val liveMsg = WearOsMessageCodec.decodeLive(liveObj.getValue("payload").toString())
        val liveResult = receiver.processLive(liveMsg, watchDeviceId, phoneNowMonotonicNanos = 10_000_000_000L)
        assertEquals(2, liveResult.acceptedSamples.size)
        assertEquals(
            setOf(MetricType.HEART_RATE, MetricType.ENERGY_KCAL),
            liveResult.acceptedSamples.map { it.metricType }.toSet(),
        )

        val batchObj = vectors.getValue("WEAR-BATCH-01").jsonObject
        val batchMsg = WearOsMessageCodec.decodeBatch(batchObj.getValue("payload").toString())
        val batchResult =
            receiver.processBatch(
                message = batchMsg,
                deviceId = watchDeviceId,
                phoneNowMonotonicNanos = 20_000_000_000L,
                phoneNowUtcMillis = 1795882810000L,
            )
        assertEquals(listOf(102L, 103L), batchResult.importedSequenceNumbers)
        assertEquals(listOf(101L), batchResult.deduplicatedSequenceNumbers)

        val statusObj = vectors.getValue("WEAR-STATUS-01").jsonObject
        val statusMsg = WearOsMessageCodec.decodeStatus(statusObj.getValue("payload").toString())
        assertEquals(SensorAvailability.ACQUIRING, statusMsg.sensorAvailability)
        assertEquals(82, statusMsg.batteryPercent)

        val invalidObj = vectors.getValue("WEAR-INVALID-01").jsonObject
        val invalidMsg = WearOsMessageCodec.decodeLive(invalidObj.getValue("payload").toString())
        val invalidResult = receiver.processLive(invalidMsg, watchDeviceId, phoneNowMonotonicNanos = 30_000_000_000L)
        assertEquals(0, invalidResult.acceptedSamples.size)
        assertEquals(1, invalidResult.discardedSamples.size)
        assertEquals(SampleValidationError.OUT_OF_RANGE, invalidResult.discardedSamples.first().reason)
    }

    @Test
    fun `wear ring buffer enforces capacity and drains in bounded batches`() {
        val buffer = WearRingBuffer(maxCapacity = 3)
        for (seq in 1L..5L) {
            buffer.enqueue(
                BatchSamplePayload(
                    sequenceNumber = seq,
                    wallClockUtcEpochMillis = seq * 1000L,
                    heartRateBpm = 140,
                ),
            )
        }
        assertEquals(3, buffer.size())
        val firstBatch = buffer.peekBatch(maxBatchSize = 2)
        assertEquals(listOf(3L, 4L), firstBatch.map { it.sequenceNumber })
        buffer.acknowledgeSent(2)
        assertEquals(1, buffer.size())
        assertEquals(listOf(5L), buffer.peekBatch(2).map { it.sequenceNumber })
    }
}
