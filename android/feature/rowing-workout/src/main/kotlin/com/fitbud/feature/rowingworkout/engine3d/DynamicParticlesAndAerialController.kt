@file:Suppress("MagicNumber")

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
import kotlin.math.cos
import kotlin.math.sin

private const val BIRD_COUNT = 5
private const val BIRD_VERTS = BIRD_COUNT * 9

/**
 * Clean, serene high-altitude distant 5-bird V-flock gliding quietly across the upper valley sky
 * (`0` heap allocations inside `update`). Party confetti, low-circling airplane/contrail, and
 * foreground triangle motes are permanently removed (`CHG-0033`).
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
    private val matrixScratch = FloatArray(16)

    fun ensureInitialized(biome: Rowing3DBiome) {
        if (flockEntity == 0) {
            initBirdFlock(biome)
        }
    }

    fun update(physics: BoatPhysicsController) {
        val vb = flockVb ?: return
        val t = physics.elapsedSec
        val cycle = (t * 0.028f) % 1.0f
        val sweepSide = if (((t * 0.028f).toInt() % 2) == 0) 1f else -1f
        val leadX = physics.camX + sweepSide * (-75f + cycle * 150f)
        val leadY = 36f + sin(cycle * 3.14159f) * 7.5f
        val leadZ = physics.camZ - 135f - cos(cycle * 3.14159f) * 32f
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
            val bx = leadX + side * rank * 3.4f
            val by = leadY + rank * 0.55f
            val bz = leadZ - rank * 3.2f
            val flap = sin(t * 5.8f + i * 0.9f) * 0.48f
            putBirdVert(bx, by, bz - 0.75f)
            putBirdVert(bx - 0.18f, by, bz + 0.40f)
            putBirdVert(bx + 0.18f, by, bz + 0.40f)
            putBirdVert(bx, by, bz - 0.22f)
            putBirdVert(bx - 1.35f, by + flap, bz + 0.24f)
            putBirdVert(bx, by, bz + 0.26f)
            putBirdVert(bx, by, bz - 0.22f)
            putBirdVert(bx, by, bz + 0.26f)
            putBirdVert(bx + 1.35f, by + flap, bz + 0.24f)
        }
        flockPosFloatBuf.flip()
        flockPosByteBuf.rewind()
        vb.setBufferAt(engine, 0, flockPosByteBuf)
    }

    fun destroy() {
        if (flockEntity != 0) {
            scene.removeEntity(flockEntity)
            engine.destroyEntity(flockEntity)
            EntityManager.get().destroy(flockEntity)
            flockEntity = 0
        }
        flockVb?.let { engine.destroyVertexBuffer(it) }
        flockIb?.let { engine.destroyIndexBuffer(it) }
        flockMaterial?.let { materialLoader.destroyMaterialInstance(it) }
        flockVb = null
        flockIb = null
        flockMaterial = null
    }

    private fun initBirdFlock(biome: Rowing3DBiome) {
        val tint =
            if (biome == Rowing3DBiome.CANYON_RIVER) {
                Rgb(0.32f, 0.24f, 0.22f)
            } else {
                Rgb(0.24f, 0.30f, 0.36f)
            }
        val vb = buildBirdFlockVertexBuffer(tint)
        val ib = buildBirdFlockIndexBuffer()
        val mat = ProceduralTerrainMeshBuilder.createPbrVertexColorInstance(materialLoader, true, 0f, 0.85f)
        val entity = EntityManager.get().create()
        matrixScratch.fill(0f)
        matrixScratch[0] = 1f
        matrixScratch[5] = 1f
        matrixScratch[10] = 1f
        matrixScratch[15] = 1f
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
        flockVb = vb
        flockIb = ib
        flockMaterial = mat
        flockEntity = entity
    }

    private fun buildBirdFlockVertexBuffer(tint: Rgb): VertexBuffer {
        val colors = FloatArray(BIRD_VERTS * 4)
        val tangents = FloatArray(BIRD_VERTS * 4)
        val uvs = FloatArray(BIRD_VERTS * 2)
        val upQuat = normalToTangentQuaternion(Vec3(0f, 1f, 0f))
        for (i in 0 until BIRD_VERTS) {
            System.arraycopy(upQuat, 0, tangents, i * 4, 4)
            colors[i * 4] = tint.r
            colors[i * 4 + 1] = tint.g
            colors[i * 4 + 2] = tint.b
            colors[i * 4 + 3] = 1.0f
        }
        val vb =
            VertexBuffer
                .Builder()
                .vertexCount(BIRD_VERTS)
                .bufferCount(4)
                .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
                .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
                .attribute(VertexBuffer.VertexAttribute.COLOR, 2, VertexBuffer.AttributeType.FLOAT4, 0, 16)
                .attribute(VertexBuffer.VertexAttribute.UV0, 3, VertexBuffer.AttributeType.FLOAT2, 0, 8)
                .build(engine)
        vb.setBufferAt(engine, 0, ByteBuffer.allocateDirect(BIRD_VERTS * 3 * 4).order(ByteOrder.nativeOrder()))
        vb.setBufferAt(engine, 1, toDirectFloatBuffer(tangents))
        vb.setBufferAt(engine, 2, toDirectFloatBuffer(colors))
        vb.setBufferAt(engine, 3, toDirectFloatBuffer(uvs))
        return vb
    }

    private fun buildBirdFlockIndexBuffer(): IndexBuffer {
        val indices = IntArray(BIRD_VERTS) { it }
        val ib =
            IndexBuffer
                .Builder()
                .indexCount(indices.size)
                .bufferType(IndexBuffer.Builder.IndexType.UINT)
                .build(engine)
        val ibBuf = ByteBuffer.allocateDirect(indices.size * 4).order(ByteOrder.nativeOrder())
        ibBuf.asIntBuffer().put(indices)
        ibBuf.rewind()
        ib.setBuffer(engine, ibBuf)
        return ib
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

    private fun toDirectFloatBuffer(data: FloatArray): ByteBuffer {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        bb.asFloatBuffer().put(data)
        bb.rewind()
        return bb
    }
}
