package com.fitbud.core.ble.proform

/**
 * Telemetry decoded from ProForm 750R multi-packet iFIT responses (`FE 02 32 04` and `FE 02 21 03`).
 */
data class ProForm750rTelemetry(
    val cadenceSpm: Double? = null,
    val strokeCount: Int? = null,
    val paceSecondsPer500m: Int? = null,
    val speedMps: Double? = null,
)

/**
 * Reassembles 20-byte ProForm 750R iFIT continuation fragments matching
 * QDomyos-Zwift `ProformRowerTelemetryParser` (commit `ae134852`).
 */
class ProForm750rTelemetryParser {
    private val body = ArrayList<Byte>(STROKE_RESPONSE_LEN)
    private var expectedLength = 0
    private var expectedPackets = 0
    private var receivedPackets = 0

    fun reset() {
        body.clear()
        expectedLength = 0
        expectedPackets = 0
        receivedPackets = 0
    }

    fun consumeFragment(fragment: ByteArray): ProForm750rTelemetry? {
        if (fragment.size != PACKET_SIZE) {
            reset()
            return null
        }
        val first = u8(fragment, HDR_MAGIC_IDX)
        val second = u8(fragment, HDR_VERSION_IDX)
        return when {
            first == HDR_MAGIC && second == HDR_VERSION -> {
                startFrame(u8(fragment, HDR_LEN_IDX), u8(fragment, HDR_PACKETS_IDX))
                null
            }
            appendContinuation(first, second, fragment) && receivedPackets == expectedPackets ->
                finishCompletedFrame()
            else -> null
        }
    }

    private fun finishCompletedFrame(): ProForm750rTelemetry? {
        val completeLength = expectedLength
        val response = body.toByteArray()
        reset()
        return if (response.size == completeLength && response.size >= MIN_RESPONSE_LEN) {
            decodeCompletedBody(response)
        } else {
            null
        }
    }

    private fun startFrame(
        len: Int,
        packets: Int,
    ) {
        reset()
        val isStrokeHdr = len == STROKE_RESPONSE_LEN && packets == STROKE_PACKET_COUNT
        val isPaceHdr = len == PACE_RESPONSE_LEN && packets == PACE_PACKET_COUNT
        if (isStrokeHdr || isPaceHdr) {
            expectedLength = len
            expectedPackets = packets
            receivedPackets = 1
        }
    }

    private fun appendContinuation(
        first: Int,
        second: Int,
        fragment: ByteArray,
    ): Boolean {
        val appended =
            when {
                expectedLength == 0 || receivedPackets == 0 -> false
                first == receivedPackets - 1 &&
                    second == CHUNK_PAYLOAD_LEN &&
                    receivedPackets < expectedPackets -> appendMiddle(fragment)
                first == EOF_MARKER && receivedPackets + 1 == expectedPackets -> appendFinal(second, fragment)
                else -> false
            }
        if (!appended) {
            reset()
        }
        return appended
    }

    private fun appendMiddle(fragment: ByteArray): Boolean {
        val valid = body.size + CHUNK_PAYLOAD_LEN <= expectedLength
        if (valid) {
            for (idx in CHUNK_HEADER_LEN until PACKET_SIZE) {
                body.add(fragment[idx])
            }
            receivedPackets += 1
        }
        return valid
    }

    private fun appendFinal(
        finalLength: Int,
        fragment: ByteArray,
    ): Boolean {
        val remaining = expectedLength - body.size
        val valid = finalLength in 1..CHUNK_PAYLOAD_LEN && finalLength == remaining
        if (valid) {
            for (idx in CHUNK_HEADER_LEN until CHUNK_HEADER_LEN + finalLength) {
                body.add(fragment[idx])
            }
            receivedPackets += 1
        }
        return valid
    }

    private fun decodeCompletedBody(response: ByteArray): ProForm750rTelemetry? {
        if (!hasValidChecksum(response)) {
            return null
        }
        return when {
            response.size == STROKE_RESPONSE_LEN && matchesPrefix(response, STROKE_PREFIX) ->
                ProForm750rTelemetry(
                    cadenceSpm = u8(response, STROKE_CADENCE_IDX).toDouble(),
                    strokeCount = u16Le(response, STROKE_COUNT_LO_IDX, STROKE_COUNT_HI_IDX),
                )
            response.size == PACE_RESPONSE_LEN && matchesPrefix(response, PACE_PREFIX) -> {
                val pace = u16Le(response, PACE_LO_IDX, PACE_HI_IDX)
                ProForm750rTelemetry(
                    paceSecondsPer500m = pace,
                    speedMps = if (pace > 0) METERS_PER_500M / pace else 0.0,
                )
            }
            else -> null
        }
    }

    companion object {
        private const val PACKET_SIZE = 20
        private const val CHUNK_HEADER_LEN = 2
        private const val CHUNK_PAYLOAD_LEN = 18
        private const val MIN_RESPONSE_LEN = 2
        private const val HDR_MAGIC_IDX = 0
        private const val HDR_VERSION_IDX = 1
        private const val HDR_LEN_IDX = 2
        private const val HDR_PACKETS_IDX = 3
        private const val HDR_MAGIC = 0xFE
        private const val HDR_VERSION = 0x02
        private const val EOF_MARKER = 0xFF
        private const val BYTE_MASK = 0xFF
        private const val SHIFT_8 = 8
        private const val CHECKSUM_START_IDX = 4
        private const val STROKE_RESPONSE_LEN = 50
        private const val STROKE_PACKET_COUNT = 4
        private const val STROKE_COUNT_LO_IDX = 46
        private const val STROKE_COUNT_HI_IDX = 47
        private const val STROKE_CADENCE_IDX = 48
        private const val PACE_RESPONSE_LEN = 33
        private const val PACE_PACKET_COUNT = 3
        private const val PACE_LO_IDX = 27
        private const val PACE_HI_IDX = 28
        private const val METERS_PER_500M = 500.0

        private val STROKE_PREFIX =
            intArrayOf(0x01, 0x04, 0x02, 0x2E, 0x14, 0x2E, 0x02, 0x02)
        private val PACE_PREFIX =
            intArrayOf(0x01, 0x04, 0x02, 0x1D, 0x14, 0x1D, 0x02, 0x02)

        private fun hasValidChecksum(response: ByteArray): Boolean {
            var sum = 0
            for (idx in CHECKSUM_START_IDX until response.lastIndex) {
                sum += u8(response, idx)
            }
            return (sum and BYTE_MASK) == u8(response, response.lastIndex)
        }

        private fun matchesPrefix(
            response: ByteArray,
            prefix: IntArray,
        ): Boolean = prefix.indices.all { idx -> u8(response, idx) == prefix[idx] }

        private fun u8(
            bytes: ByteArray,
            idx: Int,
        ): Int = bytes[idx].toInt() and BYTE_MASK

        private fun u16Le(
            bytes: ByteArray,
            loIdx: Int,
            hiIdx: Int,
        ): Int = u8(bytes, loIdx) or (u8(bytes, hiIdx) shl SHIFT_8)
    }
}
