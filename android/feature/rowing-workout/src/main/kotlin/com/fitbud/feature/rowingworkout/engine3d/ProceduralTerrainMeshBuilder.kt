@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.VertexBuffer
import com.google.android.filament.gltfio.MaterialProvider
import io.github.sceneview.loaders.MaterialLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure-Kotlin vertex/index buffers for a single terrain chunk, decoupled from Android/Filament
 * so `144x72` asymmetry, Z-periodicity, and Vertex AO can be verified deterministically in JVM tests.
 */
class TerrainChunkData(
    val chunkIndex: Int,
    val mesh: IndexedMeshData,
    val boundsCenter: Vec3,
    val boundsHalfExtent: Vec3,
)

data class GpuMeshBuffers(
    val vertexBuffer: VertexBuffer,
    val indexBuffer: IndexBuffer,
    val bounds: Box,
) {
    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vertexBuffer)
        engine.destroyIndexBuffer(indexBuffer)
    }
}

object ProceduralTerrainMeshBuilder {
    fun buildTerrainChunkData(
        biome: Rowing3DBiome,
        chunkIndex: Int,
        segX: Int = SEG_X,
        segZ: Int = SEG_Z,
    ): TerrainChunkData {
        val cfg = filamentBiomeConfig(biome)
        val cols = segX + 1
        val rows = segZ + 1
        val arrays = TerrainAttributeArrays(cols * rows)

        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        val worldStartZ = -chunkIndex * CHUNK_LENGTH

        for (iz in 0 until rows) {
            val vz = iz.toFloat() / segZ.toFloat()
            val localZ = -vz * CHUNK_LENGTH
            val worldZ = worldStartZ + localZ
            for (ix in 0 until cols) {
                val normX = (ix.toFloat() / segX.toFloat()) * 2f - 1f
                val localX = nonUniformTerrainX(normX)
                val y = sampleTerrainHeight(biome, localX, worldZ)
                minY = min(minY, y)
                maxY = max(maxY, y)

                val normal = sampleTerrainNormal(biome, localX, worldZ)
                val ao = computeTerrainVertexAo(biome, localX, worldZ, y)
                val quat = normalToTangentQuaternion(normal)
                val shadedColor = computeTerrainVertexColor(cfg, Vec3(localX, y, worldZ), normal.y, ao)

                val vIdx = iz * cols + ix
                writeVertexAttributes(
                    vIdx = vIdx,
                    arrays = arrays,
                    spec =
                        TerrainVertexSpec(
                            pos = Vec3(localX, y, localZ),
                            quat = quat,
                            color = shadedColor,
                            ao = ao,
                            u = (localX + CHUNK_WIDTH * 0.5f) / CHUNK_WIDTH,
                            v = -worldZ / CHUNK_LENGTH,
                        ),
                )
            }
        }

        val indices = buildGridIndices(cols = cols, segX = segX, segZ = segZ)
        val centerY = (minY + maxY) * 0.5f
        val halfY = max((maxY - minY) * 0.5f, 1f)
        return TerrainChunkData(
            chunkIndex = chunkIndex,
            mesh = IndexedMeshData(arrays.positions, arrays.tangents, arrays.colors, arrays.uvs, indices),
            boundsCenter = Vec3(0f, centerY, -CHUNK_LENGTH * 0.5f),
            boundsHalfExtent = Vec3(CHUNK_WIDTH * 0.5f, halfY, CHUNK_LENGTH * 0.5f),
        )
    }

