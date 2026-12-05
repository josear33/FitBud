@file:Suppress("MagicNumber", "LongMethod")

package com.fitbud.feature.devicediscovery

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.ui.components.ConnectivityStatusPill
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular

@Composable
fun DeviceDiscoveryScreen(
    state: DeviceDiscoveryUiState,
    onToggleScan: () -> Unit = {},
    onConnectDevice: (DeviceId) -> Unit = {},
    onDisconnectDevice: (DeviceId) -> Unit = {},
    onToggleFavorite: (DeviceId) -> Unit = {},
    onReconnectKnownDevice: (KnownDeviceUiItem) -> Unit = {},
    onRemoveKnownDevice: (String) -> Unit = {},
    onSendBleLogsEmail: () -> Unit = {},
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
        item {
            DeviceHeaderRow(
                isScanning = state.isScanning,
                cooldownSeconds = state.scanCooldownSecondsRemaining,
                onToggleScan = onToggleScan,
                onHomeClick = onHomeClick,
            )
        }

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
                text = "Dispositivos Habituales",
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.TextPrimaryDark,
            )
        }

        if (state.knownDevices.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(FitBudDimens.CornerMd),
                    color = FitBudColors.SurfaceDark,
                ) {
                    Text(
                        text = "Aún no hay máquinas o wearables guardados. Escanea y conéctate para recordarlos aquí.",
                        modifier = Modifier.padding(FitBudDimens.SpaceMd),
                        style = MaterialTheme.typography.bodySmall,
                        color = FitBudColors.TextSecondaryDark,
                    )
                }
            }
        } else {
            items(state.knownDevices, key = { "known_${it.deviceKey}" }) { known ->
                KnownDeviceRowCard(
                    device = known,
                    onReconnect = { onReconnectKnownDevice(known) },
                    onRemove = { onRemoveKnownDevice(known.deviceKey) },
                )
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

        item {
            BleDiagnosticsLogCard(onSendEmail = onSendBleLogsEmail)
        }
    }
}

@Composable
private fun BleDiagnosticsLogCard(onSendEmail: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        color = FitBudColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Diagnóstico Bluetooth",
                style = MaterialTheme.typography.titleMedium,
                color = FitBudColors.TextPrimaryDark,
            )
            Text(
                text = "Registra en tiempo real únicamente las tramas y comandos BLE en un fichero.",
                style = MaterialTheme.typography.bodySmall,
                color = FitBudColors.TextSecondaryDark,
            )
            OutlinedButton(
                onClick = onSendEmail,
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text("Enviar logs BLE por correo")
            }
        }
    }
}

@Composable
private fun DeviceHeaderRow(
    isScanning: Boolean,
    cooldownSeconds: Int,
    onToggleScan: () -> Unit,
    onHomeClick: () -> Unit,
) {
    val scanDisabled = isScanning || cooldownSeconds > 0
    val buttonLabel =
        when {
            isScanning && cooldownSeconds > 0 -> "Escaneando (${cooldownSeconds}s)"
            isScanning -> "Escaneando..."
            cooldownSeconds > 0 -> "Espera (${cooldownSeconds}s)"
            else -> "Escanear"
        }
    FitBudTopBar(title = "Dispositivos", onHomeClick = onHomeClick) {
        Button(
            onClick = onToggleScan,
            enabled = !scanDisabled,
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = FitBudColors.PrimaryEmerald,
                    contentColor = FitBudColors.BackgroundDark,
                ),
        ) {
            Text(text = buttonLabel)
        }
    }
}

@Composable
private fun KnownDeviceRowCard(
    device: KnownDeviceUiItem,
    onReconnect: () -> Unit,
    onRemove: () -> Unit,
) {
    val icon =
        when (device.category) {
            DeviceCategory.WEARABLE_SMARTWATCH,
            DeviceCategory.WEARABLE_SMART_BAND,
            -> FitBudIcons.Devices
            else -> FitBudIcons.Train
        }
    val statusColor = if (device.isConnected) FitBudColors.PrimaryEmerald else FitBudColors.TextSecondaryDark
    val statusLabel = if (device.isConnected) "Conectado" else "Desconectado"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        color = FitBudColors.SurfaceDark,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(FitBudDimens.SpaceMd),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = statusColor)
                Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = FitBudColors.TextPrimaryDark,
                    )
                    Text(
                        text = "${categoryLabel(device.category)} · $statusLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                if (!device.isConnected) {
                    OutlinedButton(onClick = onReconnect) { Text("Conectar") }
                }
                TextButton(onClick = onRemove) {
                    Text("Quitar", color = FitBudColors.TextSecondaryDark)
                }
            }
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

private fun categoryLabel(category: DeviceCategory): String =
    when (category) {
        DeviceCategory.FITNESS_MACHINE_ROWER -> "Máquina de remo"
        DeviceCategory.FITNESS_MACHINE_TREADMILL -> "Cinta de correr"
        DeviceCategory.FITNESS_MACHINE_INDOOR_BIKE -> "Bicicleta estática"
        DeviceCategory.FITNESS_MACHINE_ELLIPTICAL -> "Elíptica"
        DeviceCategory.WEARABLE_SMARTWATCH -> "Smartwatch"
        DeviceCategory.WEARABLE_SMART_BAND -> "Smart Band"
        DeviceCategory.SENSOR_HEART_RATE_STRAP -> "Banda FC"
        DeviceCategory.SENSOR_CADENCE_POWER -> "Sensor cadencia/potencia"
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
