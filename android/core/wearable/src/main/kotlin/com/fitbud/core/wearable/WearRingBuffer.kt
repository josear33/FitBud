package com.fitbud.core.wearable

class WearRingBuffer(
    private val maxCapacity: Int = DEFAULT_MAX_CAPACITY,
) {
    init {
        require(maxCapacity > 0) { "maxCapacity must be > 0." }
    }

    private val queue = ArrayDeque<BatchSamplePayload>(maxCapacity)

    fun size(): Int = queue.size

    fun enqueue(sample: BatchSamplePayload) {
        if (queue.size >= maxCapacity) {
            queue.removeFirst()
        }
        queue.addLast(sample)
    }

    fun peekBatch(maxBatchSize: Int = DEFAULT_BATCH_SIZE): List<BatchSamplePayload> =
        queue.take(maxBatchSize.coerceAtLeast(0))

    fun acknowledgeSent(count: Int) {
        repeat(count.coerceAtMost(queue.size)) {
            queue.removeFirst()
        }
    }

    companion object {
        const val DEFAULT_MAX_CAPACITY = 600
        const val DEFAULT_BATCH_SIZE = 50
    }
}