    fun buildWaterSurfaceMesh(
        biome: Rowing3DBiome,
        segX: Int = 44,
        segZ: Int = 96,
        width: Float = 228f,
        length: Float = WORLD_PERIOD_Z + CHUNK_LENGTH,
    ): IndexedMeshData {
        val cfg = filamentBiomeConfig(biome)
        val cols = segX + 1
        val rows = segZ + 1
        val arrays = TerrainAttributeArrays(cols * rows)
        val tangentFrameQuat = floatArrayOf(-0.70710677f, 0f, 0f, 0.70710677f)

        for (iz in 0 until rows) {
            val vz = iz.toFloat() / segZ.toFloat()
            val localZ = 80f - vz * length
            val phaseZ = (localZ / 40f) * 2f * PI.toFloat()
            for (ix in 0 until cols) {
                val normX = (ix.toFloat() / segX.toFloat()) * 2f - 1f
                val localX = normX * width * 0.5f
                val bankT = smoothstep(0.18f, 0.50f, abs(normX))
                val shimmer = 0.015f * sin(phaseZ * 2f + localX * 0.35f) * cos(phaseZ - localX * 0.22f)
                val r =
                    (cfg.deepWaterColor.r + (cfg.shallowWaterColor.r - cfg.deepWaterColor.r) * bankT + shimmer)
                        .coerceIn(0f, 1f)
                val g =
                    (cfg.deepWaterColor.g + (cfg.shallowWaterColor.g - cfg.deepWaterColor.g) * bankT + shimmer)
                        .coerceIn(0f, 1f)
                val b =
                    (cfg.deepWaterColor.b + (cfg.shallowWaterColor.b - cfg.deepWaterColor.b) * bankT + shimmer)
                        .coerceIn(0f, 1f)
                writeVertexAttributes(
                    vIdx = iz * cols + ix,
                    arrays = arrays,
                    spec =
                        TerrainVertexSpec(
                            pos = Vec3(localX, 0f, localZ),
                            quat = tangentFrameQuat,
                            color = Rgb(r, g, b),
                            ao = 1f,
                            u = (normX + 1f) * 0.5f,
                            v = vz * 10f,
                        ),
                )
            }
        }
        val indices = buildGridIndices(cols = cols, segX = segX, segZ = segZ)
        return IndexedMeshData(arrays.positions, arrays.tangents, arrays.colors, arrays.uvs, indices)
    }

    fun uploadMesh(
        engine: Engine,
        mesh: IndexedMeshData,
        boundsCenter: Vec3 = Vec3(0f, 0f, 0f),
        boundsHalfExtent: Vec3 = Vec3(240f, 80f, 240f),
    ): GpuMeshBuffers {
        val count = mesh.vertexCount
        val vertexBuffer =
            VertexBuffer
                .Builder()
                .vertexCount(count)
                .bufferCount(4)
                .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
                .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
                .attribute(VertexBuffer.VertexAttribute.COLOR, 2, VertexBuffer.AttributeType.FLOAT4, 0, 16)
                .attribute(VertexBuffer.VertexAttribute.UV0, 3, VertexBuffer.AttributeType.FLOAT2, 0, 8)
                .build(engine)

        vertexBuffer.setBufferAt(engine, 0, floatArrayToDirectBuffer(mesh.positions))
        vertexBuffer.setBufferAt(engine, 1, floatArrayToDirectBuffer(mesh.tangents))
        vertexBuffer.setBufferAt(engine, 2, floatArrayToDirectBuffer(mesh.colors))
        vertexBuffer.setBufferAt(engine, 3, floatArrayToDirectBuffer(mesh.uvs))

        val indexBuffer =
            IndexBuffer
                .Builder()
                .indexCount(mesh.indices.size)
                .bufferType(IndexBuffer.Builder.IndexType.UINT)
                .build(engine)
        val idxBuf = ByteBuffer.allocateDirect(mesh.indices.size * 4).order(ByteOrder.nativeOrder())
        idxBuf.asIntBuffer().put(mesh.indices)
        idxBuf.rewind()
        indexBuffer.setBuffer(engine, idxBuf)

        val box =
            Box(
                boundsCenter.x,
                boundsCenter.y,
                boundsCenter.z,
                boundsHalfExtent.x,
                boundsHalfExtent.y,
                boundsHalfExtent.z,
            )
        return GpuMeshBuffers(vertexBuffer, indexBuffer, box)
    }

