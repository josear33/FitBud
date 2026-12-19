@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.feature.rowingworkout.engine3d

import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndexBuffer
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import com.google.android.filament.VertexBuffer
import io.github.sceneview.loaders.MaterialLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val BIRD_COUNT = 7
private const val BIRD_VERTS = BIRD_COUNT * 9
private const val CONTRAIL_SEGMENTS = 28
private const val CONTRAIL_VERTS = CONTRAIL_SEGMENTS * 2
private const val MOTE_COUNT = 44
private const val MOTE_VERTS = MOTE_COUNT * 3
private const val CONFETTI_COUNT = 36
private const val CONFETTI_VERTS = CONFETTI_COUNT * 3

/**
 * Manages the sweeping 7-bird V-flock, distant airplane with 56-vertex preallocated contrail,
 * 44 sunlit mid-air ambient motes, and 36 colorful festive confetti pieces hovering over upcoming
 * river milestone arches (`0` heap allocations inside `update`).
 */
class DynamicParticlesAndAerialController(
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private var flockEntity: Int = 0
    private var flockVb: VertexBuffer? = null
    private var flockIb: IndexBuffer? = null
    private var flockMaterial: MaterialInstance? = null
    private val flockPosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(BIRD_VERTS * 3 * 4).order(ByteOrder.nativeOrder())
    private val flockPosFloatBuf: FloatBuffer = flockPosByteBuf.asFloatBuffer()

    private var airplaneEntity: Int = 0
    private var airplaneBuffers: GpuMeshBuffers? = null
    private var airplaneMaterial: MaterialInstance? = null

    private var contrailEntity: Int = 0
    private var contrailVb: VertexBuffer? = null
    private var contrailIb: IndexBuffer? = null
    private var contrailMaterial: MaterialInstance? = null
    private val contrailPosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(CONTRAIL_VERTS * 3 * 4).order(ByteOrder.nativeOrder())
    private val contrailPosFloatBuf: FloatBuffer = contrailPosByteBuf.asFloatBuffer()

    private var moteEntity: Int = 0
    private var moteVb: VertexBuffer? = null
    private var moteIb: IndexBuffer? = null
    private var moteMaterial: MaterialInstance? = null
    private val motePosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(MOTE_VERTS * 3 * 4).order(ByteOrder.nativeOrder())
    private val motePosFloatBuf: FloatBuffer = motePosByteBuf.asFloatBuffer()

    private var confettiEntity: Int = 0
    private var confettiVb: VertexBuffer? = null
    private var confettiIb: IndexBuffer? = null
    private var confettiMaterial: MaterialInstance? = null
    private val confettiPosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(CONFETTI_VERTS * 3 * 4).order(ByteOrder.nativeOrder())
    private val confettiPosFloatBuf: FloatBuffer = confettiPosByteBuf.asFloatBuffer()

    private val matrixScratch = FloatArray(16)

    fun ensureInitialized(biome: Rowing3DBiome) {
        if (flockEntity == 0) {
            initBirdFlock()
        }
        if (airplaneEntity == 0) {
            val mesh = ProceduralPlaceholderMeshes.buildAirplaneMesh()
            val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 0f, 0f), Vec3(5f, 2f, 5f))
            val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0.45f, 0.35f)
            airplaneBuffers = buf
            airplaneMaterial = mat
            airplaneEntity = buildStaticRenderable(buf, mat)
        }
        if (contrailEntity == 0) {
            initContrail()
        }
        if (confettiEntity == 0) {
            initConfetti()
        }
        if (moteEntity == 0) {
            initMotes(biome)
        } else {
            updateMoteColors(biome)
        }
    }

    fun update(physics: BoatPhysicsController) {
        val t = physics.elapsedSec
        val tm = engine.transformManager
        updateBirdFlock(physics)
        val airAngle = t * 0.045f
        val ax = physics.camX + cos(airAngle) * 145f
        val ay = 92f
        val az = physics.camZ - 160f + sin(airAngle) * 90f
        if (airplaneEntity != 0) {
            val inst = tm.getInstance(airplaneEntity)
            if (inst != 0) {
                fillTranslation(matrixScratch, ax, ay, az)
                tm.setTransform(inst, matrixScratch)
            }
        }
        updateContrail(physics, ax, ay, az)
        updateMotes(physics)
        updateConfetti(physics)
    }

    fun destroy() {
        destroyDynamicTriGroup(flockEntity, flockVb, flockIb, flockMaterial)
        flockEntity = 0
        flockVb = null
        flockIb = null
        flockMaterial = null

        destroyMeshEntity(airplaneEntity, airplaneBuffers, airplaneMaterial)
        airplaneEntity = 0
        airplaneBuffers = null
        airplaneMaterial = null

        destroyDynamicTriGroup(contrailEntity, contrailVb, contrailIb, contrailMaterial)
        contrailEntity = 0
        contrailVb = null
        contrailIb = null
        contrailMaterial = null

        destroyDynamicTriGroup(confettiEntity, confettiVb, confettiIb, confettiMaterial)
        confettiEntity = 0
        confettiVb = null
        confettiIb = null
        confettiMaterial = null

        destroyDynamicTriGroup(moteEntity, moteVb, moteIb, moteMaterial)
        moteEntity = 0
        moteVb = null
        moteIb = null
        moteMaterial = null
    }

    private fun initBirdFlock() {
        val colors = FloatArray(BIRD_VERTS * 4)
        val tangents = FloatArray(BIRD_VERTS * 4)
        val uvs = FloatArray(BIRD_VERTS * 2)
        val indices = IntArray(BIRD_VERTS) { it }
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        for (i in 0 until BIRD_VERTS) {
            System.arraycopy(upQuat, 0, tangents, i * 4, 4)
            colors[i * 4] = 0.08f
            colors[i * 4 + 1] = 0.10f
            colors[i * 4 + 2] = 0.13f
            colors[i * 4 + 3] = 1.0f
        }
        flockVb = createDynamicVb(engine, BIRD_VERTS, tangents, colors, uvs)
        flockIb = createIndexBuffer(engine, indices)
        flockMaterial = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.72f)
        flockEntity = createDynamicEntity(flockVb!!, flockIb!!, flockMaterial!!)
    }

    private fun updateBirdFlock(physics: BoatPhysicsController) {
        val vb = flockVb ?: return
        val t = physics.elapsedSec
        val cycle = (t * 0.042f) % 1.0f
        val sweepSide = if (((t * 0.042f).toInt() % 2) == 0) 1f else -1f
        val leadX = physics.camX + sweepSide * (-52f + cycle * 104f)
        val leadY = 19.5f + sin(cycle * 3.14159f) * 6.5f
        val leadZ = physics.camZ - 64f - cos(cycle * 3.14159f) * 28f
        flockPosFloatBuf.clear()
        for (i in 0 until BIRD_COUNT) {
            val rank = (i + 1) / 2
            val side =
                if (i == 0) {
                    0f
                } else if (i % 2 == 1) {
                    -1f
                } else {
                    1f
                }
            val bx = leadX + side * rank * 3.6f
            val by = leadY + rank * 0.65f
            val bz = leadZ - rank * 3.4f
            val flap = sin(t * 6.8f + i * 0.9f) * 0.56f
            // Body triangle
            putBirdVert(bx, by, bz - 0.85f)
            putBirdVert(bx - 0.22f, by, bz + 0.45f)
            putBirdVert(bx + 0.22f, by, bz + 0.45f)
            // Left wing
            putBirdVert(bx, by, bz - 0.25f)
            putBirdVert(bx - 1.55f, by + flap, bz + 0.28f)
            putBirdVert(bx, by, bz + 0.30f)
            // Right wing
            putBirdVert(bx, by, bz - 0.25f)
            putBirdVert(bx, by, bz + 0.30f)
            putBirdVert(bx + 1.55f, by + flap, bz + 0.28f)
        }
        flockPosFloatBuf.flip()
        flockPosByteBuf.rewind()
        vb.setBufferAt(engine, 0, flockPosByteBuf)
    }

    private fun putBirdVert(
        x: Float,
        y: Float,
        z: Float,
    ) {
        flockPosFloatBuf.put(x)
        flockPosFloatBuf.put(y)
        flockPosFloatBuf.put(z)
    }

    private fun initContrail() {
        val colors = FloatArray(CONTRAIL_VERTS * 4) { 0.96f }
        val tangents = FloatArray(CONTRAIL_VERTS * 4)
        val uvs = FloatArray(CONTRAIL_VERTS * 2)
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        for (i in 0 until CONTRAIL_VERTS) {
            System.arraycopy(upQuat, 0, tangents, i * 4, 4)
        }
        val indices = IntArray((CONTRAIL_SEGMENTS - 1) * 6)
        var cIdx = 0
        for (s in 0 until CONTRAIL_SEGMENTS - 1) {
            val v0 = s * 2
            indices[cIdx++] = v0
            indices[cIdx++] = v0 + 2
            indices[cIdx++] = v0 + 1
            indices[cIdx++] = v0 + 1
            indices[cIdx++] = v0 + 2
            indices[cIdx++] = v0 + 3
        }
        contrailVb = createDynamicVb(engine, CONTRAIL_VERTS, tangents, colors, uvs)
        contrailIb = createIndexBuffer(engine, indices)
        contrailMaterial = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.9f)
        contrailEntity = createDynamicEntity(contrailVb!!, contrailIb!!, contrailMaterial!!)
    }

    private fun updateContrail(
        physics: BoatPhysicsController,
        planeX: Float,
        planeY: Float,
        planeZ: Float,
    ) {
        val vb = contrailVb ?: return
        val t = physics.elapsedSec
        contrailPosFloatBuf.clear()
        for (s in 0 until CONTRAIL_SEGMENTS) {
            val frac = s.toFloat() / (CONTRAIL_SEGMENTS - 1)
            val lagAngle = (t - frac * 10f) * 0.045f
            val px = physics.camX + cos(lagAngle) * 145f
            val py = planeY - frac * 0.4f
            val pz = physics.camZ - 160f + sin(lagAngle) * 90f
            val halfW = 0.25f + frac * 1.2f
            contrailPosFloatBuf.put(if (s == 0) planeX - 0.25f else px - halfW)
            contrailPosFloatBuf.put(py)
            contrailPosFloatBuf.put(if (s == 0) planeZ else pz)
            contrailPosFloatBuf.put(if (s == 0) planeX + 0.25f else px + halfW)
            contrailPosFloatBuf.put(py)
            contrailPosFloatBuf.put(if (s == 0) planeZ else pz)
        }
        contrailPosFloatBuf.flip()
        contrailPosByteBuf.rewind()
        vb.setBufferAt(engine, 0, contrailPosByteBuf)
    }

    private fun destroyDynamicTriGroup(
        entity: Int,
        vb: VertexBuffer?,
        ib: IndexBuffer?,
        mat: MaterialInstance?,
    ) {
        if (entity != 0) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
        vb?.let { engine.destroyVertexBuffer(it) }
        ib?.let { engine.destroyIndexBuffer(it) }
        mat?.let { materialLoader.destroyMaterialInstance(it) }
    }

    private fun initMotes(biome: Rowing3DBiome) {
        val colors = FloatArray(MOTE_VERTS * 4)
        val tangents = FloatArray(MOTE_VERTS * 4)
        val uvs = FloatArray(MOTE_VERTS * 2)
        val indices = IntArray(MOTE_VERTS) { it }
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        val tint = moteColorForBiome(biome)
        for (i in 0 until MOTE_VERTS) {
            System.arraycopy(upQuat, 0, tangents, i * 4, 4)
            colors[i * 4] = tint.r
            colors[i * 4 + 1] = tint.g
            colors[i * 4 + 2] = tint.b
            colors[i * 4 + 3] = 0.7f
        }
        moteVb = createDynamicVb(engine, MOTE_VERTS, tangents, colors, uvs)
        moteIb = createIndexBuffer(engine, indices)
        moteMaterial = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.65f)
        moteEntity = createDynamicEntity(moteVb!!, moteIb!!, moteMaterial!!)
    }

    private fun updateMoteColors(biome: Rowing3DBiome) {
        val vb = moteVb ?: return
        val tint = moteColorForBiome(biome)
        val colors = FloatArray(MOTE_VERTS * 4)
        for (i in 0 until MOTE_VERTS) {
            colors[i * 4] = tint.r
            colors[i * 4 + 1] = tint.g
            colors[i * 4 + 2] = tint.b
            colors[i * 4 + 3] = 0.7f
        }
        vb.setBufferAt(engine, 2, toDirectFloatBuffer(colors))
    }

    private fun moteColorForBiome(biome: Rowing3DBiome): Rgb =
        when (biome) {
            Rowing3DBiome.ALPINE_LAKE -> Rgb(0.96f, 0.90f, 0.56f)
            Rowing3DBiome.CANYON_RIVER -> Rgb(0.95f, 0.72f, 0.44f)
            Rowing3DBiome.URBAN_WATERFRONT -> Rgb(0.62f, 0.84f, 0.98f)
        }

    private fun initConfetti() {
        val palette =
            arrayOf(
                floatArrayOf(0.95f, 0.30f, 0.28f),
                floatArrayOf(0.98f, 0.64f, 0.20f),
                floatArrayOf(0.96f, 0.86f, 0.28f),
                floatArrayOf(0.24f, 0.78f, 0.64f),
                floatArrayOf(0.28f, 0.56f, 0.94f),
                floatArrayOf(0.76f, 0.36f, 0.86f),
            )
        val colors = FloatArray(CONFETTI_VERTS * 4)
        val tangents = FloatArray(CONFETTI_VERTS * 4)
        val uvs = FloatArray(CONFETTI_VERTS * 2)
        val indices = IntArray(CONFETTI_VERTS) { it }
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        for (i in 0 until CONFETTI_COUNT) {
            val rgb = palette[i % palette.size]
            for (v in 0 until 3) {
                val vi = i * 3 + v
                System.arraycopy(upQuat, 0, tangents, vi * 4, 4)
                colors[vi * 4] = rgb[0]
                colors[vi * 4 + 1] = rgb[1]
                colors[vi * 4 + 2] = rgb[2]
                colors[vi * 4 + 3] = 1.0f
            }
        }
        confettiVb = createDynamicVb(engine, CONFETTI_VERTS, tangents, colors, uvs)
        confettiIb = createIndexBuffer(engine, indices)
        confettiMaterial = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.75f)
        confettiEntity = createDynamicEntity(confettiVb!!, confettiIb!!, confettiMaterial!!)
    }

    private fun updateConfetti(physics: BoatPhysicsController) {
        val vb = confettiVb ?: return
        val t = physics.elapsedSec
        val archStep = 100f
        val nextArchZ = kotlin.math.floor((physics.camZ - 14f) / archStep) * archStep
        val archX = riverCenterX(nextArchZ)
        confettiPosFloatBuf.clear()
        for (i in 0 until CONFETTI_COUNT) {
            val seed = i * 1.93f
            val life = (t * 0.45f + i * 0.13f) % 1.0f
            val px = archX + sin(seed * 2.7f + t * 1.4f) * (2.5f + life * 4.8f)
            val py = 7.4f + (1f - life) * 3.8f + cos(seed + t * 2.2f) * 0.6f
            val pz = nextArchZ + cos(seed * 3.1f + t * 1.1f) * 2.4f
            putTriInto(confettiPosFloatBuf, px, py, pz, 0.14f)
        }
        confettiPosFloatBuf.flip()
        confettiPosByteBuf.rewind()
        vb.setBufferAt(engine, 0, confettiPosByteBuf)
    }

    private fun updateMotes(physics: BoatPhysicsController) {
        val vb = moteVb ?: return
        val t = physics.elapsedSec
        motePosFloatBuf.clear()
        for (i in 0 until MOTE_COUNT) {
            val seed = i * 1.37f
            val zOffset = (seed * 8.9f + t * 1.6f) % 48f
            val px = physics.camX + sin(seed * 3.1f + t * 0.32f) * 18f
            val py = 1.45f + abs(cos(seed * 2.3f + t * 0.22f)) * 4.0f
            val pz = physics.camZ - 8f - zOffset
            val sz = 0.028f
            putTriInto(motePosFloatBuf, px, py, pz, sz)
        }
        motePosFloatBuf.flip()
        motePosByteBuf.rewind()
        vb.setBufferAt(engine, 0, motePosByteBuf)
    }

    private fun putTriInto(
        buf: FloatBuffer,
        x: Float,
        y: Float,
        z: Float,
        sz: Float,
    ) {
        buf.put(x)
        buf.put(y + sz)
        buf.put(z)
        buf.put(x - sz)
        buf.put(y - sz)
        buf.put(z + sz * 0.4f)
        buf.put(x + sz)
        buf.put(y - sz)
        buf.put(z - sz * 0.4f)
    }

    private fun buildStaticRenderable(
        buffers: GpuMeshBuffers,
        mat: MaterialInstance,
    ): Int {
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, 0f, 0f, 0f)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, buffers.vertexBuffer, buffers.indexBuffer)
            .material(0, mat)
            .boundingBox(buffers.bounds)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        return entity
    }

    private fun createDynamicEntity(
        vb: VertexBuffer,
        ib: IndexBuffer,
        mat: MaterialInstance,
    ): Int {
        val entity = EntityManager.get().create()
        fillTranslation(matrixScratch, 0f, 0f, 0f)
        engine.transformManager.create(entity, 0, matrixScratch)
        RenderableManager
            .Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vb, ib)
            .material(0, mat)
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
        scene.addEntity(entity)
        return entity
    }

    private fun destroyMeshEntity(
        entity: Int,
        buffers: GpuMeshBuffers?,
        mat: MaterialInstance?,
    ) {
        if (entity != 0) {
            scene.removeEntity(entity)
            engine.destroyEntity(entity)
            EntityManager.get().destroy(entity)
        }
        buffers?.destroy(engine)
        mat?.let { materialLoader.destroyMaterialInstance(it) }
    }
}

