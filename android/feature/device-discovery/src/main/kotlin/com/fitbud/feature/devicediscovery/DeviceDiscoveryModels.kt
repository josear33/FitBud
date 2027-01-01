package com.fitbud.feature.devicediscovery

import com.fitbud.core.domain.model.BodyMeasurementEntry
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

data class KnownDeviceUiItem(
    val deviceKey: String,
    val address: String,
    val displayName: String,
    val category: DeviceCategory,
    val protocolId: String,
    val isConnected: Boolean = false,
)

data class GoogleAccountUiState(
    val isSignedIn: Boolean = false,
    val isLocalFallback: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val driveSyncEnabled: Boolean = true,
    val lastDriveSyncUtcMillis: Long? = null,
    val driveSyncStatusMessage: String? = null,
    val driveFolderName: String? = null,
    val hasDriveFolderSelected: Boolean = false,
)

data class HealthDailyMetricsUiState(
    val isAvailable: Boolean = false,
    val hasPermissions: Boolean = false,
    val restingHeartRateBpm: Int? = null,
    val latestHeartRateBpm: Int? = null,
    val latestHeartRateAtUtcMillis: Long? = null,
    val liveWatchHeartRateBpm: Int? = null,
    val liveWatchHeartRateUtcMillis: Long? = null,
    val connectedWatchName: String? = null,
    val hrvRmssdMillis: Double? = null,
    val sleepDurationMinutes: Int? = null,
    val sleepQualityLabel: String? = null,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val bodyFatPercent: Double? = null,
)

data class HevyProfileImportState(
    val measurements: List<BodyMeasurementEntry> = emptyList(),
    val statusMessage: String? = null,
)

data class DeviceDiscoveryUiState(
    val bluetoothEnabled: Boolean = true,
    val permissionStatus: BlePermissionStatus = BlePermissionStatus.GRANTED,
    val isScanning: Boolean = false,
    val scanCooldownSecondsRemaining: Int = 0,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val knownDevices: List<KnownDeviceUiItem> = emptyList(),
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
    val themePreference: AppThemePreference = AppThemePreference.LIGHT,
    val googleAccount: GoogleAccountUiState = GoogleAccountUiState(),
    val healthMetrics: HealthDailyMetricsUiState = HealthDailyMetricsUiState(),
    val errorMessage: String? = null,
) {
    companion object {
        const val DEFAULT_REFERENCE_YEAR = 2026
    }
}