    fun tryLoadCompiledMaterial(
        materialLoader: MaterialLoader,
        context: Context,
        assetName: String,
    ): Material? {
        val path = "materials/$assetName"
        return runCatching {
            context.assets.open(path).use { stream ->
                val bytes = stream.readBytes()
                val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
                buf.put(bytes)
                buf.flip()
                materialLoader.createMaterial(buf)
            }
        }.onSuccess {
            fitbud3dInfo("Loaded compiled material $path")
        }.onFailure { err ->
            fitbud3dError("Failed to load compiled material $path", err)
        }.getOrNull()
    }

    fun loadAssetTexture(
        engine: Engine,
        context: Context,
        assetPath: String,
        srgb: Boolean,
    ): Texture? =
        runCatching {
            val opts =
                BitmapFactory.Options().apply {
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inPremultiplied = false
                }
            val bitmap =
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: error("BitmapFactory.decodeStream returned null for $assetPath")
            try {
                val direct = ByteBuffer.allocateDirect(bitmap.byteCount).order(ByteOrder.nativeOrder())
                bitmap.copyPixelsToBuffer(direct)
                direct.flip()
                var levels = 1
                var dim = max(bitmap.width, bitmap.height)
                while (dim > 1) {
                    dim /= 2
                    levels++
                }
                val tex =
                    Texture
                        .Builder()
                        .width(bitmap.width)
                        .height(bitmap.height)
                        .levels(levels)
                        .sampler(Texture.Sampler.SAMPLER_2D)
                        .format(if (srgb) Texture.InternalFormat.SRGB8_A8 else Texture.InternalFormat.RGBA8)
                        .build(engine)
                tex.setImage(
                    engine,
                    0,
                    Texture.PixelBufferDescriptor(direct, Texture.Format.RGBA, Texture.Type.UBYTE),
                )
                tex.generateMipmaps(engine)
                fitbud3dInfo("Loaded texture $assetPath (${bitmap.width}x${bitmap.height}, linear=${!srgb})")
                tex
            } finally {
                bitmap.recycle()
            }
        }.onFailure { err ->
            fitbud3dError("Failed to load texture $assetPath", err)
        }.getOrNull()

    fun createPbrVertexColorInstance(
        materialLoader: MaterialLoader,
        doubleSided: Boolean = false,
        metallic: Float = 0.0f,
        roughness: Float = 0.85f,
    ): MaterialInstance {
        val key =
            MaterialProvider.MaterialKey().apply {
                hasVertexColors = true
                this.doubleSided = doubleSided
            }
        val instance =
            materialLoader.createUbershaderInstance(config = key)
                ?: materialLoader.createColorInstance(
                    color = 0xFFFFFFFF.toInt(),
                    metallic = metallic.coerceIn(0f, 1f),
                    roughness = roughness.coerceIn(0.05f, 1f),
                    reflectance = 0.5f,
                )
        val mat = instance.material
        if (mat.hasParameter("baseColorFactor")) {
            instance.setParameter("baseColorFactor", 1f, 1f, 1f, 1f)
        }
        if (mat.hasParameter("metallicFactor")) {
            instance.setParameter("metallicFactor", metallic.coerceIn(0f, 1f))
        }
        if (mat.hasParameter("roughnessFactor")) {
            instance.setParameter("roughnessFactor", roughness.coerceIn(0.05f, 1f))
        }
        return instance
    }

