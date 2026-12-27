@file:Suppress("MagicNumber", "MatchingDeclarationName", "LongParameterList", "TooManyFunctions")

package com.fitbud.feature.strengthworkout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.ui.components.DualMuscleEcorcheCanvas
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular

/**
 * Horizontal exercise progression thread with glowing violet-halo active node (`UI-0006` v1.1).
 */
@Composable
internal fun ExerciseThreadRow(
    entries: List<StrengthExerciseEntry>,
    exercisesById: Map<String, ExerciseDefinition>,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        entries.forEachIndexed { idx, entry ->
            ExerciseThreadNode(
                exerciseDef = exercisesById[entry.exerciseId],
                fallbackLabel = entry.exerciseId,
                isActive = idx == activeIndex,
                hasCompleted = entry.sets.any { it.isCompleted },
                onClick = { onSelectIndex(idx) },
            )
            if (idx < entries.lastIndex) {
                Text(
                    text = "→",
                    color = if (idx < activeIndex) ext.violetSecondary else ext.inkDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
    }
}

private data class ThreadNodeStyle(
    val accent: Color,
    val borderColor: Color,
    val iconTint: Color,
    val statusText: String,
)

@Composable
private fun resolveThreadNodeStyle(
    isActive: Boolean,
    hasCompleted: Boolean,
): ThreadNodeStyle {
    val ext = FitBudThemeTokens.extended
    val accent =
        when {
            isActive -> ext.violetSecondary
            hasCompleted -> ext.mintPrimary
            else -> ext.inkDim
        }
    val borderColor =
        when {
            isActive -> accent
            hasCompleted -> accent.copy(alpha = 0.55f)
            else -> ext.borderSubtle
        }
    val statusText =
        when {
            isActive -> "• Actual"
            hasCompleted -> "✓"
            else -> "·"
        }
    return ThreadNodeStyle(
        accent = accent,
        borderColor = borderColor,
        iconTint = if (isActive || hasCompleted) Color.White else ext.inkSecondary,
        statusText = statusText,
    )
}

@Composable
private fun ExerciseThreadNode(
    exerciseDef: ExerciseDefinition?,
    fallbackLabel: String,
    isActive: Boolean,
    hasCompleted: Boolean,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val style = resolveThreadNodeStyle(isActive = isActive, hasCompleted = hasCompleted)
    val title = (exerciseDef?.name ?: fallbackLabel).substringBefore(" (")
    val nodeShape = RoundedCornerShape(12.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 50.dp, height = 42.dp)
                    .drawBehind {
                        if (isActive) {
                            drawRoundRect(
                                Brush.radialGradient(listOf(style.accent.copy(alpha = 0.52f), Color.Transparent)),
                                cornerRadius = CornerRadius(18f, 18f),
                            )
                        }
                    }.clip(nodeShape)
                    .background(if (isActive) style.accent.copy(alpha = 0.16f) else ext.surfaceGlass)
                    .border(BorderStroke(if (isActive) 1.5.dp else 1.dp, style.borderColor), nodeShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForExercise(exerciseDef),
                contentDescription = exerciseDef?.name ?: fallbackLabel,
                tint = style.iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = title,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) ext.inkPrimary else ext.inkSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = style.statusText, fontSize = 8.5.sp, color = style.accent, maxLines = 1)
    }
}

/**
 * Collapsible dark `#070B14` stage showcasing the realistic sculpted Dual Ecorché (`UI-0006` v1.1).
 */
@Composable
internal fun SplitHorizonStageCard(
    liveIntensities: Map<MuscleGroup, Float>,
    dominantSummary: String? = null,
    expanded: Boolean = true,
    onToggleExpanded: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = expanded,
        label = "splitHorizonCollapse",
        modifier = modifier.fillMaxWidth(),
    ) { isExpanded ->
        if (isExpanded) {
            ExpandedStageCard(
                liveIntensities = liveIntensities,
                dominantSummary = dominantSummary,
                onCollapse = onToggleExpanded,
            )
        } else {
            CollapsedStageBar(
                hasLoad = liveIntensities.isNotEmpty(),
                dominantSummary = dominantSummary,
                onExpand = onToggleExpanded,
            )
        }
    }
}

@Composable
private fun ExpandedStageCard(
    liveIntensities: Map<MuscleGroup, Float>,
    dominantSummary: String?,
    onCollapse: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(208.dp)
                .clip(shape)
                .background(Color(0xFF070B14))
                .border(BorderStroke(1.dp, ext.borderSubtle), shape)
                .clickable(onClick = onCollapse)
                .padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceSm),
    ) {
        DualMuscleEcorcheCanvas(
            intensities = liveIntensities,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        )
        Surface(
            shape = RoundedCornerShape(FitBudDimens.CornerFull),
            color = Color(0xCC0D1626),
            border = BorderStroke(1.dp, ext.borderHighlight),
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Text(
                text = dominantSummary?.let { "$it · Ocultar ▴" } ?: "Ocultar ▴",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkPrimary,
            )
        }
    }
}

