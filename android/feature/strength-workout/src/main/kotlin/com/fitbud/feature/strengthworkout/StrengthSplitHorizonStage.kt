@file:Suppress("MagicNumber", "MatchingDeclarationName", "LongParameterList", "TooManyFunctions")

package com.fitbud.feature.strengthworkout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.domain.strength.RestTimerState
import com.fitbud.core.domain.strength.StrengthExerciseEntry
import com.fitbud.core.domain.strength.StrengthSetType
import com.fitbud.core.ui.components.DualMuscleEcorcheCanvas
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.components.MeridianViewfinderBox
import com.fitbud.core.ui.components.equipmentLabelEs
import com.fitbud.core.ui.components.formatDurationSeconds
import com.fitbud.core.ui.components.muscleLabelEs
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily

/**
 * Segmented architectural exercise progress strip (`done` Pine, `active` Persimmon, `pending` Warm Parchment).
 */
@Composable
internal fun MeridianExerciseSegmentsBar(
    totalCount: Int,
    activeIndex: Int,
    completedFlags: List<Boolean>,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val count = totalCount.coerceAtLeast(1)
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for (i in 0 until count) {
            val isDone = completedFlags.getOrNull(i) == true
            val isCurrent = i == activeIndex
            val fill =
                when {
                    isCurrent -> ext.signalPersimmon
                    isDone -> ext.pineInk
                    else -> ext.surfaceParchmentWarm
                }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(fill)
                        .border(1.2.dp, ext.borderStrong, RoundedCornerShape(4.dp)),
            )
        }
    }
}

/**
 * Compact horizontal exercise thread selector matching Meridian keycap grammar.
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
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entries.forEachIndexed { idx, entry ->
            val isActive = idx == activeIndex
            val hasDone = entry.sets.any { it.isCompleted }
            val def = exercisesById[entry.exerciseId]
            val bg =
                when {
                    isActive -> ext.pineInk
                    hasDone -> ext.electricLichen
                    else -> ext.surfaceParchment
                }
            val fg =
                when {
                    isActive -> ext.electricLichen
                    hasDone -> Color(0xFF11241E)
                    else -> ext.inkPrimary
                }
            val shape = RoundedCornerShape(8.dp)
            Row(
                modifier =
                    Modifier
                        .clip(shape)
                        .background(bg)
                        .border(1.2.dp, ext.borderStrong, shape)
                        .clickable { onSelectIndex(idx) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = iconForExercise(def),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "%02d".format(idx + 1),
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = fg,
                )
            }
        }
    }
}

/**
 * Compact split Pine / Porcelain dual-anatomy viewfinder card (`03 · FUERZA`, `UI-0007 v1.1.0`).
 * Fixed compact height (`126.dp` expanded / `50.dp` collapsed) eliminates empty dead space while
 * showing BOTH anterior and posterior views side-by-side.
 */
@Composable
internal fun SplitHorizonStageCard(
    liveIntensities: Map<MuscleGroup, Float>,
    activeExercise: ExerciseDefinition? = null,
    targetLabel: String = "OBJ 4×10",
    liveHeartRateBpm: Int? = null,
    liveCaloriesKcal: Double = 0.0,
    expanded: Boolean = true,
    onToggleExpanded: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val muscleText = activeExercise?.primaryMuscle?.let(::muscleLabelEs) ?: "Tren Superior"
    val equipText = activeExercise?.equipment?.let(::equipmentLabelEs) ?: "Fuerza"
    val titleText = activeExercise?.name ?: "Sesión de Fuerza"
    val secondaryText =
        activeExercise
            ?.secondaryMuscles
            ?.takeIf { it.isNotEmpty() }
            ?.take(2)
            ?.joinToString(", ", prefix = "Sec: ") { muscleLabelEs(it) }
    val stageHighlights = computeStageMuscleHighlights(liveIntensities, activeExercise)

    MeridianFieldModule(
        modifier =
            modifier
                .animateContentSize(
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ).clickable(onClick = onToggleExpanded),
        content = null,
        footerGrid = {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "stageExpandTransition",
            ) { isExpanded ->
                if (isExpanded) {
                    Row(modifier = Modifier.fillMaxWidth().height(126.dp)) {
                        SplitStagePineDetails(
                            kicker = "$muscleText · $equipText".uppercase(),
                            titleText = titleText,
                            secondaryText = secondaryText,
                            targetLabel = targetLabel,
                            liveHeartRateBpm = liveHeartRateBpm,
                            liveCaloriesKcal = liveCaloriesKcal,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SplitStagePorcelainWindow(
                            intensities = stageHighlights,
                            modifier = Modifier.width(148.dp).fillMaxHeight(),
                        )
                    }
                } else {
                    SplitStageCollapsedBar(
                        muscleText = muscleText,
                        titleText = titleText,
                        targetLabel = targetLabel,
                    )
                }
            }
        },
    )
}

@Composable
private fun SplitStageCollapsedBar(
    muscleText: String,
    titleText: String,
    targetLabel: String,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(ext.pineInk)
                .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = muscleText.uppercase(),
                fontFamily = MonoFontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
                maxLines = 1,
            )
            Text(
                text = titleText,
                fontFamily = DisplayFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MeridianStampBadge(text = targetLabel, style = MeridianStampStyle.LICHEN)
        Text(
            text = "MAPA ▾",
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF9BB0A8),
        )
    }
}

