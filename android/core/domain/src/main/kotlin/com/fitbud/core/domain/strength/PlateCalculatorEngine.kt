package com.fitbud.core.domain.strength

import kotlin.math.abs

data class BarbellProfile(
    val barId: String,
    val name: String,
    val weightKg: Double,
)

data class PlateInventory(
    val availablePlatesKg: List<Double>,
    val defaultBarId: String = "olympic_20",
)

data class PlateBreakdown(
    val perSidePlatesKg: List<Double>,
    val achievedTotalKg: Double,
    val remainderKg: Double,
)

object PlateCalculatorEngine {
    private const val EPSILON_KG = 0.001
    private const val SIDES_COUNT = 2.0
    private const val OLYMPIC_BAR_KG = 20.0
    private const val WOMEN_BAR_KG = 15.0
    private const val TRAINING_BAR_KG = 10.0
    private const val EZ_BAR_KG = 7.5
    private const val PLATE_20 = 20.0
    private const val PLATE_10 = 10.0
    private const val PLATE_5 = 5.0
    private const val PLATE_2_5 = 2.5
    private const val PLATE_1_25 = 1.25

    val DEFAULT_BARBELLS: List<BarbellProfile> =
        listOf(
            BarbellProfile(barId = "olympic_20", name = "Olímpica 20 kg", weightKg = OLYMPIC_BAR_KG),
            BarbellProfile(barId = "women_15", name = "Barra 15 kg", weightKg = WOMEN_BAR_KG),
            BarbellProfile(barId = "training_10", name = "Técnica 10 kg", weightKg = TRAINING_BAR_KG),
            BarbellProfile(barId = "ez_7_5", name = "Barra Z 7.5 kg", weightKg = EZ_BAR_KG),
        )

    val DEFAULT_METRIC_PLATES: List<Double> =
        listOf(PLATE_20, PLATE_10, PLATE_5, PLATE_2_5, PLATE_1_25)

    fun calculatePlatesPerSide(
        targetWeightKg: Double,
        barWeightKg: Double,
        availablePlatesKg: List<Double> = DEFAULT_METRIC_PLATES,
    ): PlateBreakdown {
        val safeBar = barWeightKg.coerceAtLeast(0.0)
        if (!targetWeightKg.isFinite() || targetWeightKg <= safeBar) {
            return PlateBreakdown(
                perSidePlatesKg = emptyList(),
                achievedTotalKg = safeBar,
                remainderKg = 0.0,
            )
        }
        val sortedPlates = availablePlatesKg.filter { it.isFinite() && it > 0.0 }.sortedDescending()
        var remainingPerSide = (targetWeightKg - safeBar) / SIDES_COUNT
        val chosen = mutableListOf<Double>()
        for (plate in sortedPlates) {
            while (remainingPerSide + EPSILON_KG >= plate) {
                chosen.add(plate)
                remainingPerSide -= plate
            }
        }
        val achieved = safeBar + chosen.sum() * SIDES_COUNT
        val rem = abs(targetWeightKg - achieved).let { if (it < EPSILON_KG) 0.0 else it }
        return PlateBreakdown(
            perSidePlatesKg = chosen,
            achievedTotalKg = achieved,
            remainderKg = rem,
        )
    }
}
