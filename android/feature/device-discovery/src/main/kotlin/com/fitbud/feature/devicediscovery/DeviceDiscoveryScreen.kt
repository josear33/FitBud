@file:Suppress("MagicNumber")

package com.fitbud.feature.devicediscovery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.ui.components.ConnectivityStatusPill
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.tabular

@Composable
fun DeviceDiscoveryScreen(
    state: DeviceDiscoveryUiState,
    onToggleScan: () -> Unit = {},
    onConnectDevice: (DeviceId) -> Unit = {},
    onDisconnectDevice: (DeviceId) -> Unit = {},
    onToggleFavorite: (DeviceId) -> Unit = {},
    onPreferencesChange: (WeightUnit, Boolean) -> Unit = { _, _ -> },
    onHomeClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item { DeviceHeaderRow(state.isScanning, onToggleScan, onHomeClick) }

        if (state.errorMessage != null || !state.bluetoothEnabled) {
            item { PermissionOrAdapterBanner(state.errorMessage ?: "Bluetooth desactivado") }
        }

        if (state.watchMissingAppHint) {
            item {
                PermissionOrAdapterBanner("Pixel Watch detectado sin app FitBud instalada en Wear OS.")
            }
        }

        item {
            Text(
                text = "Sensores Conectados y Cercanos",
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.TextPrimaryDark,
            )
        }

        items(state.discoveredDevices, key = { it.deviceId.value }) { device ->
            DeviceRowCard(
                device = device,
                onConnect = { onConnectDevice(device.deviceId) },
                onDisconnect = { onDisconnectDevice(device.deviceId) },
                onToggleFavorite = { onToggleFavorite(device.deviceId) },
            )
        }

        item { PhysiologyProfileCard(state) }
        item {
            GlobalPreferencesCard(
                weightUnit = state.weightUnit,
                autoPauseEnabled = state.autoPauseEnabled,
                onPreferencesChange = onPreferencesChange,
            )
        }
    }
}

@Composable
private fun DeviceHeaderRow(
    isScanning: Boolean,
    onToggleScan: () -> Unit,
    onHomeClick: () -> Unit,
) {
    FitBudTopBar(title = "Dispositivos", onHomeClick = onHomeClick) {
        Button(
            onClick = onToggleScan,
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = FitBudColors.PrimaryEmerald,
                    contentColor = FitBudColors.BackgroundDark,
                ),
        ) {
            Text(text = if (isScanning) "Detener" else "Escanear")
        }
    }
}

@Composable
private fun PermissionOrAdapterBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.WarmupAmber.copy(alpha = 0.16f),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            style = MaterialTheme.typography.bodyMedium,
            color = FitBudColors.WarmupAmber,
        )
    }
}

@Composable
private fun DeviceRowCard(
    device: DiscoveredDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val isConnected = device.connectionState == DeviceConnectionState.Connected
    val subtitle = buildDeviceSubtitle(device)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Row(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = FitBudColors.TextPrimaryDark,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = FitBudColors.TextSecondaryDark,
                )
                ConnectivityStatusPill(
                    label = if (isConnected) "Conectado" else "Disponible",
                    connected = isConnected,
                )
            }
            OutlinedButton(
                onClick = onToggleFavorite,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(text = if (device.isFavorite) "★" else "☆")
            }
            Button(
                onClick = if (isConnected) onDisconnect else onConnect,
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(text = if (isConnected) "Desconectar" else "Conectar")
            }
        }
    }
}

@Composable
private fun PhysiologyProfileCard(state: DeviceDiscoveryUiState) {
    val weightText = state.profile.weightKg?.let { "$it kg" } ?: "-- kg"
    val estimatedTag = if (state.effectiveMaxHeartRate.isEstimated) "Tanaka" else "Manual"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Perfil Fisiológico",
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.TextPrimaryDark,
            )
            Text(
                text = "FC máx ($estimatedTag): ${state.effectiveMaxHeartRate.bpm} bpm · Peso: $weightText",
                style = MaterialTheme.typography.bodyLarge.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = FitBudColors.PrimaryEmerald,
            )
            HeartRateZonesLegendRow()
        }
    }
}

@Composable
private fun HeartRateZonesLegendRow() {
    val zoneItems =
        listOf(
            HeartRateZone.Z1 to "Z1 Azul",
            HeartRateZone.Z2 to "Z2 Verde",
            HeartRateZone.Z3 to "Z3 Ámbar",
            HeartRateZone.Z4 to "Z4 Naranja",
            HeartRateZone.Z5 to "Z5 Coral",
        )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        zoneItems.forEach { (zone, caption) ->
            val color = colorForHeartRateZone(zone)
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(FitBudDimens.CornerSm))
                        .background(color.copy(alpha = 0.2f))
                        .padding(vertical = FitBudDimens.SpaceXs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                )
            }
        }
    }
}

@Composable
private fun GlobalPreferencesCard(
    weightUnit: WeightUnit,
    autoPauseEnabled: Boolean,
    onPreferencesChange: (WeightUnit, Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Unidad de fuerza (${weightUnit.name.lowercase()})",
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedButton(
                    onClick = {
                        val next = if (weightUnit == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG
                        onPreferencesChange(next, autoPauseEnabled)
                    },
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text(text = if (weightUnit == WeightUnit.KG) "Cambiar a lb" else "Cambiar a kg")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Auto-pausa en máquina",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = autoPauseEnabled,
                    onCheckedChange = { enabled -> onPreferencesChange(weightUnit, enabled) },
                )
            }
        }
    }
}

private fun buildDeviceSubtitle(device: DiscoveredDevice): String {
    val typeText =
        when (device.category) {
            DeviceCategory.FITNESS_MACHINE_ROWER -> "Máquina de remo · BLE"
            DeviceCategory.WEARABLE_SMARTWATCH -> "Wear OS"
            else -> device.category.name.lowercase()
        }
    val extra =
        when {
            device.batteryPercent != null -> " · Batería ${device.batteryPercent}%"
            device.rssiDbm != null -> " · ${device.rssiDbm} dBm"
            else -> ""
        }
    return "$typeText$extra"
}
