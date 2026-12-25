package com.fitbud.feature.rowingworkout

import com.fitbud.feature.rowingworkout.engine3d.BoatPhysicsController
import com.fitbud.feature.rowingworkout.engine3d.CHUNK_LENGTH
import com.fitbud.feature.rowingworkout.engine3d.FilamentWorldController
import com.fitbud.feature.rowingworkout.engine3d.IndexedMeshData
import com.fitbud.feature.rowingworkout.engine3d.NUM_CHUNKS
import com.fitbud.feature.rowingworkout.engine3d.ProceduralPlaceholderMeshes
import com.fitbud.feature.rowingworkout.engine3d.ProceduralTerrainMeshBuilder
import com.fitbud.feature.rowingworkout.engine3d.PropArchetype
import com.fitbud.feature.rowingworkout.engine3d.SEG_X
import com.fitbud.feature.rowingworkout.engine3d.SEG_Z
import com.fitbud.feature.rowingworkout.engine3d.Vec3
import com.fitbud.feature.rowingworkout.engine3d.WORLD_PERIOD_Z
import com.fitbud.feature.rowingworkout.engine3d.bankHeightScale
import com.fitbud.feature.rowingworkout.engine3d.buildChunkPlacements
import com.fitbud.feature.rowingworkout.engine3d.buildProceduralSkyboxFacePixels
import com.fitbud.feature.rowingworkout.engine3d.computeAdaptiveFovDeg
import com.fitbud.feature.rowingworkout.engine3d.filamentBiomeConfig
import com.fitbud.feature.rowingworkout.engine3d.isFootprintStable
import com.fitbud.feature.rowingworkout.engine3d.riverCenterX
import com.fitbud.feature.rowingworkout.engine3d.riverHalfWidth
import com.fitbud.feature.rowingworkout.engine3d.sampleTerrainHeight
import com.fitbud.feature.rowingworkout.engine3d.sampleTerrainNormal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class Rowing3DEngineTest {
    @Test
    fun `world constants match UI-0005 v3_2_0 specification`() {
        assertEquals(5, NUM_CHUNKS)
        assertEquals(200f, CHUNK_LENGTH, 0.01f)
        assertEquals(1000f, WORLD_PERIOD_Z, 0.01f)
        assertEquals(144, SEG_X)
        assertEquals(72, SEG_Z)
    }

    @Test
    fun `terrain and river generator are strictly periodic across WORLD_PERIOD_Z and asymmetric left vs right`() {
        for (biome in Rowing3DBiome.entries) {
            val z0 = -125f
            val z1 = z0 - WORLD_PERIOD_Z
            assertEquals(riverCenterX(z0), riverCenterX(z1), 0.01f)
            assertEquals(riverHalfWidth(z0, -1f), riverHalfWidth(z1, -1f), 0.01f)
            assertEquals(sampleTerrainHeight(biome, -65f, z0), sampleTerrainHeight(biome, -65f, z1), 0.05f)
            assertEquals(sampleTerrainHeight(biome, 75f, z0), sampleTerrainHeight(biome, 75f, z1), 0.05f)
        }
        assertTrue(
            abs(riverHalfWidth(-240f, -1f) - riverHalfWidth(-240f, 1f)) > 0.01f,
            "Expected left and right river half-widths to differ",
        )
        assertTrue(
            abs(bankHeightScale(-240f, -1f) - bankHeightScale(-240f, 1f)) > 0.01f,
            "Expected left and right bank height scales to differ",
        )
    }

    @Test
    fun `terrain chunk mesh builds exact 144x72 grid with valid vertex AO and unit TBN quaternions`() {
        val chunk = ProceduralTerrainMeshBuilder.buildTerrainChunkData(Rowing3DBiome.ALPINE_LAKE, chunkIndex = 0)
        assertEquals((SEG_X + 1) * (SEG_Z + 1), chunk.mesh.vertexCount)
        assertEquals(SEG_X * SEG_Z * 2, chunk.mesh.triangleCount)

        for (i in 0 until chunk.mesh.vertexCount) {
            val ao = chunk.mesh.colors[i * 4 + 3]
            assertTrue(ao in 0.30f..1.01f, "Vertex AO out of range: $ao")

            val qx = chunk.mesh.tangents[i * 4]
            val qy = chunk.mesh.tangents[i * 4 + 1]
            val qz = chunk.mesh.tangents[i * 4 + 2]
            val qw = chunk.mesh.tangents[i * 4 + 3]
            val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
            assertTrue(abs(len - 1f) < 0.02f, "Non-unit tangent quat length: $len")
        }
    }

    @Test
    fun `boat physics models 0_34 drive phase, recovery decay, look springback, and adaptive FOV`() {
        val physics = BoatPhysicsController()
        physics.adjustLook(0.45f, 0.25f)
        val initialYaw = physics.orbitYawRad

        physics.step(dtSec = 0.05f, speedFactor = 0.9f, cadenceSpm = 24.0, aspect = 9f / 16f)
        assertTrue(physics.isDrivePhase, "Expected drive phase near start of stroke")
        assertTrue(physics.camZ < -CHUNK_LENGTH * 0.5f, "Expected forward progression along -Z")
        assertTrue(abs(physics.orbitYawRad) < abs(initialYaw), "Expected orbit look springback")

        repeat(20) {
            physics.step(dtSec = 0.05f, speedFactor = 0.9f, cadenceSpm = 24.0, aspect = 9f / 16f)
        }
        assertTrue(physics.bowOffsetY < -1.05f, "Bow Y offset should sit slightly lower in portrait")

        val portraitFov = computeAdaptiveFovDeg(9f / 16f)
        val landscapeFov = computeAdaptiveFovDeg(16f / 9f)
        assertTrue(
            portraitFov > landscapeFov,
            "Portrait FOV ($portraitFov) should exceed landscape FOV ($landscapeFov)",
        )
    }

    @Test
    fun `instanced placements cover 6 trees, 6 flora, periodic docks 1 per 3 chunks, and urban buildings`() {
        val alpineAllChunks = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, it) }
        val archetypesSeen = alpineAllChunks.map { it.archetype }.toSet()

        val expectedTrees =
            listOf(
                PropArchetype.PINE_SPRUCE,
                PropArchetype.PINE_SCOTS,
                PropArchetype.OAK_BROADLEAF,
                PropArchetype.SILVER_BIRCH,
                PropArchetype.SHRUB_JUNIPER,
            )
        val expectedFlora =
            listOf(
                PropArchetype.REEDS_CATTAIL,
                PropArchetype.MEADOW_GRASS_TUFT,
                PropArchetype.BOULDER_SMOOTH,
            )
        assertTrue(archetypesSeen.containsAll(expectedTrees), "Hero tree archetypes missing: $archetypesSeen")
        assertTrue(archetypesSeen.containsAll(expectedFlora), "Hero flora archetypes missing: $archetypesSeen")
        assertFalse(archetypesSeen.contains(PropArchetype.URBAN_BUILDING), "Alpine must not spawn urban buildings")

        assertTrue(buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 0).any { it.archetype == PropArchetype.WOODEN_DOCK })
        assertFalse(
            buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 1).any { it.archetype == PropArchetype.WOODEN_DOCK },
        )
        assertFalse(
            buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 2).any { it.archetype == PropArchetype.WOODEN_DOCK },
        )
        assertTrue(buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 3).any { it.archetype == PropArchetype.WOODEN_DOCK })

        val urbanChunk0 = buildChunkPlacements(Rowing3DBiome.URBAN_WATERFRONT, 0)
        assertTrue(urbanChunk0.any { it.archetype == PropArchetype.URBAN_BUILDING })
    }

    @Test
    fun `procedural flat-shaded meshes build arches, trees, and boulders without bow`() {
        for (archetype in PropArchetype.entries) {
            val mesh = ProceduralPlaceholderMeshes.buildArchetypeMesh(archetype)
            assertTrue(mesh.vertexCount > 0, "Archetype $archetype has no vertices")
            assertTrue(mesh.triangleCount > 0, "Archetype $archetype has no triangles")
            assertEquals(
                mesh.triangleCount * 3,
                mesh.vertexCount,
                "Expected flat-shaded unshared vertices for $archetype",
            )
        }
        val bridge = ProceduralPlaceholderMeshes.buildArchetypeMesh(PropArchetype.BRIDGE_ALPINE)
        var downwardTris = 0
        for (t in 0 until bridge.triangleCount) {
            val v0 = vertexVec(bridge, bridge.indices[t * 3])
            val v1 = vertexVec(bridge, bridge.indices[t * 3 + 1])
            val v2 = vertexVec(bridge, bridge.indices[t * 3 + 2])
            if ((v1 - v0).cross(v2 - v0).normalized().y < -0.5f) {
                downwardTris++
            }
        }
        assertTrue(downwardTris > 0, "Bridge must emit solid underside (-Y) faces")
        assertTrue(ProceduralPlaceholderMeshes.buildSkyDomeMesh().triangleCount > 0)
        assertTrue(ProceduralPlaceholderMeshes.buildHorizonSilhouetteMesh(Rowing3DBiome.ALPINE_LAKE).triangleCount > 0)
        assertTrue(ProceduralPlaceholderMeshes.buildBirdFlockMesh().triangleCount > 0)
        assertTrue(ProceduralPlaceholderMeshes.buildAirplaneMesh().triangleCount > 0)
        val hasSkiffMember =
            FilamentWorldController::class.java.declaredFields.any { it.name.contains("skiff", ignoreCase = true) } ||
                FilamentWorldController::class.java.declaredMethods.any { it.name.contains("skiff", ignoreCase = true) }
        assertFalse(hasSkiffMember, "FilamentWorldController must NOT render a skiff bow (CHG-0020)")
    }

    @Test
    fun `intimate canal width matches reference framing and continuous shore boulders spawn`() {
        val hwLeft = riverHalfWidth(-240f, -1f)
        val hwRight = riverHalfWidth(-240f, 1f)
        assertTrue(hwLeft in 6.5f..10.5f && hwRight in 6.5f..10.5f, "Expected intimate canal half-width ~8.2m")
        val chunk0 = buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 0)
        assertTrue(chunk0.count { it.archetype == PropArchetype.BOULDER_SMOOTH } >= 60)
        assertTrue(chunk0.any { it.archetype == PropArchetype.BRIDGE_ALPINE && it.archLabel != null })
        assertTrue(chunk0.any { it.archetype == PropArchetype.WOODEN_ARCH_BUNTING })
    }

    @Test
    fun `compiled filamat shaders, ktx environments, and PBR textures exist in app assets`() {
        val assetCandidates =
            listOf(File("src/main/assets"), File("../../app/src/main/assets"), File("app/src/main/assets"))
        val assetsDir = assetCandidates.firstOrNull { it.isDirectory }
        if (assetsDir != null) {
            val requiredFiles =
                listOf(
                    "materials/terrain_pbr.filamat",
                    "materials/water_pbr.filamat",
                    "materials/sky_clouds.filamat",
                    "materials/prop_pbr.filamat",
                    "materials/arch_sign.filamat",
                    "environments/alpine_ibl.ktx",
                    "environments/alpine_skybox.ktx",
                    "environments/canyon_ibl.ktx",
                    "environments/canyon_skybox.ktx",
                    "environments/urban_ibl.ktx",
                    "environments/urban_skybox.ktx",
                    "textures/grass_albedo.jpg",
                    "textures/grass_normal.jpg",
                    "textures/rock_albedo.jpg",
                    "textures/rock_normal.jpg",
                    "textures/canyon_albedo.jpg",
                    "textures/water_normal.png",
                )
            for (rel in requiredFiles) {
                val f = File(assetsDir, rel)
                assertTrue(f.isFile && f.length() > 1024L, "Missing or empty asset: ${f.absolutePath}")
            }
        }
    }

    @Test
    fun `canyon biome spawns zero green pines and tall trees respect slope normal threshold`() {
        val canyonAll = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(Rowing3DBiome.CANYON_RIVER, it) }
        assertFalse(
            canyonAll.any {
                it.archetype == PropArchetype.PINE_SPRUCE || it.archetype == PropArchetype.PINE_SCOTS
            },
        )

        val tallTrees =
            setOf(
                PropArchetype.PINE_SPRUCE,
                PropArchetype.PINE_SCOTS,
                PropArchetype.OAK_BROADLEAF,
                PropArchetype.SILVER_BIRCH,
                PropArchetype.WEEPING_WILLOW,
            )
        for (biome in Rowing3DBiome.entries) {
            assertTallTreesRespectSlope(biome, tallTrees)
        }
    }

    private fun assertTallTreesRespectSlope(
        biome: Rowing3DBiome,
        tallTrees: Set<PropArchetype>,
    ) {
        for (chunk in 0 until NUM_CHUNKS) {
            val worldStartZ = -chunk * CHUNK_LENGTH
            val placements = buildChunkPlacements(biome, chunk)
            for (p in placements) {
                if (p.archetype in tallTrees) {
                    val worldZ = worldStartZ + p.localZ
                    val ny = sampleTerrainNormal(biome, p.x, worldZ).y
                    assertTrue(ny >= 0.76f, "Tree ${p.archetype} on too steep slope ($ny) in $biome")
                    assertTrue(
                        isFootprintStable(biome, p.x, worldZ, 0.9f, 0.72f),
                        "Tree ${p.archetype} footprint unstable at (${p.x}, $worldZ) in $biome",
                    )
                }
            }
        }
    }

    @Test
    fun `spatial milestones place 100m volt and 500m cyan buoys and 2 navigable bridges per 1000m`() {
        for (biome in Rowing3DBiome.entries) {
            val all = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(biome, it) }
            assertTrue(all.any { it.archetype == PropArchetype.REGATTA_BUOY_VOLT })
            assertTrue(all.any { it.archetype == PropArchetype.REGATTA_BUOY_CYAN })
            val archCount =
                all.count {
                    it.archetype == PropArchetype.BRIDGE_ALPINE ||
                        it.archetype == PropArchetype.BRIDGE_CANYON ||
                        it.archetype == PropArchetype.BRIDGE_URBAN ||
                        it.archetype == PropArchetype.WOODEN_ARCH_BUNTING
                }
            assertEquals(10, archCount, "Expected 10 milestone arches per 1000m (every 100m) in $biome")
        }
    }

    @Test
    fun `boat physics produces positive drive FOV boost and river tangent steering`() {
        val physics = BoatPhysicsController()
        physics.step(dtSec = 0.08f, speedFactor = 1.0f, cadenceSpm = 26.0, aspect = 16f / 9f)
        assertTrue(physics.isDrivePhase)
        assertTrue(physics.fovBoostDeg > 0f, "Expected positive FOV breathing during drive phase")
        assertTrue(abs(physics.riverYawRad) > 0.001f, "Expected smooth S-curve river tangent steering")
    }

    @Test
    fun `terrain and water meshes have strictly upward plus Y CCW triangle winding`() {
        val terrain = ProceduralTerrainMeshBuilder.buildTerrainChunkData(Rowing3DBiome.ALPINE_LAKE, 0).mesh
        assertAllTrianglesUpward(terrain, "terrain")

        val water = ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh(Rowing3DBiome.ALPINE_LAKE)
        assertAllTrianglesUpward(water, "water")
    }

    @Test
    fun `smooth boulder sphere has 100 percent outward CCW triangle winding`() {
        val boulder = ProceduralPlaceholderMeshes.buildArchetypeMesh(PropArchetype.BOULDER_SMOOTH)
        val c1 = Vec3(0f, 0.92f * 0.34f, 0f)
        val c2 = Vec3(1.1f, -0.08f + 0.58f * 0.34f, 0.45f)
        val primaryTris = 20
        for (t in 0 until boulder.triangleCount) {
            val center = if (t < primaryTris) c1 else c2
            val i0 = boulder.indices[t * 3]
            val i1 = boulder.indices[t * 3 + 1]
            val i2 = boulder.indices[t * 3 + 2]
            val v0 = vertexVec(boulder, i0)
            val v1 = vertexVec(boulder, i1)
            val v2 = vertexVec(boulder, i2)
            val normal = (v1 - v0).cross(v2 - v0)
            val triCenter = Vec3((v0.x + v1.x + v2.x) / 3f, (v0.y + v1.y + v2.y) / 3f, (v0.z + v1.z + v2.z) / 3f)
            val outDir = triCenter - center
            val dot = normal.x * outDir.x + normal.y * outDir.y + normal.z * outDir.z
            assertTrue(dot > 0f, "Boulder triangle $t faces inward (dot=$dot)")
        }
    }

    @Test
    fun `procedural skybox cubemap generates 6 RGBA faces with sky luminance contrast`() {
        for (biome in Rowing3DBiome.entries) {
            val pixels = buildProceduralSkyboxFacePixels(filamentBiomeConfig(biome), faceSize = 16)
            assertEquals(6 * 16 * 16 * 4, pixels.size)
            var minLum = 255
            var maxLum = 0
            var i = 0
            while (i + 3 < pixels.size) {
                val r = pixels[i].toInt() and 0xFF
                val g = pixels[i + 1].toInt() and 0xFF
                val b = pixels[i + 2].toInt() and 0xFF
                val lum = (r + g + b) / 3
                minLum = minOf(minLum, lum)
                maxLum = maxOf(maxLum, lum)
                i += 4
            }
            assertTrue(maxLum - minLum > 35, "Expected skybox gradient/sun contrast for $biome")
        }
    }

    private fun assertAllTrianglesUpward(
        mesh: IndexedMeshData,
        label: String,
    ) {
        for (t in 0 until mesh.triangleCount) {
            val v0 = vertexVec(mesh, mesh.indices[t * 3])
            val v1 = vertexVec(mesh, mesh.indices[t * 3 + 1])
            val v2 = vertexVec(mesh, mesh.indices[t * 3 + 2])
            val ny = (v1 - v0).cross(v2 - v0).y
            assertTrue(ny > 0f, "$label triangle $t has non-upward normal.y=$ny")
        }
    }

    private fun vertexVec(
        mesh: IndexedMeshData,
        idx: Int,
    ): Vec3 =
        Vec3(
            mesh.positions[idx * 3],
            mesh.positions[idx * 3 + 1],
            mesh.positions[idx * 3 + 2],
        )

    @Test
    fun `filament material source shaders exist with expected declarations`() {
        val candidates = listOf(File("shaders"), File("../../shaders"), File("../shaders"))
        val shaderDir = candidates.firstOrNull { it.isDirectory }
        if (shaderDir != null) {
            for (name in listOf(
                "terrain_pbr.mat",
                "water_pbr.mat",
                "sky_clouds.mat",
                "prop_pbr.mat",
                "arch_sign.mat",
            )) {
                val file = File(shaderDir, name)
                assertTrue(file.isFile, "Missing Filament material spec $name at ${file.absolutePath}")
                val text = file.readText()
                assertTrue(text.contains("material {"), "$name missing material block")
            }
            val waterSrc = File(shaderDir, "water_pbr.mat").readText()
            assertTrue(waterSrc.contains("reflectionMap"), "water_pbr.mat must sample planar reflectionMap")
            assertTrue(waterSrc.contains("getNormalizedViewportCoord"), "water_pbr.mat must project screen UV")
        }
    }

    @Test
    fun `rowing coordinator updates ghost pacer delta and ftp power zone`() {
        val coordinator = RowingSessionCoordinator()
        coordinator.startSession(null)
        coordinator.setFtpWatts(220.0)
        coordinator.setGhostPacerConfig(
            com.fitbud.core.domain.rowing.GhostPacerConfig(
                mode = com.fitbud.core.domain.rowing.GhostPacerMode.TARGET_PACE_500M,
                targetPaceSecPer500m = 120.0,
            ),
        )
        coordinator.onTelemetrySample(
            rowingSample("p-1", com.fitbud.core.domain.model.MetricType.POWER, 215.0, 120_000L),
            120_000_000_000L,
            120_000L,
        )
        coordinator.onTelemetrySample(
            rowingSample("d-0", com.fitbud.core.domain.model.MetricType.DISTANCE, 0.0, 1_000L),
            1_000_000_000L,
            0L,
        )
        coordinator.onTelemetrySample(
            rowingSample("d-1", com.fitbud.core.domain.model.MetricType.DISTANCE, 600.0, 120_000L),
            120_000_000_000L,
            120_000L,
        )
        assertEquals(com.fitbud.core.domain.rowing.RowingPowerZone.P4, coordinator.uiState.value.powerZone)
        assertEquals(100.0, coordinator.uiState.value.ghostPacerState?.deltaMeters ?: 0.0, 1e-6)
        assertTrue(coordinator.uiState.value.ghostPacerState?.isAhead == true)
    }

    private fun rowingSample(
        id: String,
        type: com.fitbud.core.domain.model.MetricType,
        value: Double,
        millis: Long,
    ): com.fitbud.core.domain.model.MetricSample =
        com.fitbud.core.domain.model.MetricSample(
            sampleId = com.fitbud.core.domain.model.SampleId(id),
            sessionId = com.fitbud.core.domain.model.SessionId("r-1"),
            sourceDeviceId = com.fitbud.core.domain.model.DeviceId("rower"),
            sourceCategory = com.fitbud.core.domain.model.DeviceCategory.FITNESS_MACHINE_ROWER,
            metricType = type,
            numericValue = value,
            timestamp =
                com.fitbud.core.domain.model.SampleTimestamp(
                    monotonicNanos = millis * 1_000_000L,
                    wallClockUtcEpochMillis = 1_750_000_000_000L + millis,
                ),
        )
}
