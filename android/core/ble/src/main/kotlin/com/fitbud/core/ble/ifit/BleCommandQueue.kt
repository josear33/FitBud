package com.fitbud.core.ble.ifit

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

enum class BleWriteMode {
    WRITE_NO_RESPONSE,
    WRITE_WITH_RESPONSE,
}

/**
 * Abstraction over Android `BluetoothGatt` / Nordic `BleManager` TX writes on `0x1534`.
 */
interface BleGattChunkWriter {
    fun writeMode(): BleWriteMode

    fun writeChunk(
        chunk: ByteArray,
        writeMode: BleWriteMode,
        onWriteResult: (Boolean) -> Unit,
    ): Boolean
}

/**
 * Serialized FIFO BLE command queue backed by a Coroutine [Mutex] and [CompletableDeferred]
 * write-callback synchronization with a configurable per-chunk timeout (`1000 ms` default).
 * RX waiters resolve only on EOF packets (`bytes[0] == 0xFF`) armed before the final chunk.
 */
class BleCommandQueue(
    private val writer: BleGattChunkWriter,
    private val writeTimeoutMs: Long = DEFAULT_WRITE_TIMEOUT_MS,
    private val noResponseDelayMs: Long = DEFAULT_NO_RESPONSE_DELAY_MS,
) {
    private val queueMutex = Mutex()

    @Volatile
    private var pendingRxWaiter: CompletableDeferred<ByteArray?>? = null

    suspend fun enqueueFrames(
        frames: List<ByteArray>,
        postFrameDelayMs: Long = 0L,
        waitForRxMs: Long = 0L,
    ): Result<Unit> =
        enqueueFramesAndAwaitRx(
            frames = frames,
            postFrameDelayMs = postFrameDelayMs,
            waitForRxMs = waitForRxMs,
        ).map { Unit }

    suspend fun enqueueFramesAndAwaitRx(
        frames: List<ByteArray>,
        postFrameDelayMs: Long = 0L,
        waitForRxMs: Long = 0L,
    ): Result<ByteArray?> =
        queueMutex.withLock {
            runCatching {
                var rxWaiter: CompletableDeferred<ByteArray?>? = null
                try {
                    frames.forEachIndexed { idx, frame ->
                        if (idx == frames.lastIndex && waitForRxMs > 0L) {
                            rxWaiter = CompletableDeferred<ByteArray?>().also { pendingRxWaiter = it }
                        }
                        writeSingleChunk(frame)
                        if (postFrameDelayMs > 0L) {
                            delay(postFrameDelayMs)
                        }
                    }
                    if (rxWaiter != null && waitForRxMs > 0L) {
                        withTimeoutOrNull(waitForRxMs) { rxWaiter.await() }
                    } else {
                        null
                    }
                } finally {
                    pendingRxWaiter = null
                }
            }
        }

    fun onRxPacket(bytes: ByteArray) {
        if (bytes.isNotEmpty() && (bytes[0].toInt() and BYTE_MASK) == EOF_PACKET_MARKER) {
            pendingRxWaiter?.complete(bytes.copyOf())
        }
    }

    fun onRxNotification() {
        pendingRxWaiter?.complete(null)
    }

    private suspend fun writeSingleChunk(chunk: ByteArray) {
        val mode = writer.writeMode()
        if (mode == BleWriteMode.WRITE_NO_RESPONSE) {
            val started = writer.writeChunk(chunk, mode) {}
            check(started) { "BLE GATT writeChunk (NO_RESPONSE) was rejected locally." }
            delay(noResponseDelayMs)
        } else {
            val completion = CompletableDeferred<Boolean>()
            val started = writer.writeChunk(chunk, mode) { success -> completion.complete(success) }
            check(started) { "BLE GATT writeChunk (WITH_RESPONSE) was rejected locally." }
            val result = withTimeoutOrNull(writeTimeoutMs) { completion.await() }
            check(result == true) {
                if (result == null) {
                    "BLE write timeout after ${writeTimeoutMs}ms on chunk."
                } else {
                    "BLE GATT write failed callback."
                }
            }
        }
    }

    companion object {
        const val DEFAULT_WRITE_TIMEOUT_MS = 1_000L
        const val DEFAULT_NO_RESPONSE_DELAY_MS = 50L
        private const val BYTE_MASK = 0xFF
        private const val EOF_PACKET_MARKER = 0xFF
    }
}
