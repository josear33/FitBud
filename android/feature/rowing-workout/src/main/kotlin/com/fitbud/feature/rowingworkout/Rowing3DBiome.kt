package com.fitbud.feature.rowingworkout

import com.fitbud.core.domain.courses.SceneryTheme

enum class Rowing3DBiome(
    val shortLabel: String,
) {
    ALPINE_LAKE("ALPINO"),
    NORDIC_FJORD("FIORDO"),
    CANYON_RIVER("CAÑÓN"),
    URBAN_WATERFRONT("URBANO"),
}

fun SceneryTheme?.toDefault3DBiome(): Rowing3DBiome =
    when (this) {
        SceneryTheme.NORDIC_FJORD -> Rowing3DBiome.NORDIC_FJORD
        SceneryTheme.SUNSET_BAY -> Rowing3DBiome.CANYON_RIVER
        SceneryTheme.CITY_RIVER -> Rowing3DBiome.URBAN_WATERFRONT
        SceneryTheme.ALPINE_LAKE, null -> Rowing3DBiome.ALPINE_LAKE
    }
