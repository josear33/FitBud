package com.fitbud.core.ble

import com.fitbud.core.ble.ifit.BleCommandQueue
import com.fitbud.core.ble.ifit.BleGattChunkWriter
import com.fitbud.core.ble.ifit.BleWriteMode
import com.fitbud.core.ble.ifit.IfitControllerState
import com.fitbud.core.ble.ifit.IfitFrameCodec
import com.fitbud.core.ble.ifit.ProFormResistanceController
import com.fitbud.core.ble.ifit.ProFormRowerProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IfitResistanceControlTest {
    private class FakeGattChunkWriter(
        private val callbackScope: CoroutineScope,
        private val mode: BleWriteMode = BleWriteMode.WRITE_WITH_RESPONSE,
        private val simulatedWriteLatencyMs: Long = 10L,
        private val neverRespond: Boolean = false,
    ) : BleGattChunkWriter {
        val writtenChunks = mutableListOf<ByteArray>()

        override fun writeMode(): BleWriteMode = mode

        override fun writeChunk(
            chunk: ByteArray,
            writeMode: BleWriteMode,
            onWriteResult: (Boolean) -> Unit,
        ): Boolean {
            writtenChunks.add(chunk.copyOf())
            if (!neverRespond && writeMode == BleWriteMode.WRITE_WITH_RESPONSE) {
                callbackScope.launch {
                    delay(simulatedWriteLatencyMs)
                    onWriteResult(true)
                }
            }
            return true
        }
    }

    @Test
    fun `ca1 wrapAndChunk wraps 18-byte payload into two zero-padded 20-byte chunks`() {
        val payload = ByteArray(18) { index -> (index + 1).toByte() }
        val chunks = IfitFrameCodec.wrapAndChunk(payload)

        assertEquals(2, chunks.size)
        assertEquals(20, chunks[0].size)
        assertEquals(20, chunks[1].size)
        assertArrayEquals(
            byteArrayOf(0xFE.toByte(), 0x02, 18, 2),
            chunks[0].sliceArray(0..3),
        )
        assertArrayEquals(payload.sliceArray(0..15), chunks[0].sliceArray(4..19))
        assertArrayEquals(payload.sliceArray(16..17), chunks[1].sliceArray(0..1))
        assertTrue((2 until 20).all { chunks[1][it] == 0x00.toByte() })
    }

    @Test
    fun `ca2 calculateChecksum sums unsigned bytes and truncates overflow to 8 bits`() {
        val noOverflow = byteArrayOf(0x10, 0x20, 0x30)
        assertEquals(0x60.toByte(), IfitFrameCodec.calculateChecksum(noOverflow))

        val overflow = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x04)
        assertEquals(0x02.toByte(), IfitFrameCodec.calculateChecksum(overflow))

        for (level in 1..24) {
            val frames = IfitFrameCodec.buildSetResistanceFrames(level)
            assertEquals(2, frames.size)
            assertEquals(4, frames[0].size)
            val dataFrame = frames[1]
            assertEquals(20, dataFrame.size)
            val expectedChk = IfitFrameCodec.calculateChecksum(dataFrame.sliceArray(6..13))
            assertEquals(expectedChk, dataFrame[14])
        }
    }

    @Test
    fun `ca3 resistance level clamps safely to range 1 to 24 without throwing`() {
        val lowFrames = IfitFrameCodec.buildSetResistanceFrames(0)
        val minFrames = IfitFrameCodec.buildSetResistanceFrames(1)
        assertArrayEquals(minFrames[0], lowFrames[0])
        assertArrayEquals(minFrames[1], lowFrames[1])

        val highFrames = IfitFrameCodec.buildSetResistanceFrames(30)
        val maxFrames = IfitFrameCodec.buildSetResistanceFrames(24)
        assertArrayEquals(maxFrames[0], highFrames[0])
        assertArrayEquals(maxFrames[1], highFrames[1])

        assertEquals(24, IfitFrameCodec.buildHandshakeFrames().flatten().size)
    }

    @Test
    fun `ca4 concurrent setResistance calls serialize cleanly without chunk interleaving`() =
        runTest {
            val writer = FakeGattChunkWriter(callbackScope = this, mode = BleWriteMode.WRITE_WITH_RESPONSE)
            val queue = BleCommandQueue(writer = writer, writeTimeoutMs = 1_000L)
            val controller =
                ProFormResistanceController(
                    commandQueue = queue,
                    debounceMs = 0L,
                    handshakeStepDelayMs = 0L,
                    resistanceRxWaitMs = 0L,
                )
            assertTrue(controller.initializeHandshake().isSuccess)
            val afterHandshakeCount = writer.writtenChunks.size

            val jobs =
                listOf(
                    async { controller.setResistance(5) },
                    async { controller.setResistance(10) },
                )
            val results = jobs.awaitAll()
            assertTrue(results.all { it.isSuccess })

            val resistanceWrites = writer.writtenChunks.drop(afterHandshakeCount)
            assertEquals(4, resistanceWrites.size)
            val unlock = byteArrayOf(0xFE.toByte(), 0x02, 0x0D, 0x02)
            assertArrayEquals(unlock, resistanceWrites[0])
            assertEquals(0xF9.toByte(), resistanceWrites[1][11])
            assertArrayEquals(unlock, resistanceWrites[2])
            assertEquals(0x1C.toByte(), resistanceWrites[3][11])
        }

    @Test
    fun `ca5 setResistance fails before handshake ready and succeeds after handshake plus 250ms debounce`() =
        runTest {
            val writer = FakeGattChunkWriter(callbackScope = this, mode = BleWriteMode.WRITE_NO_RESPONSE)
            val queue = BleCommandQueue(writer = writer, noResponseDelayMs = 5L)
            val controller =
                ProFormResistanceController(
                    commandQueue = queue,
                    debounceMs = 250L,
                    handshakeStepDelayMs = 0L,
                    resistanceRxWaitMs = 0L,
                )

            assertEquals(IfitControllerState.Idle, controller.state.value)
            val preHandshakeResult = controller.setResistance(8)
            assertTrue(preHandshakeResult.isFailure)
            assertEquals(0, writer.writtenChunks.size)

            assertTrue(controller.initializeHandshake().isSuccess)
            assertEquals(IfitControllerState.Ready, controller.state.value)
            val afterHandshakeCount = writer.writtenChunks.size
            assertEquals(24, afterHandshakeCount)

            val first = launch { controller.setResistance(4) }
            delay(50L)
            val second = launch { controller.setResistance(16) }
            first.join()
            second.join()

            val postDebounceWrites = writer.writtenChunks.drop(afterHandshakeCount)
            assertEquals(2, postDebounceWrites.size)
            assertEquals(0xE0.toByte(), postDebounceWrites[1][11])
        }

    @Test
    fun `ble command queue enforces 1000ms write timeout when gatt callback stalls`() =
        runTest {
            val stalledWriter =
                FakeGattChunkWriter(
                    callbackScope = this,
                    mode = BleWriteMode.WRITE_WITH_RESPONSE,
                    neverRespond = true,
                )
            val queue = BleCommandQueue(writer = stalledWriter, writeTimeoutMs = 1_000L)
            val result = queue.enqueueFrames(IfitFrameCodec.buildSetResistanceFrames(5))
            assertTrue(result.isFailure)
        }

    private class ScriptedGattWriter(
        private val callbackScope: CoroutineScope,
        private val responses: ArrayDeque<List<ByteArray>>,
        private val onEofPacket: (List<ByteArray>) -> Unit,
    ) : BleGattChunkWriter {
        val sent = mutableListOf<ByteArray>()

        override fun writeMode(): BleWriteMode = BleWriteMode.WRITE_WITH_RESPONSE

        override fun writeChunk(
            chunk: ByteArray,
            writeMode: BleWriteMode,
            onWriteResult: (Boolean) -> Unit,
        ): Boolean {
            sent.add(chunk.copyOf())
            callbackScope.launch {
                delay(2L)
                onWriteResult(true)
                if ((chunk[0].toInt() and 0xFF) == 0xFF && responses.isNotEmpty()) {
                    onEofPacket(responses.removeFirst())
                }
            }
            return true
        }
    }

    private fun ackPacket(
        cmd: Int,
        status: Int,
        chk: Int,
    ): ByteArray =
        byteArrayOf(
            0xFF.toByte(),
            0x09,
            0x01,
            0x04,
            0x02,
            0x05,
            0x14,
            0x05,
            cmd.toByte(),
            status.toByte(),
            chk.toByte(),
        ) + ByteArray(9)

    @Test
    fun `negotiation auto-selects 750R after DEFAULT and SPORT_RL 0x90 rejections`() =
        runTest {
            lateinit var queueRef: BleCommandQueue
            val responses = ArrayDeque<List<ByteArray>>()
            val scriptWriter = ScriptedGattWriter(this, responses) { pkts -> pkts.forEach(queueRef::onRxPacket) }
            queueRef = BleCommandQueue(writer = scriptWriter, writeTimeoutMs = 1_000L)

            val rej90 = ackPacket(cmd = 0x90, status = 0x04, chk = 0xAD)
            val ok90 = ackPacket(cmd = 0x90, status = 0x02, chk = 0xAB)
            val hdr = byteArrayOf(0xFE.toByte(), 0x02, 0x09, 0x02) + ByteArray(16)

            // 6 discovery ACKs + rejected DEFAULT/SPORT_RL + accepted 750R (header must NOT unblock early)
            repeat(6) { responses.addLast(listOf(hdr, ok90)) }
            responses.addLast(listOf(hdr, rej90))
            responses.addLast(listOf(hdr, rej90))
            responses.addLast(listOf(hdr, ok90))

            val controller = ProFormResistanceController(queueRef, debounceMs = 0L, handshakeStepDelayMs = 1L, 0L)
            assertTrue(controller.initializeHandshake().isSuccess)
            assertEquals(IfitControllerState.Ready, controller.state.value)
            assertEquals(ProFormRowerProfile.ROWER_750R, controller.activeProfile.value)

            val resWritesBefore = scriptWriter.sent.size
            assertTrue(controller.setResistance(6).isSuccess)
            val written750r = scriptWriter.sent.drop(resWritesBefore).last()
            assertEquals(0xBF.toByte(), written750r[11])
            assertEquals(0x09.toByte(), written750r[12])
        }

    @Test
    fun `all built-in 0x90 rejections enter ReadOnlyUnauthorized while keeping polling active`() =
        runTest {
            lateinit var queueRef: BleCommandQueue
            val responses = ArrayDeque<List<ByteArray>>()
            val scriptWriter = ScriptedGattWriter(this, responses) { pkts -> pkts.forEach(queueRef::onRxPacket) }
            queueRef = BleCommandQueue(writer = scriptWriter, writeTimeoutMs = 1_000L)

            val rej90 = ackPacket(cmd = 0x90, status = 0x04, chk = 0xAD)
            val ok90 = ackPacket(cmd = 0x90, status = 0x02, chk = 0xAB)
            repeat(6) { responses.addLast(listOf(ok90)) }
            repeat(3) { responses.addLast(listOf(rej90)) }

            val controller = ProFormResistanceController(queueRef, debounceMs = 0L, handshakeStepDelayMs = 1L, 0L)
            assertTrue(controller.initializeHandshake().isSuccess)
            assertTrue(controller.state.value is IfitControllerState.ReadOnlyUnauthorized)
            assertTrue(controller.setResistance(5).isFailure)
            assertTrue(controller.sendPollGroup(0).isSuccess)
            assertFalse(controller.state.value is IfitControllerState.Ready)
        }

    @Test
    fun `custom 36-byte activation key wraps valid checksum and unlocks console`() =
        runTest {
            lateinit var queueRef: BleCommandQueue
            val writer =
                object : BleGattChunkWriter {
                    val sent = mutableListOf<ByteArray>()

                    override fun writeMode(): BleWriteMode = BleWriteMode.WRITE_WITH_RESPONSE

                    override fun writeChunk(
                        chunk: ByteArray,
                        writeMode: BleWriteMode,
                        onWriteResult: (Boolean) -> Unit,
                    ): Boolean {
                        sent.add(chunk.copyOf())
                        launch {
                            delay(2L)
                            onWriteResult(true)
                            if ((chunk[0].toInt() and 0xFF) == 0xFF) {
                                val ok90 =
                                    byteArrayOf(
                                        0xFF.toByte(),
                                        0x09,
                                        0x01,
                                        0x04,
                                        0x02,
                                        0x05,
                                        0x14,
                                        0x05,
                                        0x90.toByte(),
                                        0x02,
                                        0xAB.toByte(),
                                    ) + ByteArray(9)
                                queueRef.onRxPacket(ok90)
                            }
                        }
                        return true
                    }
                }
            queueRef = BleCommandQueue(writer = writer, writeTimeoutMs = 1_000L)
            val controller =
                ProFormResistanceController(
                    commandQueue = queueRef,
                    debounceMs = 0L,
                    handshakeStepDelayMs = 1L,
                    resistanceRxWaitMs = 0L,
                )
            val default36ByteKeyHex =
                "0701ede8e9e8f5f009001d283948556099b0adc8e908557089a0fd085968b5c098020000"
            controller.setCustomActivationCode(default36ByteKeyHex)
            assertTrue(controller.initializeHandshake().isSuccess)
            assertEquals(IfitControllerState.Ready, controller.state.value)
            val enableHdrIdx =
                writer.sent.indexOfFirst { frame ->
                    frame.contentEquals(byteArrayOf(0xFE.toByte(), 0x02, 0x2C, 0x04))
                }
            assertTrue(enableHdrIdx >= 0)
            assertEquals(0x55.toByte(), writer.sent[enableHdrIdx + 3][9])
        }

    @Test
    fun `non-locking post-enable sequence clears pause bit and accepts multi-fragment 0x90 reply`() =
        runTest {
            val steps =
                com.fitbud.core.ble.ifit.IfitRowerFrameProvider
                    .postEnableHandshakeSteps(ProFormRowerProfile.DEFAULT)
            assertEquals(3, steps.size)
            val flatHex =
                steps.flatMap { it.frames }.map { frame ->
                    frame.joinToString("") { "%02X".format(it) }
                }
            assertFalse(flatHex.any { it.contains("800100B6") })
            assertFalse(flatHex.any { it.contains("1001004A") })
            assertTrue(flatHex.any { it.startsWith("FF0500800000B5") })
            assertTrue(flatHex.any { it.startsWith("FF100204020C140C02050000000010000037") })

            lateinit var queueRef: BleCommandQueue
            val responses = ArrayDeque<List<ByteArray>>()
            val scriptWriter = ScriptedGattWriter(this, responses) { pkts -> pkts.forEach(queueRef::onRxPacket) }
            queueRef = BleCommandQueue(writer = scriptWriter, writeTimeoutMs = 1_000L)

            val okAck = ackPacket(cmd = 0x02, status = 0x02, chk = 0x2F)
            val multiFragmentReply90 = ByteArray(20).also { it[0] = 0xFF.toByte() }
            repeat(6) { responses.addLast(listOf(okAck)) }
            responses.addLast(listOf(multiFragmentReply90))
            responses.addLast(listOf(okAck))
            responses.addLast(listOf(okAck))

            val controller = ProFormResistanceController(queueRef, debounceMs = 0L, handshakeStepDelayMs = 1L, 0L)
            assertTrue(controller.initializeHandshake().isSuccess)
            assertEquals(IfitControllerState.Ready, controller.state.value)
            assertEquals(ProFormRowerProfile.DEFAULT, controller.activeProfile.value)

            val lvl2Frames = IfitFrameCodec.buildSetResistanceFrames(2, ProFormRowerProfile.DEFAULT)
            assertEquals(0x17.toByte(), lvl2Frames[1][11])
            assertEquals(0x03.toByte(), lvl2Frames[1][12])
        }
}
