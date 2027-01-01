@file:Suppress("MagicNumber", "TooManyFunctions")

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
 * so `144x72` Delaunay-jittered low-poly facets, Z-periodicity, and Vertex AO can be verified in JVM tests.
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
        val ctx = ChunkSampleContext(cfg, -chunkIndex * CHUNK_LENGTH, chunkIndex, segX, segZ)
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (iz in 0 until rows) {
            for (ix in 0 until cols) {
                val spec = sampleJitteredTerrainVertex(ctx, ix, iz)
                minY = min(minY, spec.pos.y)
                maxY = max(maxY, spec.pos.y)
                writeVertexAttributes(iz * cols + ix, arrays, spec)
            }
        }
        val indices = buildRidgeAlignedGridIndices(arrays.positions, cols = cols, segX = segX, segZ = segZ)
        val centerY = (minY + maxY) * 0.5f
        val halfY = max((maxY - minY) * 0.5f, 1f)
        return TerrainChunkData(
            chunkIndex = chunkIndex,
            mesh = IndexedMeshData(arrays.positions, arrays.tangents, arrays.colors, arrays.uvs, indices),
            boundsCenter = Vec3(0f, centerY, -CHUNK_LENGTH * 0.5f),
            boundsHalfExtent = Vec3(CHUNK_WIDTH * 0.5f, halfY, CHUNK_LENGTH * 0.5f),
        )
    }

    private fun sampleJitteredTerrainVertex(
        ctx: ChunkSampleContext,
        ix: Int,
        iz: Int,
    ): TerrainVertexSpec {
        val cellZ = CHUNK_LENGTH / ctx.segZ.toFloat()
        val periodRows = NUM_CHUNKS * ctx.segZ
        val baseLocalZ = -(iz.toFloat() / ctx.segZ.toFloat()) * CHUNK_LENGTH
        val baseWorldZ = ctx.worldStartZ + baseLocalZ
        val globalIz = ((ctx.chunkIndex * ctx.segZ + iz) % periodRows + periodRows) % periodRows
        val normX = (ix.toFloat() / ctx.segX.toFloat()) * 2f - 1f
        val baseX = nonUniformTerrainX(normX)
        val prevNormX = (((ix - 1).coerceAtLeast(0)).toFloat() / ctx.segX.toFloat()) * 2f - 1f
        val nextNormX = (((ix + 1).coerceAtMost(ctx.segX)).toFloat() / ctx.segX.toFloat()) * 2f - 1f
        val leftW = abs(baseX - nonUniformTerrainX(prevNormX)).coerceAtLeast(0.4f)
        val rightW = abs(nonUniformTerrainX(nextNormX) - baseX).coerceAtLeast(0.4f)
        val cellX = min(leftW, rightW)
        val center = riverCenterX(baseWorldZ)
        val side = if (baseX < center) -1f else 1f
        val bankDist = abs(baseX - center) - riverHalfWidth(baseWorldZ, side)
        val jitterMask = if (ix > 1 && ix < ctx.segX - 1) smoothstep(3.5f, 16f, bankDist) else 0f
        val localX = baseX + (hash2DSeeded(ix, globalIz, 149) - 0.5f) * 0.42f * cellX * jitterMask
        val zJitter =
            if (iz in 1 until ctx.segZ) {
                (hash2DSeeded(ix, globalIz, 211) - 0.5f) * 0.42f * cellZ * jitterMask
            } else {
                0f
            }
        val localZ = baseLocalZ + zJitter
        val worldZ = ctx.worldStartZ + localZ
        val y = sampleTerrainHeight(ctx.cfg.biome, localX, worldZ)
        val normal = sampleTerrainNormal(ctx.cfg.biome, localX, worldZ)
        val ao = computeTerrainVertexAo(ctx.cfg.biome, localX, worldZ, y)
        return TerrainVertexSpec(
            pos = Vec3(localX, y, localZ),
            quat = normalToTangentQuaternion(normal),
            color = computeTerrainVertexColor(ctx.cfg, Vec3(localX, y, worldZ), normal.y, ao),
            ao = ao,
            u = (localX + CHUNK_WIDTH * 0.5f) / CHUNK_WIDTH,
            v = -worldZ / CHUNK_LENGTH,
        )
    }

    private class ChunkSampleContext(
        val cfg: FilamentBiomeConfig,
        val worldStartZ: Float,
        val chunkIndex: Int,
        val segX: Int,
        val segZ: Int,
    )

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
                val shimmer = 0.012f * sin(phaseZ * 2f + localX * 0.35f) * cos(phaseZ - localX * 0.22f)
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
        roughness: Float = 0.88f,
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
                    reflectance = 0.35f,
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
        val slopeRock = smoothstep(0.45f, 0.78f, 1f - normalY)
        val highAlt = smoothstep(10f, 34f, pos.y)
        val shoreMask = 1f - smoothstep(0.15f, 1.05f, pos.y)
        val grassMask = smoothstep(0.45f, 3.2f, pos.y) * (1f - slopeRock) * (1f - highAlt * 0.75f)
        val rockBlend = max(slopeRock, highAlt * 0.88f)

        var r = cfg.groundColor.r + (cfg.grassColor.r - cfg.groundColor.r) * grassMask
        var g = cfg.groundColor.g + (cfg.grassColor.g - cfg.groundColor.g) * grassMask
        var b = cfg.groundColor.b + (cfg.grassColor.b - cfg.groundColor.b) * grassMask

        val gravelR = cfg.rockColor.r * 0.90f + 0.06f
        val gravelG = cfg.rockColor.g * 0.88f + 0.05f
        val gravelB = cfg.rockColor.b * 0.85f + 0.04f
        r += (gravelR - r) * shoreMask * 0.68f
        g += (gravelG - g) * shoreMask * 0.68f
        b += (gravelB - b) * shoreMask * 0.68f

        r += (cfg.rockColor.r - r) * rockBlend
        g += (cfg.rockColor.g - g) * rockBlend
        b += (cfg.rockColor.b - b) * rockBlend

        val snowBlend =
            when (cfg.biome) {
                Rowing3DBiome.ALPINE_LAKE -> smoothstep(38f, 68f, pos.y) * smoothstep(0.40f, 0.76f, normalY) * 0.75f
                Rowing3DBiome.NORDIC_FJORD -> smoothstep(26f, 54f, pos.y) * smoothstep(0.36f, 0.74f, normalY) * 0.85f
                else -> 0f
            }
        r += (0.94f - r) * snowBlend
        g += (0.95f - g) * snowBlend
        b += (0.97f - b) * snowBlend

        val aoMul = 0.56f + 0.44f * ao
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
}

