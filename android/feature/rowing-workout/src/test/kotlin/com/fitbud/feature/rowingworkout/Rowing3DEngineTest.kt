package com.fitbud.feature.rowingworkout

import com.fitbud.core.domain.courses.SceneryTheme
import com.fitbud.feature.rowingworkout.engine3d.ArchSignTextureFactory
import com.fitbud.feature.rowingworkout.engine3d.BoatPhysicsController
import com.fitbud.feature.rowingworkout.engine3d.CHUNK_LENGTH
import com.fitbud.feature.rowingworkout.engine3d.FilamentWorldController
import com.fitbud.feature.rowingworkout.engine3d.IndexedMeshData
import com.fitbud.feature.rowingworkout.engine3d.NUM_CHUNKS
import com.fitbud.feature.rowingworkout.engine3d.ProceduralPlaceholderMeshes
import com.fitbud.feature.rowingworkout.engine3d.ProceduralTerrainMeshBuilder
import com.fitbud.feature.rowingworkout.engine3d.PropArchetype
import com.fitbud.feature.rowingworkout.engine3d.RowingSceneRecipe
import com.fitbud.feature.rowingworkout.engine3d.SEG_X
import com.fitbud.feature.rowingworkout.engine3d.SEG_Z
import com.fitbud.feature.rowingworkout.engine3d.Vec3
import com.fitbud.feature.rowingworkout.engine3d.WORLD_PERIOD_Z
import com.fitbud.feature.rowingworkout.engine3d.bankHeightScale
import com.fitbud.feature.rowingworkout.engine3d.buildChunkPlacements
import com.fitbud.feature.rowingworkout.engine3d.buildProceduralSkyboxFacePixels
import com.fitbud.feature.rowingworkout.engine3d.computeAdaptiveFovDeg
import com.fitbud.feature.rowingworkout.engine3d.filamentBiomeConfig
import com.fitbud.feature.rowingworkout.engine3d.hexToLinearRgb
import com.fitbud.feature.rowingworkout.engine3d.isFootprintStable
import com.fitbud.feature.rowingworkout.engine3d.riverCenterX
import com.fitbud.feature.rowingworkout.engine3d.riverHalfWidth
import com.fitbud.feature.rowingworkout.engine3d.sampleTerrainHeight
import com.fitbud.feature.rowingworkout.engine3d.sampleTerrainNormal
import com.fitbud.feature.rowingworkout.engine3d.srgbToLinearChannel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class Rowing3DEngineTest {
    @Test
    fun `world constants and 4-biome SceneryTheme mapping match UI-0005 v5_0_0 specification`() {
        assertEquals(5, NUM_CHUNKS)
        assertEquals(200f, CHUNK_LENGTH, 0.01f)
        assertEquals(1000f, WORLD_PERIOD_Z, 0.01f)
        assertEquals(144, SEG_X)
        assertEquals(72, SEG_Z)

        assertEquals(4, Rowing3DBiome.entries.size)
        assertEquals(Rowing3DBiome.ALPINE_LAKE, SceneryTheme.ALPINE_LAKE.toDefault3DBiome())
        assertEquals(Rowing3DBiome.NORDIC_FJORD, SceneryTheme.NORDIC_FJORD.toDefault3DBiome())
        assertEquals(Rowing3DBiome.CANYON_RIVER, SceneryTheme.SUNSET_BAY.toDefault3DBiome())
        assertEquals(Rowing3DBiome.URBAN_WATERFRONT, SceneryTheme.CITY_RIVER.toDefault3DBiome())
        assertEquals(Rowing3DBiome.ALPINE_LAKE, (null as SceneryTheme?).toDefault3DBiome())
    }

    @Test
    fun `terrain and river generator are strictly periodic across WORLD_PERIOD_Z for all 4 biomes`() {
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
            assertTrue(ao in 0.40f..1.01f, "Vertex AO out of range: $ao")

            val qx = chunk.mesh.tangents[i * 4]
            val qy = chunk.mesh.tangents[i * 4 + 1]
            val qz = chunk.mesh.tangents[i * 4 + 2]
            val qw = chunk.mesh.tangents[i * 4 + 3]
            val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
            assertTrue(abs(len - 1f) < 0.02f, "Non-unit tangent quat length: $len")
        }
    }

    @Test
    fun `boat physics models water-skimming low camera, drive phase, look springback, and adaptive FOV`() {
        val physics = BoatPhysicsController()
        assertTrue(physics.camY in 1.2f..1.8f, "Expected calibrated water-skimming initial camera height")
        physics.adjustLook(0.45f, 0.25f)
        val initialYaw = physics.orbitYawRad

        physics.step(dtSec = 0.05f, speedFactor = 0.9f, cadenceSpm = 24.0, aspect = 9f / 16f)
        assertTrue(physics.isDrivePhase, "Expected drive phase near start of stroke")
        assertTrue(physics.camZ < -CHUNK_LENGTH * 0.5f, "Expected forward progression along -Z")
        assertTrue(abs(physics.orbitYawRad) < abs(initialYaw), "Expected orbit look springback")
        assertTrue(physics.camY in 1.2f..2.1f, "Camera should stay close to water level")
        assertTrue(physics.fovBoostDeg > 0f, "Expected positive FOV breathing during drive phase")
        assertTrue(abs(physics.riverYawRad) > 0.001f, "Expected smooth S-curve river tangent steering")

        val portraitFov = computeAdaptiveFovDeg(9f / 16f)
        val landscapeFov = computeAdaptiveFovDeg(16f / 9f)
        assertEquals(RowingSceneRecipe.currentAlpine().fovDeg.toDouble(), landscapeFov, 0.01)
        assertTrue(portraitFov > landscapeFov, "Portrait FOV ($portraitFov) should exceed landscape FOV")
    }

    @Test
    fun `three-layer forest, pebble shore, fjord rorbu, periodic docks, and urban houses place cleanly`() {
        val alpineChunk0 = buildChunkPlacements(Rowing3DBiome.ALPINE_LAKE, 0)
        val alpineConifers =
            alpineChunk0.count {
                it.archetype == PropArchetype.PINE_SPRUCE || it.archetype == PropArchetype.PINE_SCOTS
            }
        assertTrue(alpineConifers >= 120, "Expected dense 3-layer alpine conifers (>=120/chunk), got $alpineConifers")
        assertTrue(alpineChunk0.any { it.archetype == PropArchetype.RIVER_PEBBLE_CLUSTER })
        assertTrue(alpineChunk0.any { it.archetype == PropArchetype.BOULDER_SMOOTH })
        assertTrue(alpineChunk0.any { it.archetype == PropArchetype.SHRUB_JUNIPER })
        assertFalse(alpineChunk0.any { it.archetype == PropArchetype.URBAN_BUILDING })

        val fjordAll = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(Rowing3DBiome.NORDIC_FJORD, it) }
        assertTrue(fjordAll.any { it.archetype == PropArchetype.FJORD_SPRUCE })
        assertTrue(fjordAll.any { it.archetype == PropArchetype.FJORD_RORBU_CABIN })
        assertTrue(fjordAll.any { it.archetype == PropArchetype.BOULDER_FJORD_SLAB })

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
        assertTrue(urbanChunk0.any { it.archetype == PropArchetype.PROMENADE_RAILING })
    }

    @Test
    fun `procedural flat-shaded meshes close underside faces, suspend KM sign below beam, and omit distractions`() {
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
        assertTrue(downwardTris > 0, "Portal must emit solid underside (-Y) faces")

        val signMesh = ArchSignTextureFactory.buildSignboardMesh()
        var maxSignY = Float.NEGATIVE_INFINITY
        var i = 1
        while (i < signMesh.positions.size) {
            maxSignY = maxOf(maxSignY, signMesh.positions[i])
            i += 3
        }
        assertTrue(
            maxSignY < 4.55f,
            "Signboard (maxY=$maxSignY) must hang strictly below the 4.60m crossbeam underside",
        )

        assertTrue(ProceduralPlaceholderMeshes.buildSkyDomeMesh().triangleCount > 0)
        val cloudCluster = ProceduralPlaceholderMeshes.buildLowPolyCloudClusterMesh(7)
        assertTrue(cloudCluster.triangleCount > 0 && cloudCluster.vertexCount == cloudCluster.triangleCount * 3)
        val cattailMesh = ProceduralPlaceholderMeshes.buildArchetypeMesh(PropArchetype.REEDS_CATTAIL)
        assertTrue(
            cattailMesh.triangleCount in 1..79,
            "REEDS_CATTAIL must stay under 80 tris with cattail spikes, got ${cattailMesh.triangleCount}",
        )
        assertTrue(ProceduralPlaceholderMeshes.buildGhostPacerMesh().triangleCount > 0)
        for (biome in Rowing3DBiome.entries) {
            assertTrue(ProceduralPlaceholderMeshes.buildHorizonSilhouetteMesh(biome).triangleCount > 0)
            assertTrue(ProceduralPlaceholderMeshes.buildMidValleyAndDistantTreelineMesh(biome).triangleCount > 0)
        }
        assertTrue(ProceduralPlaceholderMeshes.buildBirdFlockMesh().triangleCount > 0)

        val hasSkiffMember =
            FilamentWorldController::class.java.declaredFields.any { it.name.contains("skiff", ignoreCase = true) } ||
                FilamentWorldController::class.java.declaredMethods.any { it.name.contains("skiff", ignoreCase = true) }
        assertFalse(hasSkiffMember, "FilamentWorldController must NOT render a skiff bow")

        val names = PropArchetype.entries.map { it.name }
        assertFalse(names.any { it.contains("NEON") || it.contains("BUNTING") }, "Neon buoys/bunting must be removed")
        assertTrue(names.contains("CHANNEL_MARKER"), "Matte channel markers must be present")
        for (biome in Rowing3DBiome.entries) {
            val markers = buildChunkPlacements(biome, 0).count { it.archetype == PropArchetype.CHANNEL_MARKER }
            assertTrue(markers >= 6, "Expected matte channel markers along banks in $biome, got $markers")
        }
    }

    @Test
    fun `milestone portals place 2 hanging KM gates per 1000m across all 4 biomes`() {
        for (biome in Rowing3DBiome.entries) {
            val all = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(biome, it) }
            val portals =
                all.filter {
                    it.archetype == PropArchetype.BRIDGE_ALPINE ||
                        it.archetype == PropArchetype.BRIDGE_FJORD ||
                        it.archetype == PropArchetype.BRIDGE_CANYON ||
                        it.archetype == PropArchetype.BRIDGE_URBAN
                }
            assertEquals(2, portals.size, "Expected 2 KM portals per 1000m (every 500m) in $biome")
            assertTrue(portals.all { !it.archLabel.isNullOrBlank() }, "Every portal must carry a KM label")
        }
    }

    @Test
    fun `assets contain 5 compiled filamat, 8 ktx environments, water_normal, and zero orphan models or jpgs`() {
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
                    "environments/fjord_ibl.ktx",
                    "environments/fjord_skybox.ktx",
                    "environments/canyon_ibl.ktx",
                    "environments/canyon_skybox.ktx",
                    "environments/urban_ibl.ktx",
                    "environments/urban_skybox.ktx",
                    "textures/water_normal.png",
                )
            for (rel in requiredFiles) {
                val f = File(assetsDir, rel)
                assertTrue(f.isFile && f.length() > 1024L, "Missing or empty asset: ${f.absolutePath}")
            }
            assertFalse(File(assetsDir, "models").exists(), "Orphan assets/models directory must be removed")
            val orphanJpgs =
                listOf(
                    "textures/grass_albedo.jpg",
                    "textures/grass_normal.jpg",
                    "textures/rock_albedo.jpg",
                    "textures/rock_normal.jpg",
                    "textures/canyon_albedo.jpg",
                )
            for (rel in orphanJpgs) {
                assertFalse(File(assetsDir, rel).exists(), "Orphan terrain texture must be removed: $rel")
            }
        }
    }

    @Test
    fun `canyon biome spawns zero green pines and tall trees respect slope normal threshold`() {
        val canyonAll = (0 until NUM_CHUNKS).flatMap { buildChunkPlacements(Rowing3DBiome.CANYON_RIVER, it) }
        assertFalse(
            canyonAll.any {
                it.archetype == PropArchetype.PINE_SPRUCE ||
                    it.archetype == PropArchetype.PINE_SCOTS ||
                    it.archetype == PropArchetype.FJORD_SPRUCE
            },
        )

        val tallTrees =
            setOf(
                PropArchetype.PINE_SPRUCE,
                PropArchetype.PINE_SCOTS,
                PropArchetype.FJORD_SPRUCE,
                PropArchetype.OAK_BROADLEAF,
                PropArchetype.SILVER_BIRCH,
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
                    assertTrue(ny >= 0.74f, "Tree ${p.archetype} on too steep slope ($ny) in $biome")
                    assertTrue(
                        isFootprintStable(biome, p.x, worldZ, 0.9f, 0.72f),
                        "Tree ${p.archetype} footprint unstable at (${p.x}, $worldZ) in $biome",
                    )
                }
            }
        }
    }

    @Test
    fun `terrain and water meshes have strictly upward plus Y CCW triangle winding across all 4 biomes`() {
        for (biome in Rowing3DBiome.entries) {
            val terrain = ProceduralTerrainMeshBuilder.buildTerrainChunkData(biome, 0).mesh
            assertAllTrianglesUpward(terrain, "terrain-$biome")
            val water = ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh(biome)
            assertAllTrianglesUpward(water, "water-$biome")
        }
    }

    @Test
    fun `planar-cut boulder polyhedra have 100 percent outward CCW triangle winding`() {
        val boulder = ProceduralPlaceholderMeshes.buildArchetypeMesh(PropArchetype.BOULDER_SMOOTH)
        val c1 = Vec3(0f, 0.45f, 0f)
        val c2 = Vec3(1.15f, 0.26f, 0.42f)
        val primaryTris = 42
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
    fun `procedural skybox cubemap generates 6 RGBA faces with sky luminance contrast for all 4 biomes`() {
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
            assertTrue(waterSrc.contains("waterNormal"), "water_pbr.mat must sample waterNormal")
            assertTrue(waterSrc.contains("sunDir"), "water_pbr.mat must declare sunDir for golden solar path")
            assertTrue(waterSrc.contains("getNormalizedViewportCoord"), "water_pbr.mat must project screen UV")
            assertTrue(waterSrc.contains("rel.y > 1.8"), "water_pbr.mat wake must stay strictly behind camera")
            val propSrc = File(shaderDir, "prop_pbr.mat").readText()
            assertTrue(propSrc.contains("sunDir"), "prop_pbr.mat must declare sunDir for rim light")
            assertTrue(propSrc.contains("sunGlowColor"), "prop_pbr.mat must declare sunGlowColor for rim light")
            val terrainSrc = File(shaderDir, "terrain_pbr.mat").readText()
            assertFalse(terrainSrc.contains("grassAlbedo"), "terrain_pbr.mat must not declare orphan samplers")
        }
    }

    @Test
    fun `arch signboard maps top vertices to v1 and bottom vertices to v0 for upright filament text`() {
        val signMesh = ArchSignTextureFactory.buildSignboardMesh()
        val frontBackOffset = 36 // 6 box faces * 2 triangles * 3 vertices
        var checked = 0
        for (idx in frontBackOffset until signMesh.vertexCount) {
            val y = signMesh.positions[idx * 3 + 1]
            val v = signMesh.uvs[idx * 2 + 1]
            if (y > ArchSignTextureFactory.SIGN_CENTER_Y) {
                assertEquals(1f, v, 1e-4f, "Top signboard vertex must sample v=1f (upright text)")
            } else {
                assertEquals(0f, v, 1e-4f, "Bottom signboard vertex must sample v=0f (upright text)")
            }
            checked++
        }
        assertEquals(12, checked, "Expected 12 vertices across front and back signboard quads")
    }

    @Test
    fun `all 4 biomes configure golden-hour or left-front sunlight, controlled IBL, and calibrated fog`() {
        for (biome in Rowing3DBiome.entries) {
            val cfg = filamentBiomeConfig(biome)
            assertTrue(cfg.sunDirection.x > 0f, "Sun must shine from left (+X) in $biome")
            if (biome == Rowing3DBiome.ALPINE_LAKE) {
                assertTrue(cfg.sunDirection.z > 0f, "Alpine golden-hour sun rays must travel toward +Z (toSun in -Z)")
                assertTrue(cfg.fogDistance in 40f..160f, "Alpine golden-hour fog start out of range")
                assertTrue(cfg.fogDensity <= 0.004f, "Alpine fog density must stay translucent")
            } else {
                assertTrue(cfg.sunDirection.z < 0f, "Sun must shine from front-above (-Z) in $biome")
                assertTrue(cfg.fogDistance >= 115f, "Fog start must stay pushed back in $biome")
                assertTrue(cfg.fogDensity <= 0.0009f, "Fog density must stay light in $biome")
            }
            assertTrue(cfg.sunIntensity >= 140_000f, "Expected crisp sunlight intensity in $biome")
            assertTrue(cfg.iblIntensity <= 16_000f, "IBL fill must stay calibrated for crisp shadows in $biome")
        }
    }

    @Test
    fun `srgb to linear conversion, alpine recipe json loading, and deterministic snapshot freeze work cleanly`() {
        assertEquals(0f, srgbToLinearChannel(0f), 1e-5f)
        assertEquals(1f, srgbToLinearChannel(1f), 1e-5f)
        assertTrue(srgbToLinearChannel(0.5f) in 0.21f..0.22f, "0.5 sRGB should decode to ~0.214 linear")

        val teal = hexToLinearRgb("#29585C")
        assertTrue(teal.r < 0.04f && teal.g in 0.09f..0.11f && teal.b in 0.10f..0.12f)

        val assetCandidates =
            listOf(File("src/main/assets"), File("../../app/src/main/assets"), File("app/src/main/assets"))
        val assetsDir = assetCandidates.firstOrNull { it.isDirectory }
        if (assetsDir != null) {
            val recipeFile = File(assetsDir, "scenes/alpine_rowing_recipe.json")
            assertTrue(recipeFile.isFile, "Missing alpine_rowing_recipe.json")
            val parsed = RowingSceneRecipe.fromJson(recipeFile.readText(Charsets.UTF_8))
            assertTrue(parsed.fovDeg in 38f..62f)
            assertTrue(parsed.sunDirX > 0f && parsed.sunDirZ > 0f)
            assertTrue(parsed.iblIntensity in 4_000f..16_000f)
            assertTrue(parsed.bloomStrength in 0.02f..0.25f)
            assertTrue(parsed.cloudClusterCount in 0..12)
        }

        val physics = BoatPhysicsController()
        val recipe = RowingSceneRecipe.defaultAlpine()
        physics.applyDeterministicSnapshot(distanceMeters = 0f, strokePhase = 0.25f, aspect = 2f, recipe = recipe)
        val frozenZ = physics.camZ
        physics.step(dtSec = 0.05f, speedFactor = 1.0f, cadenceSpm = 30.0, aspect = 2f)
        assertEquals(frozenZ, physics.camZ, 1e-5f, "Frozen snapshot must not advance on step()")
        assertEquals(0f, physics.elapsedSec, 1e-5f)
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
