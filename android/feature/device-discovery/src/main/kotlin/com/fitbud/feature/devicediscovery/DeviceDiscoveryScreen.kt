@file:Suppress("MagicNumber", "LongMethod", "TooManyFunctions")

package com.fitbud.feature.devicediscovery

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.strength.UserEquipmentInventory
import com.fitbud.core.ui.components.ConnectivityStatusPill
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.KineticGlassCard
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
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
    onHomeClick: () -> Unit = {},
    showTopBar: Boolean = true,
    equipmentInventory: UserEquipmentInventory = UserEquipmentInventory(),
    onUpdateEquipmentInventory: (UserEquipmentInventory) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item {
            if (showTopBar) {
                DeviceHeaderRow(
                    isScanning = state.isScanning,
                    cooldownSeconds = state.scanCooldownSecondsRemaining,
                    onToggleScan = onToggleScan,
                    onHomeClick = onHomeClick,
                )
            } else {
                SingleScanActionButton(
                    isScanning = state.isScanning,
                    cooldownSeconds = state.scanCooldownSecondsRemaining,
                    onToggleScan = onToggleScan,
                )
            }
        }

        if (state.isScanning) {
            item { KineticLinearScanBar() }
        }

        if (state.errorMessage != null || !state.bluetoothEnabled) {
            item { PermissionOrAdapterBanner(state.errorMessage ?: "Bluetooth desactivado") }
        }

        if (state.watchMissingAppHint) {
            item { WatchHealthConnectInfoCard() }
        }

        item { ThreeSensorCockpitCard(state = state) }

        item {
            Text(
                text = "Dispositivos Habituales",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (state.knownDevices.isEmpty()) {
            item { EmptyKnownDevicesCard() }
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
                color = MaterialTheme.colorScheme.onSurface,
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
            EquipmentInventorySection(
                inventory = equipmentInventory,
                onUpdateInventory = onUpdateEquipmentInventory,
            )
        }
    }
}

@Composable
private fun KineticLinearScanBar() {
    val ext = FitBudThemeTokens.extended
    val transition = rememberInfiniteTransition(label = "bleLinearScan")
    val offsetFrac by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "scanSweep",
    )
    Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
        drawRoundRect(
            color = ext.borderSubtle,
            size = size,
            cornerRadius = CornerRadius(4f, 4f),
        )
        val segW = size.width * 0.38f
        val startX = (size.width - segW) * offsetFrac
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(ext.mintPrimary, ext.violetSecondary), startX, startX + segW),
            topLeft = Offset(startX, 0f),
            size = Size(segW, size.height),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
}

@Composable
private fun SingleScanActionButton(
    isScanning: Boolean,
    cooldownSeconds: Int,
    onToggleScan: () -> Unit,
) {
    val scanDisabled = isScanning || cooldownSeconds > 0
    val buttonLabel =
        when {
            isScanning && cooldownSeconds > 0 -> "Escaneando (${cooldownSeconds}s)"
            isScanning -> "Escaneando sensores..."
            cooldownSeconds > 0 -> "Espera (${cooldownSeconds}s)"
            else -> "Escanear sensores"
        }
    Button(
        onClick = onToggleScan,
        enabled = !scanDisabled,
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
    ) {
        Text(text = buttonLabel)
    }
}

@Composable
private fun WatchHealthConnectInfoCard() {
    val ext = FitBudThemeTokens.extended
    KineticGlassCard(
        backgroundColor = ext.violetSecondary.copy(alpha = 0.08f),
        borderColor = ext.violetSecondary.copy(alpha = 0.36f),
    ) {
        Text(
            text = "Pixel Watch detectado",
            style = MaterialTheme.typography.titleSmall,
            color = ext.inkPrimary,
        )
        Text(
            text =
                "Las constantes vitales se sincronizan con Health Connect. " +
                    "Instala FitBud en Wear OS si deseas controles en la muñeca.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.inkSecondary,
        )
    }
}

@Composable
private fun EmptyKnownDevicesCard() {
    val ext = FitBudThemeTokens.extended
    KineticGlassCard {
        Text(
            text =
                "Aún no hay máquinas o wearables guardados. " +
                    "Pulsa «Escanear sensores» arriba para recordarlos aquí.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.inkSecondary,
        )
    }
}

@Composable
private fun ThreeSensorCockpitCard(state: DeviceDiscoveryUiState) {
    val hasMachine = state.connectedMachineId != null
    val hasHrm =
        state.discoveredDevices.any { d ->
            d.category == DeviceCategory.SENSOR_HEART_RATE_STRAP &&
                d.connectionState is DeviceConnectionState.Connected
        }
    val hasWatch = state.connectedWearableId != null
    val hrPriorityLabel =
        when {
            hasHrm -> "FC activa: Banda de pulso"
            hasWatch -> "FC activa: Wear OS"
            else -> "Sin fuente de frecuencia cardíaca"
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "COCKPIT DE 3 SENSORES",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                ConnectivityStatusPill(
                    label = if (hasMachine) "Máquina LIVE" else "Máquina",
                    connected = hasMachine,
                    modifier = Modifier.weight(1f),
                )
                ConnectivityStatusPill(
                    label = if (hasHrm) "Banda LIVE" else "Banda de pulso",
                    connected = hasHrm,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                ConnectivityStatusPill(
                    label = if (hasWatch) "Watch SYNC" else "Reloj",
                    connected = hasWatch,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = hrPriorityLabel,
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (hasHrm || hasWatch) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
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
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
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
    val statusColor =
        if (device.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val statusLabel = if (device.isConnected) "Conectado" else "Desconectado"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                        color = MaterialTheme.colorScheme.onSurface,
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
                    Text("Quitar", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ConnectivityStatusPill(
                    label =
                        if (isConnected) {
                            if (device.category == DeviceCategory.WEARABLE_SMARTWATCH) "SYNC" else "LIVE"
                        } else {
                            "Disponible"
                        },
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
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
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
        DeviceCategory.SENSOR_HEART_RATE_STRAP -> "Banda de pulso"
        DeviceCategory.SENSOR_CADENCE_POWER -> "Sensor cadencia/potencia"
    }

private fun buildDeviceSubtitle(device: DiscoveredDevice): String {
    val typeText =
        when (device.category) {
            DeviceCategory.FITNESS_MACHINE_ROWER -> "Máquina de remo · BLE"
            DeviceCategory.WEARABLE_SMARTWATCH -> "Wear OS"
            DeviceCategory.SENSOR_HEART_RATE_STRAP -> "Banda de pulso · BLE"
            else -> categoryLabel(device.category)
        }
    val extra =
        when {
            device.batteryPercent != null -> " · Batería ${device.batteryPercent}%"
            device.rssiDbm != null -> " · ${device.rssiDbm} dBm"
            else -> ""
        }
    return "$typeText$extra"
}
