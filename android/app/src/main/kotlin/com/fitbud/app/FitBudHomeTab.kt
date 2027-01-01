@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.app.runtime.LaunchedPlanModality
import com.fitbud.app.runtime.WorkoutRecommendation
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.analytics.DailyCoachAction
import com.fitbud.core.domain.analytics.DailyCoachEngine
import com.fitbud.core.domain.analytics.DailyCoachRecommendation
import com.fitbud.core.domain.analytics.MuscleHeatmapSnapshot
import com.fitbud.core.domain.analytics.ReadinessEngine
import com.fitbud.core.domain.analytics.ReadinessInputs
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.domain.analytics.SeasonChallengeEngine
import com.fitbud.core.domain.analytics.SeasonChallengeProgress
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.model.DeviceCategory
import com.fitbud.core.domain.model.DeviceConnectionState
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianHatchedGauge
import com.fitbud.core.ui.components.MeridianIconKeycap
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.components.MeridianTopoMasthead
import com.fitbud.core.ui.components.modalityLabelEs
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import java.util.Calendar
import kotlin.math.roundToInt

private data class FrequentWorkoutItem(
    val title: String,
    val modality: String,
    val count: Int,
    val matchedPlan: SavedWorkoutPlan? = null,
    val matchedCourse: MachineCourse? = null,
)

private data class MonthlyActivitySummary(
    val sessionsCount: Int,
    val totalMinutes: Int,
    val totalMeters: Int,
    val totalVolumeKg: Double,
)

private data class TrainHubData(
    val userName: String,
    val hasMachine: Boolean,
    val hasHrm: Boolean = false,
    val hasWatch: Boolean,
    val hasHealthConnect: Boolean = false,
    val connectedWatchName: String? = null,
    val unitSystem: MeasurementUnitSystem,
    val allSessions: List<WorkoutSessionEntity>,
    val allCourses: List<MachineCourse>,
    val savedPlans: List<SavedWorkoutPlan>,
    val recommendation: WorkoutRecommendation? = null,
    val isRefreshingRecommendation: Boolean = false,
    val readiness: ReadinessSnapshot =
        ReadinessEngine.calculate(ReadinessInputs(acuteLoad7d = 0.0, chronicLoad28d = 0.0)),
    val muscleHeatmap: MuscleHeatmapSnapshot = MuscleHeatmapSnapshot(),
    val sleepMinutes: Int? = null,
    val hrvMillis: Double? = null,
    val rhrBpm: Int? = null,
)

private data class TrainHubCallbacks(
    val onRefreshRecommendation: () -> Unit = {},
    val onDailyCoachAction: (DailyCoachAction) -> Unit = {},
    val onStartRecommendation: (WorkoutRecommendation) -> Unit = {},
    val onOpenExplore: () -> Unit = {},
    val onOpenProfile: () -> Unit = {},
    val onOpenDevices: () -> Unit = {},
    val onOpenChallenges: () -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartCourse: (MachineCourse) -> Unit = {},
    val onStartEmptyStrength: () -> Unit = {},
)

