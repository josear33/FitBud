package com.fitbud.core.data.preferences

import com.fitbud.core.domain.strength.BarbellProfile
import com.fitbud.core.domain.strength.DEFAULT_BANDS
import com.fitbud.core.domain.strength.DEFAULT_MACHINES
import com.fitbud.core.domain.strength.GymMachineItem
import com.fitbud.core.domain.strength.PlateCalculatorEngine
import com.fitbud.core.domain.strength.PulleySystemConfig
import com.fitbud.core.domain.strength.ResistanceBandItem
import com.fitbud.core.domain.strength.UserEquipmentInventory
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val gearJson = Json { ignoreUnknownKeys = true }
private const val DEFAULT_CODEC_PULLEY_STACK_KG = 100.0
private const val DEFAULT_CODEC_PULLEY_STEP_KG = 5.0

@Serializable
private data class BarbellDto(
    val barId: String,
    val name: String,
    val weightKg: Double,
)

@Serializable
private data class BandDto(
    val bandId: String,
    val label: String,
    val minResistanceKg: Double,
    val maxResistanceKg: Double,
    val owned: Boolean,
)

@Serializable
private data class PulleyDto(
    val available: Boolean,
    val ratioLabel: String,
    val maxStackKg: Double,
    val stepKg: Double,
)

@Serializable
private data class MachineDto(
    val machineId: String,
    val label: String,
    val maxWeightKg: Double? = null,
    val owned: Boolean,
)

@Serializable
private data class EquipmentInventoryDto(
    val barbells: List<BarbellDto> = emptyList(),
    val defaultBarId: String = "olympic_20",
    val availablePlatesKg: List<Double> = emptyList(),
    val bands: List<BandDto> = emptyList(),
    val pulley: PulleyDto = PulleyDto(false, "1:1", DEFAULT_CODEC_PULLEY_STACK_KG, DEFAULT_CODEC_PULLEY_STEP_KG),
    val hasDumbbells: Boolean = false,
    val maxDumbbellKg: Double = 40.0,
    val hasKettlebells: Boolean = false,
    val maxKettlebellKg: Double = 24.0,
    val machines: List<MachineDto> = emptyList(),
)

internal fun UserEquipmentInventory.encodeEquipmentJson(): String {
    val dto =
        EquipmentInventoryDto(
            barbells = barbells.map { BarbellDto(it.barId, it.name, it.weightKg) },
            defaultBarId = defaultBarId,
            availablePlatesKg = availablePlatesKg,
            bands = bands.map { BandDto(it.bandId, it.label, it.minResistanceKg, it.maxResistanceKg, it.owned) },
            pulley = PulleyDto(pulley.available, pulley.ratioLabel, pulley.maxStackKg, pulley.stepKg),
            hasDumbbells = hasDumbbells,
            maxDumbbellKg = maxDumbbellKg,
            hasKettlebells = hasKettlebells,
            maxKettlebellKg = maxKettlebellKg,
            machines = machines.map { MachineDto(it.machineId, it.label, it.maxWeightKg, it.owned) },
        )
    return gearJson.encodeToString(dto)
}

internal fun decodeEquipmentInventory(raw: String?): UserEquipmentInventory {
    if (raw.isNullOrBlank()) return UserEquipmentInventory()
    return runCatching {
        val dto = gearJson.decodeFromString<EquipmentInventoryDto>(raw)
        UserEquipmentInventory(
            barbells =
                dto.barbells
                    .map { BarbellProfile(it.barId, it.name, it.weightKg) }
                    .ifEmpty { PlateCalculatorEngine.DEFAULT_BARBELLS },
            defaultBarId = dto.defaultBarId,
            availablePlatesKg = dto.availablePlatesKg.ifEmpty { PlateCalculatorEngine.DEFAULT_METRIC_PLATES },
            bands =
                dto.bands
                    .map { ResistanceBandItem(it.bandId, it.label, it.minResistanceKg, it.maxResistanceKg, it.owned) }
                    .ifEmpty { DEFAULT_BANDS },
            pulley =
                PulleySystemConfig(
                    dto.pulley.available,
                    dto.pulley.ratioLabel,
                    dto.pulley.maxStackKg,
                    dto.pulley.stepKg,
                ),
            hasDumbbells = dto.hasDumbbells,
            maxDumbbellKg = dto.maxDumbbellKg,
            hasKettlebells = dto.hasKettlebells,
            maxKettlebellKg = dto.maxKettlebellKg,
            machines =
                dto.machines
                    .map { GymMachineItem(it.machineId, it.label, it.maxWeightKg, it.owned) }
                    .ifEmpty { DEFAULT_MACHINES },
        )
    }.getOrDefault(UserEquipmentInventory())
}
