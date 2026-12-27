@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.MuscleFatigueLevel
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.R
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudMicroLabelStyle
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular

private data class ThermalGlowRegion(
    val muscle: MuscleGroup,
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    val bridgeBoost: Float = 1f,
)

private val anteriorGlowRegions =
    listOf(
        ThermalGlowRegion(MuscleGroup.CHEST, 0.42f, 0.275f, 0.105f, 0.048f),
        ThermalGlowRegion(MuscleGroup.CHEST, 0.58f, 0.275f, 0.105f, 0.048f),
        ThermalGlowRegion(MuscleGroup.CHEST, 0.50f, 0.265f, 0.045f, 0.055f, bridgeBoost = 1.15f),
        ThermalGlowRegion(MuscleGroup.SHOULDERS, 0.32f, 0.245f, 0.068f, 0.048f),
        ThermalGlowRegion(MuscleGroup.SHOULDERS, 0.68f, 0.245f, 0.068f, 0.048f),
        ThermalGlowRegion(MuscleGroup.BICEPS, 0.295f, 0.335f, 0.050f, 0.062f),
        ThermalGlowRegion(MuscleGroup.BICEPS, 0.705f, 0.335f, 0.050f, 0.062f),
        ThermalGlowRegion(MuscleGroup.FOREARMS, 0.245f, 0.435f, 0.045f, 0.065f),
        ThermalGlowRegion(MuscleGroup.FOREARMS, 0.755f, 0.435f, 0.045f, 0.065f),
        ThermalGlowRegion(MuscleGroup.CORE, 0.50f, 0.385f, 0.088f, 0.088f),
        ThermalGlowRegion(MuscleGroup.QUADRICEPS, 0.425f, 0.585f, 0.072f, 0.115f),
        ThermalGlowRegion(MuscleGroup.QUADRICEPS, 0.575f, 0.585f, 0.072f, 0.115f),
        ThermalGlowRegion(MuscleGroup.ADDUCTORS, 0.465f, 0.57f, 0.038f, 0.080f),
        ThermalGlowRegion(MuscleGroup.ADDUCTORS, 0.535f, 0.57f, 0.038f, 0.080f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.415f, 0.785f, 0.048f, 0.085f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.585f, 0.785f, 0.048f, 0.085f),
    )

private val posteriorGlowRegions =
    listOf(
        ThermalGlowRegion(MuscleGroup.UPPER_BACK, 0.50f, 0.235f, 0.135f, 0.058f),
        ThermalGlowRegion(MuscleGroup.SHOULDERS, 0.315f, 0.255f, 0.068f, 0.046f),
        ThermalGlowRegion(MuscleGroup.SHOULDERS, 0.685f, 0.255f, 0.068f, 0.046f),
        ThermalGlowRegion(MuscleGroup.LATS, 0.415f, 0.335f, 0.090f, 0.075f),
        ThermalGlowRegion(MuscleGroup.LATS, 0.585f, 0.335f, 0.090f, 0.075f),
        ThermalGlowRegion(MuscleGroup.LOWER_BACK, 0.50f, 0.435f, 0.085f, 0.058f),
        ThermalGlowRegion(MuscleGroup.TRICEPS, 0.275f, 0.345f, 0.050f, 0.062f),
        ThermalGlowRegion(MuscleGroup.TRICEPS, 0.725f, 0.345f, 0.050f, 0.062f),
        ThermalGlowRegion(MuscleGroup.FOREARMS, 0.225f, 0.460f, 0.045f, 0.068f),
        ThermalGlowRegion(MuscleGroup.FOREARMS, 0.775f, 0.460f, 0.045f, 0.068f),
        ThermalGlowRegion(MuscleGroup.GLUTES, 0.435f, 0.530f, 0.075f, 0.068f),
        ThermalGlowRegion(MuscleGroup.GLUTES, 0.565f, 0.530f, 0.075f, 0.068f),
        ThermalGlowRegion(MuscleGroup.HAMSTRINGS, 0.415f, 0.675f, 0.068f, 0.100f),
        ThermalGlowRegion(MuscleGroup.HAMSTRINGS, 0.585f, 0.675f, 0.068f, 0.100f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.405f, 0.840f, 0.050f, 0.090f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.595f, 0.840f, 0.050f, 0.090f),
    )