    private fun computeTerrainVertexColor(
        cfg: FilamentBiomeConfig,
        pos: Vec3,
        normalY: Float,
        ao: Float,
    ): Rgb {
        val slopeRock = smoothstep(0.56f, 0.84f, 1f - normalY)
        val highAlt = smoothstep(12f, 36f, pos.y)
        val shoreMask = 1f - smoothstep(0.15f, 1.25f, pos.y)
        val grassMask = smoothstep(0.55f, 2.4f, pos.y) * (1f - slopeRock) * (1f - highAlt * 0.65f)
        val rockBlend = max(slopeRock, highAlt * 0.82f)

        var r = cfg.groundColor.r + (cfg.grassColor.r - cfg.groundColor.r) * grassMask
        var g = cfg.groundColor.g + (cfg.grassColor.g - cfg.groundColor.g) * grassMask
        var b = cfg.groundColor.b + (cfg.grassColor.b - cfg.groundColor.b) * grassMask

        val sandR = cfg.groundColor.r * 0.88f + 0.14f
        val sandG = cfg.groundColor.g * 0.82f + 0.12f
        val sandB = cfg.groundColor.b * 0.72f + 0.08f
        r += (sandR - r) * shoreMask * 0.72f
        g += (sandG - g) * shoreMask * 0.72f
        b += (sandB - b) * shoreMask * 0.72f

        r += (cfg.rockColor.r - r) * rockBlend
        g += (cfg.rockColor.g - g) * rockBlend
        b += (cfg.rockColor.b - b) * rockBlend

        val macroVar = 0.88f + 0.16f * periodicSignedNoise2D(pos.x, pos.z, 0.03f, 30, 71)
        val snowBlend =
            if (cfg.biome == Rowing3DBiome.ALPINE_LAKE) {
                smoothstep(26f, 38f, pos.y) * smoothstep(0.45f, 0.75f, normalY) * 0.90f
            } else {
                0f
            }
        r += (0.94f - r) * snowBlend
        g += (0.96f - g) * snowBlend
        b += (0.99f - b) * snowBlend

        val aoMul = (0.48f + 0.52f * ao) * macroVar
        return Rgb((r * aoMul).coerceIn(0f, 1f), (g * aoMul).coerceIn(0f, 1f), (b * aoMul).coerceIn(0f, 1f))
    }

    private fun writeVertexAttributes(
        vIdx: Int,
        arrays: TerrainAttributeArrays,
        spec: TerrainVertexSpec,
    ) {
        val pOff = vIdx * 3
        arrays.positions[pOff] = spec.pos.x
        arrays.positions[pOff + 1] = spec.pos.y
        arrays.positions[pOff + 2] = spec.pos.z

        val tOff = vIdx * 4
        arrays.tangents[tOff] = spec.quat[0]
        arrays.tangents[tOff + 1] = spec.quat[1]
        arrays.tangents[tOff + 2] = spec.quat[2]
        arrays.tangents[tOff + 3] = spec.quat[3]

        arrays.colors[tOff] = spec.color.r
        arrays.colors[tOff + 1] = spec.color.g
        arrays.colors[tOff + 2] = spec.color.b
        arrays.colors[tOff + 3] = spec.ao

        val uOff = vIdx * 2
        arrays.uvs[uOff] = spec.u
        arrays.uvs[uOff + 1] = spec.v
    }

    private class TerrainAttributeArrays(
        vertCount: Int,
    ) {
        val positions = FloatArray(vertCount * 3)
        val tangents = FloatArray(vertCount * 4)
        val colors = FloatArray(vertCount * 4)
        val uvs = FloatArray(vertCount * 2)
    }

    private class TerrainVertexSpec(
        val pos: Vec3,
        val quat: FloatArray,
        val color: Rgb,
        val ao: Float,
        val u: Float,
        val v: Float,
    )

    private fun buildGridIndices(
        cols: Int,
        segX: Int,
        segZ: Int,
    ): IntArray {
        val indices = IntArray(segX * segZ * 6)
        var cursor = 0
        for (iz in 0 until segZ) {
            for (ix in 0 until segX) {
                val i00 = iz * cols + ix
                val i10 = i00 + 1
                val i01 = i00 + cols
                val i11 = i01 + 1
                indices[cursor++] = i00
                indices[cursor++] = i10
                indices[cursor++] = i01
                indices[cursor++] = i10
                indices[cursor++] = i11
                indices[cursor++] = i01
            }
        }
        return indices
    }

    private fun floatArrayToDirectBuffer(data: FloatArray): ByteBuffer {
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        bb.asFloatBuffer().put(data)
        bb.rewind()
        return bb
    }
}