@Composable
private fun CollapsedStageBar(
    hasLoad: Boolean,
    dominantSummary: String?,
    onExpand: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(Color(0xFF0C1422))
                .border(
                    BorderStroke(1.dp, if (hasLoad) ext.coralEffort.copy(alpha = 0.42f) else ext.borderSubtle),
                    shape,
                )
                .clickable(onClick = onExpand)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (hasLoad) ext.coralEffort else ext.inkDim),
            )
            Text(
                text = "Mapa muscular",
                style = MaterialTheme.typography.labelLarge,
                color = ext.inkPrimary,
            )
            Text(
                text = dominantSummary ?: "Sin carga aún",
                style = MaterialTheme.typography.bodySmall,
                color = if (hasLoad) ext.coralSoftText else ext.inkSecondary,
            )
        }
        Text(
            text = "Ver ▾",
            style = MaterialTheme.typography.labelMedium,
            color = ext.mintPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Pulsating translucent dark-glass bottom rest pill matching the Strength Logger reference.
 */
@Composable
internal fun StrengthRestFloatingPill(
    restTimerState: RestTimerState,
    onAdjustRest: (Int) -> Unit = {},
    onSkipRest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val running = restTimerState as? RestTimerState.Running ?: return
    val transition = rememberInfiniteTransition(label = "restPill60")
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse),
        label = "restPillAlpha",
    )
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier =
            modifier
                .drawBehind {
                    drawRoundRect(
                        Brush.radialGradient(listOf(ext.mintPrimary.copy(alpha = 0.30f * pulse), Color.Transparent)),
                        cornerRadius = CornerRadius(48f, 48f),
                    )
                }.clip(shape)
                .background(Color(0xF0182336))
                .border(BorderStroke(1.dp, ext.borderHighlight.copy(alpha = 0.65f + 0.35f * pulse)), shape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "-15",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = ext.inkSecondary,
            modifier = Modifier.clickable { onAdjustRest(-15) }.padding(4.dp),
        )
        Column(
            modifier = Modifier.clickable(onClick = onSkipRest),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "DESCANSO ${formatDurationSeconds(running.remainingSeconds.toLong())}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(text = "Toca p/ saltar", fontSize = 9.sp, color = ext.inkSecondary)
        }
        Text(
            text = "+15",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = ext.mintPrimary,
            modifier = Modifier.clickable { onAdjustRest(15) }.padding(4.dp),
        )
    }
}

private fun iconForExercise(def: ExerciseDefinition?): ImageVector =
    when (def?.primaryMuscle) {
        MuscleGroup.CHEST -> FitBudIcons.ExBench
        MuscleGroup.LATS, MuscleGroup.UPPER_BACK -> FitBudIcons.ExPullup
        MuscleGroup.QUADRICEPS -> FitBudIcons.ExSquat
        MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.LOWER_BACK -> FitBudIcons.ExDeadlift
        MuscleGroup.SHOULDERS -> FitBudIcons.ExOverhead
        MuscleGroup.CORE -> FitBudIcons.ExCore
        else -> FitBudIcons.RailTrain
    }

internal fun computeLiveMuscleIntensities(
    entries: List<StrengthExerciseEntry>,
    exercisesById: Map<String, ExerciseDefinition>,
): Map<MuscleGroup, Float> {
    val raw = mutableMapOf<MuscleGroup, Float>()
    entries.forEach { entry ->
        val completedCount = entry.sets.count { it.isCompleted }
        if (completedCount > 0) {
            val def = exercisesById[entry.exerciseId]
            def?.primaryMuscle?.let { raw[it] = (raw[it] ?: 0f) + completedCount }
            def?.secondaryMuscles?.forEach { raw[it] = (raw[it] ?: 0f) + completedCount * 0.45f }
        }
    }
    val maxVal = raw.values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
    return raw.mapValues { (_, v) -> (v / maxVal).coerceIn(0f, 1f) }
}

internal fun computeDominantMuscleSets(
    entries: List<StrengthExerciseEntry>,
    exercisesById: Map<String, ExerciseDefinition>,
): Pair<MuscleGroup, Int>? {
    val counts = mutableMapOf<MuscleGroup, Int>()
    entries.forEach { entry ->
        val completed = entry.sets.count { it.isCompleted }
        if (completed > 0) {
            exercisesById[entry.exerciseId]?.primaryMuscle?.let { muscle ->
                counts[muscle] = (counts[muscle] ?: 0) + completed
            }
        }
    }
    return counts.maxByOrNull { it.value }?.let { it.key to it.value }
}

@Preview(widthDp = 360, heightDp = 640, showBackground = true)
@Preview(widthDp = 412, heightDp = 915, showBackground = true)
@Composable
internal fun SplitHorizonStagePreview() {
    FitBudTheme(darkTheme = true) {
        Surface(color = FitBudThemeTokens.extended.canvasBottom) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SplitHorizonStageCard(
                    liveIntensities = mapOf(MuscleGroup.CHEST to 0.95f, MuscleGroup.SHOULDERS to 0.65f),
                    dominantSummary = "Pecho · 4 ser.",
                    expanded = false,
                )
                SplitHorizonStageCard(
                    liveIntensities = mapOf(MuscleGroup.CHEST to 0.95f, MuscleGroup.SHOULDERS to 0.65f),
                    dominantSummary = "Pecho · 4 ser.",
                    expanded = true,
                )
                StrengthRestFloatingPill(
                    restTimerState = RestTimerState.Running("bench", totalSeconds = 90, remainingSeconds = 75),
                    onSkipRest = {},
                )
            }
        }
    }
}