@Composable
internal fun TrainTabContent(
    runtime: FitBudLiveRuntime,
    onOpenExplore: () -> Unit,
    onOpenSettings: (SettingsSubTab) -> Unit,
    onRequestImportHevyCsv: () -> Unit,
    onOpenOverlay: (ActiveWorkoutOverlay) -> Unit,
) {
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val rowingState by runtime.rowing.uiState.collectAsState()
    val historyState by runtime.history.uiState.collectAsState()
    val savedPlans by runtime.savedPlans.collectAsState()
    val recommendation by runtime.recommendation.collectAsState()
    val isRefreshingRecommendation by runtime.isRefreshingRecommendation.collectAsState()
    val readiness by runtime.readinessSnapshot.collectAsState()
    val hasHrmStrap =
        deviceState.discoveredDevices.any { d ->
            d.category == DeviceCategory.SENSOR_HEART_RATE_STRAP &&
                d.connectionState is DeviceConnectionState.Connected
        }
    val hasHealthConnectData =
        deviceState.healthMetrics.hasPermissions ||
            deviceState.healthMetrics.latestHeartRateBpm != null ||
            deviceState.healthMetrics.sleepDurationMinutes != null ||
            deviceState.healthMetrics.restingHeartRateBpm != null
    val userName = deviceState.profile.displayName.ifBlank { deviceState.googleAccount.displayName }

    TrainHubScreen(
        data =
            TrainHubData(
                userName = userName,
                hasMachine = deviceState.connectedMachineId != null,
                hasHrm = hasHrmStrap,
                hasWatch = deviceState.connectedWearableId != null,
                hasHealthConnect = hasHealthConnectData,
                connectedWatchName = deviceState.healthMetrics.connectedWatchName,
                unitSystem = deviceState.profile.unitSystem,
                allSessions = historyState.allSessions,
                allCourses = rowingState.allCourses,
                savedPlans = savedPlans,
                recommendation = recommendation,
                isRefreshingRecommendation = isRefreshingRecommendation,
                readiness = readiness,
                muscleHeatmap = historyState.muscleHeatmap,
                sleepMinutes = deviceState.healthMetrics.sleepDurationMinutes,
                hrvMillis = deviceState.healthMetrics.hrvRmssdMillis,
                rhrBpm = deviceState.healthMetrics.restingHeartRateBpm,
            ),
        callbacks =
            TrainHubCallbacks(
                onRefreshRecommendation = runtime::refreshRecommendation,
                onOpenProfile = { onOpenSettings(SettingsSubTab.PROFILE) },
                onOpenDevices = { onOpenSettings(SettingsSubTab.DEVICES) },
                onOpenChallenges = { onOpenOverlay(ActiveWorkoutOverlay.CHALLENGES) },
                onDailyCoachAction = { action ->
                    when (action) {
                        DailyCoachAction.ONBOARDING_OR_IMPORT_HEVY -> onRequestImportHevyCsv()
                        DailyCoachAction.ACTIVE_RECOVERY -> {
                            runtime.startRowingSession(rowingState.allCourses.firstOrNull())
                            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        }
                        DailyCoachAction.UPPER_BODY_OR_ZONE2_ROW,
                        DailyCoachAction.PROGRESSIVE_STRENGTH_OR_INTERVAL_ROW,
                        -> {
                            runtime.startStrengthSession(null)
                            onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                        }
                    }
                },
                onStartRecommendation = { rec ->
                    when (rec) {
                        is WorkoutRecommendation.RowingCourseRec -> {
                            runtime.startRowingSession(rec.course)
                            onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        }
                        is WorkoutRecommendation.GeneratedStrengthRec -> {
                            when (runtime.startWorkoutFromPlan(rec.plan)) {
                                LaunchedPlanModality.STRENGTH -> onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                                LaunchedPlanModality.ROWING -> onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                                LaunchedPlanModality.HIIT -> onOpenOverlay(ActiveWorkoutOverlay.HIIT)
                                null -> Unit
                            }
                        }
                    }
                },
                onOpenExplore = onOpenExplore,
                onStartPlan = { plan ->
                    when (runtime.startWorkoutFromPlan(plan)) {
                        LaunchedPlanModality.STRENGTH -> onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                        LaunchedPlanModality.ROWING -> onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        LaunchedPlanModality.HIIT -> onOpenOverlay(ActiveWorkoutOverlay.HIIT)
                        null -> Unit
                    }
                },
                onStartCourse = { course ->
                    runtime.startRowingSession(course)
                    onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                },
                onStartEmptyStrength = {
                    runtime.startStrengthSession(null)
                    onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                },
            ),
    )
}

