@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.fitbud.core.domain.courses.ErgZoneLockConfig
import com.fitbud.core.domain.rowing.GhostPacerConfig
import com.fitbud.core.domain.rowing.GhostPacerMode
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens

data class RowingLaunchConfig(
    val biome: Rowing3DBiome,
    val ghostConfig: GhostPacerConfig,
    val zoneLockConfig: ErgZoneLockConfig?,
    val ftpWatts: Double,
)

/**
 * Pre-flight modal dialog allowing athletes to configure 3D biome, Ghost Pacer,
 * ERG Zone Lock (Zone 2), and FTP watts before launching a rowing session (`CHG-0028` / `TASK-0013`).
 */
@Composable
fun RowingLaunchSheet(
    courseTitle: String,
    defaultBiome: Rowing3DBiome,
    defaultFtpWatts: Double = 200.0,
    onConfirm: (RowingLaunchConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var biome by remember { mutableStateOf(defaultBiome) }
    var ghostModePace by remember { mutableStateOf<Double?>(null) }
    var zoneLockEnabled by remember { mutableStateOf(false) }
    var ftpWatts by remember { mutableDoubleStateOf(defaultFtpWatts) }

    val ext = FitBudThemeTokens.extended
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerLg),
        containerColor = ext.surfaceParchment,
        title = {
            Text(
                text = "Preparar: $courseTitle",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
            )
        },
        text = {
            RowingLaunchBody(
                biome = biome,
                ghostModePace = ghostModePace,
                zoneLockEnabled = zoneLockEnabled,
                ftpWatts = ftpWatts,
                onSelectBiome = { biome = it },
                onSelectGhostPace = { ghostModePace = it },
                onToggleZoneLock = { zoneLockEnabled = it },
                onSelectFtp = { ftpWatts = it },
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val ghostCfg =
                        ghostModePace?.let { pace ->
                            GhostPacerConfig(GhostPacerMode.TARGET_PACE_500M, targetPaceSecPer500m = pace)
                        } ?: GhostPacerConfig(GhostPacerMode.OFF)
                    val zLock = if (zoneLockEnabled) ErgZoneLockConfig() else null
                    onConfirm(RowingLaunchConfig(biome, ghostCfg, zLock, ftpWatts))
                },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                colors = ButtonDefaults.buttonColors(containerColor = ext.glacierFjord),
            ) {
                Text("Remar ahora", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun RowingLaunchBody(
    biome: Rowing3DBiome,
    ghostModePace: Double?,
    zoneLockEnabled: Boolean,
    ftpWatts: Double,
    onSelectBiome: (Rowing3DBiome) -> Unit,
    onSelectGhostPace: (Double?) -> Unit,
    onToggleZoneLock: (Boolean) -> Unit,
    onSelectFtp: (Double) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        LaunchSectionLabel("Entorno 3D")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Rowing3DBiome.entries.forEach { option ->
                FilterChip(
                    selected = biome == option,
                    onClick = { onSelectBiome(option) },
                    label = { Text(option.shortLabel, maxLines = 1) },
                )
            }
        }
        LaunchSectionLabel("Ghost Pacer")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            FilterChip(selected = ghostModePace == null, onClick = { onSelectGhostPace(null) }, label = { Text("Off") })
            FilterChip(
                selected = ghostModePace == 120.0,
                onClick = { onSelectGhostPace(120.0) },
                label = { Text("2:00") },
            )
            FilterChip(
                selected = ghostModePace == 135.0,
                onClick = { onSelectGhostPace(135.0) },
                label = { Text("2:15") },
            )
        }
        LaunchSectionLabel("ERG Zone Lock (Zona 2 · 135–145 bpm)")
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            FilterChip(
                selected = !zoneLockEnabled,
                onClick = { onToggleZoneLock(false) },
                label = { Text("Manual") },
            )
            FilterChip(
                selected = zoneLockEnabled,
                onClick = { onToggleZoneLock(true) },
                label = { Text("Auto Z2") },
            )
        }
        LaunchSectionLabel("FTP de referencia")
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            listOf(160.0, 200.0, 240.0).forEach { w ->
                FilterChip(
                    selected = ftpWatts == w,
                    onClick = { onSelectFtp(w) },
                    label = { Text("${w.toInt()}W") },
                )
            }
        }
    }
}

@Composable
private fun LaunchSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
}
