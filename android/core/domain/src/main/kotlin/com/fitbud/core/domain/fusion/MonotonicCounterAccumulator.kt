package com.fitbud.core.domain.fusion

import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionState

data class CounterResetDetected(
    val sourceDeviceId: DeviceId,
    val metricType: MetricType,
    val previousRawValue: Double,
    val newRawValue: Double,
    val timestamp: SampleTimestamp,
)

data class AccumulatorUpdateResult(
    val sessionTotal: Double,
    val deltaApplied: Double,
    val resetEvent: CounterResetDetected? = null,
)

class MonotonicCounterAccumulator(
    val metricType: MetricType,
) {
    private data class SourceState(
        var isInitialized: Boolean = false,
        var lastRawValue: Double = 0.0,
    )

    private var sessionTotal: Double = 0.0
    private val sourceStates = mutableMapOf<DeviceId, SourceState>()

    fun currentTotal(): Double = sessionTotal

    fun recordSample(
        sourceDeviceId: DeviceId,
        rawValue: Double,
        sessionState: SessionState,
        timestamp: SampleTimestamp,
        isTitularSource: Boolean = true,
    ): AccumulatorUpdateResult {
        val state = sourceStates.getOrPut(sourceDeviceId) { SourceState() }
        val delta: Double
        var resetEvent: CounterResetDetected? = null

        when (sessionState) {
            SessionState.Preparing, is SessionState.Paused -> {
                state.lastRawValue = rawValue
                delta = 0.0
            }

            SessionState.Active -> {
                if (!state.isInitialized) {
                    state.isInitialized = true
                    state.lastRawValue = rawValue
                    delta = 0.0
                } else if (rawValue >= state.lastRawValue) {
                    val increment = rawValue - state.lastRawValue
                    state.lastRawValue = rawValue
                    delta = if (isTitularSource) increment else 0.0
                } else {
                    val previousRaw = state.lastRawValue
                    val increment = if (rawValue >= 0.0) rawValue else 0.0
                    state.lastRawValue = rawValue
                    delta = if (isTitularSource) increment else 0.0
                    resetEvent =
                        CounterResetDetected(
                            sourceDeviceId = sourceDeviceId,
                            metricType = metricType,
                            previousRawValue = previousRaw,
                            newRawValue = rawValue,
                            timestamp = timestamp,
                        )
                }
            }

            SessionState.Completed, SessionState.Discarded -> {
                delta = 0.0
            }
        }

        sessionTotal += delta
        return AccumulatorUpdateResult(
            sessionTotal = sessionTotal,
            deltaApplied = delta,
            resetEvent = resetEvent,
        )
    }
}