private fun triNormalY(
    positions: FloatArray,
    a: Int,
    b: Int,
    c: Int,
): Float {
    val abx = positions[b * 3] - positions[a * 3]
    val abz = positions[b * 3 + 2] - positions[a * 3 + 2]
    val acx = positions[c * 3] - positions[a * 3]
    val acz = positions[c * 3 + 2] - positions[a * 3 + 2]
    return abz * acx - abx * acz
}

private fun buildRidgeAlignedGridIndices(
    positions: FloatArray,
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
            val dyA = abs(positions[i00 * 3 + 1] - positions[i11 * 3 + 1])
            val dyB = abs(positions[i10 * 3 + 1] - positions[i01 * 3 + 1])
            val splitAValid =
                triNormalY(positions, i00, i10, i11) > 0f && triNormalY(positions, i00, i11, i01) > 0f
            val useSplitA = if (dyA < dyB) splitAValid else !splitBValid(positions, i00, i10, i01, i11)
            if (useSplitA) {
                indices[cursor++] = i00
                indices[cursor++] = i10
                indices[cursor++] = i11
                indices[cursor++] = i00
                indices[cursor++] = i11
                indices[cursor++] = i01
            } else {
                indices[cursor++] = i00
                indices[cursor++] = i10
                indices[cursor++] = i01
                indices[cursor++] = i10
                indices[cursor++] = i11
                indices[cursor++] = i01
            }
        }
    }
    return indices
}

private fun splitBValid(
    positions: FloatArray,
    i00: Int,
    i10: Int,
    i01: Int,
    i11: Int,
): Boolean = triNormalY(positions, i00, i10, i01) > 0f && triNormalY(positions, i10, i11, i01) > 0f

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
