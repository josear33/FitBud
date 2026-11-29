package com.fitbud.core.domain.model

@JvmInline
value class SessionId(val value: String)

@JvmInline
value class DeviceId(val value: String)

@JvmInline
value class SampleId(val value: String)

@JvmInline
value class SegmentId(val value: String)

data class SampleTimestamp(
    val monotonicNanos: Long,
    val wallClockUtcEpochMillis: Long,
)

fun interface MonotonicClock {
    fun nowNanos(): Long
}
