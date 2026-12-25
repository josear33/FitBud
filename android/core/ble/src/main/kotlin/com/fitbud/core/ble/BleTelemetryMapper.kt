package com.fitbud.core.ble

import com.fitbud.core.ble.ftms.FtmsRowerData
import com.fitbud.core.ble.proform.ProForm750rTelemetry
import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import java.security.MessageDigest

enum class BleMachineProtocol {
    PROFORM_SPORT_RL,
    FTMS,
    HEART_RATE_STRAP_180D,
}

/**
 * Produces non-reversible anonymized [DeviceId] hashes from hardware MAC addresses
 * so raw MACs are never logged or stored in plain domain/analytics records.
 */
object BleDeviceIdHasher {
    private const val HEX_CHARS_COUNT = 16
    private const val PREFIX = "ble_"

    fun hashAddress(address: String): DeviceId {
        val digest =
            MessageDigest
                .getInstance("SHA-256")
                .digest(address.uppercase().toByteArray(Charsets.UTF_8))
        val hex =
            digest
                .joinToString(separator = "") { byte -> "%02x".format(byte) }
                .take(HEX_CHARS_COUNT)
        return DeviceId("$PREFIX$hex")
    }
}

/**
 * Converts decoded ProForm Sport RL (`PROTO-0002`) and FTMS (`PROTO-0001`) frames
 * into canonical domain [MetricSample] instances.
 */
object BleTelemetryMapper {
    fun fromProForm(
        rx: ProFormRxResult,
        sessionId: SessionId,
        deviceId: DeviceId,
        timestamp: SampleTimestamp,
    ): List<MetricSample> {
        val samples = mutableListOf<MetricSample>()
        when (rx) {
            is ProFormRxResult.TypeA -> {
                samples.addSample(sessionId, deviceId, MetricType.CADENCE, rx.cadenceSpm, timestamp)
                if (rx.speedMps > 0.0) {
                    samples.addSample(sessionId, deviceId, MetricType.SPEED, rx.speedMps, timestamp)
                }
            }

            is ProFormRxResult.TypeB -> {
                samples.addSample(sessionId, deviceId, MetricType.RESISTANCE_LEVEL, rx.resistanceLevel, timestamp)
                samples.addSample(sessionId, deviceId, MetricType.POWER, rx.powerWatts, timestamp)
                samples.addSample(sessionId, deviceId, MetricType.DISTANCE, rx.distanceMeters, timestamp)
            }

            is ProFormRxResult.Ack, is ProFormRxResult.Ignored, ProFormRxResult.InvalidLength -> Unit
        }
        return samples
    }

    fun fromProForm750r(
        telemetry: ProForm750rTelemetry,
        sessionId: SessionId,
        deviceId: DeviceId,
        timestamp: SampleTimestamp,
    ): List<MetricSample> {
        val samples = mutableListOf<MetricSample>()
        telemetry.cadenceSpm?.let {
            samples.addSample(sessionId, deviceId, MetricType.CADENCE, it, timestamp)
        }
        telemetry.strokeCount?.let {
            samples.addSample(sessionId, deviceId, MetricType.STROKE_COUNT, it.toDouble(), timestamp)
        }
        telemetry.speedMps?.takeIf { it > 0.0 }?.let {
            samples.addSample(sessionId, deviceId, MetricType.SPEED, it, timestamp)
        }
        return samples
    }

    fun fromFtmsRower(
        data: FtmsRowerData,
        sessionId: SessionId,
        deviceId: DeviceId,
        timestamp: SampleTimestamp,
    ): List<MetricSample> {
        val samples = mutableListOf<MetricSample>()
        data.strokeRateSpm?.let { samples.addSample(sessionId, deviceId, MetricType.CADENCE, it, timestamp) }
        data.strokeCount?.let {
            samples.addSample(sessionId, deviceId, MetricType.STROKE_COUNT, it.toDouble(), timestamp)
        }
        data.distanceMeters?.let { samples.addSample(sessionId, deviceId, MetricType.DISTANCE, it, timestamp) }
        data.speedMps?.let { samples.addSample(sessionId, deviceId, MetricType.SPEED, it, timestamp) }
        data.powerWatts?.let { samples.addSample(sessionId, deviceId, MetricType.POWER, it, timestamp) }
        data.resistanceLevel?.let {
            samples.addSample(sessionId, deviceId, MetricType.RESISTANCE_LEVEL, it, timestamp)
        }
        data.totalEnergyKcal?.let { samples.addSample(sessionId, deviceId, MetricType.ENERGY_KCAL, it, timestamp) }
        data.heartRateBpm?.let {
            samples.addSample(sessionId, deviceId, MetricType.HEART_RATE, it.toDouble(), timestamp)
        }
        return samples
    }
}

private fun MutableList<MetricSample>.addSample(
    sessionId: SessionId,
    deviceId: DeviceId,
    metricType: MetricType,
    value: Double,
    timestamp: SampleTimestamp,
) {
    add(
        MetricSample(
            sampleId = SampleId("${sessionId.value}-${deviceId.value}-$metricType-${timestamp.monotonicNanos}"),
            sessionId = sessionId,
            sourceDeviceId = deviceId,
            sourceCategory = DeviceCategory.FITNESS_MACHINE_ROWER,
            metricType = metricType,
            numericValue = value,
            timestamp = timestamp,
        ),
    )
}
