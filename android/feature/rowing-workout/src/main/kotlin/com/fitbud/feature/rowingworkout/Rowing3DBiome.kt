package com.fitbud.feature.rowingworkout

import com.fitbud.core.domain.courses.SceneryTheme

enum class Rowing3DBiome(
    val shortLabel: String,
) {
    CANYON_RIVER("CAÑÓN"),
    ALPINE_LAKE("ALPINO"),
    URBAN_WATERFRONT("URBANO"),
}

fun SceneryTheme?.toDefault3DBiome(): Rowing3DBiome =
    when (this) {
        SceneryTheme.SUNSET_BAY -> Rowing3DBiome.CANYON_RIVER
        SceneryTheme.CITY_RIVER -> Rowing3DBiome.URBAN_WATERFRONT
        SceneryTheme.ALPINE_LAKE, SceneryTheme.NORDIC_FJORD, null -> Rowing3DBiome.ALPINE_LAKE
    }
