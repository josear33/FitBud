@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import com.fitbud.feature.rowingworkout.engine3d.DeterministicSnapshotConfig
import com.fitbud.feature.rowingworkout.engine3d.FilamentWorldController
import com.fitbud.feature.rowingworkout.engine3d.FilamentWorldDeps
import com.fitbud.feature.rowingworkout.engine3d.WorkoutSkyPhase
import io.github.sceneview.Scene
import io.github.sceneview.gesture.CameraGestureDetector
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberRenderer
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView

/**
 * Full-screen hybrid PBR 3D rowing viewport powered by Google Filament + SceneView.
 * Preserves its public signature so higher-level navigation and domain wiring remain untouched.
 */
@Suppress("LongParameterList")
@Composable
fun Rowing3DViewport(
    biome: Rowing3DBiome,
    speedFactor: Float,
    cadenceSpm: Double,
    modifier: Modifier = Modifier,
    skyPhase: WorkoutSkyPhase = WorkoutSkyPhase.MAIN_WORK,
    ghostDeltaMeters: Float? = null,
    deterministicSnapshot: DeterministicSnapshotConfig? = null,
) {
    val context = LocalContext.current
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val modelLoader = rememberModelLoader(engine)
    val renderer = rememberRenderer(engine)
    val view = rememberView(engine)
    val scene = rememberScene(engine)
    val cameraNode = rememberCameraNode(engine)

    val deps =
        remember(context, engine, scene, view, renderer, cameraNode, materialLoader, environmentLoader) {
            FilamentWorldDeps(
                context = context,
                engine = engine,
                scene = scene,
                view = view,
                renderer = renderer,
                cameraNode = cameraNode,
                materialLoader = materialLoader,
                environmentLoader = environmentLoader,
            )
        }
    val controller = remember(deps, deterministicSnapshot) { FilamentWorldController(deps, deterministicSnapshot) }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }
    LaunchedEffect(controller, skyPhase) {
        controller.setWorkoutSkyPhase(skyPhase)
    }

    RowingSceneSurface(
        deps = deps,
        modelLoader = modelLoader,
        controller = controller,
        biome = biome,
        speedFactor = speedFactor,
        cadenceSpm = cadenceSpm,
        ghostDeltaMeters = ghostDeltaMeters,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun RowingSceneSurface(
    deps: FilamentWorldDeps,
    modelLoader: io.github.sceneview.loaders.ModelLoader,
    controller: FilamentWorldController,
    biome: Rowing3DBiome,
    speedFactor: Float,
    cadenceSpm: Double,
    ghostDeltaMeters: Float?,
    modifier: Modifier = Modifier,
) {
    val environment = remember(controller, biome) { controller.applyBiome(biome) }
    var viewportAspect by remember { mutableFloatStateOf(16f / 9f) }
    val latestSpeed by rememberUpdatedState(speedFactor)
    val latestCadence by rememberUpdatedState(cadenceSpm)
    val latestGhostDelta by rememberUpdatedState(ghostDeltaMeters)

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    if (size.width > 0 && size.height > 0) {
                        viewportAspect = size.width.toFloat() / size.height.toFloat()
                    }
                }
                .pointerInput(controller) {
                    detectDragGestures { _, dragAmount ->
                        controller.onDragLook(
                            deltaYawRad = -dragAmount.x * 0.0024f,
                            deltaPitchRad = dragAmount.y * 0.0018f,
                        )
                    }
                },
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = deps.engine,
            modelLoader = modelLoader,
            materialLoader = deps.materialLoader,
            environmentLoader = deps.environmentLoader,
            view = deps.view,
            isOpaque = true,
            renderer = deps.renderer,
            scene = deps.scene,
            environment = environment,
            mainLightNode = null,
            cameraNode = deps.cameraNode,
            cameraManipulator = null as CameraGestureDetector.CameraManipulator?,
            onFrame = { frameTimeNanos ->
                controller.updateGhostPacer(latestGhostDelta)
                controller.onFrame(
                    frameTimeNanos = frameTimeNanos,
                    speedFactor = latestSpeed,
                    cadenceSpm = latestCadence,
                    aspect = viewportAspect,
                )
            },
        )
    }
}
