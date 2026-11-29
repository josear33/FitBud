package com.fitbud.core.data.performance

import com.fitbud.core.domain.model.MetricSample
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Buffers high-frequency [MetricSample] events in memory and flushes them in batches
 * to minimize SQLite transaction overhead during active workout sessions.
 */
class MetricSampleBatchBuffer(
    private val batchSize: Int = DEFAULT_BATCH_SIZE,
    private val onFlush: suspend (List<MetricSample>) -> Unit,
) {
    private val mutex = Mutex()
    private val pending = ArrayList<MetricSample>(batchSize)

    init {
        require(batchSize > 0) { "batchSize must be positive" }
    }

    /**
     * Appends a single [sample] and flushes automatically when [batchSize] is reached.
     */
    suspend fun append(sample: MetricSample) {
        val toFlush: List<MetricSample>? =
            mutex.withLock {
                pending.add(sample)
                if (pending.size >= batchSize) {
                    pending.toList().also { pending.clear() }
                } else {
                    null
                }
            }
        if (toFlush != null) {
            onFlush(toFlush)
        }
    }

    /**
     * Appends all [samples] and flushes whenever the buffer reaches [batchSize].
     */
    suspend fun appendAll(samples: List<MetricSample>) {
        if (samples.isEmpty()) return
        val toFlush: List<MetricSample>? =
            mutex.withLock {
                pending.addAll(samples)
                if (pending.size >= batchSize) {
                    pending.toList().also { pending.clear() }
                } else {
                    null
                }
            }
        if (toFlush != null) {
            onFlush(toFlush)
        }
    }

    /**
     * Flushes any buffered samples immediately (e.g., on pause, segment split, or workout completion).
     */
    suspend fun flush(): Int {
        val toFlush: List<MetricSample> =
            mutex.withLock {
                if (pending.isEmpty()) {
                    emptyList()
                } else {
                    pending.toList().also { pending.clear() }
                }
            }
        if (toFlush.isNotEmpty()) {
            onFlush(toFlush)
        }
        return toFlush.size
    }

    /**
     * Returns the current number of buffered samples awaiting flush.
     */
    suspend fun pendingCount(): Int = mutex.withLock { pending.size }

    companion object {
        const val DEFAULT_BATCH_SIZE = 20
    }
}

/**
 * Downsamples dense telemetry series in O(N) time while preserving exact first/last points
 * and bucket min/max extrema so chart peaks and valleys are never clipped.
 */
class TelemetryDownsampler private constructor() {
    companion object {
        const val DEFAULT_MAX_POINTS = 300
        private const val MIN_ENDPOINT_COUNT = 2
        private const val POINTS_PER_BUCKET = 2

        fun downsample(
            samples: List<MetricSample>,
            maxPoints: Int = DEFAULT_MAX_POINTS,
        ): List<MetricSample> {
            require(maxPoints >= MIN_ENDPOINT_COUNT) { "maxPoints must be at least 2" }
            if (samples.size <= maxPoints) {
                return samples
            }

            val first = samples.first()
            val last = samples.last()
            val interiorCount = samples.size - MIN_ENDPOINT_COUNT
            val bucketBudget = ((maxPoints - MIN_ENDPOINT_COUNT) / POINTS_PER_BUCKET).coerceAtLeast(1)
            val result = ArrayList<MetricSample>(maxPoints)
            result.add(first)

            for (bucketIndex in 0 until bucketBudget) {
                val startIdx = 1 + (bucketIndex.toLong() * interiorCount / bucketBudget).toInt()
                val endIdx = 1 + ((bucketIndex + 1).toLong() * interiorCount / bucketBudget).toInt()
                if (startIdx < endIdx) {
                    appendBucketExtrema(samples, startIdx, endIdx, result)
                }
            }

            result.add(last)
            return result
        }

        private fun appendBucketExtrema(
            samples: List<MetricSample>,
            startIdx: Int,
            endIdx: Int,
            out: MutableList<MetricSample>,
        ) {
            var minIdx = startIdx
            var maxIdx = startIdx
            for (idx in (startIdx + 1) until endIdx) {
                val value = samples[idx].numericValue
                if (value < samples[minIdx].numericValue) {
                    minIdx = idx
                }
                if (value > samples[maxIdx].numericValue) {
                    maxIdx = idx
                }
            }
            if (minIdx == maxIdx) {
                out.add(samples[minIdx])
            } else if (minIdx < maxIdx) {
                out.add(samples[minIdx])
                out.add(samples[maxIdx])
            } else {
                out.add(samples[maxIdx])
                out.add(samples[minIdx])
            }
        }
    }
}
