@file:Suppress("MagicNumber", "TooManyFunctions", "LongMethod", "CyclomaticComplexMethod")

package com.fitbud.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.app.runtime.LaunchedPlanModality
import com.fitbud.core.data.ai.AiRowingCourseRequest
import com.fitbud.core.data.db.StrengthSetLogEntity
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.courses.SceneryMediaSource
import com.fitbud.core.domain.model.DeviceId
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.ExerciseDefinition
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianMechanicalSwitch
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianTopoMasthead
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.feature.devicediscovery.BlePermissionStatus
import com.fitbud.feature.devicediscovery.DeviceDiscoveryScreen
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState
import com.fitbud.feature.devicediscovery.KnownDeviceUiItem
import com.fitbud.feature.rowingworkout.RowingCourseCatalogSection
import com.fitbud.feature.rowingworkout.RowingCourseFilter
import com.fitbud.feature.rowingworkout.RowingLaunchSheet
import com.fitbud.feature.rowingworkout.RowingWorkoutUiState
import com.fitbud.feature.rowingworkout.toDefault3DBiome
import com.fitbud.feature.strengthworkout.ExerciseCatalogFiltersHeader
import com.fitbud.feature.strengthworkout.ExerciseCatalogItemCard
import com.fitbud.feature.strengthworkout.ExerciseDetailDialogHost
import com.fitbud.feature.strengthworkout.StrengthWorkoutUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.UUID

private const val EXERCISE_PAGE_SIZE = 30
private const val SCROLL_PREFETCH_THRESHOLD = 5

private enum class ExploreSubTab(
    val label: String,
) {
    ROUTINES("Rutinas"),
    ROWING("Remo 3D"),
    DEVICES("Equipos"),
}

private sealed interface ExploreAddTarget {
    data class Exercise(val exerciseId: String, val label: String) : ExploreAddTarget

    data class Course(val courseId: String, val label: String) : ExploreAddTarget
}

internal data class ExploreTabActions(
    val onGoHome: () -> Unit,
    val onEditPlan: (SavedWorkoutPlan) -> Unit,
    val onOpenOverlay: (ActiveWorkoutOverlay) -> Unit,
    val onRequestPermissions: () -> Unit,
    val onRequestImportHevyCsv: () -> Unit,
)

private data class ExploreData(
    val rowingState: RowingWorkoutUiState,
    val strengthState: StrengthWorkoutUiState,
    val deviceState: DeviceDiscoveryUiState,
    val allSessions: List<WorkoutSessionEntity>,
    val allStrengthSets: List<StrengthSetLogEntity>,
    val savedPlans: List<SavedWorkoutPlan>,
    val isGeneratingAiCourse: Boolean = false,
)

private data class ExploreCallbacks(
    val onHomeClick: () -> Unit = {},
    val onImportHevyCsv: () -> Unit = {},
    val onRequestPermissions: () -> Unit = {},
    val onToggleScan: () -> Unit = {},
    val onConnectDevice: (DeviceId) -> Unit = {},
    val onDisconnectDevice: (DeviceId) -> Unit = {},
    val onToggleFavorite: (DeviceId) -> Unit = {},
    val onReconnectKnownDevice: (KnownDeviceUiItem) -> Unit = {},
    val onRemoveKnownDevice: (String) -> Unit = {},
    val onCreateNewPlan: () -> Unit = {},
    val onEditPlan: (SavedWorkoutPlan) -> Unit = {},
    val onDeletePlan: (SavedWorkoutPlan) -> Unit = {},
    val onStartPlan: (SavedWorkoutPlan) -> Unit = {},
    val onRowingFilter: (RowingCourseFilter) -> Unit = {},
    val onGenerateAiRowingCourse: (AiRowingCourseRequest, Boolean) -> Unit = { _, _ -> },
    val onStartCourse: (MachineCourse) -> Unit = {},
    val onStartFreeRow: () -> Unit = {},
    val onCreateCourse: () -> Unit = {},
    val onQuickStartExercise: (ExerciseDefinition) -> Unit = {},
    val onAddExerciseToPlan: (ExerciseDefinition) -> Unit = {},
    val onAddCourseToPlan: (MachineCourse) -> Unit = {},
    val onStrengthQuery: (String) -> Unit = {},
    val onStrengthMuscle: (MuscleGroup?) -> Unit = {},
    val onStrengthEquipment: (EquipmentType?) -> Unit = {},
)

