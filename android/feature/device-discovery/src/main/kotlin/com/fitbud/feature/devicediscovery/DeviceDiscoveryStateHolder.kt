package com.fitbud.feature.devicediscovery

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.HeartRateZoneCalculator
import com.fitbud.core.domain.model.UserPhysiologyProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Coordinates BLE/Wear OS device discovery, simultaneous machine + wearable connections,
 * and physiological profile calculations without storing or logging sensitive hardware identifiers.
 */
@Suppress("TooManyFunctions")
class DeviceDiscoveryStateHolder
    @Inject
    constructor() {
        private val mutableState = MutableStateFlow(DeviceDiscoveryUiState())
        val uiState: StateFlow<DeviceDiscoveryUiState> = mutableState.asStateFlow()

        fun updateAdapterAndPermissionState(
            bluetoothEnabled: Boolean,
            permissionStatus: BlePermissionStatus,
        ) {
            mutableState.update { current ->
                val canScan = bluetoothEnabled && permissionStatus == BlePermissionStatus.GRANTED
                current.copy(
                    bluetoothEnabled = bluetoothEnabled,
                    permissionStatus = permissionStatus,
                    isScanning = if (canScan) current.isScanning else false,
                    errorMessage = if (canScan) null else current.errorMessage,
                )
            }
        }

        fun startScan() {
            mutableState.update { current ->
                when {
                    !current.bluetoothEnabled ->
                        current.copy(
                            isScanning = false,
                            errorMessage = BLUETOOTH_DISABLED_ERROR,
                        )

                    current.permissionStatus != BlePermissionStatus.GRANTED ->
                        current.copy(
                            isScanning = false,
                            errorMessage = PERMISSION_REQUIRED_ERROR,
                        )

                    else ->
                        current.copy(
                            isScanning = true,
                            errorMessage = null,
                        )
                }
            }
        }

        fun stopScan() {
            mutableState.update { it.copy(isScanning = false) }
        }

        fun updateScanCooldown(secondsRemaining: Int) {
            mutableState.update { it.copy(scanCooldownSecondsRemaining = secondsRemaining.coerceAtLeast(0)) }
        }

        fun updateKnownDevices(devices: List<KnownDeviceUiItem>) {
            mutableState.update { it.copy(knownDevices = devices) }
        }

        fun updateGoogleAccount(account: GoogleAccountUiState) {
            mutableState.update { it.copy(googleAccount = account) }
        }

        fun updateHealthMetrics(metrics: HealthDailyMetricsUiState) {
            mutableState.update { current ->
                val prev = current.healthMetrics
                current.copy(
                    healthMetrics =
                        metrics.copy(
                            liveWatchHeartRateBpm = metrics.liveWatchHeartRateBpm ?: prev.liveWatchHeartRateBpm,
                            liveWatchHeartRateUtcMillis =
                                metrics.liveWatchHeartRateUtcMillis ?: prev.liveWatchHeartRateUtcMillis,
                            connectedWatchName = metrics.connectedWatchName ?: prev.connectedWatchName,
                        ),
                )
            }
        }

        fun updateLiveWatchHeartRate(
            bpm: Int,
            atUtcMillis: Long,
            watchName: String? = null,
        ) {
            mutableState.update { current ->
                val prev = current.healthMetrics
                current.copy(
                    healthMetrics =
                        prev.copy(
                            liveWatchHeartRateBpm = bpm,
                            liveWatchHeartRateUtcMillis = atUtcMillis,
                            connectedWatchName = watchName ?: prev.connectedWatchName,
                        ),
                )
            }
        }

        fun updateConnectedWatchName(watchName: String?) {
            mutableState.update { current ->
                current.copy(
                    healthMetrics = current.healthMetrics.copy(connectedWatchName = watchName),
                )
            }
        }

        fun onDeviceDiscovered(device: DiscoveredDevice) {
            mutableState.update { current ->
                val existing = current.discoveredDevices.find { it.deviceId == device.deviceId }
                val merged =
                    if (existing != null) {
                        device.copy(
                            isFavorite = existing.isFavorite,
                            connectionState = existing.connectionState,
                        )
                    } else {
                        device
                    }
                val updatedList =
                    current.discoveredDevices
                        .filterNot { it.deviceId == device.deviceId } + merged
                current.copy(discoveredDevices = updatedList)
            }
        }

        fun onPairedWatchWithoutAppDetected(missingApp: Boolean) {
            mutableState.update { it.copy(watchMissingAppHint = missingApp) }
        }

        fun connectDevice(deviceId: DeviceId) {
            mutableState.update { current ->
                val target = current.discoveredDevices.find { it.deviceId == deviceId }
                if (target == null) {
                    current
                } else {
                    val isMachine = isMachineCategory(target.category)
                    val updatedDevices =
                        current.discoveredDevices.map { device ->
                            when {
                                device.deviceId == deviceId ->
                                    device.copy(connectionState = DeviceConnectionState.Connected)

                                isMachineCategory(device.category) == isMachine ->
                                    device.copy(connectionState = DeviceConnectionState.Disconnected)

                                else -> device
                            }
                        }
                    current.copy(
                        discoveredDevices = updatedDevices,
                        connectedMachineId = if (isMachine) deviceId else current.connectedMachineId,
                        connectedWearableId = if (!isMachine) deviceId else current.connectedWearableId,
                        errorMessage = null,
                    )
                }
            }
        }

        fun disconnectDevice(deviceId: DeviceId) {
            mutableState.update { current ->
                val updatedDevices =
                    current.discoveredDevices.map { device ->
                        if (device.deviceId == deviceId) {
                            device.copy(connectionState = DeviceConnectionState.Disconnected)
                        } else {
                            device
                        }
                    }
                current.copy(
                    discoveredDevices = updatedDevices,
                    connectedMachineId =
                        if (current.connectedMachineId == deviceId) null else current.connectedMachineId,
                    connectedWearableId =
                        if (current.connectedWearableId == deviceId) null else current.connectedWearableId,
                )
            }
        }

        fun toggleFavorite(deviceId: DeviceId) {
            mutableState.update { current ->
                current.copy(
                    discoveredDevices =
                        current.discoveredDevices.map { device ->
                            if (device.deviceId == deviceId) {
                                device.copy(isFavorite = !device.isFavorite)
                            } else {
                                device
                            }
                        },
                )
            }
        }

        fun updatePhysiologyProfile(
            profile: UserPhysiologyProfile,
            currentYear: Int = DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR,
        ) {
            val effectiveHr = HeartRateZoneCalculator.effectiveMaxHeartRate(profile, currentYear)
            mutableState.update { current ->
                current.copy(
                    profile = profile,
                    effectiveMaxHeartRate = effectiveHr,
                )
            }
        }

        fun updatePreferences(
            weightUnit: WeightUnit? = null,
            autoPauseEnabled: Boolean? = null,
            themePreference: AppThemePreference? = null,
        ) {
            mutableState.update { current ->
                current.copy(
                    weightUnit = weightUnit ?: current.weightUnit,
                    autoPauseEnabled = autoPauseEnabled ?: current.autoPauseEnabled,
                    themePreference = themePreference ?: current.themePreference,
                )
            }
        }

        companion object {
            const val BLUETOOTH_DISABLED_ERROR = "Bluetooth is turned off"
            const val PERMISSION_REQUIRED_ERROR = "Nearby Bluetooth permission required without location"
        }
    }

private fun isMachineCategory(category: DeviceCategory): Boolean =
    when (category) {
        DeviceCategory.FITNESS_MACHINE_ROWER,
        DeviceCategory.FITNESS_MACHINE_TREADMILL,
        DeviceCategory.FITNESS_MACHINE_INDOOR_BIKE,
        DeviceCategory.FITNESS_MACHINE_ELLIPTICAL,
        -> true

        else -> false
    }
