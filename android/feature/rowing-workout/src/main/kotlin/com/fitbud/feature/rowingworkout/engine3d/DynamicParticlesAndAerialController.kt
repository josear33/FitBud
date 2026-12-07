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

private const val MOTE_COUNT = 84
private const val MOTE_VERTS = MOTE_COUNT * 3
private const val CONTRAIL_SEGMENTS = 28
private const val CONTRAIL_VERTS = CONTRAIL_SEGMENTS * 2
private const val CLOUD_COUNT = 6

/**
 * Manages the 7-bird V-flock, distant airplane with 56-vertex preallocated contrail,
 * 6 slow-drifting high-altitude 3D clouds, and 84 preallocated ambient atmospheric motes
 * (`0` heap allocations inside `update`).
 */
class DynamicParticlesAndAerialController(
    private val engine: Engine,
    private val scene: Scene,
    private val materialLoader: MaterialLoader,
) {
    private var flockEntity: Int = 0
    private var flockBuffers: GpuMeshBuffers? = null
    private var flockMaterial: MaterialInstance? = null

    private var airplaneEntity: Int = 0
    private var airplaneBuffers: GpuMeshBuffers? = null
    private var airplaneMaterial: MaterialInstance? = null

    private val cloudEntities = IntArray(CLOUD_COUNT)
    private var cloudBuffers: GpuMeshBuffers? = null
    private var cloudMaterial: MaterialInstance? = null

    private var moteEntity: Int = 0
    private var moteVb: VertexBuffer? = null
    private var moteIb: IndexBuffer? = null
    private var moteMaterial: MaterialInstance? = null
    private val motePosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(
            MOTE_VERTS * 3 * 4,
        ).order(ByteOrder.nativeOrder())
    private val motePosFloatBuf: FloatBuffer = motePosByteBuf.asFloatBuffer()

    private var contrailEntity: Int = 0
    private var contrailVb: VertexBuffer? = null
    private var contrailIb: IndexBuffer? = null
    private var contrailMaterial: MaterialInstance? = null
    private val contrailPosByteBuf: ByteBuffer =
        ByteBuffer.allocateDirect(CONTRAIL_VERTS * 3 * 4).order(ByteOrder.nativeOrder())
    private val contrailPosFloatBuf: FloatBuffer = contrailPosByteBuf.asFloatBuffer()

    private val matrixScratch = FloatArray(16)

    fun ensureInitialized(biome: Rowing3DBiome) {
        if (flockEntity == 0) {
            val mesh = ProceduralPlaceholderMeshes.buildBirdFlockMesh()
            val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 0f, -6f), Vec3(12f, 4f, 12f))
            val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0f, 0.7f)
            flockBuffers = buf
            flockMaterial = mat
            flockEntity = buildStaticRenderable(buf, mat)
        }
        if (airplaneEntity == 0) {
            val mesh = ProceduralPlaceholderMeshes.buildAirplaneMesh()
            val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 0f, 0f), Vec3(5f, 2f, 5f))
            val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0.45f, 0.35f)
            airplaneBuffers = buf
            airplaneMaterial = mat
            airplaneEntity = buildStaticRenderable(buf, mat)
        }
        if (moteEntity == 0) {
            initMotes(biome)
            initContrail()
        }
        initClouds()
    }

    fun update(physics: BoatPhysicsController) {
        val t = physics.elapsedSec
        val tm = engine.transformManager
        if (flockEntity != 0) {
            val inst = tm.getInstance(flockEntity)
            if (inst != 0) {
                val fx = physics.camX - 24f + sin(t * 0.14f) * 32f
                val fy = 22f + sin(t * 0.45f) * 1.4f
                val fz = physics.camZ - 115f + cos(t * 0.10f) * 28f
                fillTranslation(matrixScratch, fx, fy, fz)
                tm.setTransform(inst, matrixScratch)
            }
        }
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
        updateClouds(physics)
    }

    fun destroy() {
        destroyMeshEntity(flockEntity, flockBuffers, flockMaterial)
        flockEntity = 0
        flockBuffers = null
        flockMaterial = null

        destroyMeshEntity(airplaneEntity, airplaneBuffers, airplaneMaterial)
        airplaneEntity = 0
        airplaneBuffers = null
        airplaneMaterial = null

        destroyClouds()

        if (moteEntity != 0) {
            scene.removeEntity(moteEntity)
            engine.destroyEntity(moteEntity)
            EntityManager.get().destroy(moteEntity)
            moteEntity = 0
        }
        moteVb?.let { engine.destroyVertexBuffer(it) }
        moteIb?.let { engine.destroyIndexBuffer(it) }
        moteMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        moteVb = null
        moteIb = null
        moteMaterial = null

        if (contrailEntity != 0) {
            scene.removeEntity(contrailEntity)
            engine.destroyEntity(contrailEntity)
            EntityManager.get().destroy(contrailEntity)
            contrailEntity = 0
        }
        contrailVb?.let { engine.destroyVertexBuffer(it) }
        contrailIb?.let { engine.destroyIndexBuffer(it) }
        contrailMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        contrailVb = null
        contrailIb = null
        contrailMaterial = null
    }

    private fun initMotes(biome: Rowing3DBiome) {
        val cfg = filamentBiomeConfig(biome)
        val colors = FloatArray(MOTE_VERTS * 4)
        val tangents = FloatArray(MOTE_VERTS * 4)
        val uvs = FloatArray(MOTE_VERTS * 2)
        val indices = IntArray(MOTE_VERTS) { it }
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        for (i in 0 until MOTE_VERTS) {
            System.arraycopy(upQuat, 0, tangents, i * 4, 4)
            colors[i * 4] = cfg.sunGlowColor.r
            colors[i * 4 + 1] = cfg.sunGlowColor.g
            colors[i * 4 + 2] = cfg.sunGlowColor.b
            colors[i * 4 + 3] = 0.8f
        }
        moteVb = createDynamicVb(engine, MOTE_VERTS, tangents, colors, uvs)
        moteIb = createIndexBuffer(engine, indices)
        moteMaterial = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.5f)
        moteEntity = createDynamicEntity(moteVb!!, moteIb!!, moteMaterial!!)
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

    private fun initClouds() {
        if (cloudBuffers != null) return
        val mesh = ProceduralPlaceholderMeshes.buildCloudClusterMesh()
        val buf = ProceduralTerrainMeshBuilder.uploadMesh(engine, mesh, Vec3(0f, 0f, 0f), Vec3(14f, 6f, 10f))
        val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, false, 0f, 0.98f)
        cloudBuffers = buf
        cloudMaterial = mat
        for (i in 0 until CLOUD_COUNT) {
            cloudEntities[i] = buildStaticRenderable(buf, mat)
        }
    }

    private fun updateClouds(physics: BoatPhysicsController) {
        val tm = engine.transformManager
        val t = physics.elapsedSec
        for (i in 0 until CLOUD_COUNT) {
            val entity = cloudEntities[i]
            val inst = if (entity != 0) tm.getInstance(entity) else 0
            if (inst != 0) {
                val lateral = if (i % 2 == 0) -1f else 1f
                val cx = physics.camX + lateral * (34f + (i * 29f)) + sin(t * 0.04f + i) * 18f
                val cy = 68f + (i % 3) * 14f
                val zSpan = 340f
                val rawZ = ((i * 62f + t * 2.6f) % zSpan)
                val cz = physics.camZ - 75f - rawZ
                fillTranslation(matrixScratch, cx, cy, cz)
                tm.setTransform(inst, matrixScratch)
            }
        }
    }

    private fun destroyClouds() {
        val em = EntityManager.get()
        for (i in 0 until CLOUD_COUNT) {
            val e = cloudEntities[i]
            if (e != 0) {
                scene.removeEntity(e)
                engine.destroyEntity(e)
                em.destroy(e)
                cloudEntities[i] = 0
            }
        }
        cloudBuffers?.destroy(engine)
        cloudMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        cloudBuffers = null
        cloudMaterial = null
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

    private fun updateMotes(physics: BoatPhysicsController) {
        val vb = moteVb ?: return
        val t = physics.elapsedSec
        motePosFloatBuf.clear()
        for (i in 0 until MOTE_COUNT) {
            val seed = i * 1.37f
            val zOffset = (seed * 9.3f + t * 2.2f) % 56f
            val x = physics.camX + sin(seed * 3.1f + t * 0.35f) * 18f
            val y = 0.6f + abs(cos(seed * 2.3f + t * 0.25f)) * 7.5f
            val z = physics.camZ - 4f - zOffset
            val sz = 0.055f
            motePosFloatBuf.put(x)
            motePosFloatBuf.put(y + sz)
            motePosFloatBuf.put(z)
            motePosFloatBuf.put(x - sz)
            motePosFloatBuf.put(y - sz)
            motePosFloatBuf.put(z + sz * 0.4f)
            motePosFloatBuf.put(x + sz)
            motePosFloatBuf.put(y - sz)
            motePosFloatBuf.put(z - sz * 0.4f)
        }
        motePosFloatBuf.flip()
        motePosByteBuf.rewind()
        vb.setBufferAt(engine, 0, motePosByteBuf)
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
