package com.fitbud.feature.devicediscovery

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.EffectiveMaxHeartRate
import com.fitbud.core.domain.model.HeartRateZoneCalculator
import com.fitbud.core.domain.model.UserPhysiologyProfile

enum class WeightUnit {
    KG,
    LB,
}

enum class AppThemePreference {
    DARK,
    LIGHT,
    SYSTEM,
}

enum class BlePermissionStatus {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED,
}

data class DiscoveredDevice(
    val deviceId: DeviceId,
    val displayName: String,
    val category: DeviceCategory,
    val rssiDbm: Int? = null,
    val connectionState: DeviceConnectionState = DeviceConnectionState.Disconnected,
    val isFavorite: Boolean = false,
    val batteryPercent: Int? = null,
)

data class DeviceDiscoveryUiState(
    val bluetoothEnabled: Boolean = true,
    val permissionStatus: BlePermissionStatus = BlePermissionStatus.GRANTED,
    val isScanning: Boolean = false,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val connectedMachineId: DeviceId? = null,
    val connectedWearableId: DeviceId? = null,
    val watchMissingAppHint: Boolean = false,
    val profile: UserPhysiologyProfile = UserPhysiologyProfile(),
    val effectiveMaxHeartRate: EffectiveMaxHeartRate =
        HeartRateZoneCalculator.effectiveMaxHeartRate(
            UserPhysiologyProfile(),
            DEFAULT_REFERENCE_YEAR,
        ),
    val weightUnit: WeightUnit = WeightUnit.KG,
    val autoPauseEnabled: Boolean = true,
    val themePreference: AppThemePreference = AppThemePreference.DARK,
    val errorMessage: String? = null,
) {
    companion object {
        const val DEFAULT_REFERENCE_YEAR = 2026
    }
}
