@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.R
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily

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
        ThermalGlowRegion(MuscleGroup.CHEST, 0.50f, 0.265f, 0.045f, 0.055f, bridgeBoost = 1.1f),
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
        ThermalGlowRegion(MuscleGroup.ABDUCTORS, 0.365f, 0.545f, 0.042f, 0.056f),
        ThermalGlowRegion(MuscleGroup.ABDUCTORS, 0.635f, 0.545f, 0.042f, 0.056f),
        ThermalGlowRegion(MuscleGroup.HAMSTRINGS, 0.415f, 0.675f, 0.068f, 0.100f),
        ThermalGlowRegion(MuscleGroup.HAMSTRINGS, 0.585f, 0.675f, 0.068f, 0.100f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.405f, 0.840f, 0.050f, 0.090f),
        ThermalGlowRegion(MuscleGroup.CALVES, 0.595f, 0.840f, 0.050f, 0.090f),
    )

private val PERSIMMON_HEAT = Color(0xFFFF521B)
private val PERSIMMON_CORE = Color(0xFFE03D0E)
private val FJORD_HEAT = Color(0xFF158086)
private val PULL_MUSCLES =
    setOf(
        MuscleGroup.UPPER_BACK,
        MuscleGroup.LATS,
        MuscleGroup.LOWER_BACK,
        MuscleGroup.BICEPS,
        MuscleGroup.HAMSTRINGS,
    )

private val FULL_BODY_TARGETS =
    listOf(
        MuscleGroup.CHEST,
        MuscleGroup.UPPER_BACK,
        MuscleGroup.CORE,
        MuscleGroup.QUADRICEPS,
        MuscleGroup.GLUTES,
        MuscleGroup.SHOULDERS,
    )
private const val FULL_BODY_DISTRIBUTED_SCALE = 0.72f

internal fun expandDisplayMuscleIntensities(intensities: Map<MuscleGroup, Float>): Map<MuscleGroup, Float> {
    val fullBodyLevel = (intensities[MuscleGroup.FULL_BODY] ?: 0f).coerceIn(0f, 1f)
    if (fullBodyLevel <= 0f) return intensities
    val expanded = intensities.toMutableMap()
    val shared = (fullBodyLevel * FULL_BODY_DISTRIBUTED_SCALE).coerceIn(0f, 1f)
    FULL_BODY_TARGETS.forEach { muscle ->
        expanded[muscle] = maxOf(expanded[muscle] ?: 0f, shared)
    }
    return expanded
}

/**
 * Color matrix transforming the dark slate anatomy bitmaps into warm ivory porcelain figures
 * resting seamlessly on a crisp `#FFFFFF` viewfinder stage.
 */
private fun buildPorcelainColorFilter(): ColorFilter {
    val matrix =
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0.0f, 0.0f, 0.0f, 255f,
                0.0f, -0.90f, 0.0f, 0.0f, 253f,
                0.0f, 0.0f, -0.94f, 0.0f, 248f,
                0.0f, 0.0f, 0.0f, 1.0f, 0f,
            ),
        )
    return ColorFilter.colorMatrix(matrix)
}

/**
 * Dual sculpted Anterior + Posterior athletic ecorché in Meridian warm-ivory porcelain style
 * on a pure `#FFFFFF` stage. Set [compactDual] to fit both Front and Back views side-by-side
 * inside a compact viewfinder.
 */
@Composable
fun DualMuscleEcorcheCanvas(
    intensities: Map<MuscleGroup, Float>,
    modifier: Modifier = Modifier,
    compactDual: Boolean = false,
) {
    val porcelainFilter = remember { buildPorcelainColorFilter() }
    val displayIntensities = remember(intensities) { expandDisplayMuscleIntensities(intensities) }
    val animatedIntensities =
        MuscleGroup.entries.associateWith { group ->
            val target = (displayIntensities[group] ?: 0f).coerceIn(0f, 1f)
            val animated by animateFloatAsState(
                targetValue = target,
                animationSpec = tween(durationMillis = 320),
                label = "porcelain_${group.name}",
            )
            animated
        }

    DualPorcelainRow(
        intensities = animatedIntensities,
        porcelainFilter = porcelainFilter,
        compactDual = compactDual,
        modifier = modifier,
    )
}

