@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "LongParameterList")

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import com.fitbud.core.domain.model.BiologicalSex
import com.fitbud.core.domain.model.BodyMeasurements
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.UserPhysiologyProfile
import com.fitbud.core.ui.components.FitBudTopBar
import com.fitbud.core.ui.components.VisualHeroBanner
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.colorForHeartRateZone
import com.fitbud.core.ui.theme.tabular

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

@Composable
fun UserProfileScreen(
    state: DeviceDiscoveryUiState,
    onSaveProfile: (UserPhysiologyProfile) -> Unit = {},
    onHomeClick: () -> Unit = {},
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

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = FitBudDimens.SpaceLg, vertical = FitBudDimens.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
    ) {
        item { FitBudTopBar(title = "Perfil", onHomeClick = onHomeClick) }
        item {
            VisualHeroBanner(
                title = name.ifBlank { "Tu Perfil Atlético" },
                subtitle = "FC máx: ${state.effectiveMaxHeartRate.bpm} bpm · Unidades: $weightUnit / $lenUnit",
                badgeText = if (isMetric) "SISTEMA MÉTRICO" else "SISTEMA IMPERIAL",
            )
        }
        item {
            OutlinedButton(
                onClick = {
                    val nextUnit =
                        if (isMetric) MeasurementUnitSystem.IMPERIAL else MeasurementUnitSystem.METRIC
                    onSaveProfile(profile.copy(unitSystem = nextUnit))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
            ) {
                Text(if (isMetric) "Cambiar unidades a Imperial (lb / in)" else "Cambiar unidades a Métrico (kg / cm)")
            }
        }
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
        item { ProfileZonesLegendCard() }
        item {
            Button(
                onClick = {
                    val age = ageText.toIntOrNull()?.coerceIn(10, 110)
                    val birthYear = age?.let { currentYear - it }
                    val updated =
                        profile.copy(
                            displayName = name.trim(),
                            birthYear = birthYear ?: profile.birthYear,
                            sex = selectedSex,
                            weightKg = parseWeightToKg(weightText, isMetric),
                            heightCm = parseLengthToCm(heightText, isMetric),
                            bodyMeasurements =
                                BodyMeasurements(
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
                    onSaveProfile(updated)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchWorkout),
                colors = ButtonDefaults.buttonColors(containerColor = FitBudColors.PrimaryEmerald),
            ) {
                Text("Guardar perfil", color = FitBudColors.BackgroundDark)
            }
        }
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
        color = FitBudColors.SurfaceDark,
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
            Text("Sexo", style = MaterialTheme.typography.labelMedium, color = FitBudColors.TextSecondaryDark)
            Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                sexOptions.forEach { (sex, label) ->
                    FilterChip(
                        selected = selectedSex == sex,
                        onClick = { onSexSelected(sex) },
                        label = { Text(label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FitBudColors.PrimaryEmerald,
                                selectedLabelColor = FitBudColors.BackgroundDark,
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
        color = FitBudColors.SurfaceDark,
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
        color = FitBudColors.SurfaceDark,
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
        color = FitBudColors.SurfaceDark,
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
