package com.fitbud.feature.devicediscovery

import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.UserPhysiologyProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DeviceDiscoveryTest {
    @Test
    fun `ca01 simultaneous proform rower and pixel watch discovery and connection`() {
        val holder = DeviceDiscoveryStateHolder()
        val rowerId = DeviceId("proform-irw-01")
        val watchId = DeviceId("pixel-watch-01")

        holder.startScan()
        holder.onDeviceDiscovered(
            DiscoveredDevice(
                deviceId = rowerId,
                displayName = "I_RW_PROFORM_RL",
                category = DeviceCategory.FITNESS_MACHINE_ROWER,
                rssiDbm = -55,
            ),
        )
        holder.onDeviceDiscovered(
            DiscoveredDevice(
                deviceId = watchId,
                displayName = "Pixel Watch 3",
                category = DeviceCategory.WEARABLE_SMARTWATCH,
                batteryPercent = 88,
            ),
        )

        holder.connectDevice(rowerId)
        holder.connectDevice(watchId)
        holder.toggleFavorite(rowerId)

        val state = holder.uiState.value
        assertEquals(rowerId, state.connectedMachineId)
        assertEquals(watchId, state.connectedWearableId)
        assertEquals(2, state.discoveredDevices.size)
        assertTrue(state.discoveredDevices.all { it.connectionState == DeviceConnectionState.Connected })
        assertTrue(state.discoveredDevices.first { it.deviceId == rowerId }.isFavorite)
    }

    @Test
    fun `ca02 denied bluetooth scan permission prevents scan without crashing`() {
        val holder = DeviceDiscoveryStateHolder()
        holder.updateAdapterAndPermissionState(
            bluetoothEnabled = true,
            permissionStatus = BlePermissionStatus.DENIED,
        )

        holder.startScan()

        val state = holder.uiState.value
        assertFalse(state.isScanning)
        assertNotNull(state.errorMessage)
    }

    @Test
    fun `ca03 physiology profile computes tanaka max heart rate accurately`() {
        val holder = DeviceDiscoveryStateHolder()
        val profile =
            UserPhysiologyProfile(
                birthYear = 1990,
                weightKg = 78.0,
            )

        holder.updatePhysiologyProfile(profile = profile, currentYear = 2026)

        val state = holder.uiState.value
        assertEquals(183, state.effectiveMaxHeartRate.bpm)
        assertTrue(state.effectiveMaxHeartRate.isEstimated)
        assertEquals(78.0, state.profile.weightKg)
    }
}
