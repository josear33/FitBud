package com.fitbud.core.domain.model

enum class DeviceCategory {
    FITNESS_MACHINE_ROWER,
    FITNESS_MACHINE_TREADMILL,
    FITNESS_MACHINE_INDOOR_BIKE,
    FITNESS_MACHINE_ELLIPTICAL,
    WEARABLE_SMARTWATCH,
    WEARABLE_SMART_BAND,
    SENSOR_HEART_RATE_STRAP,
    SENSOR_CADENCE_POWER,
}

enum class ConnectionError {
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    TIMEOUT,
    GATT_ERROR,
    NODE_UNREACHABLE,
    UNKNOWN,
}

sealed interface DeviceConnectionState {
    data object Disconnected : DeviceConnectionState

    data object Scanning : DeviceConnectionState

    data object Connecting : DeviceConnectionState

    data object Connected : DeviceConnectionState

    data class Reconnecting(
        val attempt: Int,
        val nextRetryAtMonotonicNanos: Long,
    ) : DeviceConnectionState

    data class Failed(
        val error: ConnectionError,
    ) : DeviceConnectionState
}

data class DeviceSource(
    val id: DeviceId,
    val displayName: String,
    val category: DeviceCategory,
    val protocolId: String,
    val capabilities: Set<MetricType>,
)

data class DeviceConnectionStatus(
    val source: DeviceSource,
    val state: DeviceConnectionState,
)