private fun createDynamicVb(
    engine: Engine,
    vertCount: Int,
    tangents: FloatArray,
    colors: FloatArray,
    uvs: FloatArray,
): VertexBuffer {
    val vb =
        VertexBuffer
            .Builder()
            .vertexCount(vertCount)
            .bufferCount(4)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 2, VertexBuffer.AttributeType.FLOAT4, 0, 16)
            .attribute(VertexBuffer.VertexAttribute.UV0, 3, VertexBuffer.AttributeType.FLOAT2, 0, 8)
            .build(engine)
    vb.setBufferAt(engine, 0, ByteBuffer.allocateDirect(vertCount * 3 * 4).order(ByteOrder.nativeOrder()))
    vb.setBufferAt(engine, 1, toDirectFloatBuffer(tangents))
    vb.setBufferAt(engine, 2, toDirectFloatBuffer(colors))
    vb.setBufferAt(engine, 3, toDirectFloatBuffer(uvs))
    return vb
}

private fun createIndexBuffer(
    engine: Engine,
    indices: IntArray,
): IndexBuffer {
    val ib =
        IndexBuffer
            .Builder()
            .indexCount(indices.size)
            .bufferType(IndexBuffer.Builder.IndexType.UINT)
            .build(engine)
    val bb = ByteBuffer.allocateDirect(indices.size * 4).order(ByteOrder.nativeOrder())
    bb.asIntBuffer().put(indices)
    bb.rewind()
    ib.setBuffer(engine, bb)
    return ib
}

private fun toDirectFloatBuffer(data: FloatArray): ByteBuffer {
    val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
    bb.asFloatBuffer().put(data)
    bb.rewind()
    return bb
}

private fun fillTranslation(
    out: FloatArray,
    tx: Float,
    ty: Float,
    tz: Float,
) {
    out.fill(0f)
    out[0] = 1f
    out[5] = 1f
    out[10] = 1f
    out[15] = 1f
    out[12] = tx
    out[13] = ty
    out[14] = tz
}
