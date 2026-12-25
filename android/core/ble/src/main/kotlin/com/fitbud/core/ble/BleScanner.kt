package com.fitbud.core.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class BleScanEvent(
    val deviceId: DeviceId,
    val displayName: String,
    val category: DeviceCategory,
    val protocol: BleMachineProtocol,
    val rssiDbm: Int,
    val bluetoothDevice: BluetoothDevice,
)

/**
 * Unified Android BLE scanner filtering FTMS (`0x1826`) and ProForm (`I_RW` / `00001533-...`) machines
 * without requesting location permissions (`neverForLocation`).
 */
@Singleton
class BleScanner
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val bleLogger: BleCommunicationLogger,
    ) {
        private val bluetoothAdapter
            get() = context.getSystemService(BluetoothManager::class.java)?.adapter

        fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

        fun hasBlePermissions(): Boolean =
            hasPermission(Manifest.permission.BLUETOOTH_SCAN) &&
                hasPermission(Manifest.permission.BLUETOOTH_CONNECT)

        @SuppressLint("MissingPermission")
        fun scanMachines(timeoutMillis: Long = DEFAULT_SCAN_TIMEOUT_MS): Flow<BleScanEvent> =
            callbackFlow {
                val scanner = bluetoothAdapter?.bluetoothLeScanner
                if (!isBluetoothEnabled() || !hasBlePermissions() || scanner == null) {
                    close()
                    return@callbackFlow
                }

                val callback =
                    object : ScanCallback() {
                        override fun onScanResult(
                            callbackType: Int,
                            result: ScanResult,
                        ) {
                            toBleScanEvent(result)?.let { event ->
                                bleLogger.log(
                                    "BLE_SCAN",
                                    "Found '${event.displayName}' proto=${event.protocol} rssi=${event.rssiDbm}",
                                )
                                trySend(event)
                            }
                        }

                        override fun onBatchScanResults(results: MutableList<ScanResult>) {
                            results.forEach { result ->
                                toBleScanEvent(result)?.let { event -> trySend(event) }
                            }
                        }
                    }

                val settings =
                    ScanSettings
                        .Builder()
                        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                        .build()
                scanner.startScan(null, settings, callback)

                val timeoutJob =
                    launch {
                        delay(timeoutMillis)
                        close()
                    }

                awaitClose {
                    timeoutJob.cancel()
                    if (hasBlePermissions() && isBluetoothEnabled()) {
                        scanner.stopScan(callback)
                    }
                }
            }

        @SuppressLint("MissingPermission")
        private fun toBleScanEvent(result: ScanResult): BleScanEvent? {
            val device = result.device ?: return null
            val recordName = result.scanRecord?.deviceName ?: device.name.orEmpty()
            val uuids = result.scanRecord?.serviceUuids.orEmpty()
            val isProForm =
                recordName.startsWith(BleProtocolUuids.PROFORM_NAME_PREFIX, ignoreCase = true) ||
                    ParcelUuid(BleProtocolUuids.PROFORM_SERVICE) in uuids
            val isFtms = ParcelUuid(BleProtocolUuids.FTMS_SERVICE) in uuids
            val isHrmStrap = ParcelUuid(BleProtocolUuids.HEART_RATE_SERVICE) in uuids

            return when {
                isProForm ->
                    BleScanEvent(
                        deviceId = BleDeviceIdHasher.hashAddress(device.address),
                        displayName = recordName.ifBlank { "ProForm Rower" },
                        category = DeviceCategory.FITNESS_MACHINE_ROWER,
                        protocol = BleMachineProtocol.PROFORM_SPORT_RL,
                        rssiDbm = result.rssi,
                        bluetoothDevice = device,
                    )

                isFtms ->
                    BleScanEvent(
                        deviceId = BleDeviceIdHasher.hashAddress(device.address),
                        displayName = recordName.ifBlank { "FTMS Rower" },
                        category = DeviceCategory.FITNESS_MACHINE_ROWER,
                        protocol = BleMachineProtocol.FTMS,
                        rssiDbm = result.rssi,
                        bluetoothDevice = device,
                    )

                isHrmStrap ->
                    BleScanEvent(
                        deviceId = BleDeviceIdHasher.hashAddress(device.address),
                        displayName = recordName.ifBlank { "HRM Strap (0x180D)" },
                        category = DeviceCategory.SENSOR_HEART_RATE_STRAP,
                        protocol = BleMachineProtocol.HEART_RATE_STRAP_180D,
                        rssiDbm = result.rssi,
                        bluetoothDevice = device,
                    )

                else -> null
            }
        }

        private fun hasPermission(permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        companion object {
            const val DEFAULT_SCAN_TIMEOUT_MS = 20_000L
        }
    }