private val THERMAL_OUTER_CORAL = Color(0xFFFF5A32)
private val THERMAL_MID_CORAL = Color(0xFFFF6B42)
private val THERMAL_CORE_GOLD = Color(0xFFFFF2CC)
private val THERMAL_CORE_WARM = Color(0xFFFF8A5B)
private val STAGE_BG = Color(0xFF070B14)

/**
 * Dual sculpted Anterior + Posterior athletic ecorché backed by high-detail dark slate-navy anatomy
 * bitmaps with pale-cyan Fresnel rims and dynamic `BlendMode.Screen` thermal coral-gold muscle glow.
 */
@Composable
fun DualMuscleEcorcheCanvas(
    intensities: Map<MuscleGroup, Float>,
    modifier: Modifier = Modifier,
) {
    val animatedIntensities =
        MuscleGroup.entries.associateWith { group ->
            val target = (intensities[group] ?: 0f).coerceIn(0f, 1f)
            val animated by animateFloatAsState(
                targetValue = target,
                animationSpec = tween(durationMillis = 350),
                label = "ecorche_${group.name}",
            )
            animated
        }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SingleEcorcheFigure(
            label = "ANTERIOR",
            drawableRes = R.drawable.ecorche_anterior_base,
            regions = anteriorGlowRegions,
            intensities = animatedIntensities,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        SingleEcorcheFigure(
            label = "POSTERIOR",
            drawableRes = R.drawable.ecorche_posterior_base,
            regions = posteriorGlowRegions,
            intensities = animatedIntensities,
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

@Composable
private fun SingleEcorcheFigure(
    label: String,
    @DrawableRes drawableRes: Int,
    regions: List<ThermalGlowRegion>,
    intensities: Map<MuscleGroup, Float>,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.weight(1f).aspectRatio(2f / 3f).background(STAGE_BG),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            regions.forEach { region ->
                                val raw = (intensities[region.muscle] ?: 0f) * region.bridgeBoost
                                val level = raw.coerceIn(0f, 1f)
                                if (level > 0.02f) {
                                    drawThermalEllipticalGlow(region, level)
                                }
                            }
                        },
            )
        }
        Text(
            text = label,
            style = FitBudMicroLabelStyle,
            color = ext.inkSecondary,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun DrawScope.drawThermalEllipticalGlow(
    region: ThermalGlowRegion,
    intensity: Float,
) {
    val center = Offset(size.width * region.cx, size.height * region.cy)
    val baseRx = size.width * region.rx
    val baseRy = size.height * region.ry
    val scaleY = if (baseRx > 0f) baseRy / baseRx else 1f
    val outerRadius = baseRx * 1.45f
    val innerRadius = baseRx * 0.78f

    scale(scaleX = 1f, scaleY = scaleY, pivot = center) {
        drawCircle(
            brush =
                Brush.radialGradient(
                    colorStops =
                        arrayOf(
                            0.0f to THERMAL_OUTER_CORAL.copy(alpha = 0.78f * intensity),
                            0.55f to THERMAL_MID_CORAL.copy(alpha = 0.34f * intensity),
                            1.0f to Color.Transparent,
                        ),
                    center = center,
                    radius = outerRadius,
                ),
            radius = outerRadius,
            center = center,
            blendMode = BlendMode.Screen,
        )
        drawCircle(
            brush =
                Brush.radialGradient(
                    colorStops =
                        arrayOf(
                            0.0f to THERMAL_CORE_GOLD.copy(alpha = 0.72f * intensity),
                            0.52f to THERMAL_CORE_WARM.copy(alpha = 0.38f * intensity),
                            1.0f to Color.Transparent,
                        ),
                    center = center,
                    radius = innerRadius,
                ),
            radius = innerRadius,
            center = center,
            blendMode = BlendMode.Screen,
        )
    }
}

@Composable
fun MuscleHeatmapCard(
    snapshot: MuscleHeatmapSnapshot,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    KineticGlassCard(modifier = modifier) {
        Text(
            text = "CARGA MUSCULAR EN VIVO",
            style = FitBudMicroLabelStyle,
            color = ext.mintPrimary,
        )
        if (snapshot.isEmpty) {
            Text(
                text = "Completa series de fuerza para visualizar tu ecorché dual y recuperación 24–48 h.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
            )
        } else {
            val shape = RoundedCornerShape(FitBudDimens.CornerLg)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(248.dp)
                        .clip(shape)
                        .background(STAGE_BG)
                        .border(1.dp, ext.borderSubtle, shape)
                        .padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceMd),
            ) {
                DualMuscleEcorcheCanvas(
                    intensities = snapshot.normalizedIntensityByMuscle,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                )
            }
            HeatmapSummaryColumn(snapshot = snapshot)
        }
    }
}

