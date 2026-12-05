@file:Suppress(
    "MagicNumber",
    "TooManyFunctions",
    "LongMethod",
    "LongParameterList",
    "MatchingDeclarationName",
    "LargeClass",
    "ComplexCondition",
)

package com.fitbud.feature.rowingworkout

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.fitbud.core.domain.courses.SceneryTheme
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class Rowing3DBiome(
    val label: String,
) {
    CANYON_RIVER("Río Cañón"),
    ALPINE_LAKE("Lago Alpino"),
    URBAN_WATERFRONT("Río Urbano"),
}

fun SceneryTheme.toDefault3DBiome(): Rowing3DBiome =
    when (this) {
        SceneryTheme.ALPINE_LAKE, SceneryTheme.NORDIC_FJORD -> Rowing3DBiome.ALPINE_LAKE
        SceneryTheme.CITY_RIVER -> Rowing3DBiome.URBAN_WATERFRONT
        SceneryTheme.SUNSET_BAY -> Rowing3DBiome.CANYON_RIVER
    }

@Composable
fun Rowing3DViewport(
    biome: Rowing3DBiome,
    speedFactor: Float,
    cadenceSpm: Double,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember { RowingLowPolyRenderer() }
    val glView =
        remember(context) {
            RowingGlSurfaceView(context, renderer)
        }

    renderer.updateState(
        biome = biome,
        speedFactor = speedFactor,
        cadenceSpm = cadenceSpm.toFloat(),
    )

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier.fillMaxSize(),
    )
}

