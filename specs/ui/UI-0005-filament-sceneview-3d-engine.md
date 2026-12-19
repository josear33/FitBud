# [UI-0005] Motor Gráfico 3D Painterly Low-Poly sobre Google Filament + SceneView (v4.0.0)

- **ID:** `UI-0005`
- **Versión:** `4.0.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Módulos derivados:** `android/shaders/*.mat`, `android/app/src/main/assets/{materials,environments,models,textures}/`, `android/feature/rowing-workout/.../engine3d/` (`FilamentWorldController.kt`, `ProceduralTerrainMeshBuilder.kt`, `ProceduralPlaceholderMeshes.kt`, `BiomeEnvironmentManager.kt`, `BoatPhysicsController.kt`, `DynamicParticlesAndAerialController.kt`, `HorizonAndSkyController.kt`, `GlbPropCatalog.kt`, `InstancedPropPool.kt`, `Rowing3DMath.kt`), `Rowing3DViewport.kt`
- **Referencias:** [`CONST-0001`](../constitution.md), [`ADR-0005`](../architecture/adr/ADR-0005-filament-sceneview-3d-engine.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0003`](./UI-0003-3d-procedural-rowing-engine-gles20.md) *(sustituido)*, [`CHG-0014`](../changes/CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`CHG-0016`](../changes/CHG-0016-3d-winding-water-sky-props-and-no-keel.md), [`CHG-0017`](../changes/CHG-0017-photorealistic-filament-filamat-hdri-pbr-and-forests.md) *(histórico, sustituido)*, [`CHG-0018`](../changes/CHG-0018-3d-visual-overhaul-v2-directors-cut.md) *(histórico, sustituido)*, [`CHG-0019`](../changes/CHG-0019-stylized-painterly-lowpoly-3d-and-cc0-glb-assets.md), [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md)

---

## 1. Arquitectura Híbrida PBR Stylizada (*Painterly Low-Poly* · Google Filament + SceneView)

Todo el renderizado 3D del entorno de remo corre sobre **Google Filament + SceneView** (`io.github.sceneview:sceneview:2.3.0`, Filament `1.56.0`), cumpliendo la firma pública `Rowing3DViewport(biome, speedFactor, cadenceSpm, modifier)` y los siguientes invariantes de dirección de arte (*Painterly Low-Poly* moderno al estilo *Firewatch*, *Lonely Mountains: Downhill*, *Dredge*, *Wind Waker*):
1. **0 asignaciones de memoria (GC) en `onFrame`** (`FloatArray` / `FloatBuffer` / pools preasignados reutilizados).
2. **0 llamadas residuales a `GLES20`** en `android/feature/rowing-workout`.
3. **Prohibido usar *billboards* 2D** para nubes bajas o árboles; vegetación, fauna, mobiliario y edificios emplean modelos 3D `.glb` curados (Kenney CC0 1.0) instanciados mediante `ModelLoader.createInstancedModel(...)`, combinados con hitos procedurales sólidos de geometría cerrada (`addBox` de 6 caras).
4. **Vista limpia sin quilla, proa ni salpicaduras (`CHG-0019`):** Queda **eliminada de forma definitiva** cualquier malla `skiff_bow`, proa de canoa o partícula triangular blanca frente a la cámara, garantizando un plano despejado del río sobre el HUD inferior (`UI-0004`).

---

## 2. Terreno Facetado, Winding CCW, Horizonte Cerrado y Agua Estilizada

- **Constantes del mundo (`Rowing3DMath`):** `NUM_CHUNKS = 5`, `CHUNK_LENGTH = 200f`, `CHUNK_WIDTH = 440f`, `WORLD_PERIOD_Z = 1000f`.
- **Winding CCW obligatorio (`+Y`) y sólidos cerrados:**
  - `ProceduralTerrainMeshBuilder.buildGridIndices()` emite triángulos en sentido antihorario (`i00, i10, i01` y `i10, i11, i01`) con normal geométrica `+Y`.
  - `ProceduralPlaceholderMeshes.MeshDataBuilder.addCylinder()` utiliza orden exterior `(a1, a0)` con tapa superior (`rTop > 0.05f`), y `MeshDataBuilder.addBox()` emite las **6 caras cerradas** incluyendo `-Y` (`normal.y < -0.5`) para puentes sólidos desde abajo.
- **Malla y riberas asimétricas periódicas en S (`WORLD_PERIOD_Z`):**
  - `SEG_X = 144`, `SEG_Z = 72` con distribución no uniforme en X (`sign(nx) * abs(nx)^1.38`).
  - Centro sinusoidal compuesto: `sin((z / 1000f) * 2π) * 34f + sin((z / 1000f) * 4π + 1.1f) * 14f`, con orientación suave de cámara siguiendo la tangente del cauce (`riverYawRad`).
  - `terrain_pbr.mat` (`terrain_pbr.filamat`): relieve facetado mediante derivadas `dFdx/dFdy` en acantilados rocosos, estratos horizontales limpios en `CANYON_RIVER`, praderas y malecón mate definidos en `URBAN_WATERFRONT`, `wetBand` mate sin destellos blancos y sombras proyectadas activas (`castShadows = true`).
  - **Horizonte cerrado (`HorizonAndSkyController.kt`):** anillo lejana de cordillera/skyline en `r = 820 m` integrado cromáticamente con el horizonte y niebla de cada bioma.
- **Agua PBR estilizada (`water_pbr.mat` / `water_pbr.filamat`):** Plano único ampliado a **`228 m`** de ancho con tangentes explícitas (`T=(1,0,0), N=(0,1,0)`), micro-rizado direccional estilizado (`roughness = 0.22`), mapa normal lineal `RGBA8` (*nunca* `SRGB8_A8`), predominio del cuerpo cromático por bioma (turquesa alpino / esmeralda cañón / azul noche urbano sin tintes lechosos HDRI), espuma nítida de doble banda en orillas, estela en V limpia reactiva a `wakeStrength` y reflejos verticales limpios en `URBAN_WATERFRONT`.

---

## 3. Cielo Pictórico, Iluminación, Atmósfera e Hitos Espaciales

1. **Cúpula celeste (`sky_clouds.mat` / `.filamat`) e IBL limpio (`BiomeEnvironmentManager`):**
   - Cúpula de `1200 m` centrada en cámara con `65–75 %` de cielo despejado saturado, disco solar nítido, cúmulos pictóricos recortados y Hora Azul urbana (`#08132A → #293F63`).
   - IBL y Skybox `.ktx` (`128 px`) sintetizados proceduralmente con `cmgen` a partir de panoramas estilizados puros en `assets/environments/{alpine,canyon,urban}_{ibl,skybox}.ktx`. **Prohibido** pasar texturas sin PMREM a `IndirectLight.reflections` o cargar normales en `SRGB8`.
2. **Niebla estratificada, sombras y post-proceso:**
   - `View.FogOptions` (`height = 24f`, `fogHeightFalloff` suave sin banda gris en orilla, `cutOffDistance = 950f`), sombras direccionales en cascada (`castShadows = true` en terreno y props, `mapSize = 1024`, `shadowCascades = 2`, `shadowFar = 180f`, `normalBias = 0.8f`), `ACES ColorGrading` y `BloomOptions(0.09f)`.
3. **Hitos espaciales y prop shader (`prop_pbr.mat` / `.filamat`):**
   - `prop_pbr.mat` incluye *Contact AO* y canal emisivo HDR.
   - Boyas de regata emisivas cada `100 m` (`Volt` cada `100 m`, `Cian` cada `500 m`) con balanceo suave.
   - Puentes navegables «Hero» cada `500 m` (`2` por ciclo `1000 m`): viaducto alpino con bóveda de piedra (`BRIDGE_ALPINE`), celosía Warren roja (`BRIDGE_CANYON`) y puente atirantado moderno (`BRIDGE_URBAN`), cerrados a 6 caras.
   - Muelles de madera cada `3` chunks (`~600 m`) con farolillo `#FFD27A` y pilotes bajo el tablero (`y <= 0.42f`).
4. **Fauna, atmósfera y cámara (`BoatPhysicsController.kt` & `DynamicParticlesAndAerialController.kt`):**
   - Bandada de `7` aves en arco diagonal amplio con aleteo preasignado (sin quedar congelada bajo el HUD), avión lejano con estela de `56` vértices y `80` motas atmosféricas sutiles a media altura (`y = 1.4..5.5 m`).
   - Cámara responsiva: Horizontal (`aspect >= 1.0`) → `54.0..58.0°` (`56°`); Vertical (`aspect < 1.0`) → `(58.0 + (1.0 - aspect) * 20.0).coerceIn(54.0, 68.0)`; impulso de palada, micro-respiración de FOV (`+0.7°` en ataque) y *drag-to-look* suave.
   - Dynamic Resolution: `enabled = true`, `minScale = 0.70f`, `maxScale = 1.0f`, `quality = View.QualityLevel.MEDIUM`.

---

## 4. Catálogo `.glb` CC0 y Colocación Multipunto (`GlbPropCatalog.kt` & `InstancedPropPool.kt`)

- Normalización automática de escala y pivote por `boundingBox` (`GlbModelSpec`), **validación multipunto de pendiente** (`centro + 4 muestras de radio`) para asegurar cero árboles/cabañas/rocas flotando en acantilados, racimos orgánicos (*groves*) y **cero pinos verdes en `CANYON_RIVER`**.
- Assets empaquetados en `android/app/src/main/assets/models/` con atribución en `ATTRIBUTION_CC0.txt` (Kenney *Nature Kit*, *Watercraft Pack*, *City Kit Commercial/Suburban/Roads*, licencia `CC0 1.0 Universal`):

| Arquetipo (`PropArchetype`) | Archivo `.glb` (`assets/models/`) | `targetSizeMeters` | Biomas y reglas |
| :--- | :--- | :--- | :--- |
| `PINE_SPRUCE` / `PINE_SCOTS` | `tree_pineTallA_detailed.glb`, `tree_pineTallB_detailed.glb` | `12.0 m` / `10.5 m` | `ALPINE_LAKE` (laderas válidas multipunto) |
| `OAK_BROADLEAF` / `SILVER_BIRCH` | `tree_oak.glb`, `tree_detailed.glb` | `9.0 m` / `9.5 m` | `ALPINE_LAKE` (ribera habitable y laderas medias) |
| `WEEPING_WILLOW` | `tree_detailed_fall.glb` | `8.5 m` | `ALPINE_LAKE` (orillas bajas `y < 3.0 m`) |
| `CANYON_SCRUB` / `CANYON_CACTUS` | `tree_plateau_fall.glb`, `cactus_tall.glb`, `cactus_short.glb` | `3.8 m` / `3.4 m` / `1.65 m` | `CANYON_RIVER` (vegetación árida exclusiva) |
| `SHRUB_JUNIPER` / `RIVER_FERN` / `MEADOW_GRASS_TUFT` / `REEDS_CATTAIL` | `plant_bushDetailed.glb`, `plant_bushLarge.glb`, `grass_large.glb` | `1.35 m..2.5 m` | Flora de ribera y praderas |
| `WATER_LILIES` / `MOSSY_DRIFTWOOD` | `lily_large.glb`, `log_large.glb` | `1.85 m` / `3.2 m` | Remansos y troncos en orilla |
| `BOULDER_SMOOTH` / `BOULDER_CRAG` | `rock_largeA.glb`, `rock_tallA.glb` | `2.5 m` / `4.2 m` | Cantos y escarpes rocosos |
| `ALPINE_CABIN` / `CAMP_TENT` | `building-type-h.glb`, `tent_detailedClosed.glb` | `6.8 m` / `2.5 m` | `ALPINE_LAKE` (en zonas llanas validadas) |
| `SAILBOAT` / `ROWBOAT_MOORED` | `boat-sail-a.glb`, `boat-row-small.glb` | `6.8 m` / `3.2 m` | Remansos / muelles |
| `URBAN_BUILDING*` / `URBAN_TOWER*` / `PROMENADE_LAMP` | `building-{b,e}.glb`, `building-skyscraper-{b,c}.glb`, `light-curved.glb` | `5.8 m..38.0 m` | `URBAN_WATERFRONT` (2 filas + farolas cada `35 m`) |

---

## 5. Compilación de Assets (`cmgen` / `matc`) y Empaquetado Android

- **Empaquetado (`android/app/build.gradle.kts`):** `noCompress += listOf("filamat", "ktx", "glb")`.
- **Materiales compilados (`assets/materials/`):** `terrain_pbr.filamat`, `water_pbr.filamat`, `sky_clouds.filamat`, `prop_pbr.filamat` (`Filament v1.56.0`, `--platform=mobile --api=opengl --api=vulkan`).

---

## 6. Degradación, Fallbacks y Criterios de Aceptación (`Rowing3DEngineTest.kt`)

- **Fallback 2D automático (`RowingSceneryCanvas.kt`):** En *Compose Previews* (`LocalInspectionMode`) o dispositivos sin soporte Filament/EGL, `Rowing3DViewport` conmuta limpiamente al renderizado 2D sin crash.
- **Fallback sin assets externos:** Si falta algún binario `.glb`/`.filamat`/`.ktx`, el motor utiliza sus equivalentes procedurales y traza diagnósticos `"Fitbud3D"`.
- `CA-3D-01`: **Dado** `ProceduralTerrainMeshBuilder.buildGridIndices()`, `buildWaterSurfaceMesh()` y `MeshDataBuilder.addBox()`, **cuando** se evalúa `Rowing3DEngineTest`, **entonces** el `100 %` mantiene winding CCW (`+Y`), el agua mide `228 m` continuos y los puentes poseen cara inferior cerrada (`normal.y < -0.5`).
- `CA-3D-02`: **Dado** un recorrido continuo a través de múltiples `WORLD_PERIOD_Z` (`1000 m`), **cuando** el bote cruza `z = 1000f`, **entonces** terreno en S, boyas (`100 m`/`500 m`) y puentes (`2` por ciclo) empalman sin saltos.
- `CA-3D-03`: **Dado** `FilamentWorldController` inicializado en cualquier bioma, **cuando** se inspeccionan sus entidades y `GlbPropCatalog`, **entonces** no existe ninguna referencia ni malla `skiff_bow`, todos los `.glb` declaran tamaño `> 2 KB` y cabecera `glTF` válida, y no hay pinos en `CANYON_RIVER`.
- `CA-3D-04`: **Dado** un cambio de relación de aspecto de *portrait* (`< 1.0`) a *landscape* (`>= 1.0`), **cuando** se actualiza la cámara, **entonces** el FOV vertical se interpola dentro de `54.0°..68.0°` sin bloquear el gesto *drag-to-look*.

---

## 7. Extensión Ola 2 (`CHG-0021`): Liebre Virtual / Bote Fantasma 3D (`Ghost Pacer`)

- **Renderizado en carril paralelo:** Cuando `GhostPacerConfig.mode != OFF`, `FilamentWorldController` activa un marcador/bote estilizado translúcido (*Painterly Low-Poly*) en el carril paralelo del río (`offsetX = +4.5 m` respecto al cauce de la cámara).
- **Posicionamiento sin GC en `onFrame`:** Su coordenada longitudinal `zGhost` se calcula frame a frame a partir de `zCamera + GhostPacerState.deltaMeters` siguiendo `Rowing3DMath.riverCenterX(z)` y su tangente `riverYawRad`, permitiendo ver visualmente al bote fantasma adelantarse (tinte `#FF5A36`) o quedar atrás (tinte `#D4FF00`) sin reservar buffers por frame.