@Composable
private fun DualPorcelainRow(
    intensities: Map<MuscleGroup, Float>,
    porcelainFilter: ColorFilter,
    compactDual: Boolean,
    modifier: Modifier = Modifier,
) {
    val gap = if (compactDual) 2.dp else FitBudDimens.SpaceSm
    val frontLabel = if (compactDual) "FRONT" else "[ ANTERIOR ]"
    val backLabel = if (compactDual) "ESPALDA" else "[ POSTERIOR ]"
    Row(
        modifier = modifier.fillMaxWidth().background(Color.White),
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SinglePorcelainFigure(
            spec =
                PorcelainFigureSpec(
                    label = frontLabel,
                    drawableRes = R.drawable.ecorche_anterior_base,
                    regions = anteriorGlowRegions,
                    intensities = intensities,
                    porcelainFilter = porcelainFilter,
                    compactLabel = compactDual,
                ),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        SinglePorcelainFigure(
            spec =
                PorcelainFigureSpec(
                    label = backLabel,
                    drawableRes = R.drawable.ecorche_posterior_base,
                    regions = posteriorGlowRegions,
                    intensities = intensities,
                    porcelainFilter = porcelainFilter,
                    compactLabel = compactDual,
                ),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

private data class PorcelainFigureSpec(
    val label: String,
    @DrawableRes val drawableRes: Int,
    val regions: List<ThermalGlowRegion>,
    val intensities: Map<MuscleGroup, Float>,
    val porcelainFilter: ColorFilter,
    val compactLabel: Boolean = false,
)

@Composable
private fun SinglePorcelainFigure(
    spec: PorcelainFigureSpec,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.weight(1f).aspectRatio(2f / 3f).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(spec.drawableRes),
                contentDescription = spec.label,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                colorFilter = spec.porcelainFilter,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            spec.regions.forEach { region ->
                                val raw = spec.intensities[region.muscle] ?: 0f
                                val level = (raw * region.bridgeBoost).coerceIn(0f, 1f)
                                if (level > 0.02f) {
                                    val col = if (region.muscle in PULL_MUSCLES) FJORD_HEAT else PERSIMMON_HEAT
                                    drawPorcelainMuscleTint(region, level, col)
                                }
                            }
                        },
            )
        }
        Text(
            text = spec.label,
            fontFamily = MonoFontFamily,
            fontSize = if (spec.compactLabel) 7.5.sp else 9.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = if (spec.compactLabel) 0.3.sp else 0.6.sp,
            color = ext.inkSecondary,
            maxLines = 1,
            modifier = Modifier.padding(top = if (spec.compactLabel) 1.dp else 2.dp),
        )
    }
}

private fun DrawScope.drawPorcelainMuscleTint(
    region: ThermalGlowRegion,
    intensity: Float,
    tint: Color,
) {
    val center = Offset(size.width * region.cx, size.height * region.cy)
    val baseRx = size.width * region.rx
    val baseRy = size.height * region.ry
    val scaleY = if (baseRx > 0f) baseRy / baseRx else 1f
    val radius = baseRx * 1.25f

    val midColor = if (tint == PERSIMMON_HEAT) PERSIMMON_CORE else tint
    scale(scaleX = 1f, scaleY = scaleY, pivot = center) {
        drawCircle(
            brush =
                Brush.radialGradient(
                    colorStops =
                        arrayOf(
                            0.0f to tint.copy(alpha = 0.85f * intensity),
                            0.52f to midColor.copy(alpha = 0.45f * intensity),
                            1.0f to Color.Transparent,
                        ),
                    center = center,
                    radius = radius,
                ),
            radius = radius,
            center = center,
            blendMode = BlendMode.Multiply,
        )
    }
}

/**
 * Meridian Biomechanical Atlas card (`04 · PROGRESO`, `UI-0007` §4.4):
 * white viewfinder with corner reticles, porcelain anterior/posterior figures,
 * hatched Push/Pull split bar, and bordered muscle set stamps.
 */
@Composable
fun MuscleHeatmapCard(
    snapshot: MuscleHeatmapSnapshot,
    modifier: Modifier = Modifier,
    periodLabel: String = "7 DÍAS",
) {
    val ext = FitBudThemeTokens.extended
    val totalSets = snapshot.weightedSetsByMuscle.values.sum().toInt()
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = "CARGA MUSCULAR · $periodLabel",
                headerRight = "$totalSets SERIES",
                bodyPadding = PaddingValues(12.dp),
            ),
    ) {
        if (snapshot.isEmpty) {
            Text(
                text = "Completa series de fuerza para activar el atlas biomecánico y el balance Empuje/Tracción.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
            )
        } else {
            HeatmapAtlasBody(snapshot = snapshot)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeatmapAtlasBody(snapshot: MuscleHeatmapSnapshot) {
    val ext = FitBudThemeTokens.extended
    val pushPullTotal = (snapshot.pushSets + snapshot.pullSets).coerceAtLeast(1.0)
    val pushRatio = (snapshot.pushSets / pushPullTotal).toFloat().coerceIn(0f, 1f)
    val pullRatio = (snapshot.pullSets / pushPullTotal).toFloat().coerceIn(0f, 1f - pushRatio)
    val pushPct = (pushRatio * 100f).toInt()
    val pullPct = 100 - pushPct
    val topMuscles = snapshot.weightedSetsByMuscle.entries.sortedByDescending { it.value }.take(5)

    MeridianViewfinderBox(
        modifier = Modifier.fillMaxWidth().height(198.dp),
        backgroundColor = Color.White,
    ) {
        DualMuscleEcorcheCanvas(
            intensities = snapshot.normalizedIntensityByMuscle,
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
    MeridianHatchedGauge(
        primaryFraction = pushRatio,
        secondaryFraction = pullRatio,
        primaryColor = ext.signalPersimmon,
        secondaryColor = ext.glacierFjord,
        modifier = Modifier.padding(top = 10.dp),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "EMPUJE $pushPct%",
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.coralSoftText,
        )
        Text(
            text = "TRACCIÓN $pullPct%",
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.glacierFjord,
        )
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        topMuscles.forEach { (muscle, sets) ->
            MeridianStampBadge(
                text = "${muscleLabelEs(muscle)} · ${formatSetsEs(sets)}",
                style = MeridianStampStyle.PAPER,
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
