package com.fitbud.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.Context
import android.os.SystemClock
import com.fitbud.core.ble.ftms.FtmsControlPointCodec
import com.fitbud.core.ble.ftms.FtmsDataDecoder
import com.fitbud.core.ble.ftms.FtmsParseResult
import com.fitbud.core.ble.proform.ProFormRxResult
import com.fitbud.core.ble.proform.ProFormSportRlCodec
import com.fitbud.core.domain.model.ConnectionError
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.MetricSample
import com.fitbud.core.domain.model.SampleTimestamp
import com.fitbud.core.domain.model.SessionId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import no.nordicsemi.android.ble.BleManager
import no.nordicsemi.android.ble.observer.ConnectionObserver
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Nordic `BleManager` client supporting live ProForm Sport RL (`PROTO-0002`)
 * and standard FTMS (`PROTO-0001`) telemetry and dynamic resistance control.
 */
@Singleton
@Suppress("TooManyFunctions")
class FitnessMachineBleClient
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val internalManager = RowerBleManager(context)

        private var activeProtocol: BleMachineProtocol? = null
        private var activeDeviceId: DeviceId = DeviceId("unknown-machine")
        private var sessionIdProvider: () -> SessionId = { SessionId("default-session") }
        private var pollJob: Job? = null
        private var expectedResistanceLevel: Int? = null
        private var mismatchCycles = 0

        private val mutableConnectionState =
            MutableStateFlow<DeviceConnectionState>(DeviceConnectionState.Disconnected)
        val connectionState: StateFlow<DeviceConnectionState> = mutableConnectionState.asStateFlow()

        private val mutableTelemetrySamples =
            MutableSharedFlow<MetricSample>(extraBufferCapacity = TELEMETRY_BUFFER_CAPACITY)
        val telemetrySamples: SharedFlow<MetricSample> = mutableTelemetrySamples.asSharedFlow()

        private val mutableManualOverrideWarning = MutableStateFlow(false)
        val consoleManualOverrideWarning: StateFlow<Boolean> = mutableManualOverrideWarning.asStateFlow()

        init {
            internalManager.connectionObserver =
                object : ConnectionObserver {
                    override fun onDeviceConnecting(device: BluetoothDevice) {
                        mutableConnectionState.value = DeviceConnectionState.Connecting
                    }

                    override fun onDeviceConnected(device: BluetoothDevice) {
                        mutableConnectionState.value = DeviceConnectionState.Connecting
                    }

                    override fun onDeviceFailedToConnect(
                        device: BluetoothDevice,
                        reason: Int,
                    ) {
                        stopPolling()
                        mutableConnectionState.value = DeviceConnectionState.Failed(ConnectionError.GATT_ERROR)
                    }

                    override fun onDeviceReady(device: BluetoothDevice) {
                        mutableConnectionState.value = DeviceConnectionState.Connected
                        if (activeProtocol == BleMachineProtocol.PROFORM_SPORT_RL) {
                            startProFormPolling()
                        }
                    }

                    override fun onDeviceDisconnecting(device: BluetoothDevice) = Unit

                    override fun onDeviceDisconnected(
                        device: BluetoothDevice,
                        reason: Int,
                    ) {
                        stopPolling()
                        mutableConnectionState.value = DeviceConnectionState.Disconnected
                    }
                }
        }

        @SuppressLint("MissingPermission")
        fun connect(
            device: BluetoothDevice,
            protocol: BleMachineProtocol,
            sessionIdProvider: () -> SessionId,
        ) {
            this.activeProtocol = protocol
            this.activeDeviceId = BleDeviceIdHasher.hashAddress(device.address)
            this.sessionIdProvider = sessionIdProvider
            this.expectedResistanceLevel = null
            this.mismatchCycles = 0
            mutableManualOverrideWarning.value = false
            internalManager
                .connect(device)
                .retry(RETRY_COUNT, RETRY_DELAY_MS)
                .useAutoConnect(true)
                .enqueue()
        }

        fun setTargetResistance(level: Int) {
            expectedResistanceLevel = level
            mismatchCycles = 0
            mutableManualOverrideWarning.value = false
            internalManager.writeResistanceLevel(level)
        }

        fun disconnect() {
            stopPolling()
            internalManager.disconnect().enqueue()
        }

        private fun startProFormPolling() {
            stopPolling()
            pollJob =
                scope.launch {
                    val sequence = ProFormSportRlCodec.pollSequence()
                    while (isActive) {
                        sequence.forEach { frame ->
                            internalManager.writeProFormFrame(frame)
                            delay(POLL_FRAME_SPACING_MS)
                        }
                        delay(POLL_CYCLE_INTERVAL_MS)
                    }
                }
        }

        private fun stopPolling() {
            pollJob?.cancel()
            pollJob = null
        }

        private fun handleProFormPacket(bytes: ByteArray) {
            val result = ProFormSportRlCodec.decodeRx(bytes)
            if (result is ProFormRxResult.TypeB) {
                trackResistanceMismatch(result.resistanceLevel.roundToInt())
            }
            val now = currentSampleTimestamp()
            BleTelemetryMapper
                .fromProForm(result, sessionIdProvider(), activeDeviceId, now)
                .forEach { mutableTelemetrySamples.tryEmit(it) }
        }

        private fun handleFtmsRowerPacket(bytes: ByteArray) {
            val decoded = FtmsDataDecoder.decodeRowerData(bytes)
            if (decoded is FtmsParseResult.Success) {
                val now = currentSampleTimestamp()
                BleTelemetryMapper
                    .fromFtmsRower(decoded.data, sessionIdProvider(), activeDeviceId, now)
                    .forEach { mutableTelemetrySamples.tryEmit(it) }
            }
        }

        private fun trackResistanceMismatch(actualLevel: Int) {
            val expected = expectedResistanceLevel ?: return
            if (actualLevel == expected) {
                mismatchCycles = 0
                mutableManualOverrideWarning.value = false
            } else {
                mismatchCycles += 1
                if (mismatchCycles >= MAX_MISMATCH_CYCLES) {
                    mutableManualOverrideWarning.value = true
                }
            }
        }

        private fun currentSampleTimestamp(): SampleTimestamp =
            SampleTimestamp(
                monotonicNanos = SystemClock.elapsedRealtimeNanos(),
                wallClockUtcEpochMillis = System.currentTimeMillis(),
            )

        private inner class RowerBleManager(
            context: Context,
        ) : BleManager(context) {
            private var proFormWriteChar: BluetoothGattCharacteristic? = null
            private var proFormNotifyChar: BluetoothGattCharacteristic? = null
            private var ftmsRowerChar: BluetoothGattCharacteristic? = null
            private var ftmsControlChar: BluetoothGattCharacteristic? = null
            private var ftmsControlGranted = false

            override fun isRequiredServiceSupported(gatt: BluetoothGatt): Boolean {
                val proFormService = gatt.getService(BleProtocolUuids.PROFORM_SERVICE)
                if (proFormService != null) {
                    proFormWriteChar = proFormService.getCharacteristic(BleProtocolUuids.PROFORM_WRITE_CHAR)
                    proFormNotifyChar = proFormService.getCharacteristic(BleProtocolUuids.PROFORM_NOTIFY_CHAR)
                }
                val ftmsService = gatt.getService(BleProtocolUuids.FTMS_SERVICE)
                if (ftmsService != null) {
                    ftmsRowerChar = ftmsService.getCharacteristic(BleProtocolUuids.FTMS_ROWER_DATA)
                    ftmsControlChar = ftmsService.getCharacteristic(BleProtocolUuids.FTMS_CONTROL_POINT)
                }
                val proFormReady = proFormWriteChar != null && proFormNotifyChar != null
                val ftmsReady = ftmsRowerChar != null
                return proFormReady || ftmsReady
            }

            override fun initialize() {
                proFormNotifyChar?.let { notifyChar ->
                    setNotificationCallback(notifyChar).with { _, data ->
                        data.value?.let(::handleProFormPacket)
                    }
                    enableNotifications(notifyChar).enqueue()
                }
                ftmsRowerChar?.let { rowerChar ->
                    setNotificationCallback(rowerChar).with { _, data ->
                        data.value?.let(::handleFtmsRowerPacket)
                    }
                    enableNotifications(rowerChar).enqueue()
                }
                ftmsControlChar?.let { controlChar ->
                    setIndicationCallback(controlChar).with { _, data ->
                        val response = data.value?.let(FtmsControlPointCodec::decodeResponse)
                        if (response?.isSuccess == true) {
                            ftmsControlGranted = true
                        }
                    }
                    enableIndications(controlChar).enqueue()
                }
            }

            override fun onServicesInvalidated() {
                proFormWriteChar = null
                proFormNotifyChar = null
                ftmsRowerChar = null
                ftmsControlChar = null
                ftmsControlGranted = false
            }

            fun writeProFormFrame(bytes: ByteArray) {
                val char = proFormWriteChar ?: return
                writeCharacteristic(char, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT).enqueue()
            }

            fun writeResistanceLevel(level: Int) {
                val pfChar = proFormWriteChar
                if (pfChar != null) {
                    writeCharacteristic(
                        pfChar,
                        ProFormSportRlCodec.unlockResistancePacket(),
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    ).enqueue()
                    writeCharacteristic(
                        pfChar,
                        ProFormSportRlCodec.buildResistancePacket(level),
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    ).enqueue()
                    return
                }
                val ctrlChar = ftmsControlChar ?: return
                if (!ftmsControlGranted) {
                    writeCharacteristic(
                        ctrlChar,
                        FtmsControlPointCodec.encodeRequestControl(),
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    ).enqueue()
                }
                writeCharacteristic(
                    ctrlChar,
                    FtmsControlPointCodec.encodeSetResistance(level.toDouble()),
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                ).enqueue()
            }
        }

        companion object {
            private const val TELEMETRY_BUFFER_CAPACITY = 64
            private const val RETRY_COUNT = 3
            private const val RETRY_DELAY_MS = 200
            private const val POLL_FRAME_SPACING_MS = 20L
            private const val POLL_CYCLE_INTERVAL_MS = 400L
            private const val MAX_MISMATCH_CYCLES = 3
        }
    }