@Composable
internal fun ExploreTabContent(
    runtime: FitBudLiveRuntime,
    actions: ExploreTabActions,
) {
    val rowingState by runtime.rowing.uiState.collectAsState()
    val strengthState by runtime.strength.uiState.collectAsState()
    val deviceState by runtime.deviceDiscovery.uiState.collectAsState()
    val historyState by runtime.history.uiState.collectAsState()
    val allStrengthSets by runtime.allStrengthSets.collectAsState()
    val savedPlans by runtime.savedPlans.collectAsState()
    val isGeneratingAiCourse by runtime.isGeneratingRowingCourse.collectAsState()

    var pendingAddTarget by remember { mutableStateOf<ExploreAddTarget?>(null) }
    var launchDialogCourse by remember { mutableStateOf<Pair<Boolean, MachineCourse?>?>(null) }

    ExploreScreen(
        data =
            ExploreData(
                rowingState = rowingState,
                strengthState = strengthState,
                deviceState = deviceState,
                allSessions = historyState.allSessions,
                allStrengthSets = allStrengthSets,
                savedPlans = savedPlans,
                isGeneratingAiCourse = isGeneratingAiCourse,
            ),
        callbacks =
            ExploreCallbacks(
                onHomeClick = actions.onGoHome,
                onImportHevyCsv = actions.onRequestImportHevyCsv,
                onRequestPermissions = actions.onRequestPermissions,
                onToggleScan = {
                    if (deviceState.permissionStatus != BlePermissionStatus.GRANTED) {
                        actions.onRequestPermissions()
                    } else {
                        runtime.toggleBleScan()
                    }
                },
                onConnectDevice = runtime::connectDevice,
                onDisconnectDevice = runtime::disconnectDevice,
                onToggleFavorite = runtime::toggleFavorite,
                onReconnectKnownDevice = runtime::reconnectKnownDevice,
                onRemoveKnownDevice = runtime::removeKnownDevice,
                onCreateNewPlan = {
                    val now = System.currentTimeMillis()
                    actions.onEditPlan(
                        SavedWorkoutPlan(
                            planId = UUID.randomUUID().toString(),
                            name = "Nuevo entrenamiento",
                            activities = emptyList(),
                            createdAtUtcEpochMillis = now,
                            updatedAtUtcEpochMillis = now,
                        ),
                    )
                },
                onEditPlan = actions.onEditPlan,
                onDeletePlan = { plan -> runtime.deleteWorkoutPlan(plan.planId) },
                onStartPlan = { plan ->
                    when (runtime.startWorkoutFromPlan(plan)) {
                        LaunchedPlanModality.STRENGTH -> actions.onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                        LaunchedPlanModality.ROWING -> actions.onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                        LaunchedPlanModality.HIIT -> actions.onOpenOverlay(ActiveWorkoutOverlay.HIIT)
                        null -> Unit
                    }
                },
                onRowingFilter = runtime.rowing::selectFilter,
                onGenerateAiRowingCourse = { request, autoStart ->
                    runtime.generateAiRowingCourse(request = request, autoStart = autoStart) {
                        if (autoStart) actions.onOpenOverlay(ActiveWorkoutOverlay.ROWING)
                    }
                },
                onStartCourse = { course -> launchDialogCourse = true to course },
                onStartFreeRow = { launchDialogCourse = true to null },
                onCreateCourse = { actions.onOpenOverlay(ActiveWorkoutOverlay.COURSE_BUILDER) },
                onQuickStartExercise = { exercise ->
                    runtime.startQuickStrengthExercise(exercise.exerciseId)
                    actions.onOpenOverlay(ActiveWorkoutOverlay.STRENGTH)
                },
                onAddExerciseToPlan = { ex ->
                    pendingAddTarget = ExploreAddTarget.Exercise(ex.exerciseId, ex.name)
                },
                onAddCourseToPlan = { c ->
                    pendingAddTarget = ExploreAddTarget.Course(c.courseId, c.title)
                },
                onStrengthQuery = { query ->
                    runtime.strength.filterCatalog(
                        query,
                        strengthState.selectedMuscle,
                        strengthState.selectedEquipment,
                    )
                },
                onStrengthMuscle = { muscle ->
                    runtime.strength.filterCatalog(
                        strengthState.searchQuery,
                        muscle,
                        strengthState.selectedEquipment,
                    )
                },
                onStrengthEquipment = { eq ->
                    runtime.strength.filterCatalog(
                        strengthState.searchQuery,
                        strengthState.selectedMuscle,
                        eq,
                    )
                },
            ),
    )

    launchDialogCourse?.let { (_, course) ->
        val defaultTheme = (course?.mediaSource as? SceneryMediaSource.Procedural2D)?.theme
        RowingLaunchSheet(
            courseTitle = course?.title ?: "Remo Libre",
            defaultBiome = defaultTheme.toDefault3DBiome(),
            defaultFtpWatts = rowingState.ftpWatts,
            onConfirm = { cfg ->
                launchDialogCourse = null
                runtime.startRowingSession(course)
                runtime.rowing.setGhostPacerConfig(cfg.ghostConfig)
                runtime.rowing.setErgZoneLockConfig(cfg.zoneLockConfig)
                runtime.rowing.setFtpWatts(cfg.ftpWatts)
                lastSelectedLaunchBiome = cfg.biome
                actions.onOpenOverlay(ActiveWorkoutOverlay.ROWING)
            },
            onDismiss = { launchDialogCourse = null },
        )
    }

    pendingAddTarget?.let { target ->
        ExplorePlanPickerOverlay(
            target = target,
            savedPlans = savedPlans,
            runtime = runtime,
            onDismiss = { pendingAddTarget = null },
        )
    }
}