@Composable
private fun TrainHubScreen(
    data: TrainHubData,
    callbacks: TrainHubCallbacks,
) {
    val ext = FitBudThemeTokens.extended
    val frequentWorkouts =
        remember(data.allSessions, data.savedPlans, data.allCourses) {
            computeFrequentWorkouts(data.allSessions, data.savedPlans, data.allCourses)
        }
    val bleCount =
        (if (data.hasMachine) 1 else 0) +
            (if (data.hasHrm) 1 else 0) +
            (if (data.hasWatch || data.connectedWatchName != null) 1 else 0)
    val dailyCoach: DailyCoachRecommendation =
        remember(data.allSessions, data.readiness, data.muscleHeatmap) {
            DailyCoachEngine.fromSnapshots(
                hasHistory = data.allSessions.isNotEmpty(),
                readiness = if (data.allSessions.isNotEmpty()) data.readiness else null,
                heatmap = data.muscleHeatmap,
            )
        }
    val topChallenge = remember(data.allSessions) { computeMonthlyChallenges(data.allSessions).firstOrNull() }
    val featuredCourse = data.allCourses.firstOrNull()
    val distanceMeters = ((featuredCourse?.totalTargetValue ?: 5000.0) / 1000.0)
    val distanceTag = "${"%.1f".format(distanceMeters).replace('.', ',')} KM"

    Column(modifier = Modifier.fillMaxSize()) {
        MeridianTopoMasthead(
            kicker = "RESUMEN DE HOY",
            title = "INICIO",
            actions = {
                MeridianKeycapButton(
                    label = "$bleCount BLE",
                    onClick = callbacks.onOpenDevices,
                    leadingDotColor = if (bleCount > 0) ext.electricLichen else ext.inkDim,
                )
                MeridianIconKeycap(
                    icon = FitBudIcons.Profile,
                    contentDescription = "Perfil",
                    onClick = callbacks.onOpenProfile,
                )
            },
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            item {
                MeridianAltimeterReadinessCard(
                    snapshot = data.readiness,
                    sleepMinutes = data.sleepMinutes,
                    hrvMillis = data.hrvMillis,
                    rhrBpm = data.rhrBpm,
                )
            }
            item {
                val activeRec = data.recommendation
                val suggestionTitle =
                    when (activeRec) {
                        is WorkoutRecommendation.RowingCourseRec -> activeRec.course.title
                        is WorkoutRecommendation.GeneratedStrengthRec -> activeRec.plan.name
                        null -> null
                    }
                HomeDailyCoachCard(
                    recommendation = dailyCoach,
                    readiness = if (data.allSessions.isNotEmpty()) data.readiness else null,
                    suggestionTitle = suggestionTitle,
                    isRefreshingSuggestion = data.isRefreshingRecommendation,
                    onRefreshSuggestion = callbacks.onRefreshRecommendation,
                    onActionClick = { action ->
                        if (activeRec != null && data.allSessions.isNotEmpty()) {
                            callbacks.onStartRecommendation(activeRec)
                        } else {
                            callbacks.onDailyCoachAction(action)
                        }
                    },
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MeridianRemoBentoTile(
                        courseTitle = featuredCourse?.title ?: "Lago Alpino",
                        distanceLabel = distanceTag,
                        hasFtmsMachine = data.hasMachine,
                        onLaunchRowing = {
                            if (featuredCourse != null) {
                                callbacks.onStartCourse(featuredCourse)
                            } else {
                                callbacks.onOpenExplore()
                            }
                        },
                        modifier = Modifier.weight(1.02f).fillMaxHeight(),
                    )
                    CurrentMonthCalendarCard(
                        sessions = data.allSessions,
                        modifier = Modifier.weight(1.18f).fillMaxHeight(),
                    )
                }
            }
            topChallenge?.let { challenge ->
                item {
                    HomeMonthlyChallengeStrip(
                        challenge = challenge,
                        onClick = callbacks.onOpenChallenges,
                    )
                }
            }
            if (frequentWorkouts.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (data.allSessions.isEmpty()) "ACCESOS RÁPIDOS" else "FRECUENTES",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.inkSecondary,
                        )
                        Text(
                            text = "VER CATÁLOGO →",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ext.glacierFjord,
                            modifier = Modifier.clickable(onClick = callbacks.onOpenExplore),
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        frequentWorkouts.take(3).forEach { item ->
                            FrequentWorkoutCard(
                                item = item,
                                onStart = {
                                    when {
                                        item.matchedPlan != null -> callbacks.onStartPlan(item.matchedPlan)
                                        item.matchedCourse != null -> callbacks.onStartCourse(item.matchedCourse)
                                        item.modality == WorkoutModality.ROWING.name &&
                                            data.allCourses.isNotEmpty() ->
                                            callbacks.onStartCourse(data.allCourses.first())
                                        else -> callbacks.onStartEmptyStrength()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FrequentWorkoutCard(
    item: FrequentWorkoutItem,
    onStart: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val modalityText = modalityLabelEs(item.modality)
    val badgeText = if (item.count > 0) "${item.count} SES. · $modalityText" else modalityText
    val isRowing = item.modality == WorkoutModality.ROWING.name
    MeridianFieldModule(
        config = MeridianModuleConfig(bodyPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkPrimary,
                    maxLines = 1,
                )
                Text(
                    text = badgeText.uppercase(),
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ext.inkSecondary,
                )
            }
            MeridianKeycapButton(
                label = "INICIAR",
                onClick = onStart,
                style = if (isRowing) MeridianKeycapStyle.FJORD else MeridianKeycapStyle.PERSIMMON,
            )
        }
    }
}

@Composable
private fun HomeMonthlyChallengeStrip(
    challenge: SeasonChallengeProgress,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val pct = (challenge.progressRatio * 100.0).roundToInt()
    MeridianFieldModule(
        modifier = Modifier.clickable(onClick = onClick),
        config =
            MeridianModuleConfig(
                headerLeft = "DESAFÍO DEL MES",
                headerRight = "$pct% →",
                headerRightColor = ext.glacierFjord,
                bodyPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = challenge.definition.title,
                fontFamily = DisplayFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            MeridianStampBadge(
                text = "$pct%",
                style = if (pct >= 100) MeridianStampStyle.LICHEN else MeridianStampStyle.FJORD,
            )
        }
        MeridianHatchedGauge(
            primaryFraction = challenge.progressRatio.toFloat().coerceIn(0f, 1f),
            primaryColor = ext.glacierFjord,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

internal fun computeMonthlyChallenges(sessions: List<WorkoutSessionEntity>): List<SeasonChallengeProgress> {
    val summary = computeMonthlySummary(sessions)
    val hybridCount =
        sessions.count { s ->
            s.notes?.contains("híbrido", ignoreCase = true) == true
        }
    return SeasonChallengeEngine.evaluateMonthlySet(
        monthlyRowMeters = summary.totalMeters.toDouble(),
        monthlyStrengthTonnageKg = summary.totalVolumeKg,
        monthlyHybridSessions = hybridCount,
    )
}

private fun computeMonthlySummary(sessions: List<WorkoutSessionEntity>): MonthlyActivitySummary {
    val cal = Calendar.getInstance()
    val currentYear = cal.get(Calendar.YEAR)
    val currentMonth = cal.get(Calendar.MONTH)
    val monthSessions =
        sessions.filter { session ->
            cal.timeInMillis = session.startedAtUtcMillis
            cal.get(Calendar.YEAR) == currentYear && cal.get(Calendar.MONTH) == currentMonth
        }
    return MonthlyActivitySummary(
        sessionsCount = monthSessions.size,
        totalMinutes = (monthSessions.sumOf { it.activeDurationMillis } / 60_000L).toInt(),
        totalMeters = monthSessions.sumOf { it.totalDistanceMeters }.roundToInt(),
        totalVolumeKg = monthSessions.sumOf { it.totalVolumeKg },
    )
}

private fun computeFrequentWorkouts(
    sessions: List<WorkoutSessionEntity>,
    savedPlans: List<SavedWorkoutPlan>,
    courses: List<MachineCourse>,
): List<FrequentWorkoutItem> {
    if (sessions.isEmpty()) {
        return savedPlans.take(3).map { plan ->
            FrequentWorkoutItem(
                title = plan.name,
                modality = "PLAN GUARDADO",
                count = 0,
                matchedPlan = plan,
            )
        }
    }
    return sessions
        .groupBy { session ->
            val label = session.courseTitle?.takeIf { it.isNotBlank() } ?: session.modality
            label to session.modality
        }.entries
        .sortedByDescending { it.value.size }
        .take(4)
        .map { (key, list) ->
            val (title, modality) = key
            FrequentWorkoutItem(
                title = title,
                modality = modality,
                count = list.size,
                matchedPlan = savedPlans.firstOrNull { it.name.equals(title, ignoreCase = true) },
                matchedCourse = courses.firstOrNull { it.title.equals(title, ignoreCase = true) },
            )
        }
}
