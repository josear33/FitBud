# [UI-0005] Motor Gráfico 3D Diorama Low-Poly en 4 Biomas sobre Google Filament + SceneView (v5.2.0)

- **ID:** `UI-0005`
- **Versión:** `5.2.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-29`
- **Módulos derivados:** `android/shaders/*.mat`, `android/app/src/main/assets/{materials,environments,textures,scenes}/`, `android/app/src/debug/kotlin/com/fitbud/app/Rowing3DSnapshotActivity.kt`, `android/feature/rowing-workout/.../engine3d/` (`FilamentWorldController.kt`, `ProceduralTerrainMeshBuilder.kt`, `ProceduralPlaceholderMeshes.kt`, `FlatLowPolyMeshBuilder.kt`, `ArchSignTextureFactory.kt`, `PlanarReflectionController.kt`, `BiomeEnvironmentManager.kt`, `DynamicSkyMoodController.kt`, `BoatPhysicsController.kt`, `DynamicParticlesAndAerialController.kt`, `HorizonAndSkyController.kt`, `InstancedPropPool.kt`, `Rowing3DMath.kt`, `RowingSceneRecipe.kt`), `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `RowingSceneryCanvas.kt`
- **Referencias:** [`CONST-0001`](../constitution.md), [`ADR-0005`](../architecture/adr/ADR-0005-filament-sceneview-3d-engine.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md), [`UI-0003`](./UI-0003-3d-procedural-rowing-engine-gles20.md) *(sustituido)*, [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md), [`CHG-0024`](../changes/CHG-0024-mirror-lowpoly-video-recreation.md), [`CHG-0027`](../changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md), [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`CHG-0036`](../changes/CHG-0036-visual-tdd-and-4biome-linear-fidelity.md)

---

## 1. Arquitectura Diorama Low-Poly de Autor (`Google Filament 1.56 + SceneView 2.3`)

Todo el renderizado 3D del simulador de remo corre sobre **Google Filament + SceneView**, manteniendo retrocompatible la firma pública `Rowing3DViewport(biome, speedFactor, cadenceSpm, modifier, skyPhase, ghostDeltaMeters, deterministicSnapshot = null)` y cumpliendo los siguientes invariantes visuales y de rendimiento (`CHG-0033`, `CHG-0036`):

1. **0 asignaciones de memoria (GC) en `onFrame`** (matrices `FloatArray(16)` y buffers nativos preasignados).
2. **0 llamadas residuales a `GLES20`** en `android/feature/rowing-workout`.
3. **Geometría 100 % *Flat-Shaded* esculpida proceduralmente y pre-combinada (*Static Chunk Batching*):** Cada triángulo emite vértices no compartidos con normal geométrica exacta de cara `(v1 - v0) × (v2 - v0)`. Quedan eliminados del APK los antiguos `.glb` y texturas JPG de terreno sin uso, fusionando todos los props estáticos de cada chunk (`200 m`) en un único `GpuMeshBuffers` por chunk con **AABB ceñido** (`5` *draw calls* para toda la vegetación, escollera, boyas mate, muelles y pórticos).
4. **Espacio de color lineal estricto (`sRGB → Linear RGB`):** Toda paleta de bioma, color de malla procedural y parámetro de `alpine_rowing_recipe.json` definido en sRGB/hex se convierte explícitamente mediante la curva IEC 61966-2-1 (`srgbToLinearChannel`, `srgbRgb`, `hexToLinearRgb`) antes de subirse a vértices o uniformes de Filament (`ToneMapper.Agx()`).
5. **Limpieza escénica editorial:** Vista despejada a ras de agua **sin proa/quilla (`skiff_bow`)**, **sin confeti**, **sin banderines festivos**, **sin boyas neón ni emisivas** y **sin aviones girando a baja altura**. Se permiten únicamente marcadores de canal mate (`PropArchetype.CHANNEL_MARKER`, no emisivos) delimitando las dos riberas navegables.

---

## 2. Los 4 Escenarios 3D (`Rowing3DBiome` 1:1 con `SceneryTheme`)

`Rowing3DBiome` expone 4 biomas completos mapeados 1:1 desde `SceneryTheme`:

| `Rowing3DBiome` (`shortLabel`) | `SceneryTheme` origen | Dirección artística, relieve, agua, vegetación y pórtico `KM` |
| :--- | :--- | :--- |
| `ALPINE_LAKE` (`"ALPINO"`) | `ALPINE_LAKE` (`null` default) | Cielo azul-hielo a crema cálido, nubes 3D iluminadas, agua turquesa glacial cristalina, escollera caliza gris clara, praderas inclinadas verde salvia, bosque 100 % de coníferas multicapa en 3 planos de profundidad, macizos alpinos grises/nevados en 3 capas y pórtico rústico de madera con vallas de 2 travesaños y cartel de 3 tablones colgado. |
| `NORDIC_FJORD` (`"FIORDO"`) | `NORDIC_FJORD` | Día subártico cristalino con bruma glaciar, agua azul acero-verdoso profunda en espejo, paredes escarpadas de basalto oscuro con vetas de nieve cayendo al fiordo, lajas de granito húmedo, abetos nórdicos esbeltos + abedules + cabañas *rorbu* rojas/ocres sobre pilotes y pórtico escandinavo en madera roja/pino. |
| `CANYON_RIVER` (`"CAÑÓN"`) | `SUNSET_BAY` | Cielo cobalto suave a melocotón dorado con nubes 3D crema-rosadas, río verde jade/esmeralda encañonado, paredes escalonadas de *mesas* y *buttes* en terracota/ocre, taludes de arenisca rojiza, sabinas, saguaros y matorral árido (cero pinos alpinos) y pórtico de vigas curtidas al sol sobre estribos de roca roja. |
| `URBAN_WATERFRONT` (`"URBANO"`) | `CITY_RIVER` | *Golden Hour* arquitectónica europea (cielo azul serenidad a ámbar-lavanda), canal zafiro-verdoso reflejando malecones de sillería clara biselada con barandilla clásica, doble hilera de árboles de paseo y setos geométricos, arquitectura estilizada con cubiertas facetadas y farolas cálidas, y pórtico/pasarela clásica de regata. |

---

## 3. Cámara Baja, Receta Paramétrica, Gradación `AgX`, Sombras PCF y Clima Sutil

1. **Encuadre editorial y receta paramétrica (`BoatPhysicsController.kt`, `RowingSceneRecipe.kt`, `alpine_rowing_recipe.json`):**
   - `assets/scenes/alpine_rowing_recipe.json` concentra los parámetros ajustables de cámara, sol, IBL, sombras, cielo, niebla, terreno, pinos, pórtico, boyas mate y agua.
   - `camY ≈ 1.62 m` con oscilación suave de palada, `lookTargetY ≈ 1.38 m` a `-28 m` siguiendo la tangente del cauce (`riverYawRad`) + *drag-to-look* con retorno elástico.
   - FOV vertical adaptativo: `48.0°` en formato apaisado (`aspect >= 1.0`, parametrizable vía receta) e interpolación suave `52.0°..62.0°` en vertical (`aspect < 1.0`), más micro-respiración (`+0.65°`) en la fase de ataque (`0.0..0.34`).
2. **Iluminación solar frontal-izquierda, sombras PCF y Tone Mapping (`BiomeEnvironmentManager.kt`):**
   - `ToneMapper.AgX()` en `ColorGrading` (`contrast = 1.07f`, `saturation = 1.08f` parametrizable), luz solar desde **arriba-izquierda** (`sunDirection = [0.58, -0.48, -0.66]`, `sunIntensity = 205_000f`) frente a relleno IBL calibrado (`iblIntensity = 14_800f`) para lograr sombras proyectadas visibles y contraste cálido-frío nítido en los 4 biomas.
   - Sombras PCF activadas explícitamente en `View` (`isShadowingEnabled = true`, `shadowType = View.ShadowType.PCF`, `mapSize = 2048`, `shadowCascades = 2`, `cascadeSplitPositions = [0.24f]`, `shadowFar = 90f`, `constantBias = 0.0010..0.0014f`, `normalBias = 0.24..0.30f`). Los chunks de terreno usan `castShadows(false)` + `receiveShadows(true)` con normales suaves en `terrain_pbr.mat` (sin `dFdx/dFdy`) para eliminar por completo el *shadow acne* en laderas manteniendo nítidas las sombras de árboles, rocas y pórticos.
   - `sky_clouds.mat` renderiza con `depthWrite : true` (evitando que el `Skybox` `.ktx` de Filament a `priority(7)` sobrescriba la cúpula), salida HDR `material.emissive = vec4(sky * 1.28, 0.0)` calibrada bajo `ToneMapper.AgX()` (cielo azul-hielo suave a resplandor dorado en el valle sin blanqueo grisáceo) y nubes poligonales *low-poly* facetadas en 3 tonos discretos (`polyCircle` + triángulos planos). `water_pbr.mat` sincroniza la salida HDR vía `material.emissive`, usa ondas diagonales/cruzadas orgánicas (sin bandas horizontales), facetas de rombo esmeralda-turquesa en primer plano y brillo dorado centrado hacia el horizonte (`reflectionMinMix = 0.22`, `reflectionMaxMix = 0.52`, `waveDistortion = 1.05`).
   - Perspectiva aérea cálida ligera sincronizada entre vista principal y reflejo planar (`View.FogOptions`: `distance = 125f`, `density = 0.00072`, `maximumOpacity = 0.42`, `height = 18f`, `inScatteringStart = 95f`), manteniendo nítidos primer plano y laderas.
3. **Variación climática sutil anclada al bioma (`DynamicSkyMoodController.kt`):**
   - Interpola sin asignaciones por frame multiplicadores/desplazamientos suaves (`<= 15 %`) sobre la paleta lineal base del `FilamentBiomeConfig` activo: `MAIN_WORK` reproduce al `100 %` la paleta canónica del bioma; `WARMUP`, `PEAK_INTERVAL` y `COOLDOWN` aplican modulación atmosférica sutil sincronizando cielo, agua y color de niebla.

---

## 4. Topología de Valle en V, Pórtico Limpio, Boyas Mate y Agua Espejo

1. **Terreno *Low-Poly* irregular y valle en V (`Rowing3DMath.kt`, `ProceduralTerrainMeshBuilder.kt`, `HorizonAndSkyController.kt`):**
   - `NUM_CHUNKS = 5`, `CHUNK_LENGTH = 200f`, `CHUNK_WIDTH = 440f`, `WORLD_PERIOD_Z = 1000f`, `SEG_X = 144`, `SEG_Z = 72`.
   - `terrain_pbr.mat` recibe colores y umbrales de altura en RGB lineal mediante uniformes compartidos desde `FilamentWorldController`.
   - Los anillos de montañas (`780 m` y `385 m`) modulan su altura según el eje central `-Z` formando un **valle abierto en V** con cielo luminoso detrás del pórtico `KM 1.0`, picos laterales nevados en `ALPINE_LAKE` y `NORDIC_FJORD` y `sky_clouds.mat` + skyboxes `.ktx` `128 px` alineados al vector solar arriba-izquierda.
   - **Orientación de texto en pórticos `KM` (`ArchSignTextureFactory.kt`):** Quads frontales (`+Z`) y traseros (`-Z`) con `v0 = 1f, v1 = 0f` para lectura correcta al derecho.
2. **Bosque en 3 capas, pórticos `KM`, muelles y boyas mate (`ProceduralPlaceholderMeshes.kt`, `InstancedPropPool.kt`):**
   - Coníferas de 5–6 pisos acampanados de 8 lados en albedo lineal uniforme por piso, alejadas ligeramente del agua (`pineMinBankOffset = 4.2f`) para mostrar pradera soleada y escollera caliza. Flora baja y juncos (`REEDS_CATTAIL` cada 4 ranuras en `ALPINE_LAKE`) pegados a la ribera (`halfW + 0.6f..2.8f`); en `URBAN_WATERFRONT`, `SHRUB_JUNIPER` se retranquea (`halfW + 3.2f..5.8f`) para descansar sobre el paseo del malecón detrás de la barandilla.
   - Picos alpinos nevados visibles con `snowStartY = 16.5f` y `snowEndY = 25.5f` sobre `mtnHeightScale = 0.66f` (`mtnStartY = 5.8f`, `mtnEndY = 13.0f`).
   - Pórtico navegable cada `500 m` (`2` por ciclo de `1000 m`, chunk `0` a `~26 m` delante de la cámara inicial vía `portalAheadDist`) con cartel de 3 tablones suspendido bajo la viga (`y < 4.55 m`) y **sin vallas laterales anchas** en `BRIDGE_ALPINE`.
   - Par de muelles bajos (`WOODEN_DOCK`) en ambas orillas justo delante de los pórticos (`+11 m`, chunks `0` y `3`).
   - Boyas cónicas mate de canal (`PropArchetype.CHANNEL_MARKER`, no neón, no emisivas) en pares a ambos bordes del carril en los 4 biomas.
3. **Agua con reflejo planar recortado y micro-ondas horizontales (`PlanarReflectionController.kt`, `water_pbr.mat`):**
   - `RenderTarget` offscreen `768×384` (`R11F_G11F_B10F` + `DEPTH24`) renderizado con cámara espejada limpia.
   - `water_pbr.mat` parametriza `reflectionMinMix`, `reflectionMaxMix`, `waveDistortion`, `fresnelPower`, `shoreFoamWidth`, `riverHalfWidthBase` y `riverSwayScale` para equilibrar el color teal/jade/zafiro en primer plano con reflejos sedosos del cielo y pórtico más una fina línea de espuma junto a las rocas de ribera.

---

## 5. Ghost Pacer 3D, `SnapshotMode` Determinista y Criterios de Aceptación

- **Ghost Pacer 3D (`CHG-0021`):** Mantiene su **forma de bote *low-poly*** (`buildGhostPacerMesh`) en carril paralelo (`offsetX = +3.2 m`) actualizado sin asignaciones en `onFrame`.
- **Verificación visual en bucle cerrado (`DeterministicSnapshotConfig` + `Rowing3DSnapshotActivity`):**
  - `Rowing3DViewport` admite `deterministicSnapshot: DeterministicSnapshotConfig? = null` (`enabled`, `seed`, `distanceMeters`, `strokePhase`, `hideHud`, `recipeOverrideJson`).
  - `android/app/src/debug/.../Rowing3DSnapshotActivity.kt` (exclusiva de `debug`) renderiza a pantalla completa sin HUD y permite recargar `alpine_rowing_recipe.json` desde almacenamiento externo para iterar en el emulador `fitbud_api35` con `tools/verify-3d-scene.ps1` (`global_score >= 82.0`, todas las zonas `>= 70.0`, `exit code 0`).
- **Fallback 2D (`RowingSceneryCanvas.kt`):** Soporta los 4 temas de `SceneryTheme` con paletas coherentes cuando EGL/Filament no esté disponible o en *Compose Previews*.
- **Criterios verificados en `Rowing3DEngineTest.kt`:**
  - `CA-3D-01`: Winding CCW (`+Y`) en terreno y agua, caras cerradas (`-Y`) en pórticos, cartel `KM` suspendido bajo la viga y `0` referencias a `skiff_bow`.
  - `CA-3D-02`: Periodicidad exacta en `WORLD_PERIOD_Z` (`1000 m`) para los **4 biomas**, sin pinos alpinos en `CANYON_RIVER`.
  - `CA-3D-03`: *Static Chunk Batching* activo con AABB ceñido, ausencia de confeti/banderines/boyas neón/avión bajo, presencia de `CHANNEL_MARKER` mate y ausencia de `.glb`/JPG huérfanos.
  - `CA-3D-04`: `DynamicSkyMoodController`, `srgbToLinearChannel`/`hexToLinearRgb`, carga de `alpine_rowing_recipe.json` y congelación determinista de `BoatPhysicsController.applyDeterministicSnapshot`.