private class RowingGlSurfaceView(
    context: Context,
    renderer: RowingLowPolyRenderer,
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

private data class FlyingActor(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vz: Float,
    var phase: Float,
    var scale: Float,
    var isPlane: Boolean,
)

private class RowingLowPolyRenderer : GLSurfaceView.Renderer {
    @Volatile
    private var currentBiome: Rowing3DBiome = Rowing3DBiome.CANYON_RIVER

    @Volatile
    private var targetSpeed: Float = 0.25f

    @Volatile
    private var targetCadence: Float = 20f

    private var activeBuiltBiome: Rowing3DBiome? = null
    private var programId: Int = 0
    private var posHandle: Int = 0
    private var colHandle: Int = 0
    private var uvHandle: Int = 0
    private var texIdHandle: Int = 0
    private var mvpHandle: Int = 0
    private var wavePhaseHandle: Int = 0
    private var isWaterHandle: Int = 0
    private var sunXHandle: Int = 0
    private var texWaterUniform: Int = 0
    private var texMountainUniform: Int = 0
    private var texStoneUniform: Int = 0
    private var texBuildingUniform: Int = 0

    private var waterTexGlId: Int = 0
    private var mountainTexGlId: Int = 0
    private var stoneTexGlId: Int = 0
    private var buildingTexGlId: Int = 0

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var travelZ = 0f
    private var timeSec = 0f
    private var sunPhase = Random.nextFloat() * (PI.toFloat() * 2f)
    private var lastFrameNs = 0L

    private var skyBuffer: FloatBuffer? = null
    private var skyVertexCount = 0
    private var horizonBuffer: FloatBuffer? = null
    private var horizonVertexCount = 0
    private var sunBuffer: FloatBuffer? = null
    private var sunVertexCount = 0
    private var cloudBuffer: FloatBuffer? = null
    private var cloudVertexCount = 0
    private var waterBuffer: FloatBuffer? = null
    private var waterVertexCount = 0
    private var worldBuffer: FloatBuffer? = null
    private var worldVertexCount = 0
    private var planeBuffer: FloatBuffer? = null
    private var planeVertexCount = 0

    private val skyActors = mutableListOf<FlyingActor>()

    fun updateState(
        biome: Rowing3DBiome,
        speedFactor: Float,
        cadenceSpm: Float,
    ) {
        currentBiome = biome
        targetSpeed = speedFactor.coerceIn(0.08f, 3.0f)
        targetCadence = cadenceSpm.coerceIn(0f, 50f)
    }

    override fun onSurfaceCreated(
        gl: GL10?,
        config: EGLConfig?,
    ) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        colHandle = GLES20.glGetAttribLocation(programId, "aColor")
        uvHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
        texIdHandle = GLES20.glGetAttribLocation(programId, "aTexId")
        mvpHandle = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        wavePhaseHandle = GLES20.glGetUniformLocation(programId, "uWavePhase")
        isWaterHandle = GLES20.glGetUniformLocation(programId, "uIsWater")
        sunXHandle = GLES20.glGetUniformLocation(programId, "uSunX")
        texWaterUniform = GLES20.glGetUniformLocation(programId, "uTexWater")
        texMountainUniform = GLES20.glGetUniformLocation(programId, "uTexMountain")
        texStoneUniform = GLES20.glGetUniformLocation(programId, "uTexStone")
        texBuildingUniform = GLES20.glGetUniformLocation(programId, "uTexBuilding")

        waterTexGlId = createProceduralTexture(TEX_WATER)
        mountainTexGlId = createProceduralTexture(TEX_MOUNTAIN)
        stoneTexGlId = createProceduralTexture(TEX_STONE)
        buildingTexGlId = createProceduralTexture(TEX_BUILDING)

        initSkyActors()
        rebuildGeometryIfNeeded(force = true)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(
        gl: GL10?,
        width: Int,
        height: Int,
    ) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = if (height > 0) width.toFloat() / height.toFloat() else 16f / 9f
        Matrix.perspectiveM(projectionMatrix, 0, 56f, aspect, 0.3f, 230f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        timeSec += dt

        val strokeFreq = (targetCadence / 60f).coerceAtLeast(0.25f)
        val strokeSurge = 1f + 0.18f * sin(timeSec * strokeFreq * PI.toFloat() * 2f)
        val forwardSpeed = (2.6f + targetSpeed * 12.0f) * strokeSurge
        travelZ = (travelZ + forwardSpeed * dt) % CHUNK_LENGTH

        rebuildGeometryIfNeeded(force = false)

        val sunAngle = sunPhase + timeSec * 0.035f
        val sunWorldX = 48f * sin(sunAngle)
        val sunWorldY = 20f + 11f * cos(sunAngle * 0.7f)
        val sunGlintX = sunWorldX * 0.25f

        val skyTop = skyColorFor(currentBiome)
        GLES20.glClearColor(skyTop[0], skyTop[1], skyTop[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(wavePhaseHandle, timeSec * 2.8f)
        GLES20.glUniform1f(sunXHandle, sunGlintX)
        bindTextures()

        val bobY = 2.45f + 0.07f * sin(timeSec * 2.2f)
        val swayX = 0.16f * sin(timeSec * 1.1f)
        Matrix.setLookAtM(
            viewMatrix,
            0,
            swayX,
            bobY,
            1.5f,
            swayX * 0.35f,
            1.7f,
            -42f,
            0f,
            1f,
            0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        // Sky backdrop & irregular distant horizon ridge
        GLES20.glUniform1f(isWaterHandle, 0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        drawBuffer(skyBuffer, skyVertexCount, mvpMatrix)
        drawBuffer(horizonBuffer, horizonVertexCount, mvpMatrix)

        // Dynamic sun position
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, sunWorldX, sunWorldY, -174f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        drawBuffer(sunBuffer, sunVertexCount, mvpMatrix)

        // Drifting clouds
        val cloudDrift = (timeSec * 0.9f) % 120f - 60f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cloudDrift, 0f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        drawBuffer(cloudBuffer, cloudVertexCount, mvpMatrix)

        // Animated water + irregular terrain chunks
        for (chunk in -1..2) {
            val zOffset = travelZ - chunk * CHUNK_LENGTH
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, zOffset)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniform1f(isWaterHandle, 1f)
            drawBuffer(waterBuffer, waterVertexCount, mvpMatrix)

            GLES20.glUniform1f(isWaterHandle, 0f)
            drawBuffer(worldBuffer, worldVertexCount, mvpMatrix)
        }

        // Random animated birds & airplanes
        updateAndDrawSkyActors(dt)
    }

    private fun updateAndDrawSkyActors(dt: Float) {
        GLES20.glUniform1f(isWaterHandle, 0f)
        for (actor in skyActors) {
            actor.x += actor.vx * dt
            actor.z += actor.vz * dt
            if (actor.x > 75f || actor.x < -75f || actor.z > 10f || actor.z < -150f) {
                respawnActor(actor)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, actor.x, actor.y, actor.z)
            Matrix.scaleM(modelMatrix, 0, actor.scale, actor.scale, actor.scale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            if (actor.isPlane) {
                drawBuffer(planeBuffer, planeVertexCount, mvpMatrix)
            } else {
                val flap = sin(timeSec * 8.5f + actor.phase) * 0.45f
                val birdBuf = toFloatBuffer(buildBirdMesh(flap))
                drawBuffer(birdBuf, 6, mvpMatrix)
            }
        }
    }

    private fun initSkyActors() {
        skyActors.clear()
        repeat(6) { idx ->
            skyActors.add(
                FlyingActor(
                    x = Random.nextFloat() * 80f - 40f,
                    y = 14f + Random.nextFloat() * 14f,
                    z = -35f - idx * 14f,
                    vx = (if (idx % 2 == 0) 1f else -1f) * (3.5f + Random.nextFloat() * 3f),
                    vz = -1.5f + Random.nextFloat() * 2f,
                    phase = Random.nextFloat() * 6.28f,
                    scale = 0.85f + Random.nextFloat() * 0.5f,
                    isPlane = false,
                ),
            )
        }
        skyActors.add(
            FlyingActor(
                x = -65f,
                y = 26f + Random.nextFloat() * 10f,
                z = -95f,
                vx = 8.5f,
                vz = 0.4f,
                phase = 0f,
                scale = 1.4f,
                isPlane = true,
            ),
        )
    }

    private fun respawnActor(actor: FlyingActor) {
        val fromLeft = Random.nextBoolean()
        actor.x = if (fromLeft) -70f else 70f
        actor.vx = (if (fromLeft) 1f else -1f) * (if (actor.isPlane) 8.5f else 4.0f + Random.nextFloat() * 2.5f)
        actor.y = if (actor.isPlane) 25f + Random.nextFloat() * 12f else 13f + Random.nextFloat() * 14f
        actor.z = -40f - Random.nextFloat() * 85f
    }

    private fun bindTextures() {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, waterTexGlId)
        GLES20.glUniform1i(texWaterUniform, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mountainTexGlId)
        GLES20.glUniform1i(texMountainUniform, 1)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, stoneTexGlId)
        GLES20.glUniform1i(texStoneUniform, 2)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, buildingTexGlId)
        GLES20.glUniform1i(texBuildingUniform, 3)
    }

    private fun drawBuffer(
        buffer: FloatBuffer?,
        vertexCount: Int,
        mvp: FloatArray,
    ) {
        if (buffer == null || vertexCount == 0) return
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)

        buffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(colHandle)
        GLES20.glVertexAttribPointer(colHandle, 4, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)

        buffer.position(7)
        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glVertexAttribPointer(uvHandle, 2, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)

        buffer.position(9)
        GLES20.glEnableVertexAttribArray(texIdHandle)
        GLES20.glVertexAttribPointer(texIdHandle, 1, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private fun rebuildGeometryIfNeeded(force: Boolean) {
        if (!force && activeBuiltBiome == currentBiome) return
        activeBuiltBiome = currentBiome
        val skyData = buildSkyBackdrop(currentBiome)
        skyVertexCount = skyData.size / FLOATS_PER_VERTEX
        skyBuffer = toFloatBuffer(skyData)

        val horizonData = buildDistantHorizonRidge(currentBiome)
        horizonVertexCount = horizonData.size / FLOATS_PER_VERTEX
        horizonBuffer = toFloatBuffer(horizonData)

        val sunData = buildSunDisc(currentBiome)
        sunVertexCount = sunData.size / FLOATS_PER_VERTEX
        sunBuffer = toFloatBuffer(sunData)

        val cloudData = buildClouds()
        cloudVertexCount = cloudData.size / FLOATS_PER_VERTEX
        cloudBuffer = toFloatBuffer(cloudData)

        val waterData = buildWaterMesh(currentBiome)
        waterVertexCount = waterData.size / FLOATS_PER_VERTEX
        waterBuffer = toFloatBuffer(waterData)

        val worldData = buildWorldChunk(currentBiome)
        worldVertexCount = worldData.size / FLOATS_PER_VERTEX
        worldBuffer = toFloatBuffer(worldData)

        val planeData = buildAirplaneMesh()
        planeVertexCount = planeData.size / FLOATS_PER_VERTEX
        planeBuffer = toFloatBuffer(planeData)
    }

    private fun buildSkyBackdrop(biome: Rowing3DBiome): FloatArray {
        val out = ArrayList<Float>(128)
        val (topR, topG, topB) =
            when (biome) {
                Rowing3DBiome.CANYON_RIVER -> Triple(0.42f, 0.64f, 0.86f)
                Rowing3DBiome.ALPINE_LAKE -> Triple(0.28f, 0.56f, 0.88f)
                Rowing3DBiome.URBAN_WATERFRONT -> Triple(0.18f, 0.28f, 0.52f)
            }
        val (horR, horG, horB) =
            when (biome) {
                Rowing3DBiome.CANYON_RIVER -> Triple(0.98f, 0.85f, 0.66f)
                Rowing3DBiome.ALPINE_LAKE -> Triple(0.80f, 0.91f, 0.98f)
                Rowing3DBiome.URBAN_WATERFRONT -> Triple(0.94f, 0.58f, 0.42f)
            }
        addQuad(
            out,
            -170f, -2f, -180f,
            170f, -2f, -180f,
            170f, 100f, -180f,
            -170f, 100f, -180f,
            horR, horG, horB,
            topR, topG, topB,
        )
        return out.toFloatArray()
    }

    private fun buildSunDisc(biome: Rowing3DBiome): FloatArray {
        val out = ArrayList<Float>(128)
        val sunR = 1.0f
        val sunG = if (biome == Rowing3DBiome.ALPINE_LAKE) 0.98f else 0.91f
        val sunB = if (biome == Rowing3DBiome.ALPINE_LAKE) 0.90f else 0.70f
        val segments = 12
        val radius = 8.5f
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            addTriangle(
                out,
                0f, 0f, 0f, sunR, sunG, sunB,
                cos(a0) * radius, sin(a0) * radius, 0f, sunR, sunG, sunB,
                cos(a1) * radius, sin(a1) * radius, 0f, sunR, sunG, sunB,
            )
        }
        return out.toFloatArray()
    }

    private fun buildClouds(): FloatArray {
        val out = ArrayList<Float>(512)
        val positions =
            listOf(
                Triple(-40f, 34f, -140f),
                Triple(5f, 40f, -155f),
                Triple(42f, 32f, -135f),
                Triple(-18f, 30f, -120f),
            )
        positions.forEach { (cx, cy, cz) ->
            addBuilding(out, cx, cy, cz, 16f, 2.6f, 5f, -2)
            addBuilding(out, cx - 5f, cy + 1.5f, cz, 8f, 2.8f, 4f, -2)
            addBuilding(out, cx + 4.5f, cy + 1.2f, cz, 9f, 2.2f, 4f, -2)
        }
        return out.toFloatArray()
    }

    private fun buildBirdMesh(flapY: Float): FloatArray {
        val out = ArrayList<Float>(48)
        val r = 0.14f
        val g = 0.16f
        val b = 0.22f
        addTriangle(out, 0f, 0f, 0.3f, r, g, b, -1.2f, flapY, -0.3f, r, g, b, 0f, 0.1f, -0.2f, r, g, b)
        addTriangle(out, 0f, 0f, 0.3f, r, g, b, 0f, 0.1f, -0.2f, r, g, b, 1.2f, flapY, -0.3f, r, g, b)
        return out.toFloatArray()
    }

    private fun buildAirplaneMesh(): FloatArray {
        val out = ArrayList<Float>(256)
        // Fuselage
        addBuilding(out, 0f, 0f, 0f, 4.2f, 0.65f, 0.7f, -2)
        // Wings
        addBuilding(out, 0.2f, 0.15f, 0f, 1.2f, 0.15f, 4.8f, -3)
        // Tail fin
        addBuilding(out, -1.7f, 0.6f, 0f, 0.8f, 0.9f, 0.18f, -3)
        return out.toFloatArray()
    }

    private fun buildWaterMesh(biome: Rowing3DBiome): FloatArray {
        val out = ArrayList<Float>(4096)
        val halfWidth = if (biome == Rowing3DBiome.ALPINE_LAKE) 29f else 20f
        val cols = 12
        val rows = 12
        val dx = (halfWidth * 2f) / cols
        val dz = CHUNK_LENGTH / rows

        for (r in 0 until rows) {
            val z0 = -r * dz
            val z1 = -(r + 1) * dz
            for (c in 0 until cols) {
                val x0 = -halfWidth + c * dx
                val x1 = x0 + dx
                val facetNoise = if ((r + c) % 2 == 0) 0.05f else -0.04f
                val (baseR, baseG, baseB) =
                    when (biome) {
                        Rowing3DBiome.CANYON_RIVER -> Triple(0.08f, 0.46f, 0.58f)
                        Rowing3DBiome.ALPINE_LAKE -> Triple(0.06f, 0.42f, 0.68f)
                        Rowing3DBiome.URBAN_WATERFRONT -> Triple(0.12f, 0.34f, 0.50f)
                    }
                val rCol = (baseR + facetNoise).coerceIn(0f, 1f)
                val gCol = (baseG + facetNoise).coerceIn(0f, 1f)
                val bCol = (baseB + facetNoise).coerceIn(0f, 1f)

                addTriangle(
                    out,
                    x0, 0f, z0, rCol, gCol, bCol,
                    x1, 0f, z0, rCol, gCol, bCol,
                    x1, 0f, z1, rCol * 0.92f, gCol * 0.94f, bCol * 0.96f,
                    u0 = x0 * 0.14f, v0 = z0 * 0.14f,
                    u1 = x1 * 0.14f, v1 = z0 * 0.14f,
                    u2 = x1 * 0.14f, v2 = z1 * 0.14f,
                    texId = TEX_WATER,
                )
                addTriangle(
                    out,
                    x0, 0f, z0, rCol * 0.90f, gCol * 0.94f, bCol * 0.98f,
                    x1, 0f, z1, rCol * 0.90f, gCol * 0.94f, bCol * 0.98f,
                    x0, 0f, z1, rCol * 0.95f, gCol * 0.97f, bCol,
                    u0 = x0 * 0.14f, v0 = z0 * 0.14f,
                    u1 = x1 * 0.14f, v1 = z1 * 0.14f,
                    u2 = x0 * 0.14f, v2 = z1 * 0.14f,
                    texId = TEX_WATER,
                )
            }
        }
        return out.toFloatArray()
    }

    private fun shoreLeftX(
        biome: Rowing3DBiome,
        z: Float,
    ): Float {
        val base = if (biome == Rowing3DBiome.ALPINE_LAKE) -24f else -14.5f
        val k = (2.0 * PI / CHUNK_LENGTH).toFloat()
        return base + 2.6f * sin(z * k) + 1.4f * cos(z * k * 2f) + 0.8f * sin(z * k * 3f)
    }

    private fun shoreRightX(
        biome: Rowing3DBiome,
        z: Float,
    ): Float {
        val base = if (biome == Rowing3DBiome.ALPINE_LAKE) 24f else 14.5f
        val k = (2.0 * PI / CHUNK_LENGTH).toFloat()
        return base + 2.4f * cos(z * k) - 1.5f * sin(z * k * 2f) + 0.9f * cos(z * k * 3f)
    }

    private fun buildWorldChunk(biome: Rowing3DBiome): FloatArray {
        val out = ArrayList<Float>(12288)
        val rows = 12
        val dz = CHUNK_LENGTH / rows

        for (r in 0 until rows) {
            val z0 = -r * dz
            val z1 = -(r + 1) * dz
            val left0 = shoreLeftX(biome, z0)
            val left1 = shoreLeftX(biome, z1)
            val right0 = shoreRightX(biome, z0)
            val right1 = shoreRightX(biome, z1)

            val (grassR, grassG, grassB) =
                when (biome) {
                    Rowing3DBiome.CANYON_RIVER -> Triple(0.28f, 0.45f, 0.22f)
                    Rowing3DBiome.ALPINE_LAKE -> Triple(0.18f, 0.44f, 0.26f)
                    Rowing3DBiome.URBAN_WATERFRONT -> Triple(0.36f, 0.39f, 0.44f)
                }

            // Irregular sandy/pebble shoreline strip (textured stone)
            addQuad(
                out,
                left0 - 2.4f, 0.42f, z0, left0 + 0.4f, 0.08f, z0,
                left1 + 0.4f, 0.08f, z1, left1 - 2.4f, 0.42f, z1,
                0.76f, 0.69f, 0.56f, 0.70f, 0.64f, 0.52f,
                texId = TEX_STONE,
            )
            addQuad(
                out,
                right0 - 0.4f, 0.08f, z0, right0 + 2.4f, 0.42f, z0,
                right1 + 2.4f, 0.42f, z1, right1 - 0.4f, 0.08f, z1,
                0.76f, 0.69f, 0.56f, 0.70f, 0.64f, 0.52f,
                texId = TEX_STONE,
            )

            // Irregular grass/promenade banks
            val bankHeightL0 = 1.8f + 0.45f * sin(r * 1.1f)
            val bankHeightL1 = 1.8f + 0.45f * sin((r + 1) * 1.1f)
            val bankHeightR0 = 1.8f + 0.45f * cos(r * 1.3f)
            val bankHeightR1 = 1.8f + 0.45f * cos((r + 1) * 1.3f)
            addQuad(
                out,
                left0 - 22f, bankHeightL0, z0, left0 - 2.4f, 0.42f, z0,
                left1 - 2.4f, 0.42f, z1, left1 - 22f, bankHeightL1, z1,
                grassR, grassG, grassB, grassR * 0.82f, grassG * 0.85f, grassB * 0.82f,
                texId = if (biome == Rowing3DBiome.URBAN_WATERFRONT) TEX_STONE else TEX_NONE,
            )
            addQuad(
                out,
                right0 + 2.4f, 0.42f, z0, right0 + 22f, bankHeightR0, z0,
                right1 + 22f, bankHeightR1, z1, right1 + 2.4f, 0.42f, z1,
                grassR, grassG, grassB, grassR * 0.82f, grassG * 0.85f, grassB * 0.82f,
                texId = if (biome == Rowing3DBiome.URBAN_WATERFRONT) TEX_STONE else TEX_NONE,
            )

            addShoreDetailForRow(out, biome, r, z0, dz, left0, right0)
        }
        return out.toFloatArray()
    }

    private fun addShoreDetailForRow(
        out: MutableList<Float>,
        biome: Rowing3DBiome,
        r: Int,
        z0: Float,
        dz: Float,
        leftX: Float,
        rightX: Float,
    ) {
        val zMid = z0 - dz * 0.5f
        when (biome) {
            Rowing3DBiome.CANYON_RIVER, Rowing3DBiome.ALPINE_LAKE -> {
                if (r % 2 == 0) {
                    val peakH = if (biome == Rowing3DBiome.ALPINE_LAKE) 29f else 21f
                    val rockR = if (biome == Rowing3DBiome.ALPINE_LAKE) 0.56f else 0.68f
                    val rockG = if (biome == Rowing3DBiome.ALPINE_LAKE) 0.60f else 0.55f
                    val rockB = if (biome == Rowing3DBiome.ALPINE_LAKE) 0.68f else 0.44f
                    val hL = peakH + 7.5f * sin(r * 1.7f)
                    val hR = peakH + 7.5f * cos(r * 1.9f)
                    val offsetL = 13.5f + 3.5f * sin(r * 1.3f)
                    val offsetR = 13.5f + 3.5f * cos(r * 1.5f)
                    addMountainPyramid(
                        out, leftX - offsetL, 1.2f, zMid, 12.5f + (r % 3), hL, rockR, rockG, rockB, TEX_MOUNTAIN,
                    )
                    addMountainPyramid(
                        out, rightX + offsetR, 1.2f, zMid, 12.5f + ((r + 1) % 3), hR, rockR, rockG, rockB, TEX_MOUNTAIN,
                    )
                    if (biome == Rowing3DBiome.ALPINE_LAKE) {
                        addMountainPyramid(
                            out, leftX - offsetL, 1.2f + hL * 0.65f, zMid,
                            4.2f, hL * 0.36f, 0.94f, 0.97f, 1f, TEX_NONE,
                        )
                        addMountainPyramid(
                            out, rightX + offsetR, 1.2f + hR * 0.65f, zMid,
                            4.2f, hR * 0.36f, 0.94f, 0.97f, 1f, TEX_NONE,
                        )
                    }
                }
                // Textured shoreline rocks & cliffs
                if (r % 3 == 0) {
                    addMountainPyramid(
                        out, leftX - 1.3f, 0.15f, zMid, 1.3f, 1.1f, 0.64f, 0.62f, 0.60f, TEX_STONE,
                    )
                    addMountainPyramid(
                        out, rightX + 1.3f, 0.15f, zMid, 1.5f, 1.3f, 0.60f, 0.60f, 0.58f, TEX_STONE,
                    )
                }
                addPineTree(out, leftX - 3.6f - (r % 3), 0.5f, zMid, 1.0f + (r % 3) * 0.22f)
                addPineTree(out, rightX + 3.6f + ((r + 1) % 3), 0.5f, zMid, 1.05f + ((r + 1) % 3) * 0.2f)
            }

            Rowing3DBiome.URBAN_WATERFRONT -> {
                if (r % 2 == 0) {
                    val bHeightL = 10f + (r % 4) * 5.8f
                    val bHeightR = 12f + ((r + 2) % 4) * 5.2f
                    addBuilding(out, leftX - 10f - (r % 3), 1.0f, zMid, 6.8f, bHeightL, 6.5f, r)
                    addBuilding(out, rightX + 10f + ((r + 1) % 3), 1.0f, zMid, 6.8f, bHeightR, 6.5f, r + 1)
                }
                if (r % 4 == 0) {
                    addMountainPyramid(out, leftX + 2.5f, 0.05f, zMid, 0.55f, 1.1f, 0.95f, 0.35f, 0.20f, TEX_NONE)
                }
                addPineTree(out, leftX - 2.6f, 0.4f, zMid, 0.85f)
                addPineTree(out, rightX + 2.6f, 0.4f, zMid, 0.85f)
            }
        }
    }

    private fun addMountainPyramid(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        height: Float,
        r: Float,
        g: Float,
        b: Float,
        texId: Float = TEX_MOUNTAIN,
    ) {
        val apexY = cy + height
        val p0x = cx - radius
        val p0z = cz + radius
        val p1x = cx + radius
        val p1z = cz + radius
        val p2x = cx + radius
        val p2z = cz - radius
        val p3x = cx - radius
        val p3z = cz - radius

        addTriangle(
            out, p0x, cy, p0z, r * 0.9f, g * 0.9f, b * 0.9f,
            p1x, cy, p1z, r, g, b, cx, apexY, cz, r * 1.1f, g * 1.05f, b,
            0f, 1f, 1f, 1f, 0.5f, 0f, texId,
        )
        addTriangle(
            out, p1x, cy, p1z, r * 0.85f, g * 0.85f, b * 0.85f,
            p2x, cy, p2z, r * 0.8f, g * 0.8f, b * 0.8f, cx, apexY, cz, r, g, b,
            0f, 1f, 1f, 1f, 0.5f, 0f, texId,
        )
        addTriangle(
            out, p2x, cy, p2z, r * 0.65f, g * 0.65f, b * 0.7f,
            p3x, cy, p3z, r * 0.65f, g * 0.65f, b * 0.7f, cx, apexY, cz, r * 0.8f, g * 0.8f, b * 0.85f,
            0f, 1f, 1f, 1f, 0.5f, 0f, texId,
        )
        addTriangle(
            out, p3x, cy, p3z, r * 0.75f, g * 0.75f, b * 0.75f,
            p0x, cy, p0z, r * 0.8f, g * 0.8f, b * 0.8f, cx, apexY, cz, r * 0.95f, g * 0.95f, b * 0.95f,
            0f, 1f, 1f, 1f, 0.5f, 0f, texId,
        )
    }

    private fun addPineTree(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        scale: Float,
    ) {
        addBuilding(out, cx, cy, cz, 0.32f * scale, 1.2f * scale, 0.32f * scale, -1)
        addMountainPyramid(out, cx, cy + 1.1f * scale, cz, 1.35f * scale, 2.4f * scale, 0.14f, 0.38f, 0.18f, TEX_NONE)
        addMountainPyramid(out, cx, cy + 2.4f * scale, cz, 0.95f * scale, 2.0f * scale, 0.18f, 0.46f, 0.22f, TEX_NONE)
    }

    private fun addBuilding(
        out: MutableList<Float>,
        cx: Float,
        cy: Float,
        cz: Float,
        w: Float,
        h: Float,
        d: Float,
        variant: Int,
    ) {
        val hw = w * 0.5f
        val hd = d * 0.5f
        val texId = if (variant >= 0) TEX_BUILDING else TEX_NONE
        val (r, g, b) =
            when {
                variant == -3 -> Triple(0.20f, 0.72f, 0.85f)
                variant == -2 -> Triple(0.95f, 0.97f, 1.0f)
                variant < 0 -> Triple(0.35f, 0.22f, 0.14f)
                variant % 2 == 0 -> Triple(0.68f, 0.74f, 0.84f)
                else -> Triple(0.76f, 0.80f, 0.88f)
            }
        val x0 = cx - hw
        val x1 = cx + hw
        val y0 = cy
        val y1 = cy + h
        val z0 = cz + hd
        val z1 = cz - hd

        addQuad(out, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, r * 1.15f, g * 1.15f, b * 1.15f, texId)
        addQuad(
            out, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0,
            r * 0.8f, g * 0.8f, b * 0.85f, r * 0.9f, g * 0.9f, b * 0.95f, texId,
        )
        addQuad(
            out, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1,
            r * 0.75f, g * 0.75f, b * 0.8f, r * 0.85f, g * 0.85f, b * 0.9f, texId,
        )
        addQuad(
            out, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1,
            r * 1.2f, g * 1.2f, b * 1.25f, r * 1.2f, g * 1.2f, b * 1.25f, TEX_STONE,
        )
    }

    private fun buildDistantHorizonRidge(biome: Rowing3DBiome): FloatArray {
        val out = ArrayList<Float>(2048)
        val segments = 26
        val startX = -145f
        val stepX = 290f / segments
        for (i in 0 until segments) {
            val x0 = startX + i * stepX
            val x1 = x0 + stepX
            val zBase = -164f - (i % 3) * 3.5f
            val h0 = 12f + 11f * sin(i * 0.75f) + 6f * cos(i * 1.9f)
            val h1 = 12f + 11f * sin((i + 1) * 0.75f) + 6f * cos((i + 1) * 1.9f)
            val peakX = (x0 + x1) * 0.5f + 1.8f * sin(i * 2.3f)
            val peakY = (h0 + h1) * 0.55f + if (biome == Rowing3DBiome.URBAN_WATERFRONT) 8f else 11f
            if (biome == Rowing3DBiome.URBAN_WATERFRONT) {
                addBuilding(out, peakX, -1f, zBase, stepX * 0.85f, peakY, 4f, i)
            } else {
                addTriangle(
                    out,
                    x0, -1f, zBase, 0.38f, 0.44f, 0.52f,
                    x1, -1f, zBase, 0.36f, 0.42f, 0.50f,
                    peakX, peakY, zBase - 2f, 0.62f, 0.68f, 0.76f,
                    0f, 1f, 1f, 1f, 0.5f, 0f, TEX_MOUNTAIN,
                )
            }
        }
        return out.toFloatArray()
    }

    private fun addQuad(
        out: MutableList<Float>,
        x0: Float,
        y0: Float,
        z0: Float,
        x1: Float,
        y1: Float,
        z1: Float,
        x2: Float,
        y2: Float,
        z2: Float,
        x3: Float,
        y3: Float,
        z3: Float,
        r0: Float,
        g0: Float,
        b0: Float,
        r1: Float,
        g1: Float,
        b1: Float,
        texId: Float = TEX_NONE,
    ) {
        addTriangle(
            out, x0, y0, z0, r0, g0, b0, x1, y1, z1, r0, g0, b0, x2, y2, z2, r1, g1, b1,
            0f, 1f, 1f, 1f, 1f, 0f, texId,
        )
        addTriangle(
            out, x0, y0, z0, r0, g0, b0, x2, y2, z2, r1, g1, b1, x3, y3, z3, r1, g1, b1,
            0f, 1f, 1f, 0f, 0f, 0f, texId,
        )
    }

    private fun addTriangle(
        out: MutableList<Float>,
        x0: Float,
        y0: Float,
        z0: Float,
        r0: Float,
        g0: Float,
        b0: Float,
        x1: Float,
        y1: Float,
        z1: Float,
        r1: Float,
        g1: Float,
        b1: Float,
        x2: Float,
        y2: Float,
        z2: Float,
        r2: Float,
        g2: Float,
        b2: Float,
        u0: Float = 0f,
        v0: Float = 0f,
        u1: Float = 1f,
        v1: Float = 0f,
        u2: Float = 0.5f,
        v2: Float = 1f,
        texId: Float = TEX_NONE,
    ) {
        out.addAll(listOf(x0, y0, z0, r0, g0, b0, 1f, u0, v0, texId))
        out.addAll(listOf(x1, y1, z1, r1, g1, b1, 1f, u1, v1, texId))
        out.addAll(listOf(x2, y2, z2, r2, g2, b2, 1f, u2, v2, texId))
    }

    private fun skyColorFor(biome: Rowing3DBiome): FloatArray =
        when (biome) {
            Rowing3DBiome.CANYON_RIVER -> floatArrayOf(0.76f, 0.80f, 0.85f)
            Rowing3DBiome.ALPINE_LAKE -> floatArrayOf(0.54f, 0.75f, 0.94f)
            Rowing3DBiome.URBAN_WATERFRONT -> floatArrayOf(0.42f, 0.40f, 0.56f)
        }

    private fun toFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer
            .allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }

    private fun createProgram(
        vertexSrc: String,
        fragmentSrc: String,
    ): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        return GLES20.glCreateProgram().also { program ->
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
        }
    }

    private fun compileShader(
        type: Int,
        src: String,
    ): Int =
        GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
        }

    private fun createProceduralTexture(kind: Float): Int {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) {
                bitmap.setPixel(x, y, sampleProceduralPixel(kind, x, y))
            }
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return ids[0]
    }

    private fun sampleProceduralPixel(
        kind: Float,
        x: Int,
        y: Int,
    ): Int =
        when (kind) {
            TEX_WATER -> {
                val ripple = sin(x * 0.35 + y * 0.25) * 0.5 + cos(x * 0.18 - y * 0.42) * 0.5
                val shade = (225 + (ripple * 30).toInt()).coerceIn(170, 255)
                Color.rgb(shade - 10, shade, 255)
            }
            TEX_MOUNTAIN -> {
                val strata = sin(y * 0.45 + sin(x * 0.25) * 1.5)
                val grain = ((x * 37 + y * 73) % 29) - 14
                val v = (205 + (strata * 28).toInt() + grain).coerceIn(135, 255)
                Color.rgb(v, v, (v - 4).coerceIn(130, 255))
            }
            TEX_STONE -> {
                val crack = if (((x + y * 2) % 19 == 0) || ((x * 3 - y) % 23 == 0)) -38 else 0
                val speck = ((x * 53 + y * 97) % 35) - 17
                val v = (200 + speck + crack).coerceIn(115, 250)
                Color.rgb(v, (v - 4).coerceIn(110, 250), (v - 10).coerceIn(105, 245))
            }
            else -> sampleBuildingPixel(x, y)
        }

    private fun sampleBuildingPixel(
        x: Int,
        y: Int,
    ): Int {
        val winX = x % 16 in 3..11
        val winY = y % 16 in 3..11
        return if (winX && winY) {
            val lit = ((x / 16 + y / 16) % 3) != 0
            if (lit) Color.rgb(252, 240, 195) else Color.rgb(120, 155, 185)
        } else {
            Color.rgb(175, 182, 192)
        }
    }

    companion object {
        private const val FLOATS_PER_VERTEX = 10
        private const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
        private const val CHUNK_LENGTH = 60f
        private const val TEX_NONE = 0f
        private const val TEX_WATER = 1f
        private const val TEX_MOUNTAIN = 2f
        private const val TEX_STONE = 3f
        private const val TEX_BUILDING = 4f

        private const val VERTEX_SHADER =
            """
            uniform mat4 uMvpMatrix;
            uniform float uWavePhase;
            uniform float uIsWater;
            uniform float uSunX;
            attribute vec4 aPosition;
            attribute vec4 aColor;
            attribute vec2 aTexCoord;
            attribute float aTexId;
            varying vec4 vColor;
            varying vec2 vTexCoord;
            varying float vTexId;
            void main() {
                vec4 pos = aPosition;
                vec4 col = aColor;
                vec2 uv = aTexCoord;
                if (uIsWater > 0.5) {
                    float waveX = pos.x * 0.45 + uWavePhase;
                    float waveZ = pos.z * 0.35 + uWavePhase * 0.8;
                    pos.y += sin(waveX) * cos(waveZ) * 0.16;
                    uv += vec2(sin(uWavePhase * 0.25) * 0.08, uWavePhase * 0.06);
                    float distSun = abs(pos.x - uSunX);
                    float glint = clamp(1.0 - distSun / 12.0, 0.0, 1.0);
                    float pulse = 0.28 + 0.14 * sin(pos.z * 0.5 + uWavePhase * 1.5);
                    float shimmer = glint * glint * pulse;
                    col.rgb = clamp(col.rgb + vec3(shimmer, shimmer * 0.92, shimmer * 0.72), 0.0, 1.0);
                }
                vColor = col;
                vTexCoord = uv;
                vTexId = aTexId;
                gl_Position = uMvpMatrix * pos;
            }
            """

        private const val FRAGMENT_SHADER =
            """
            precision mediump float;
            uniform sampler2D uTexWater;
            uniform sampler2D uTexMountain;
            uniform sampler2D uTexStone;
            uniform sampler2D uTexBuilding;
            varying vec4 vColor;
            varying vec2 vTexCoord;
            varying float vTexId;
            void main() {
                vec4 tex = vec4(1.0);
                if (vTexId > 3.5) {
                    tex = texture2D(uTexBuilding, vTexCoord);
                } else if (vTexId > 2.5) {
                    tex = texture2D(uTexStone, vTexCoord);
                } else if (vTexId > 1.5) {
                    tex = texture2D(uTexMountain, vTexCoord);
                } else if (vTexId > 0.5) {
                    tex = texture2D(uTexWater, vTexCoord);
                }
                gl_FragColor = vec4(vColor.rgb * tex.rgb, vColor.a);
            }
            """
    }
}
