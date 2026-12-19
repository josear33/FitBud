@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.fitbud.core.domain.analytics.MuscleFatigueLevel
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.theme.FitBudColors
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.tabular

private val HEATMAP_EMPTY_COLOR = Color(0xFF1A212B)
private val HEATMAP_MID_TEAL = Color(0xFF00F0D5)
private val HEATMAP_HIGH_VOLT = Color(0xFFC6FF00)

private data class MuscleRegionRect(
    val muscle: MuscleGroup,
    val leftFraction: Float,
    val topFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
)

private val frontRegions =
    listOf(
        MuscleRegionRect(MuscleGroup.SHOULDERS, 0.24f, 0.16f, 0.14f, 0.09f),
        MuscleRegionRect(MuscleGroup.SHOULDERS, 0.62f, 0.16f, 0.14f, 0.09f),
        MuscleRegionRect(MuscleGroup.CHEST, 0.34f, 0.17f, 0.32f, 0.13f),
        MuscleRegionRect(MuscleGroup.BICEPS, 0.20f, 0.26f, 0.11f, 0.14f),
        MuscleRegionRect(MuscleGroup.BICEPS, 0.69f, 0.26f, 0.11f, 0.14f),
        MuscleRegionRect(MuscleGroup.FOREARMS, 0.18f, 0.41f, 0.10f, 0.14f),
        MuscleRegionRect(MuscleGroup.FOREARMS, 0.72f, 0.41f, 0.10f, 0.14f),
        MuscleRegionRect(MuscleGroup.CORE, 0.37f, 0.31f, 0.26f, 0.21f),
        MuscleRegionRect(MuscleGroup.QUADRICEPS, 0.33f, 0.54f, 0.15f, 0.22f),
        MuscleRegionRect(MuscleGroup.QUADRICEPS, 0.52f, 0.54f, 0.15f, 0.22f),
        MuscleRegionRect(MuscleGroup.CALVES, 0.35f, 0.78f, 0.12f, 0.17f),
        MuscleRegionRect(MuscleGroup.CALVES, 0.53f, 0.78f, 0.12f, 0.17f),
    )

private val backRegions =
    listOf(
        MuscleRegionRect(MuscleGroup.SHOULDERS, 0.24f, 0.16f, 0.14f, 0.09f),
        MuscleRegionRect(MuscleGroup.SHOULDERS, 0.62f, 0.16f, 0.14f, 0.09f),
        MuscleRegionRect(MuscleGroup.UPPER_BACK, 0.35f, 0.16f, 0.30f, 0.11f),
        MuscleRegionRect(MuscleGroup.LATS, 0.32f, 0.28f, 0.36f, 0.13f),
        MuscleRegionRect(MuscleGroup.LOWER_BACK, 0.38f, 0.42f, 0.24f, 0.10f),
        MuscleRegionRect(MuscleGroup.TRICEPS, 0.20f, 0.26f, 0.11f, 0.14f),
        MuscleRegionRect(MuscleGroup.TRICEPS, 0.69f, 0.26f, 0.11f, 0.14f),
        MuscleRegionRect(MuscleGroup.GLUTES, 0.33f, 0.53f, 0.34f, 0.11f),
        MuscleRegionRect(MuscleGroup.HAMSTRINGS, 0.33f, 0.65f, 0.15f, 0.14f),
        MuscleRegionRect(MuscleGroup.HAMSTRINGS, 0.52f, 0.65f, 0.15f, 0.14f),
        MuscleRegionRect(MuscleGroup.CALVES, 0.35f, 0.80f, 0.12f, 0.15f),
        MuscleRegionRect(MuscleGroup.CALVES, 0.53f, 0.80f, 0.12f, 0.15f),
    )

@Composable
fun MuscleHeatmapCard(
    snapshot: MuscleHeatmapSnapshot,
    modifier: Modifier = Modifier,
) {
    var showBack by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(FitBudDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        ) {
            HeatmapHeaderRow(showBack = showBack, onToggleSide = { showBack = it })
            if (snapshot.isEmpty) {
                Text(
                    text = "Completa series de fuerza para visualizar tu mapa muscular y recuperación 24–48 h.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SilhouetteCanvas(
                        regions = if (showBack) backRegions else frontRegions,
                        intensities = snapshot.normalizedIntensityByMuscle,
                        modifier = Modifier.weight(1f).height(210.dp),
                    )
                    HeatmapSummaryColumn(snapshot = snapshot, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeatmapHeaderRow(
    showBack: Boolean,
    onToggleSide: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Mapa Muscular",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
            FilterChip(
                selected = !showBack,
                onClick = { onToggleSide(false) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text("Frontal") },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
            FilterChip(
                selected = showBack,
                onClick = { onToggleSide(true) },
                modifier = Modifier.heightIn(min = FitBudDimens.TouchMin),
                label = { Text("Posterior") },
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
private fun SilhouetteCanvas(
    regions: List<MuscleRegionRect>,
    intensities: Map<MuscleGroup, Float>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawHeadOutline()
        regions.forEach { region ->
            val intensity = (intensities[region.muscle] ?: 0f).coerceIn(0f, 1f)
            val fill = heatmapColorForIntensity(intensity)
            val x = size.width * region.leftFraction
            val y = size.height * region.topFraction
            val w = size.width * region.widthFraction
            val h = size.height * region.heightFraction
            drawRoundRect(
                color = fill,
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }
    }
}

@Composable
private fun HeatmapSummaryColumn(
    snapshot: MuscleHeatmapSnapshot,
    modifier: Modifier = Modifier,
) {
    val fatiguedCount = snapshot.fatigueByMuscle.values.count { it == MuscleFatigueLevel.FATIGUED }
    val recoveringCount = snapshot.fatigueByMuscle.values.count { it == MuscleFatigueLevel.RECOVERING }
    val topMuscles =
        snapshot.weightedSetsByMuscle.entries
            .sortedByDescending { it.value }
            .take(4)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        Text(
            text = "Empuje ${snapshot.pushSets} · Tracción ${snapshot.pullSets}",
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = MaterialTheme.colorScheme.secondary,
        )
        snapshot.imbalanceMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        topMuscles.forEach { (muscle, sets) ->
            Text(
                text = "${muscleLabelEs(muscle)}: ${"%.1f".format(sets)} series",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = "Fatigados <24h: $fatiguedCount · Recup.: $recoveringCount",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = if (fatiguedCount > 0) FitBudColors.AlertDark else MaterialTheme.colorScheme.primary,
        )
    }
}

private fun DrawScope.drawHeadOutline() {
    val headRadius = size.width * 0.085f
    drawCircle(
        color = HEATMAP_EMPTY_COLOR,
        radius = headRadius,
        center = Offset(size.width * 0.5f, size.height * 0.08f),
    )
}

private fun heatmapColorForIntensity(intensity: Float): Color =
    when {
        intensity <= 0.01f -> HEATMAP_EMPTY_COLOR
        intensity < 0.55f -> lerp(HEATMAP_EMPTY_COLOR, HEATMAP_MID_TEAL, intensity / 0.55f)
        else -> lerp(HEATMAP_MID_TEAL, HEATMAP_HIGH_VOLT, (intensity - 0.55f) / 0.45f)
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

private fun muscleLabelEs(muscle: MuscleGroup): String = MUSCLE_LABELS_ES[muscle] ?: muscle.name