@Composable
private fun SplitStagePineDetails(
    kicker: String,
    titleText: String,
    secondaryText: String?,
    targetLabel: String,
    liveHeartRateBpm: Int?,
    liveCaloriesKcal: Double = 0.0,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Column(
        modifier = modifier.background(ext.pineInk).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = kicker,
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "▴",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9BB0A8),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = titleText,
                fontFamily = DisplayFontFamily,
                fontSize = 15.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            secondaryText?.let { sec ->
                Text(
                    text = sec,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    color = Color(0xFF9BB0A8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SplitStageMetricBadges(
            targetLabel = targetLabel,
            liveHeartRateBpm = liveHeartRateBpm,
            liveCaloriesKcal = liveCaloriesKcal,
        )
    }
}

@Composable
private fun SplitStageMetricBadges(
    targetLabel: String,
    liveHeartRateBpm: Int?,
    liveCaloriesKcal: Double,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        MeridianStampBadge(text = targetLabel, style = MeridianStampStyle.LICHEN)
        liveHeartRateBpm?.let { bpm ->
            MeridianStampBadge(text = "♥ $bpm", style = MeridianStampStyle.PAPER)
        }
        if (liveCaloriesKcal >= 1.0) {
            MeridianStampBadge(text = "${liveCaloriesKcal.toInt()} kcal", style = MeridianStampStyle.PERSIMMON)
        }
    }
}

@Composable
private fun SplitStagePorcelainWindow(
    intensities: Map<MuscleGroup, Float>,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Row(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .width(FitBudDimens.BorderArchitectural)
                    .fillMaxHeight()
                    .background(ext.borderStrong),
        )
        MeridianViewfinderBox(
            modifier = Modifier.weight(1f).fillMaxHeight().background(Color.White),
            cornerRadius = 0.dp,
            backgroundColor = Color.White,
        ) {
            DualMuscleEcorcheCanvas(
                intensities = intensities,
                compactDual = true,
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * Legacy helper retained for fallback preview/callers.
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
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier =
            modifier
                .clip(shape)
                .background(ext.pineInk)
                .border(FitBudDimens.BorderArchitectural, ext.borderStrong, shape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "-15S",
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = Color(0xFFA5B8B0),
            modifier = Modifier.clickable { onAdjustRest(-15) },
        )
        Text(
            text = "DESCANSO ${formatDurationSeconds(running.remainingSeconds.toLong())}",
            fontFamily = MonoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.electricLichen,
            modifier = Modifier.clickable(onClick = onSkipRest),
        )
        Text(
            "+15S",
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = Color.White,
            modifier = Modifier.clickable { onAdjustRest(15) },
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

private const val SESSION_PROGRESS_MIN_SETS = 4.0f
private const val WORKOUT_BASE_HEAT = 0.24f
private const val SECONDARY_MUSCLE_WEIGHT = 0.5f
private const val ACTIVE_PREVIEW_PRIMARY = 0.16f
private const val ACTIVE_PREVIEW_SECONDARY = 0.09f

/**
 * Computes anatomy highlights for the active strength stage card: preserves full progressive
 * session fatigue accumulated from completed sets and applies only a subtle target preview glow
 * on the active exercise's unworked muscles (`CHG-0038`).
 */
internal fun computeStageMuscleHighlights(
    liveIntensities: Map<MuscleGroup, Float>,
    activeExercise: ExerciseDefinition?,
): Map<MuscleGroup, Float> {
    val result = liveIntensities.mapValues { (_, v) -> v.coerceIn(0f, 1f) }.toMutableMap()
    if (activeExercise != null) {
        val primary = activeExercise.primaryMuscle
        result[primary] = maxOf(result[primary] ?: 0f, ACTIVE_PREVIEW_PRIMARY)
        activeExercise.secondaryMuscles
            .filterNot { it == primary }
            .forEach { sec ->
                result[sec] = maxOf(result[sec] ?: 0f, ACTIVE_PREVIEW_SECONDARY)
            }
    }
    return result
}

internal fun computeLiveMuscleIntensities(
    entries: List<StrengthExerciseEntry>,
    exercisesById: Map<String, ExerciseDefinition>,
): Map<MuscleGroup, Float> {
    val plannedRaw = mutableMapOf<MuscleGroup, Float>()
    val completedRaw = mutableMapOf<MuscleGroup, Float>()
    entries.forEach { entry ->
        val def = exercisesById[entry.exerciseId] ?: return@forEach
        val workingSets = entry.sets.filter { it.setType != StrengthSetType.WARMUP }
        val plannedCount = workingSets.size.toFloat()
        val completedCount = workingSets.count { it.isCompleted }.toFloat()
        if (plannedCount > 0f) {
            plannedRaw[def.primaryMuscle] = (plannedRaw[def.primaryMuscle] ?: 0f) + plannedCount
            def.secondaryMuscles
                .filterNot { it == def.primaryMuscle }
                .forEach { sec ->
                    plannedRaw[sec] = (plannedRaw[sec] ?: 0f) + plannedCount * SECONDARY_MUSCLE_WEIGHT
                }
        }
        if (completedCount > 0f) {
            completedRaw[def.primaryMuscle] = (completedRaw[def.primaryMuscle] ?: 0f) + completedCount
            def.secondaryMuscles
                .filterNot { it == def.primaryMuscle }
                .forEach { sec ->
                    completedRaw[sec] = (completedRaw[sec] ?: 0f) + completedCount * SECONDARY_MUSCLE_WEIGHT
                }
        }
    }
    return completedRaw.mapValues { (muscle, done) ->
        val denom = maxOf(plannedRaw[muscle] ?: 0f, SESSION_PROGRESS_MIN_SETS)
        val ratio = (done / denom).coerceIn(0f, 1f)
        (WORKOUT_BASE_HEAT + (1f - WORKOUT_BASE_HEAT) * ratio).coerceIn(0f, 1f)
    }
}