@Composable
private fun ExplorePlanPickerOverlay(
    target: ExploreAddTarget,
    savedPlans: List<SavedWorkoutPlan>,
    runtime: FitBudLiveRuntime,
    onDismiss: () -> Unit,
) {
    val targetLabel =
        when (target) {
            is ExploreAddTarget.Exercise -> target.label
            is ExploreAddTarget.Course -> target.label
        }
    SelectPlanDialog(
        targetName = targetLabel,
        plans = savedPlans,
        onSelectPlan = { plan ->
            when (target) {
                is ExploreAddTarget.Exercise -> runtime.addExerciseToPlan(plan.planId, target.exerciseId)
                is ExploreAddTarget.Course -> runtime.addCourseToPlan(plan.planId, target.courseId)
            }
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun SelectPlanDialog(
    targetName: String,
    plans: List<SavedWorkoutPlan>,
    onSelectPlan: (SavedWorkoutPlan) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FitBudDimens.CornerMd),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Añadir a entrenamiento", color = MaterialTheme.colorScheme.secondary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs)) {
                Text(text = "Elige entrenamiento para «$targetName»:", style = MaterialTheme.typography.bodyMedium)
                if (plans.isEmpty()) {
                    Text(
                        text = "No tienes entrenamientos guardados. Crea uno en Explorar primero.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    plans.forEach { plan ->
                        TextButton(onClick = { onSelectPlan(plan) }, modifier = Modifier.fillMaxWidth()) {
                            Text(text = plan.name, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ExploreScreen(
    data: ExploreData,
    callbacks: ExploreCallbacks,
) {
    val listState = rememberLazyListState()
    var activeTab by rememberSaveable { mutableStateOf(ExploreSubTab.ROUTINES) }
    var showExerciseCatalog by rememberSaveable { mutableStateOf(false) }
    var visibleExerciseCount by rememberSaveable { mutableIntStateOf(EXERCISE_PAGE_SIZE) }
    var inspectedExercise by remember { mutableStateOf<ExerciseDefinition?>(null) }
    val filteredCatalog = data.strengthState.filteredCatalog
    val exerciseNamesById =
        remember(data.strengthState.catalog) {
            data.strengthState.catalog.associate { it.exerciseId to it.name }
        }
    val totalFiltered = filteredCatalog.size
    val visibleExercises =
        remember(filteredCatalog, visibleExerciseCount) { filteredCatalog.take(visibleExerciseCount) }

    LaunchedEffect(
        data.strengthState.searchQuery,
        data.strengthState.selectedMuscle,
        data.strengthState.selectedEquipment,
    ) {
        visibleExerciseCount = EXERCISE_PAGE_SIZE
    }

    LaunchedEffect(listState, totalFiltered, activeTab, showExerciseCatalog) {
        if (activeTab != ExploreSubTab.ROUTINES || !showExerciseCatalog) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to layout.totalItemsCount
        }.distinctUntilChanged().collect { (lastVisible, totalItems) ->
            val nearBottom = totalItems > 0 && lastVisible >= totalItems - SCROLL_PREFETCH_THRESHOLD
            if (nearBottom && visibleExerciseCount < totalFiltered) {
                visibleExerciseCount = (visibleExerciseCount + EXERCISE_PAGE_SIZE).coerceAtMost(totalFiltered)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MeridianTopoMasthead(
            kicker = "RUTINAS Y SESIONES",
            title = "ENTRENAR",
            actions = {
                MeridianKeycapButton(
                    label = "+ PLAN",
                    onClick = callbacks.onCreateNewPlan,
                    style = MeridianKeycapStyle.PERSIMMON,
                )
            },
        )
        MeridianMechanicalSwitch(
            options = ExploreSubTab.entries.map { it.label },
            selectedIndex = ExploreSubTab.entries.indexOf(activeTab).coerceAtLeast(0),
            onSelect = { idx -> activeTab = ExploreSubTab.entries[idx] },
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )
        AnimatedContent(
            targetState = activeTab,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(200)) { dir * it / 6 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(150)) { -dir * it / 8 } + fadeOut(tween(140)))
            },
            modifier = Modifier.weight(1f),
            label = "exploreSubTabTransition",
        ) { currentSubTab ->
            if (currentSubTab == ExploreSubTab.DEVICES) {
                DeviceDiscoveryScreen(
                    state = data.deviceState,
                    onToggleScan = callbacks.onToggleScan,
                    onConnectDevice = callbacks.onConnectDevice,
                    onDisconnectDevice = callbacks.onDisconnectDevice,
                    onToggleFavorite = callbacks.onToggleFavorite,
                    onReconnectKnownDevice = callbacks.onReconnectKnownDevice,
                    onRemoveKnownDevice = callbacks.onRemoveKnownDevice,
                    onHomeClick = callbacks.onHomeClick,
                    showTopBar = false,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    when (currentSubTab) {
                        ExploreSubTab.ROUTINES -> {
                            item(key = "patchbay") {
                                MeridianBlePatchbayCard(
                                    deviceState = data.deviceState,
                                    onOpenDevicesTab = { activeTab = ExploreSubTab.DEVICES },
                                )
                            }
                            item(key = "plans_list") {
                                if (data.savedPlans.isEmpty()) {
                                    EmptySavedPlansCard(onCreateNewPlan = callbacks.onCreateNewPlan)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        data.savedPlans.forEachIndexed { idx, plan ->
                                            MeridianRoutineCartridgeCard(
                                                indexNumber = idx + 1,
                                                plan = plan,
                                                completionCount = countPlanCompletions(plan, data.allSessions),
                                                exerciseNamesById = exerciseNamesById,
                                                onStart = { callbacks.onStartPlan(plan) },
                                                onEdit = { callbacks.onEditPlan(plan) },
                                                onDelete = { callbacks.onDeletePlan(plan) },
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "featured_rowing") {
                                MeridianFeaturedRowingRouteCard(
                                    course = data.rowingState.allCourses.firstOrNull(),
                                    onLaunch = {
                                        val first = data.rowingState.allCourses.firstOrNull()
                                        if (first != null) {
                                            callbacks.onStartCourse(
                                                first,
                                            )
                                        } else {
                                            callbacks.onStartFreeRow()
                                        }
                                    },
                                )
                            }
                            item(key = "catalog_toggle") {
                                MeridianKeycapButton(
                                    label =
                                        if (showExerciseCatalog) {
                                            "OCULTAR EJERCICIOS ($totalFiltered) ▲"
                                        } else {
                                            "EXPLORAR EJERCICIOS ($totalFiltered) ▼"
                                        },
                                    onClick = { showExerciseCatalog = !showExerciseCatalog },
                                    style = MeridianKeycapStyle.PARCHMENT,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (showExerciseCatalog) {
                                item(key = "strength_filters") {
                                    ExerciseCatalogFiltersHeader(
                                        state = data.strengthState,
                                        visibleCount = visibleExercises.size,
                                        onQueryChange = callbacks.onStrengthQuery,
                                        onSelectMuscle = callbacks.onStrengthMuscle,
                                        onSelectEquipment = callbacks.onStrengthEquipment,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                                items(items = visibleExercises, key = { it.exerciseId }) { exercise ->
                                    Box(modifier = Modifier.animateItem()) {
                                        ExerciseCatalogItemCard(
                                            exercise = exercise,
                                            onInspect = { inspectedExercise = exercise },
                                            onQuickStart = { callbacks.onQuickStartExercise(exercise) },
                                            onAddToPlan = { callbacks.onAddExerciseToPlan(exercise) },
                                        )
                                    }
                                }
                                if (visibleExercises.size < totalFiltered) {
                                    item(key = "strength_load_more") {
                                        ExploreLoadMoreFooter(
                                            visibleCount = visibleExercises.size,
                                            totalCount = totalFiltered,
                                            onLoadMore = {
                                                visibleExerciseCount =
                                                    (visibleExerciseCount + EXERCISE_PAGE_SIZE)
                                                        .coerceAtMost(totalFiltered)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        ExploreSubTab.ROWING -> {
                            item(key = "rowing_featured") {
                                MeridianFeaturedRowingRouteCard(
                                    course = data.rowingState.allCourses.firstOrNull(),
                                    onLaunch = {
                                        val first = data.rowingState.allCourses.firstOrNull()
                                        if (first != null) {
                                            callbacks.onStartCourse(
                                                first,
                                            )
                                        } else {
                                            callbacks.onStartFreeRow()
                                        }
                                    },
                                )
                            }
                            item(key = "rowing_section") {
                                RowingCourseCatalogSection(
                                    state = data.rowingState,
                                    allSessions = data.allSessions,
                                    isGeneratingAiCourse = data.isGeneratingAiCourse,
                                    onGenerateAiCourse = callbacks.onGenerateAiRowingCourse,
                                    onSelectFilter = callbacks.onRowingFilter,
                                    onStartCourse = callbacks.onStartCourse,
                                    onAddCourseToPlan = callbacks.onAddCourseToPlan,
                                    onStartFreeRow = callbacks.onStartFreeRow,
                                    onCreateCourseClick = callbacks.onCreateCourse,
                                )
                            }
                        }
                        ExploreSubTab.DEVICES -> Unit
                    }
                }
            }
        }
    }

    inspectedExercise?.let { exercise ->
        ExerciseDetailDialogHost(
            exercise = exercise,
            unitSystem = data.deviceState.profile.unitSystem,
            allStrengthSets = data.allStrengthSets,
            onQuickStart = {
                inspectedExercise = null
                callbacks.onQuickStartExercise(exercise)
            },
            onAddToPlan = {
                inspectedExercise = null
                callbacks.onAddExerciseToPlan(exercise)
            },
            onDismiss = { inspectedExercise = null },
        )
    }
}

@Composable
private fun EmptySavedPlansCard(onCreateNewPlan: () -> Unit) {
    MeridianFieldModule(
        config = MeridianModuleConfig(headerLeft = "SIN RUTINAS", headerRight = "0 RUTINAS"),
    ) {
        Text(
            text = "Aún no tienes rutinas guardadas. Crea tu primer plan de fuerza o mixto.",
            style = MaterialTheme.typography.bodyMedium,
            color = FitBudThemeTokens.extended.inkSecondary,
        )
        MeridianKeycapButton(
            label = "+ CREAR TU PRIMERA RUTINA",
            onClick = onCreateNewPlan,
            style = MeridianKeycapStyle.PERSIMMON,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

@Composable
private fun ExploreLoadMoreFooter(
    visibleCount: Int,
    totalCount: Int,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = FitBudDimens.SpaceSm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXs),
    ) {
        Text(
            text = "Mostrando $visibleCount de $totalCount ejercicios",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = onLoadMore,
            modifier = Modifier.fillMaxWidth().heightIn(min = FitBudDimens.TouchMin),
        ) {
            Text("Cargar más ejercicios")
        }
    }
}