@Composable
private fun HeatmapSummaryColumn(snapshot: MuscleHeatmapSnapshot) {
    val ext = FitBudThemeTokens.extended
    val fatiguedCount = snapshot.fatigueByMuscle.values.count { it == MuscleFatigueLevel.FATIGUED }
    val recoveringCount = snapshot.fatigueByMuscle.values.count { it == MuscleFatigueLevel.RECOVERING }
    val topMuscles =
        snapshot.weightedSetsByMuscle.entries
            .sortedByDescending { it.value }
            .take(4)

    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
        Text(
            text = "Empuje ${formatSetsEs(snapshot.pushSets)} · Tracción ${formatSetsEs(snapshot.pullSets)}",
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = ext.violetSecondary,
        )
        topMuscles.forEach { (muscle, sets) ->
            HeatmapLoadBarRow(
                label = muscleLabelEs(muscle),
                sets = sets,
                fraction = (snapshot.normalizedIntensityByMuscle[muscle] ?: 0f).coerceIn(0.08f, 1f),
            )
        }
        Text(
            text = "Fatigados <24h: $fatiguedCount · Recup.: $recoveringCount",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = if (fatiguedCount > 0) ext.coralEffort else ext.mintPrimary,
        )
    }
}

@Composable
private fun HeatmapLoadBarRow(
    label: String,
    sets: Double,
    fraction: Float,
) {
    val ext = FitBudThemeTokens.extended
    val barBrush =
        if (fraction >= 0.6f) {
            Brush.horizontalGradient(listOf(ext.violetSecondary, ext.coralEffort))
        } else {
            Brush.horizontalGradient(listOf(ext.mintPrimary, ext.violetSecondary))
        }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = ext.inkPrimary)
            Text(
                "${formatSetsEs(sets)} series",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = ext.inkSecondary,
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(FitBudDimens.CornerFull))
                    .background(ext.borderSubtle),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .clip(RoundedCornerShape(FitBudDimens.CornerFull))
                        .background(barBrush),
            )
        }
    }
}

private val MUSCLE_LABELS_ES: Map<MuscleGroup, String> =
    mapOf(
        MuscleGroup.CHEST to "Pecho",
        MuscleGroup.UPPER_BACK to "Espalda alta",
        MuscleGroup.LATS to "Dorsal",
        MuscleGroup.LOWER_BACK to "Lumbar",
        MuscleGroup.SHOULDERS to "Hombro",
        MuscleGroup.BICEPS to "Bíceps",
        MuscleGroup.TRICEPS to "Tríceps",
        MuscleGroup.FOREARMS to "Antebrazo",
        MuscleGroup.QUADRICEPS to "Cuádriceps",
        MuscleGroup.HAMSTRINGS to "Isquios",
        MuscleGroup.GLUTES to "Glúteos",
        MuscleGroup.CALVES to "Gemelos",
        MuscleGroup.ADDUCTORS to "Aductores",
        MuscleGroup.ABDUCTORS to "Abductores",
        MuscleGroup.CORE to "Core",
        MuscleGroup.FULL_BODY to "Cuerpo completo",
        MuscleGroup.CARDIO to "Cardio",
    )

fun muscleLabelEs(muscle: MuscleGroup): String = MUSCLE_LABELS_ES[muscle] ?: muscle.name
