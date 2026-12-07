package com.fitbud.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.Context
import android.os.SystemClock
import com.fitbud.core.ble.ftms.FtmsControlPointCodec
import com.fitbud.core.ble.ftms.FtmsControlResponse
import com.fitbud.core.ble.ftms.FtmsDataDecoder
import com.fitbud.core.ble.ftms.FtmsParseResult
import com.fitbud.core.ble.ifit.BleCommandQueue
import com.fitbud.core.ble.ifit.BleGattChunkWriter
import com.fitbud.core.ble.ifit.BleWriteMode
import com.fitbud.core.ble.ifit.IfitControllerState
import com.fitbud.core.ble.ifit.IfitRowerFrameProvider
import com.fitbud.core.ble.ifit.ProFormResistanceController
import com.fitbud.core.ble.ifit.ProFormRowerProfile
import com.fitbud.core.ble.proform.ProForm750rTelemetry
import com.fitbud.core.ble.proform.ProForm750rTelemetryParser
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
@Suppress("TooManyFunctions", "LargeClass")
class FitnessMachineBleClient
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val bleLogger: BleCommunicationLogger,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val internalManager = RowerBleManager(context)
        private val proFormCommandQueue = BleCommandQueue(internalManager.proFormChunkWriter)
        private val proFormController = ProFormResistanceController(proFormCommandQueue)
        private val telemetry750rParser = ProForm750rTelemetryParser()
        val proFormResistanceState: StateFlow<IfitControllerState> = proFormController.state
        val proFormActiveProfile: StateFlow<ProFormRowerProfile> = proFormController.activeProfile

        private var activeProtocol: BleMachineProtocol? = null
        private var activeDeviceId: DeviceId = DeviceId("unknown-machine")
        private var sessionIdProvider: () -> SessionId = { SessionId("default-session") }
        private var pollJob: Job? = null

        @Volatile
        private var pendingResistanceWrite: Int? = null

        @Volatile
        private var pendingResistanceRequestedAtMs: Long = 0L

        private var expectedResistanceLevel: Int? = null
        private var mismatchCycles = 0
        private var retrySentForMismatch = false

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
                        bleLogger.log("BLE_CONN", "Connecting protocol=$activeProtocol")
                        mutableConnectionState.value = DeviceConnectionState.Connecting
                    }

                    override fun onDeviceConnected(device: BluetoothDevice) {
                        bleLogger.log("BLE_CONN", "Connected GATT; discovering services")
                        mutableConnectionState.value = DeviceConnectionState.Connecting
                    }

                    override fun onDeviceFailedToConnect(
                        device: BluetoothDevice,
                        reason: Int,
                    ) {
                        bleLogger.log("BLE_CONN", "Failed to connect reason=$reason")
                        stopPolling()
                        mutableConnectionState.value = DeviceConnectionState.Failed(ConnectionError.GATT_ERROR)
                    }

                    override fun onDeviceReady(device: BluetoothDevice) {
                        bleLogger.log("BLE_CONN", "Device ready protocol=$activeProtocol")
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
                        bleLogger.log("BLE_CONN", "Disconnected reason=$reason")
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
            this.pendingResistanceWrite = null
            this.pendingResistanceRequestedAtMs = 0L
            proFormController.reset()
            telemetry750rParser.reset()
            this.mismatchCycles = 0
            this.retrySentForMismatch = false
            mutableManualOverrideWarning.value = false
            internalManager
                .connect(device)
                .retry(RETRY_COUNT, RETRY_DELAY_MS)
                .timeout(CONNECT_TIMEOUT_MS)
                .useAutoConnect(false)
                .enqueue()
        }

        fun setProFormCustomActivationCode(hex: String?) {
            proFormController.setCustomActivationCode(hex)
        }

        fun setTargetResistance(level: Int) {
            val resState = proFormController.state.value
            bleLogger.log("BLE_CTRL", "setTargetResistance($level) protocol=$activeProtocol state=$resState")
            expectedResistanceLevel = level
            mismatchCycles = 0
            retrySentForMismatch = false
            if (activeProtocol == BleMachineProtocol.PROFORM_SPORT_RL) {
                if (resState is IfitControllerState.ReadOnlyUnauthorized) {
                    pendingResistanceWrite = null
                    mutableManualOverrideWarning.value = true
                    bleLogger.log("BLE_CTRL", "ProForm resistance($level) ignored: read-only mode (0x90 rejected)")
                } else {
                    mutableManualOverrideWarning.value = false
                    pendingResistanceRequestedAtMs = SystemClock.elapsedRealtime()
                    pendingResistanceWrite = level
                }
            } else {
                mutableManualOverrideWarning.value = false
                internalManager.writeResistanceLevel(level)
            }
        }

        fun disconnect() {
            bleLogger.log("BLE_CONN", "Client requested disconnect()")
            stopPolling()
            proFormController.reset()
            telemetry750rParser.reset()
            pendingResistanceWrite = null
            pendingResistanceRequestedAtMs = 0L
            internalManager.disconnect().enqueue()
        }

        private fun startProFormPolling() {
            stopPolling()
            pollJob =
                scope.launch {
                    bleLogger.log("BLE_TX", "Starting ProForm iFIT discovery and 0x90 negotiation")
                    val initResult = proFormController.initializeHandshake()
                    if (initResult.isFailure) {
                        bleLogger.log(
                            "BLE_TX",
                            "ProForm iFIT handshake failed: ${initResult.exceptionOrNull()?.message}",
                        )
                        return@launch
                    }
                    val profile = proFormController.activeProfile.value
                    bleLogger.log(
                        "BLE_TX",
                        "ProForm iFIT init done state=${proFormController.state.value} profile=$profile",
                    )
                    val pollCount = IfitRowerFrameProvider.pollCommands(profile).size
                    var pollGroupIdx = 0
                    while (isActive) {
                        if (profile != ProFormRowerProfile.ROWER_750R && pollGroupIdx == 1) {
                            flushPendingProFormResistanceIfDue()
                        }
                        proFormController.sendPollGroup(pollGroupIdx).onFailure { err ->
                            bleLogger.log("BLE_TX", "ProForm poll[$pollGroupIdx] failed: ${err.message}")
                        }
                        if (profile == ProFormRowerProfile.ROWER_750R && pollGroupIdx == 1) {
                            flushPendingProFormResistanceIfDue()
                        }
                        pollGroupIdx = (pollGroupIdx + 1) % pollCount
                        delay(POLL_TICK_INTERVAL_MS)
                    }
                }
        }

        private suspend fun flushPendingProFormResistanceIfDue() {
            val level = pendingResistanceWrite
            val elapsed = SystemClock.elapsedRealtime() - pendingResistanceRequestedAtMs
            val isReady = proFormController.state.value is IfitControllerState.Ready
            if (level != null && isReady && elapsed >= RESISTANCE_DEBOUNCE_MS) {
                pendingResistanceWrite = null
                proFormController.sendResistanceImmediate(level)
                    .onSuccess { eofPacket -> handleProFormResistanceAck(level, eofPacket) }
                    .onFailure { err ->
                        bleLogger.log("BLE_CTRL", "ProForm resistance($level) error: ${err.message}")
                    }
            }
        }

        private fun handleProFormResistanceAck(
            level: Int,
            eofPacket: ByteArray?,
        ) {
            val ack = eofPacket?.let(ProFormSportRlCodec::decodeRx) as? ProFormRxResult.Ack
            when (ack?.status) {
                ProFormRxResult.Ack.STATUS_OK -> {
                    bleLogger.log("BLE_CTRL", "ProForm resistance($level) ACK OK")
                    mutableManualOverrideWarning.value = false
                }
                ProFormRxResult.Ack.STATUS_UNAUTHORIZED -> {
                    bleLogger.log("BLE_CTRL", "ProForm resistance($level) REJECTED status=0x08 (UNAUTHORIZED)")
                    mutableManualOverrideWarning.value = true
                }
                ProFormRxResult.Ack.STATUS_REJECTED -> {
                    bleLogger.log("BLE_CTRL", "ProForm resistance($level) REJECTED status=0x04")
                }
            }
        }

        private fun stopPolling() {
            pollJob?.cancel()
            pollJob = null
            proFormController.reset()
            telemetry750rParser.reset()
        }

        private fun handleProFormPacket(bytes: ByteArray) {
            proFormController.onRxPacket(bytes)
            val now = currentSampleTimestamp()
            val sessionId = sessionIdProvider()
            if (proFormController.activeProfile.value == ProFormRowerProfile.ROWER_750R) {
                telemetry750rParser.consumeFragment(bytes)?.let { telemetry ->
                    emitProForm750rTelemetry(telemetry, sessionId, now)
                }
            }
            val result = ProFormSportRlCodec.decodeRx(bytes)
            logProFormRx(result, bytes)
            BleTelemetryMapper
                .fromProForm(result, sessionId, activeDeviceId, now)
                .forEach { mutableTelemetrySamples.tryEmit(it) }
        }

        private fun emitProForm750rTelemetry(
            telemetry: ProForm750rTelemetry,
            sessionId: SessionId,
            now: SampleTimestamp,
        ) {
            bleLogger.log(
                "BLE_RX",
                "ProForm 750R spm=${telemetry.cadenceSpm} " +
                    "strokes=${telemetry.strokeCount} m/s=${telemetry.speedMps}",
            )
            BleTelemetryMapper
                .fromProForm750r(telemetry, sessionId, activeDeviceId, now)
                .forEach { mutableTelemetrySamples.tryEmit(it) }
        }

        private fun logProFormRx(
            result: ProFormRxResult,
            bytes: ByteArray,
        ) {
            when (result) {
                is ProFormRxResult.TypeA ->
                    bleLogger.log("BLE_RX", "ProForm TypeA spm=${result.cadenceSpm} pace=${result.paceSecondsPer500m}s")
                is ProFormRxResult.TypeB -> {
                    bleLogger.log(
                        "BLE_RX",
                        "ProForm TypeB res=${result.resistanceLevel} " +
                            "W=${result.powerWatts} m=${result.distanceMeters}",
                    )
                    trackResistanceMismatch(result.resistanceLevel.roundToInt())
                }
                is ProFormRxResult.Ack ->
                    bleLogger.log(
                        "BLE_RX",
                        "ProForm ACK cmd=0x${result.command.toString(HEX_RADIX)} " +
                            "status=0x${result.status.toString(HEX_RADIX)}",
                    )
                is ProFormRxResult.Ignored -> {
                    val isInitializing = proFormController.state.value is IfitControllerState.Initializing
                    if (isInitializing || result.reason != FRAGMENT_IGNORED_REASON) {
                        bleLogger.logHex("BLE_RX", "ProForm $result", bytes)
                    }
                }
                ProFormRxResult.InvalidLength -> bleLogger.logHex("BLE_RX", "ProForm $result", bytes)
            }
        }

        private fun handleFtmsRowerPacket(bytes: ByteArray) {
            val decoded = FtmsDataDecoder.decodeRowerData(bytes)
            if (decoded is FtmsParseResult.Success) {
                decoded.data.resistanceLevel?.let {
                    bleLogger.log("BLE_RX", "FTMS RowerData res=$it W=${decoded.data.powerWatts}")
                    trackResistanceMismatch(it.roundToInt())
                }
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
                retrySentForMismatch = false
                mutableManualOverrideWarning.value = false
                return
            }
            mismatchCycles += 1
            if (mismatchCycles == RETRY_MISMATCH_CYCLES && !retrySentForMismatch) {
                retrySentForMismatch = true
                retryResistanceWrite(expected)
            } else if (mismatchCycles >= MAX_MISMATCH_CYCLES) {
                mutableManualOverrideWarning.value = true
            }
        }

        private fun retryResistanceWrite(expected: Int) {
            when {
                activeProtocol != BleMachineProtocol.PROFORM_SPORT_RL ->
                    internalManager.writeResistanceLevel(expected)
                proFormController.state.value is IfitControllerState.Ready -> {
                    pendingResistanceRequestedAtMs = SystemClock.elapsedRealtime() - RESISTANCE_DEBOUNCE_MS
                    pendingResistanceWrite = expected
                }
                proFormController.state.value is IfitControllerState.ReadOnlyUnauthorized -> Unit
                else -> pendingResistanceWrite = expected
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
            private var ftmsStarted = false
            private var ftmsUseSint16Quirk = false
            private var ftmsUseRawLevelQuirk = false
            private var ftmsPendingLevel: Int? = null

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
                bleLogger.log(
                    "BLE_GATT",
                    "Services: proFormWrite=${proFormWriteChar?.properties} " +
                        "proFormNotify=${proFormNotifyChar?.properties} " +
                        "ftmsRower=${ftmsRowerChar?.properties} " +
                        "ftmsCtrl=${ftmsControlChar?.properties}",
                )
                val proFormReady = proFormWriteChar != null && proFormNotifyChar != null
                val ftmsReady = ftmsRowerChar != null
                return proFormReady || ftmsReady
            }

            override fun initialize() {
                requestMtu(PREFERRED_MTU).enqueue()
                proFormNotifyChar?.let { notifyChar ->
                    setNotificationCallback(notifyChar).with { _, data ->
                        data.value?.let(::handleProFormPacket)
                    }
                    enableNotifications(notifyChar)
                        .done { bleLogger.log("BLE_GATT", "ProForm notify enabled") }
                        .fail { _, status -> bleLogger.log("BLE_GATT", "ProForm notify failed status=$status") }
                        .enqueue()
                }
                ftmsRowerChar?.let { rowerChar ->
                    setNotificationCallback(rowerChar).with { _, data ->
                        data.value?.let(::handleFtmsRowerPacket)
                    }
                    enableNotifications(rowerChar)
                        .done { bleLogger.log("BLE_GATT", "FTMS RowerData notify enabled") }
                        .fail { _, status -> bleLogger.log("BLE_GATT", "FTMS RowerData notify failed status=$status") }
                        .enqueue()
                }
                ftmsControlChar?.let { controlChar ->
                    setIndicationCallback(controlChar).with { _, data ->
                        data.value?.let { handleFtmsControlIndication(controlChar, it) }
                    }
                    enableIndications(controlChar)
                        .done { bleLogger.log("BLE_GATT", "FTMS ControlPoint indications enabled") }
                        .fail { _, status -> bleLogger.log("BLE_GATT", "FTMS ControlPoint ind failed status=$status") }
                        .enqueue()
                }
            }

            private fun handleFtmsControlIndication(
                controlChar: BluetoothGattCharacteristic,
                bytes: ByteArray,
            ) {
                bleLogger.logHex("BLE_CTRL", "FTMS ControlPoint IND", bytes)
                val response = FtmsControlPointCodec.decodeResponse(bytes) ?: return
                when {
                    response.requestOpCode == OP_REQUEST_CONTROL && response.isSuccess -> {
                        ftmsControlGranted = true
                        if (!ftmsStarted) {
                            ftmsStarted = true
                            val startBytes = FtmsControlPointCodec.encodeStartOrResume()
                            bleLogger.logHex("BLE_TX", "FTMS StartOrResume", startBytes)
                            writeCharacteristic(controlChar, startBytes, resolveWriteType(controlChar))
                                .fail { _, status -> bleLogger.log("BLE_CTRL", "FTMS Start fail status=$status") }
                                .enqueue()
                        } else {
                            flushFtmsPendingLevel(controlChar)
                        }
                    }
                    response.requestOpCode == OP_START_OR_RESUME -> flushFtmsPendingLevel(controlChar)
                    response.requestOpCode == OP_SET_TARGET_RESISTANCE &&
                        response.resultCode == FtmsControlResponse.RESULT_INVALID_PARAMETER ->
                        retryFtmsResistanceWithFallback(controlChar)
                }
            }

            private fun flushFtmsPendingLevel(controlChar: BluetoothGattCharacteristic) {
                ftmsPendingLevel?.let { level ->
                    ftmsPendingLevel = null
                    enqueueFtmsSetResistance(controlChar, level)
                }
            }

            private fun retryFtmsResistanceWithFallback(controlChar: BluetoothGattCharacteristic) {
                when {
                    !ftmsUseSint16Quirk -> {
                        ftmsUseSint16Quirk = true
                        bleLogger.log("BLE_CTRL", "FTMS fallback -> sint16")
                        expectedResistanceLevel?.let { enqueueFtmsSetResistance(controlChar, it) }
                    }
                    !ftmsUseRawLevelQuirk -> {
                        ftmsUseRawLevelQuirk = true
                        bleLogger.log("BLE_CTRL", "FTMS fallback -> raw uint8")
                        expectedResistanceLevel?.let { enqueueFtmsSetResistance(controlChar, it) }
                    }
                }
            }

            val proFormChunkWriter: BleGattChunkWriter =
                object : BleGattChunkWriter {
                    override fun writeMode(): BleWriteMode {
                        val char = proFormWriteChar ?: return BleWriteMode.WRITE_WITH_RESPONSE
                        val noResp =
                            (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                        return if (noResp) BleWriteMode.WRITE_NO_RESPONSE else BleWriteMode.WRITE_WITH_RESPONSE
                    }

                    override fun writeChunk(
                        chunk: ByteArray,
                        writeMode: BleWriteMode,
                        onWriteResult: (Boolean) -> Unit,
                    ): Boolean {
                        val char = proFormWriteChar ?: return false
                        val gattType =
                            if (writeMode == BleWriteMode.WRITE_NO_RESPONSE) {
                                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                            } else {
                                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                            }
                        bleLogger.logHex("BLE_TX", "0x1534 ($writeMode)", chunk)
                        writeCharacteristic(char, chunk, gattType)
                            .done { onWriteResult(true) }
                            .fail { _, status ->
                                bleLogger.log("BLE_TX", "0x1534 GATT_FAIL status=$status")
                                onWriteResult(false)
                            }.enqueue()
                        return true
                    }
                }

            override fun onServicesInvalidated() {
                proFormWriteChar = null
                proFormNotifyChar = null
                ftmsRowerChar = null
                ftmsControlChar = null
                ftmsControlGranted = false
                ftmsStarted = false
                ftmsUseSint16Quirk = false
                ftmsUseRawLevelQuirk = false
                ftmsPendingLevel = null
            }

            fun writeResistanceLevel(level: Int) {
                val pfChar = proFormWriteChar
                val ctrlChar = ftmsControlChar
                when {
                    pfChar != null -> Unit
                    ctrlChar != null && !ftmsControlGranted -> {
                        ftmsPendingLevel = level
                        val reqBytes = FtmsControlPointCodec.encodeRequestControl()
                        bleLogger.logHex("BLE_TX", "FTMS RequestControl", reqBytes)
                        writeCharacteristic(ctrlChar, reqBytes, resolveWriteType(ctrlChar))
                            .fail { _, status -> bleLogger.log("BLE_CTRL", "FTMS ReqCtrl fail status=$status") }
                            .enqueue()
                    }
                    ctrlChar != null -> enqueueFtmsSetResistance(ctrlChar, level)
                }
            }

            private fun enqueueFtmsSetResistance(
                ctrlChar: BluetoothGattCharacteristic,
                level: Int,
            ) {
                val payload =
                    if (ftmsUseRawLevelQuirk) {
                        FtmsControlPointCodec.encodeSetResistanceRaw(level)
                    } else {
                        FtmsControlPointCodec.encodeSetResistance(
                            level = level.toDouble(),
                            useSint16Quirk = ftmsUseSint16Quirk,
                        )
                    }
                bleLogger.logHex("BLE_TX", "FTMS SetResistance($level)", payload)
                writeCharacteristic(ctrlChar, payload, resolveWriteType(ctrlChar))
                    .done { bleLogger.log("BLE_CTRL", "FTMS SetResistance($level) -> GATT_OK") }
                    .fail { _, status -> bleLogger.log("BLE_CTRL", "FTMS SetResistance($level) -> FAIL $status") }
                    .enqueue()
            }

            private fun resolveWriteType(char: BluetoothGattCharacteristic): Int {
                val noResp = (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                val withResp = (char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                return if (noResp && !withResp) {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                }
            }
        }

        companion object {
            private const val TELEMETRY_BUFFER_CAPACITY = 64
            private const val PREFERRED_MTU = 247
            private const val RETRY_COUNT = 3
            private const val RETRY_DELAY_MS = 200
            private const val CONNECT_TIMEOUT_MS = 10_000L
            private const val RESISTANCE_DEBOUNCE_MS = 250L
            private const val POLL_TICK_INTERVAL_MS = 200L
            private const val RETRY_MISMATCH_CYCLES = 2
            private const val MAX_MISMATCH_CYCLES = 5
            private const val HEX_RADIX = 16
            private const val FRAGMENT_IGNORED_REASON = "IFIT_PROTOCOL_FRAGMENT"
            private const val OP_REQUEST_CONTROL = 0x00
            private const val OP_SET_TARGET_RESISTANCE = 0x04
            private const val OP_START_OR_RESUME = 0x07
        }
    }
