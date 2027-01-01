package com.fitbud.core.domain.strength

/**
 * Full user strength and conditioning gear inventory managed from `Perfil → Equipo` (`CHG-0039`).
 */
data class ResistanceBandItem(
    val bandId: String,
    val label: String,
    val minResistanceKg: Double,
    val maxResistanceKg: Double,
    val owned: Boolean = false,
)

data class PulleySystemConfig(
    val available: Boolean = false,
    val ratioLabel: String = "1:1",
    val maxStackKg: Double = DEFAULT_PULLEY_STACK_KG,
    val stepKg: Double = DEFAULT_PULLEY_STEP_KG,
)

data class GymMachineItem(
    val machineId: String,
    val label: String,
    val maxWeightKg: Double? = null,
    val owned: Boolean = false,
)

data class UserEquipmentInventory(
    val barbells: List<BarbellProfile> = PlateCalculatorEngine.DEFAULT_BARBELLS,
    val defaultBarId: String = "olympic_20",
    val availablePlatesKg: List<Double> = PlateCalculatorEngine.DEFAULT_METRIC_PLATES,
    val bands: List<ResistanceBandItem> = DEFAULT_BANDS,
    val pulley: PulleySystemConfig = PulleySystemConfig(),
    val hasDumbbells: Boolean = false,
    val maxDumbbellKg: Double = DEFAULT_MAX_DUMBBELL_KG,
    val hasKettlebells: Boolean = false,
    val maxKettlebellKg: Double = DEFAULT_MAX_KETTLEBELL_KG,
    val machines: List<GymMachineItem> = DEFAULT_MACHINES,
) {
    fun toPlateInventory(): PlateInventory =
        PlateInventory(
            availablePlatesKg =
                availablePlatesKg.ifEmpty { PlateCalculatorEngine.DEFAULT_METRIC_PLATES },
            defaultBarId =
                if (barbells.any { it.barId == defaultBarId }) {
                    defaultBarId
                } else {
                    barbells.firstOrNull()?.barId ?: "olympic_20"
                },
        )

    fun withAddedBarbell(
        name: String,
        weightKg: Double,
    ): UserEquipmentInventory {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || !weightKg.isFinite() || weightKg <= 0.0) return this
        val id = "custom_bar_${System.currentTimeMillis()}"
        return copy(barbells = barbells + BarbellProfile(barId = id, name = cleanName, weightKg = weightKg))
    }

    fun withToggledPlate(plateKg: Double): UserEquipmentInventory {
        if (!plateKg.isFinite() || plateKg <= 0.0) return this
        val next =
            if (availablePlatesKg.contains(plateKg)) {
                availablePlatesKg.filterNot { it == plateKg }
            } else {
                (availablePlatesKg + plateKg).sortedDescending()
            }
        return copy(availablePlatesKg = next.ifEmpty { listOf(plateKg) })
    }

    fun withAddedBand(
        label: String,
        minKg: Double,
        maxKg: Double,
    ): UserEquipmentInventory {
        val cleanLabel = label.trim()
        val invalidRange = !minKg.isFinite() || !maxKg.isFinite() || maxKg <= 0.0
        if (cleanLabel.isEmpty() || invalidRange) return this
        val safeMin = minKg.coerceIn(0.0, maxKg)
        val id = "custom_band_${System.currentTimeMillis()}"
        val item = ResistanceBandItem(id, cleanLabel, safeMin, maxKg, owned = true)
        return copy(bands = bands + item)
    }

    fun withAddedMachine(
        label: String,
        maxWeightKg: Double? = null,
    ): UserEquipmentInventory {
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty()) return this
        val id = "custom_machine_${System.currentTimeMillis()}"
        return copy(machines = machines + GymMachineItem(id, cleanLabel, maxWeightKg, owned = true))
    }
}

private const val DEFAULT_PULLEY_STACK_KG = 100.0
private const val DEFAULT_PULLEY_STEP_KG = 5.0
private const val DEFAULT_MAX_DUMBBELL_KG = 40.0
private const val DEFAULT_MAX_KETTLEBELL_KG = 24.0
private const val BAND_LIGHT_MIN_KG = 5.0
private const val BAND_LIGHT_MAX_KG = 15.0
private const val BAND_MEDIUM_MIN_KG = 15.0
private const val BAND_MEDIUM_MAX_KG = 30.0
private const val BAND_HEAVY_MIN_KG = 30.0
private const val BAND_HEAVY_MAX_KG = 50.0
private const val BAND_EXTRA_MIN_KG = 50.0
private const val BAND_EXTRA_MAX_KG = 80.0
private const val PLATE_25_KG = 25.0
private const val PLATE_20_KG = 20.0
private const val PLATE_15_KG = 15.0
private const val PLATE_10_KG = 10.0
private const val PLATE_5_KG = 5.0
private const val PLATE_2_5_KG = 2.5
private const val PLATE_1_25_KG = 1.25
private const val PLATE_0_5_KG = 0.5

val DEFAULT_BANDS: List<ResistanceBandItem> =
    listOf(
        ResistanceBandItem("band_light", "Ligera", BAND_LIGHT_MIN_KG, BAND_LIGHT_MAX_KG, owned = false),
        ResistanceBandItem("band_medium", "Media", BAND_MEDIUM_MIN_KG, BAND_MEDIUM_MAX_KG, owned = false),
        ResistanceBandItem("band_heavy", "Fuerte", BAND_HEAVY_MIN_KG, BAND_HEAVY_MAX_KG, owned = false),
        ResistanceBandItem("band_extra", "Extra fuerte", BAND_EXTRA_MIN_KG, BAND_EXTRA_MAX_KG, owned = false),
    )

val DEFAULT_MACHINES: List<GymMachineItem> =
    listOf(
        GymMachineItem("mach_rower", "Máquina de remo", owned = false),
        GymMachineItem("mach_lat_pull", "Jalón / Polea alta", owned = false),
        GymMachineItem("mach_leg_press", "Prensa de piernas", owned = false),
        GymMachineItem("mach_smith", "Multipower (Smith)", owned = false),
        GymMachineItem("mach_pec_deck", "Pec Deck / Aperturas", owned = false),
        GymMachineItem("mach_cable_cross", "Cruce de poleas", owned = false),
    )

val DEFAULT_STANDARD_PLATES_KG: List<Double> =
    listOf(
        PLATE_25_KG,
        PLATE_20_KG,
        PLATE_15_KG,
        PLATE_10_KG,
        PLATE_5_KG,
        PLATE_2_5_KG,
        PLATE_1_25_KG,
        PLATE_0_5_KG,
    )
