@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class GlbModelSpec(
    val assetPath: String,
    val targetSizeMeters: Float,
    val sinkMeters: Float = 0.25f,
    val normalizeByWidth: Boolean = false,
)

/**
 * Curated mapping from procedural [PropArchetype] entries to Kenney CC0 1.0 `.glb` models
 * bundled under `android/app/src/main/assets/models/`. Returning `null` selects the solid
 * procedural hero mesh (navigable bridges, wooden docks, promenade railings, glowing regatta buoys).
 */
object GlbPropCatalog {
    val glbSpecs: Map<PropArchetype, GlbModelSpec> =
        mapOf(
            PropArchetype.PINE_SPRUCE to GlbModelSpec("models/tree_pineTallA_detailed.glb", 12.0f, 0.45f),
            PropArchetype.PINE_SCOTS to GlbModelSpec("models/tree_pineTallB_detailed.glb", 10.5f, 0.45f),
            PropArchetype.OAK_BROADLEAF to GlbModelSpec("models/tree_oak.glb", 9.0f, 0.40f),
            PropArchetype.SILVER_BIRCH to GlbModelSpec("models/tree_detailed.glb", 9.5f, 0.40f),
            PropArchetype.WEEPING_WILLOW to GlbModelSpec("models/tree_detailed_fall.glb", 8.5f, 0.40f),
            PropArchetype.SHRUB_JUNIPER to GlbModelSpec("models/plant_bushDetailed.glb", 2.5f, 0.22f),
            PropArchetype.CANYON_SCRUB to GlbModelSpec("models/tree_plateau_fall.glb", 3.8f, 0.28f),
            PropArchetype.CANYON_CACTUS to GlbModelSpec("models/cactus_tall.glb", 3.4f, 0.25f),
            PropArchetype.REEDS_CATTAIL to GlbModelSpec("models/grass_large.glb", 1.55f, 0.18f),
            PropArchetype.MEADOW_GRASS_TUFT to GlbModelSpec("models/plant_bushLarge.glb", 1.45f, 0.18f),
            PropArchetype.DRY_GRASS_TUFT to GlbModelSpec("models/cactus_short.glb", 1.65f, 0.18f),
            PropArchetype.RIVER_FERN to GlbModelSpec("models/plant_bushDetailed.glb", 1.35f, 0.18f),
            PropArchetype.WATER_LILIES to
                GlbModelSpec("models/lily_large.glb", 1.85f, 0.0f, normalizeByWidth = true),
            PropArchetype.MOSSY_DRIFTWOOD to
                GlbModelSpec("models/log_large.glb", 3.2f, 0.18f, normalizeByWidth = true),
            PropArchetype.BOULDER_SMOOTH to GlbModelSpec("models/rock_largeA.glb", 2.5f, 0.42f),
            PropArchetype.BOULDER_CRAG to GlbModelSpec("models/rock_tallA.glb", 4.2f, 0.65f),
            PropArchetype.ALPINE_CABIN to GlbModelSpec("models/building-type-h.glb", 6.8f, 0.42f),
            PropArchetype.CAMP_TENT to GlbModelSpec("models/tent_detailedClosed.glb", 2.5f, 0.20f),
            PropArchetype.SAILBOAT to GlbModelSpec("models/boat-sail-a.glb", 6.8f, 0.22f),
            PropArchetype.ROWBOAT_MOORED to
                GlbModelSpec("models/boat-row-small.glb", 3.2f, 0.12f, normalizeByWidth = true),
            PropArchetype.URBAN_BUILDING to GlbModelSpec("models/building-b.glb", 21.0f, 0.85f),
            PropArchetype.URBAN_BUILDING_ALT to GlbModelSpec("models/building-e.glb", 18.5f, 0.85f),
            PropArchetype.URBAN_TOWER_TALL to GlbModelSpec("models/building-skyscraper-b.glb", 38.0f, 1.00f),
            PropArchetype.URBAN_TOWER_ALT to GlbModelSpec("models/building-skyscraper-c.glb", 34.0f, 1.00f),
            PropArchetype.PROMENADE_LAMP to GlbModelSpec("models/light-curved.glb", 5.8f, 0.15f),
        )

    fun specFor(archetype: PropArchetype): GlbModelSpec? = glbSpecs[archetype]

    fun writeTransformMatrix(
        p: PropPlacement,
        normScale: Float,
        baseLiftY: Float,
        out: FloatArray,
    ) {
        val c = cos(p.yawRad)
        val s = sin(p.yawRad)
        val sx = p.scaleX * normScale
        val sy = p.scaleY * normScale
        val sz = p.scaleZ * normScale
        out[0] = c * sx
        out[1] = 0f
        out[2] = -s * sx
        out[3] = 0f
        out[4] = 0f
        out[5] = sy
        out[6] = 0f
        out[7] = 0f
        out[8] = s * sz
        out[9] = 0f
        out[10] = c * sz
        out[11] = 0f
        out[12] = p.x
        out[13] = p.y + baseLiftY * p.scaleY
        out[14] = p.localZ
        out[15] = 1f
    }

    fun computeNormalizedMetrics(
        centerY: Float,
        halfExtentX: Float,
        halfExtentY: Float,
        halfExtentZ: Float,
        spec: GlbModelSpec,
    ): Pair<Float, Float> {
        val rawSpan =
            if (spec.normalizeByWidth) {
                max(halfExtentX, halfExtentZ) * 2f
            } else {
                halfExtentY * 2f
            }.coerceAtLeast(0.05f)
        val normScale = spec.targetSizeMeters / rawSpan
        val minY = (centerY - halfExtentY) * normScale
        val baseLiftY = -minY - spec.sinkMeters
        return normScale to baseLiftY
    }
}
