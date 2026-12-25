package com.fitbud.core.ble

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.Context
import android.os.SystemClock
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.MetricType
import com.fitbud.core.domain.model.SampleId
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import no.nordicsemi.android.ble.BleManager
import no.nordicsemi.android.ble.observer.ConnectionObserver
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class HeartRateMeasurement(
    val heartRateBpm: Int,
    val sensorContactDetected: Boolean? = null,
    val energyExpendedKcal: Int? = null,
    val rrIntervalsMillis: List<Double> = emptyList(),
)

/**
 * Pure JVM parser for BLE Heart Rate Measurement (`0x2A37`, service `0x180D`) frames (`PROTO-0001`).
 */
object HeartRateMeasurementParser {
    private const val FLAG_UINT16_FORMAT = 0x01
    private const val FLAG_CONTACT_SUPPORTED = 0x04
    private const val FLAG_CONTACT_DETECTED = 0x02
    private const val FLAG_ENERGY_EXPENDED = 0x08
    private const val FLAG_RR_INTERVAL = 0x10
    private const val MIN_VALID_BPM = 25
    private const val MAX_VALID_BPM = 240
    private const val RR_RESOLUTION_MS = 1000.0 / 1024.0
    private const val UINT16_BYTES = 2

    fun parse(payload: ByteArray): HeartRateMeasurement? {
        val reader = LittleEndianReader(payload)
        val flags = reader.readUInt8()
        val isUint16 = flags != null && (flags and FLAG_UINT16_FORMAT) != 0
        val bpm =
            if (flags == null) {
                null
            } else if (isUint16) {
                reader.readUInt16()
            } else {
                reader.readUInt8()
            }
        return if (flags == null || bpm == null || bpm !in MIN_VALID_BPM..MAX_VALID_BPM) {
            null
        } else {
            val contactDetected =
                if ((flags and FLAG_CONTACT_SUPPORTED) != 0) (flags and FLAG_CONTACT_DETECTED) != 0 else null
            val energyExpended = if ((flags and FLAG_ENERGY_EXPENDED) != 0) reader.readUInt16() else null
            val rrIntervals = if ((flags and FLAG_RR_INTERVAL) != 0) readRrIntervals(reader) else emptyList()
            HeartRateMeasurement(
                heartRateBpm = bpm,
                sensorContactDetected = contactDetected,
                energyExpendedKcal = energyExpended,
                rrIntervalsMillis = rrIntervals,
            )
        }
    }

    private fun readRrIntervals(reader: LittleEndianReader): List<Double> {
        val values = mutableListOf<Double>()
        while (reader.hasRemaining(UINT16_BYTES)) {
            val raw = reader.readUInt16() ?: break
            values.add(raw * RR_RESOLUTION_MS)
        }
        return values
    }
}

/**
 * Concurrent BLE Heart Rate Strap (`0x180D`) client emitting `SENSOR_HEART_RATE_STRAP` samples
 * without logging MAC addresses or raw biometric values (`CONST-0001`).
 */
@Singleton
class HeartRateStrapClient
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val manager = HrmBleManager(context)
        private var activeDeviceId: DeviceId = DeviceId("unknown-hrm")
        private var sessionIdProvider: () -> SessionId = { SessionId("default-session") }

        private val mutableConnectionState =
            MutableStateFlow<DeviceConnectionState>(DeviceConnectionState.Disconnected)
        val connectionState: StateFlow<DeviceConnectionState> = mutableConnectionState.asStateFlow()

        private val mutableHeartRateSamples =
            MutableSharedFlow<MetricSample>(extraBufferCapacity = BUFFER_CAPACITY)
        val heartRateSamples: SharedFlow<MetricSample> = mutableHeartRateSamples.asSharedFlow()

        init {
            manager.connectionObserver =
                object : ConnectionObserver {
                    override fun onDeviceConnecting(device: BluetoothDevice) {
                        mutableConnectionState.value = DeviceConnectionState.Connecting
                    }

                    override fun onDeviceConnected(device: BluetoothDevice) = Unit

                    override fun onDeviceFailedToConnect(
                        device: BluetoothDevice,
                        reason: Int,
                    ) {
                        mutableConnectionState.value = DeviceConnectionState.Disconnected
                    }

                    override fun onDeviceReady(device: BluetoothDevice) {
                        mutableConnectionState.value = DeviceConnectionState.Connected
                    }

                    override fun onDeviceDisconnecting(device: BluetoothDevice) = Unit

                    override fun onDeviceDisconnected(
                        device: BluetoothDevice,
                        reason: Int,
                    ) {
                        mutableConnectionState.value = DeviceConnectionState.Disconnected
                    }
                }
        }

        fun connect(
            device: BluetoothDevice,
            deviceId: DeviceId,
            sessionIdProvider: () -> SessionId,
        ) {
            this.activeDeviceId = deviceId
            this.sessionIdProvider = sessionIdProvider
            manager
                .connect(device)
                .retry(CONNECT_RETRIES, CONNECT_RETRY_DELAY_MS)
                .useAutoConnect(true)
                .enqueue()
        }

        fun disconnect() {
            manager.disconnect().enqueue()
        }

        private inner class HrmBleManager(
            context: Context,
        ) : BleManager(context) {
            private var hrCharacteristic: BluetoothGattCharacteristic? = null

            override fun isRequiredServiceSupported(gatt: BluetoothGatt): Boolean {
                val service = gatt.getService(BleProtocolUuids.HEART_RATE_SERVICE) ?: return false
                hrCharacteristic = service.getCharacteristic(BleProtocolUuids.HEART_RATE_MEASUREMENT)
                return hrCharacteristic != null
            }

            override fun initialize() {
                val characteristic = hrCharacteristic ?: return
                setNotificationCallback(characteristic).with { _, data ->
                    val bytes = data.value ?: return@with
                    val parsed = HeartRateMeasurementParser.parse(bytes) ?: return@with
                    mutableHeartRateSamples.tryEmit(
                        MetricSample(
                            sampleId = SampleId(UUID.randomUUID().toString()),
                            sessionId = sessionIdProvider(),
                            sourceDeviceId = activeDeviceId,
                            sourceCategory = DeviceCategory.SENSOR_HEART_RATE_STRAP,
                            metricType = MetricType.HEART_RATE,
                            numericValue = parsed.heartRateBpm.toDouble(),
                            timestamp =
                                SampleTimestamp(
                                    monotonicNanos = SystemClock.elapsedRealtimeNanos(),
                                    wallClockUtcEpochMillis = System.currentTimeMillis(),
                                ),
                        ),
                    )
                }
                enableNotifications(characteristic).enqueue()
            }

            override fun onServicesInvalidated() {
                hrCharacteristic = null
            }
        }

        companion object {
            private const val BUFFER_CAPACITY = 64
            private const val CONNECT_RETRIES = 3
            private const val CONNECT_RETRY_DELAY_MS = 250
        }
    }
