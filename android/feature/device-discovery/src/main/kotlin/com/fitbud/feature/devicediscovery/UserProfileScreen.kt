@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "LongParameterList")

package com.fitbud.feature.devicediscovery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.HealthProfileHydrator
import com.fitbud.core.domain.audio.AudioCoachPreferences
import com.fitbud.core.domain.audio.AudioCoachVoicePersona
import com.fitbud.core.domain.model.BiologicalSex
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PlateInventory
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.MetricReadoutCard
import com.fitbud.core.ui.components.VisualHeroBanner
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.tabular
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MEASUREMENT_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())

private class CircumferenceStates(
    val waist: MutableState<String>,
    val leftBicep: MutableState<String>,
    val rightBicep: MutableState<String>,
    val chest: MutableState<String>,
    val forearm: MutableState<String>,
    val shoulder: MutableState<String>,
    val neck: MutableState<String>,
    val thigh: MutableState<String>,
    val calf: MutableState<String>,
)

private enum class ProfileSubTab(
    val label: String,
) {
    ACCOUNT("Cuenta"),
    BODY("Cuerpo"),
    COACH("Coach"),
    BACKUPS("Backups"),
}

@Composable
fun UserProfileScreen(
    state: DeviceDiscoveryUiState,
    onSaveProfile: (UserPhysiologyProfile) -> Unit = {},
    onPreferencesChange: (WeightUnit, Boolean) -> Unit = { _, _ -> },
    onToggleTheme: (AppThemePreference) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onRequestHealthConnectPermissions: () -> Unit = {},
    onRefreshHealthConnect: () -> Unit = {},
    onToggleDriveAutoSync: (Boolean) -> Unit = {},
    onSelectDriveFolder: () -> Unit = {},
    onSyncDriveNow: () -> Unit = {},
    hevyImport: HevyProfileImportState = HevyProfileImportState(),
    onImportHevyCsv: () -> Unit = {},
    audioCoachPrefs: AudioCoachPreferences = AudioCoachPreferences(),
    plateInventory: PlateInventory = PlateInventory(PlateCalculatorEngine.DEFAULT_METRIC_PLATES),
    onUpdateAudioCoachPrefs: (AudioCoachPreferences) -> Unit = {},
    onPreviewAudioCoachVoice: () -> Unit = {},
    onUpdatePlateInventory: (PlateInventory) -> Unit = {},
    volumeButtonsEnabled: Boolean = false,
    autoDaylightEnabled: Boolean = false,
    onUpdateQolToggles: (Boolean, Boolean) -> Unit = { _, _ -> },
    isRailOnLeft: Boolean = false,
    onToggleRailSide: (Boolean) -> Unit = {},
    onHomeClick: () -> Unit = {},
    showTopBar: Boolean = true,
    openBodyTabInitially: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val profile = state.profile
    val currentYear = DeviceDiscoveryUiState.DEFAULT_REFERENCE_YEAR
    val isMetric = profile.unitSystem == MeasurementUnitSystem.METRIC
    val weightUnit = if (isMetric) "kg" else "lb"
    val lenUnit = if (isMetric) "cm" else "in"
    var name by remember(profile) { mutableStateOf(profile.displayName) }
    var ageText by remember(profile) {
        mutableStateOf(profile.birthYear?.let { (currentYear - it).coerceAtLeast(0).toString() }.orEmpty())
    }
    var selectedSex by remember(profile) { mutableStateOf(profile.sex) }
    var weightText by remember(profile) { mutableStateOf(formatWeightForInput(profile.weightKg, isMetric)) }
    var heightText by remember(profile) { mutableStateOf(formatLengthForInput(profile.heightCm, isMetric)) }
    var bodyFatText by remember(profile) {
        mutableStateOf(profile.bodyMeasurements.bodyFatPercent?.let { "%.1f".format(it) }.orEmpty())
    }
    val circ = rememberCircumferenceStates(profile.bodyMeasurements, isMetric)
    var activeSubTab by rememberSaveable(openBodyTabInitially) {
        mutableStateOf(if (openBodyTabInitially) ProfileSubTab.BODY else ProfileSubTab.ACCOUNT)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        if (showTopBar) {
            item { FitBudTopBar(title = "Perfil", onHomeClick = onHomeClick) }
        }
        item {
            VisualHeroBanner(
                title = resolveProfileHeroTitle(state.googleAccount, name),
                subtitle = "FC máx: ${state.effectiveMaxHeartRate.bpm} bpm · Unidades: $weightUnit / $lenUnit",
                badgeText = if (isMetric) "SISTEMA MÉTRICO" else "SISTEMA IMPERIAL",
            )
        }
        item { ProfileSubTabsRow(selected = activeSubTab, onSelect = { activeSubTab = it }) }
        when (activeSubTab) {
            ProfileSubTab.ACCOUNT -> {
                item {
                    GoogleAccountCard(
                        account = state.googleAccount,
                        onSignIn = onGoogleSignIn,
                        onSignOut = onGoogleSignOut,
                    )
                }
                item {
                    HealthConnectDailyCard(
                        health = state.healthMetrics,
                        onRequestPermissions = onRequestHealthConnectPermissions,
                        onRefresh = onRefreshHealthConnect,
                    )
                }
                item {
                    ProfilePreferencesSection(
                        state = state,
                        isMetric = isMetric,
                        onSaveProfile = onSaveProfile,
                        onPreferencesChange = onPreferencesChange,
                        onToggleTheme = onToggleTheme,
                    )
                }
                item {
                    QolControlsCard(
                        autoDaylightEnabled = autoDaylightEnabled,
                        volumeButtonsEnabled = volumeButtonsEnabled,
                        onUpdateQolToggles = onUpdateQolToggles,
                        isRailOnLeft = isRailOnLeft,
                        onToggleRailSide = onToggleRailSide,
                    )
                }
                item { ProfileZonesLegendCard() }
            }
            ProfileSubTab.BODY -> {
                item {
                    ProfileIdentityCard(
                        name = name,
                        onNameChange = { name = it },
                        ageText = ageText,
                        onAgeChange = { ageText = it },
                        selectedSex = selectedSex,
                        onSexSelected = { selectedSex = it },
                    )
                }
                item {
                    CoreBodyStatsCard(
                        weightText = weightText,
                        onWeightChange = { weightText = it },
                        heightText = heightText,
                        onHeightChange = { heightText = it },
                        bodyFatText = bodyFatText,
                        onBodyFatChange = { bodyFatText = it },
                        weightUnit = weightUnit,
                        lenUnit = lenUnit,
                    )
                }
                item { CircumferencesCard(lenUnit = lenUnit, states = circ) }
                item {
                    Button(
                        onClick = {
                            val updated =
                                buildUpdatedProfile(
                                    profile = profile,
                                    name = name,
                                    ageText = ageText,
                                    currentYear = currentYear,
                                    selectedSex = selectedSex,
                                    weightText = weightText,
                                    heightText = heightText,
                                    bodyFatText = bodyFatText,
                                    isMetric = isMetric,
                                    circ = circ,
                                )
                            onSaveProfile(updated)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchWorkout),
                        shape = RoundedCornerShape(FitBudDimens.CornerFull),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text("Guardar datos corporales", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            ProfileSubTab.COACH -> {
                item {
                    AudioCoachAndBarbellCard(
                        audioPrefs = audioCoachPrefs,
                        plateInventory = plateInventory,
                        onUpdateAudio = onUpdateAudioCoachPrefs,
                        onPreviewVoice = onPreviewAudioCoachVoice,
                        onUpdateInventory = onUpdatePlateInventory,
                    )
                }
            }
            ProfileSubTab.BACKUPS -> {
                item {
                    GoogleDriveSyncCard(
                        account = state.googleAccount,
                        onToggleAutoSync = onToggleDriveAutoSync,
                        onSelectFolder = onSelectDriveFolder,
                        onSyncNow = onSyncDriveNow,
                    )
                }
                item {
                    WeeklyBackupStatusCard(enabled = state.googleAccount.driveSyncEnabled)
                }
                item {
                    HevyImportCard(
                        hevyImport = hevyImport,
                        isMetric = isMetric,
                        weightUnit = weightUnit,
                        lenUnit = lenUnit,
                        onImportHevyCsv = onImportHevyCsv,
                    )
                }
            }
        }
    }
}

private fun resolveProfileHeroTitle(
    account: GoogleAccountUiState,
    localName: String,
): String =
    account.displayName.takeIf { account.isSignedIn && it.isNotBlank() }
        ?: localName.ifBlank { "Tu Perfil Atlético" }

@Composable
private fun ProfilePreferencesSection(
    state: DeviceDiscoveryUiState,
    isMetric: Boolean,
    onSaveProfile: (UserPhysiologyProfile) -> Unit,
    onPreferencesChange: (WeightUnit, Boolean) -> Unit,
    onToggleTheme: (AppThemePreference) -> Unit,
) {
    ProfileUnitsAndAutoPauseCard(
        isMetric = isMetric,
        autoPauseEnabled = state.autoPauseEnabled,
        isDarkTheme = state.themePreference != AppThemePreference.LIGHT,
        onToggleUnit = {
            val nextUnit = if (isMetric) MeasurementUnitSystem.IMPERIAL else MeasurementUnitSystem.METRIC
            val nextWeightUnit = if (nextUnit == MeasurementUnitSystem.METRIC) WeightUnit.KG else WeightUnit.LB
            onSaveProfile(state.profile.copy(unitSystem = nextUnit))
            onPreferencesChange(nextWeightUnit, state.autoPauseEnabled)
        },
        onToggleAutoPause = { enabled -> onPreferencesChange(state.weightUnit, enabled) },
        onToggleDarkTheme = { dark ->
            onToggleTheme(if (dark) AppThemePreference.DARK else AppThemePreference.LIGHT)
        },
    )
}

private fun buildUpdatedProfile(
    profile: UserPhysiologyProfile,
    name: String,
    ageText: String,
    currentYear: Int,
    selectedSex: BiologicalSex,
    weightText: String,
    heightText: String,
    bodyFatText: String,
    isMetric: Boolean,
    circ: CircumferenceStates,
): UserPhysiologyProfile {
    val age = ageText.toIntOrNull()?.coerceIn(10, 110)
    val birthYear = age?.let { currentYear - it }
    return profile.copy(
        displayName = name.trim(),
        birthYear = birthYear ?: profile.birthYear,
        sex = selectedSex,
        weightKg = parseWeightToKg(weightText, isMetric),
        heightCm = parseLengthToCm(heightText, isMetric),
        bodyMeasurements =
            profile.bodyMeasurements.copy(
                waistCm = parseLengthToCm(circ.waist.value, isMetric),
                bodyFatPercent = bodyFatText.replace(',', '.').toDoubleOrNull(),
                leftBicepCm = parseLengthToCm(circ.leftBicep.value, isMetric),
                rightBicepCm = parseLengthToCm(circ.rightBicep.value, isMetric),
                chestCm = parseLengthToCm(circ.chest.value, isMetric),
                forearmCm = parseLengthToCm(circ.forearm.value, isMetric),
                shoulderCm = parseLengthToCm(circ.shoulder.value, isMetric),
                neckCm = parseLengthToCm(circ.neck.value, isMetric),
                thighCm = parseLengthToCm(circ.thigh.value, isMetric),
                calfCm = parseLengthToCm(circ.calf.value, isMetric),
            ),
    )
}

@Composable
private fun ProfileSubTabsRow(
    selected: ProfileSubTab,
    onSelect: (ProfileSubTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        ProfileSubTab.entries.forEach { tab ->
            FilterChip(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                shape = RoundedCornerShape(FitBudDimens.CornerSm),
                label = { Text(tab.label, maxLines = 1) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
    }
}

@Composable
private fun WeeklyBackupStatusCard(enabled: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
        ) {
            Text(
                text = "RESPALDO SEMANAL AUTOMÁTICO",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text =
                    if (enabled) {
                        "Activo (WorkManager cada 7 días con batería y espacio suficientes)."
                    } else {
                        "Desactivado. Activa la sincronización automática de Drive para programarlo."
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TechnicalAvatar(displayName: String) {
    val initials =
        displayName
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "FB" }
    Surface(
        modifier = Modifier.size(FitBudDimens.TechAvatarSize),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun GoogleAccountCard(
    account: GoogleAccountUiState,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Cuenta de Google",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (account.isSignedIn) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TechnicalAvatar(displayName = account.displayName)
                    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXxs)) {
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text("Cerrar sesión de Google")
                }
            } else {
                Text(
                    text = "Inicia sesión con tu perfil de Google del teléfono para sincronizar datos y Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onSignIn,
                    shape = RoundedCornerShape(FitBudDimens.CornerFull),
                    modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Iniciar sesión con Google", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun HealthConnectDailyCard(
    health: HealthDailyMetricsUiState,
    onRequestPermissions: () -> Unit,
    onRefresh: () -> Unit,
) {
    val effectiveHr =
        HealthProfileHydrator.resolveEffectiveHeartRate(
            liveWatchHrBpm = health.liveWatchHeartRateBpm,
            liveWatchAtUtcMillis = health.liveWatchHeartRateUtcMillis,
            healthConnectHrBpm = health.latestHeartRateBpm,
            nowUtcMillis = System.currentTimeMillis(),
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Constantes Vitales y Health Connect",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (health.hasPermissions || health.connectedWatchName != null) {
                    TextButton(onClick = onRefresh) { Text("Actualizar") }
                }
            }
            health.connectedWatchName?.let { watchName ->
                Text(
                    text = "Reloj conectado: $watchName",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (!health.isAvailable) {
                Text(
                    text = "Health Connect no disponible en este dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!health.hasPermissions) {
                Text(
                    text = "Concede permisos de Health Connect para leer pulso, HRV, sueño, peso y altura.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                ) {
                    Text("Conectar Health Connect")
                }
            } else {
                HealthConnectGrantedSummary(health, effectiveHr.bpm, effectiveHr.isLiveFromWatch)
            }
        }
    }
}

@Composable
private fun HealthConnectGrantedSummary(
    health: HealthDailyMetricsUiState,
    effectiveBpm: Int? = null,
    isLiveWatch: Boolean = false,
) {
    val sleepVal = health.sleepDurationMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "--"
    val hrvVal = health.hrvRmssdMillis?.let { "${"%.0f".format(it)}" } ?: "--"
    val pulseVal = effectiveBpm?.toString() ?: "--"
    val pulseUnit = if (isLiveWatch) "bpm*" else "bpm"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        MetricReadoutCard("Pulso actual", pulseVal, pulseUnit, modifier = Modifier.weight(1f))
        MetricReadoutCard(
            "FC reposo",
            health.restingHeartRateBpm?.toString() ?: "--",
            "bpm",
            modifier = Modifier.weight(1f),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        MetricReadoutCard("HRV", hrvVal, "ms", modifier = Modifier.weight(1f))
        MetricReadoutCard("Sueño", sleepVal, "", modifier = Modifier.weight(1f))
    }
    val bodyParts =
        listOfNotNull(
            health.weightKg?.let { "Peso: ${"%.1f".format(it)} kg" },
            health.heightCm?.let { "Altura: ${"%.0f".format(it)} cm" },
            health.bodyFatPercent?.let { "Grasa: ${"%.1f".format(it)}%" },
        )
    if (bodyParts.isNotEmpty()) {
        Text(
            text = bodyParts.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GoogleDriveSyncCard(
    account: GoogleAccountUiState,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectFolder: () -> Unit,
    onSyncNow: () -> Unit,
) {
    var askFolderDialogOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Respaldo AI Coach (Google Drive)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = account.driveSyncEnabled,
                    onCheckedChange = onToggleAutoSync,
                )
            }
            Text(
                text =
                    account.driveFolderName?.let { "Carpeta de destino en Drive: $it" }
                        ?: "Aún no has elegido la carpeta de Google Drive donde guardar las sesiones.",
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (account.hasDriveFolderSelected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
            account.driveSyncStatusMessage?.takeIf { it.isNotBlank() }?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedButton(
                onClick = { askFolderDialogOpen = true },
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(
                    if (account.hasDriveFolderSelected) {
                        "Cambiar carpeta de Drive"
                    } else {
                        "Elegir carpeta de Google Drive"
                    },
                )
            }
            Button(
                onClick = {
                    if (account.hasDriveFolderSelected) {
                        onSyncNow()
                    } else {
                        askFolderDialogOpen = true
                    }
                },
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Subir entrenamientos a Drive ahora", color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }

    if (askFolderDialogOpen) {
        AlertDialog(
            onDismissRequest = { askFolderDialogOpen = false },
            shape = RoundedCornerShape(FitBudDimens.CornerMd),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Carpeta en Google Drive", color = MaterialTheme.colorScheme.secondary) },
            text = {
                Text(
                    text =
                        "Selecciona en el selector del sistema la carpeta de tu Google Drive donde " +
                            "quieres guardar las exportaciones JSON para AI Coach.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        askFolderDialogOpen = false
                        onSelectFolder()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Seleccionar carpeta", color = MaterialTheme.colorScheme.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { askFolderDialogOpen = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun QolControlsCard(
    autoDaylightEnabled: Boolean,
    volumeButtonsEnabled: Boolean,
    onUpdateQolToggles: (Boolean, Boolean) -> Unit,
    isRailOnLeft: Boolean = false,
    onToggleRailSide: (Boolean) -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Comodidad y Controles Rápidos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tema Día automático (07–19h)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Usa alto contraste claro durante el día",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoDaylightEnabled,
                    onCheckedChange = { checked -> onUpdateQolToggles(volumeButtonsEnabled, checked) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Control con botones de volumen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Ajusta resistencia en remo o completa series",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = volumeButtonsEnabled,
                    onCheckedChange = { checked -> onUpdateQolToggles(checked, autoDaylightEnabled) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cinta rápida de Remo 3D a la izquierda",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Aplica al HUD 3D durante sesiones de remo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isRailOnLeft,
                    onCheckedChange = onToggleRailSide,
                )
            }
        }
    }
}

@Composable
private fun ProfileUnitsAndAutoPauseCard(
    isMetric: Boolean,
    autoPauseEnabled: Boolean,
    isDarkTheme: Boolean,
    onToggleUnit: () -> Unit,
    onToggleAutoPause: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Apariencia, Unidades y Preferencias",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tema Obsidian (oscuro)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Desactiva para Modo Día (alto contraste)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = onToggleDarkTheme,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                FilterChip(
                    selected = isMetric,
                    onClick = { if (!isMetric) onToggleUnit() },
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                    label = { Text("Métrico (kg/cm)", maxLines = 1) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                )
                FilterChip(
                    selected = !isMetric,
                    onClick = { if (isMetric) onToggleUnit() },
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                    label = { Text("Imperial (lb/in)", maxLines = 1) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Auto-pausa en máquina de remo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = autoPauseEnabled,
                    onCheckedChange = onToggleAutoPause,
                )
            }
        }
    }
}

@Composable
private fun AudioCoachAndBarbellCard(
    audioPrefs: AudioCoachPreferences,
    plateInventory: PlateInventory,
    onUpdateAudio: (AudioCoachPreferences) -> Unit,
    onPreviewVoice: () -> Unit,
    onUpdateInventory: (PlateInventory) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Audio Coach y Equipo de Discos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            AudioToggleRow(
                label = "Chimes alegres de intervalo y descanso",
                checked = audioPrefs.enableBeeps,
                onCheckedChange = { onUpdateAudio(audioPrefs.copy(enableBeeps = it)) },
            )
            AudioToggleRow(
                label = "Voz TTS animada y atenuar música",
                checked = audioPrefs.enableVoiceTts && audioPrefs.duckMusic,
                onCheckedChange = { onUpdateAudio(audioPrefs.copy(enableVoiceTts = it, duckMusic = true)) },
            )
            AudioToggleRow(
                label = "Vibración háptica en transiciones",
                checked = audioPrefs.enableHaptics,
                onCheckedChange = { onUpdateAudio(audioPrefs.copy(enableHaptics = it)) },
            )
            Text(
                text = "Voz del Coach (tono jovial y motivador)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                AudioCoachVoicePersona.entries.forEach { persona ->
                    FilterChip(
                        selected = audioPrefs.voicePersona == persona,
                        onClick = { onUpdateAudio(audioPrefs.copy(voicePersona = persona, energeticTone = true)) },
                        modifier = Modifier.weight(1f).heightIn(min = FitBudDimens.TouchMin),
                        label = { Text(persona.displayLabel, maxLines = 1) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
            OutlinedButton(
                onClick = onPreviewVoice,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text("Probar voz (${audioPrefs.voicePersona.displayLabel})")
            }
            Text(
                text = "Barra por defecto",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
            ) {
                PlateCalculatorEngine.DEFAULT_BARBELLS.take(3).forEach { bar ->
                    FilterChip(
                        selected = plateInventory.defaultBarId == bar.barId,
                        onClick = { onUpdateInventory(plateInventory.copy(defaultBarId = bar.barId)) },
                        modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                        label = { Text("${bar.weightKg.toInt()} kg") },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun rememberCircumferenceStates(
    m: BodyMeasurements,
    isMetric: Boolean,
): CircumferenceStates =
    remember(m, isMetric) {
        CircumferenceStates(
            waist = mutableStateOf(formatLengthForInput(m.waistCm, isMetric)),
            leftBicep = mutableStateOf(formatLengthForInput(m.leftBicepCm, isMetric)),
            rightBicep = mutableStateOf(formatLengthForInput(m.rightBicepCm, isMetric)),
            chest = mutableStateOf(formatLengthForInput(m.chestCm, isMetric)),
            forearm = mutableStateOf(formatLengthForInput(m.forearmCm, isMetric)),
            shoulder = mutableStateOf(formatLengthForInput(m.shoulderCm, isMetric)),
            neck = mutableStateOf(formatLengthForInput(m.neckCm, isMetric)),
            thigh = mutableStateOf(formatLengthForInput(m.thighCm, isMetric)),
            calf = mutableStateOf(formatLengthForInput(m.calfCm, isMetric)),
        )
    }

@Composable
private fun ProfileIdentityCard(
    name: String,
    onNameChange: (String) -> Unit,
    ageText: String,
    onAgeChange: (String) -> Unit,
    selectedSex: BiologicalSex,
    onSexSelected: (BiologicalSex) -> Unit,
) {
    val sexOptions =
        listOf(
            BiologicalSex.MALE to "Hombre",
            BiologicalSex.FEMALE to "Mujer",
            BiologicalSex.OTHER to "Otro",
            BiologicalSex.UNSPECIFIED to "Omitir",
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text("Datos personales", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Nombre de usuario") },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = onAgeChange,
                    label = { Text("Edad") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                "Sexo",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                sexOptions.forEach { (sex, label) ->
                    FilterChip(
                        selected = selectedSex == sex,
                        onClick = { onSexSelected(sex) },
                        label = { Text(label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoreBodyStatsCard(
    weightText: String,
    onWeightChange: (String) -> Unit,
    heightText: String,
    onHeightChange: (String) -> Unit,
    bodyFatText: String,
    onBodyFatChange: (String) -> Unit,
    weightUnit: String = "kg",
    lenUnit: String = "cm",
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text("Composición base", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                NumericMetricField("Peso ($weightUnit)", weightText, onWeightChange, Modifier.weight(1f))
                NumericMetricField("Altura ($lenUnit)", heightText, onHeightChange, Modifier.weight(1f))
                NumericMetricField("Grasa (%)", bodyFatText, onBodyFatChange, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CircumferencesCard(
    lenUnit: String,
    states: CircumferenceStates,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text("Perímetros corporales ($lenUnit)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                NumericMetricField("Cintura", states.waist.value, { states.waist.value = it }, Modifier.weight(1f))
                NumericMetricField("Pecho", states.chest.value, { states.chest.value = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                NumericMetricField(
                    "Bíceps izq.",
                    states.leftBicep.value,
                    { states.leftBicep.value = it },
                    Modifier.weight(1f),
                )
                NumericMetricField(
                    "Bíceps der.",
                    states.rightBicep.value,
                    { states.rightBicep.value = it },
                    Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                NumericMetricField(
                    "Antebrazo",
                    states.forearm.value,
                    { states.forearm.value = it },
                    Modifier.weight(1f),
                )
                NumericMetricField("Hombro", states.shoulder.value, { states.shoulder.value = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
                NumericMetricField("Cuello", states.neck.value, { states.neck.value = it }, Modifier.weight(1f))
                NumericMetricField("Muslos", states.thigh.value, { states.thigh.value = it }, Modifier.weight(1f))
                NumericMetricField("Pantorrilla", states.calf.value, { states.calf.value = it }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumericMetricField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.tabular(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

@Composable
private fun HevyImportCard(
    hevyImport: HevyProfileImportState,
    isMetric: Boolean,
    weightUnit: String,
    lenUnit: String,
    onImportHevyCsv: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text(
                text = "Importar datos de Hevy",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text =
                    "Importa tus exportaciones de entrenamientos o medidas corporales de Hevy sin duplicados. " +
                        "Las últimas medidas se aplican automáticamente a tu perfil.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onImportHevyCsv,
                shape = RoundedCornerShape(FitBudDimens.CornerFull),
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text("Importar CSV de Hevy")
            }
            if (hevyImport.measurements.isNotEmpty()) {
                Text(
                    text = "Últimas medidas registradas (${hevyImport.measurements.size}):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                hevyImport.measurements.take(5).forEach { entry ->
                    val date =
                        MEASUREMENT_DATE_FORMAT.format(
                            Instant.ofEpochMilli(entry.recordedAtUtcMillis).atZone(ZoneId.systemDefault()),
                        )
                    val weightText =
                        entry.weightKg?.let { "${formatWeightForInput(it, isMetric)} $weightUnit" } ?: "--"
                    val fatText = entry.measurements.bodyFatPercent?.let { "%.1f%%".format(it) } ?: "--"
                    val waistText =
                        entry.measurements.waistCm?.let { "${formatLengthForInput(it, isMetric)} $lenUnit" } ?: "--"
                    Text(
                        text = "$date · Peso: $weightText · Grasa: $fatText · Cintura: $waistText",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileZonesLegendCard() {
    val zoneItems =
        listOf(
            HeartRateZone.Z1 to "Z1 Azul",
            HeartRateZone.Z2 to "Z2 Verde",
            HeartRateZone.Z3 to "Z3 Ámbar",
            HeartRateZone.Z4 to "Z4 Naranja",
            HeartRateZone.Z5 to "Z5 Coral",
        )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            Text("Zonas de Frecuencia Cardíaca", style = MaterialTheme.typography.titleMedium)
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
                        Text(caption, style = MaterialTheme.typography.labelMedium, color = color)
                    }
                }
            }
        }
    }
}

private fun formatWeightForInput(
    weightKg: Double?,
    isMetric: Boolean,
): String =
    weightKg?.let { kg ->
        val value = if (isMetric) kg else UnitConverters.kgToLb(kg)
        "%.1f".format(value)
    }.orEmpty()

private fun formatLengthForInput(
    lengthCm: Double?,
    isMetric: Boolean,
): String =
    lengthCm?.let { cm ->
        val value = if (isMetric) cm else UnitConverters.cmToInches(cm)
        "%.1f".format(value)
    }.orEmpty()

private fun parseWeightToKg(
    raw: String,
    isMetric: Boolean,
): Double? {
    val num = raw.replace(',', '.').toDoubleOrNull() ?: return null
    return if (isMetric) num else UnitConverters.lbToKg(num)
}

private fun parseLengthToCm(
    raw: String,
    isMetric: Boolean,
): Double? {
    val num = raw.replace(',', '.').toDoubleOrNull() ?: return null
    return if (isMetric) num else UnitConverters.inchesToCm(num)
}
