# [UI-0005] Motor Gráfico 3D Fotorrealista sobre Google Filament + SceneView (v3.3.0)

- **ID:** `UI-0005`
- **Versión:** `3.3.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Módulos derivados:** `android/shaders/*.mat`, `android/feature/rowing-workout/.../engine3d/` (`FilamentWorldController.kt`, `ProceduralTerrainMeshBuilder.kt`, `ProceduralPlaceholderMeshes.kt`, `BiomeEnvironmentManager.kt`, `BoatPhysicsController.kt`, `DynamicParticlesAndAerialController.kt`, `InstancedPropPool.kt`, `Rowing3DMath.kt`), `Rowing3DViewport.kt`
- **Referencias:** [`CONST-0001`](../constitution.md), [`ADR-0005`](../architecture/adr/ADR-0005-filament-sceneview-3d-engine.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0003`](./UI-0003-3d-procedural-rowing-engine-gles20.md) *(sustituido)*, [`CHG-0014`](../changes/CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`CHG-0016`](../changes/CHG-0016-3d-winding-water-sky-props-and-no-keel.md)

---

## 1. Arquitectura Híbrida PBR (Google Filament + SceneView)

Todo el renderizado 3D del entorno de remo corre sobre **Google Filament + SceneView** (`io.github.sceneview:sceneview:2.3.0`, Filament `1.56.0`), cumpliendo la firma pública `Rowing3DViewport(biome, speedFactor, cadenceSpm, modifier)` y los siguientes invariantes:
1. **0 asignaciones de memoria (GC) en `onFrame`** (`FloatArray` / `FloatBuffer` / pools preasignados reutilizados).
2. **0 llamadas residuales a `GLES20`** en `android/feature/rowing-workout`.
3. **Prohibido usar *billboards* 2D** para nubes bajas o árboles; vegetación, rocas, embarcaderos y edificios usan mallas 3D `.glb` con **Hardware Instancing** nativo (o generadores procedurales suaves en `ProceduralPlaceholderMeshes` mientras los `.glb` CC0 no estén empaquetados en `assets/models/`).
4. **Vista limpia sin quilla ni proa (`CHG-0016`):** El renderizado presenta una vista limpia en primera persona al nivel del agua; queda **retirada** de forma permanente cualquier malla `skiff_bow`, quilla o casco frontal en `FilamentWorldController` y `ProceduralPlaceholderMeshes`.

---

## 2. Terreno Procedural Asimétrico, Winding CCW y Agua PBR

- **Constantes del mundo (`Rowing3DMath`):** `NUM_CHUNKS = 5`, `CHUNK_LENGTH = 200f`, `CHUNK_WIDTH = 440f`, `WORLD_PERIOD_Z = 1000f`.
- **Winding CCW obligatorio (`+Y`, `CHG-0016`):**
  - `ProceduralTerrainMeshBuilder.buildGridIndices()` emite triángulos estrictamente en sentido antihorario (`i00, i10, i01` y `i10, i11, i01`) con normal geométrica `+Y` para evitar *back-face culling* en agua y laderas.
  - `ProceduralPlaceholderMeshes.MeshDataBuilder.addCylinder()` utiliza orden exterior `(a1, a0)` e incluye tapa superior cuando `rTop > 0.05f`.
- **Malla de alta resolución:** `SEG_X = 144`, `SEG_Z = 72` con distribución no uniforme en X (`sign(nx) * abs(nx)^1.38`) concentrando polígonos en orillas y riberas cercanas.
- **Riberas izquierda y derecha asimétricas (periódicas en `WORLD_PERIOD_Z`):**
  - Centro de río sinusoidal: `sin((z / 1000f) * 2π) * 13f`.
  - Semiancho independiente por orilla (`21.5f ± 6.0f`) y perfil de altura/pendiente asimétrico (`heightScale` `0.28f..1.60f`, `slopeSteepness` `0.45f..1.60f`).
  - `Rowing3DMath.sampleTerrainHeight()` suaviza el salto en la línea de ribera (`halfWidth - 2.6f .. halfWidth + 2.2f`) y `computeTerrainVertexColor()` añade una franja húmeda de arena/grava antes de la hierba y roca estratificada.
- **Relieve por bioma:** `5` octavas *Ridged Multifractal* + *Domain Warping* + microrrelieve de ribera (`ALPINE_LAKE`: crestas alpinas; `CANYON_RIVER`: mesetas escalonadas cada `6.5 m`; `URBAN_WATERFRONT`: diques/paseos desiguales y colinas lejanas). *Vertex AO* precalculado por concavidad en el canal alfa de `COLOR` (`0.32f..1.0f`).
- **Agua PBR (`water_pbr.mat` / `ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh()`):** Lámina de agua ampliada a **`148 m`** que acompaña al bote en Z, con normales ondulatorias periódicas para reflejos solares, contraste cromático profundo-somero (`metallic = 0.02f`, `roughness = 0.24f`), sombras de nubes, espuma en orillas asimétricas, estela en V (`boatPos`, `wakeStrength`) y *shimmer* nocturno en `URBAN_WATERFRONT` (con fallback PBR nativo si `.filamat` aún no está compilado).

---

## 3. Cielo Procedural, Iluminación, Atmósfera y Cámara

1. **Cielo Cubemap Procedural (`BiomeEnvironmentManager`):** Sustituye cualquier `Skybox` monocromo plano por un *cubemap* procedural de 6 caras (`SRGB8_A8`) con gradiente cenit-horizonte, disco solar, halo *Mie* y nubosidad atmosférica alta. **Prohibido** pasar texturas sin PMREM prefiltrado a `IndirectLight.reflections` (para IBL se utiliza `.ktx` prefiltrado con `cmgen` o SH procedural de 3 bandas por bioma).
2. **Nubes Volumétricas 3D y Atmósfera (`DynamicParticlesAndAerialController`):**
   - `6` cúmulos volumétricos 3D de nubes en altura (`68..102 m`) con desplazamiento lento por viento y cero asignaciones por frame.
   - `80–90` motas de polen/bruma cercanas (`0.6..7 m` sobre el agua).
   - Bandada de `7` aves en V cada `14–26 s` (`y = 24..38 m`) y avión distante cada `22–37 s` (`y = 140..175 m`) con estela en `VertexBuffer` preasignado de `56` vértices.
3. **Sombras, Niebla y Post-proceso:**
   - Sombras de nubes en movimiento (`cloudShadowMask`) en `terrain_pbr.mat` y `water_pbr.mat`.
   - `View.FogOptions`: `distance = 115..135 m`, `maximumOpacity = 0.62f`, `cutOffDistance = 535f > farPlane (520f)` con `heightFalloff` y orientación solar adelantada a derecha para evitar lavado grisáceo.
   - Luz direccional con sombras (`mapSize = 1024`, `shadowCascades = 2`), `ColorGrading` (`ACES`), `Dithering.TEMPORAL`, `FXAA` y `BloomOptions` (`0.08f`).
4. **Cámara Responsiva (`BoatPhysicsController.kt`):**
   - FOV vertical adaptativo: Horizontal (`aspect >= 1.0`) → `54.0..58.0°` (`56°`); Vertical (`aspect < 1.0`) → `(58.0 + (1.0 - aspect) * 20.0).coerceIn(54.0, 68.0)`.
   - Ciclo de palada (`0..0.34` ataque, `0.34..1.0` recuperación) y *drag-to-look* con retorno suave.
5. **Dynamic Resolution:** `view.dynamicResolutionOptions` con `enabled = true`, `minScale = 0.70f`, `maxScale = 1.0f`, `quality = View.QualityLevel.MEDIUM`.

---

## 4. Biodiversidad, Siluetas Orgánicas y Anclaje en Laderas (`ProceduralPlaceholderMeshes` / `InstancedPropPool`)

- Todos los árboles, arbustos, rocas y nubes procedurales utilizan esferas suaves sombreadas (`addSmoothSphere`) en lugar de bloques cúbicos, y las estructuras reciben anclaje vertical explícito en laderas para evitar flotación (`-0.65f` en árboles, `-0.28f` en flora/rocas de ribera y `-1.2f` en edificios urbanos).
- **Muelles proporcionales:** Tablones diferenciados sobre pilotes rasantes bajo el tablero (`y <= 0.42f`), bolardos bajos y farolillo emisivo `#FFD27A` en la esquina (`1` cada `3` chunks, ~`600 m` de separación, en la ribera más baja).

| Asset objetivo (`.glb`) | Triángulos máx. | Instancias / Chunk | Biomas y reglas de colocación |
| :--- | :--- | :--- | :--- |
| `pine_spruce.glb` | <= 900 | 46 | `ALPINE_LAKE` — Abeto alto en laderas (`h` `1.8m..38m`) |
| `pine_scots.glb` | <= 900 | 40 | `ALPINE_LAKE` — Pino silvestre irregular en laderas medias |
| `oak_broadleaf.glb` | <= 1.000 | 22 | `ALPINE_LAKE`, `URBAN_WATERFRONT` — Franja media-baja (`2.4m..20m`) |
| `silver_birch.glb` | <= 900 | 24 | `ALPINE_LAKE`, `URBAN_WATERFRONT` — Abedul plateado copa verde-dorada |
| `weeping_willow.glb` | <= 1.100 | 10 | `ALPINE_LAKE` — Sauce llorón inclinado hacia el río en orillas bajas (`h < 3.5m`) |
| `shrub_juniper.glb` | <= 450 | 52 | `ALPINE_LAKE`, `CANYON_RIVER` — Matorrales y enebros |
| `reeds_cattail.glb` | <= 300 | 46 | Todos — Juncos con espadañas en la línea exacta de agua |
| `meadow_grass_tuft.glb` | <= 250 | 64 | Todos — Hierba alta verde/dorada (tinte seco en `CANYON_RIVER`) |
| `river_fern.glb` | <= 250 | 40 | `ALPINE_LAKE` — Helechos radiales en orillas húmedas (`h` `0.25m..7m`) |
| `water_lilies.glb` | <= 200 | 18 | `ALPINE_LAKE` — Nenúfares flotantes en remansos (`y = 0.01m`) |
| `mossy_driftwood.glb` | <= 400 | 8 | `ALPINE_LAKE`, `CANYON_RIVER` — Troncos caídos musgosos en ribera |
| `boulder_smooth.glb` / `boulder_crag.glb` | <= 350 | 28 + 24 | `ALPINE_LAKE`, `CANYON_RIVER` — Cantos rodados + bloques fracturados con variación mineral |
| `wooden_dock.glb` | <= 1.200 | **1 cada 3 chunks** | Todos — Ribera baja (~`600 m`) con farolillo `#FFD27A` y pilotes `y <= 0.42f` |
| `urban_building_a/b.glb` | <= 600 | 44 | `URBAN_WATERFRONT` — Ambos lados tras el paseo, ventanas emisivas |

---

## 5. Catálogo CC0 y Compilación de Assets (`cmgen` / `matc`)

- **HDRIs (Poly Haven, 1K `.hdr`):** `qwantani_dawn_puresky` (`ALPINE_LAKE`), `belfast_sunset_puresky` (`CANYON_RIVER`), `shanghai_riverside` (`URBAN_WATERFRONT`).
- **Modelos `.glb` (CC0):** Quaternius *Ultimate Stylized Nature Pack*, Poly Haven *Nature*, Kenney *City Kit (Commercial)*.
- **Texturas PBR terreno/madera (`512×512`):** ambientCG (`Grass`, `Rock`, `Sandstone`, `Gravel`, `Wood Planks`).
- **Empaquetado Android (`build.gradle.kts`):** `noCompress += listOf("filamat", "ktx", "glb")` para carga mapeada sin descompresión.

```bash
cmgen -x app/src/main/assets/environments --format=ktx --size=256 --extract-blur=0.08 qwantani_dawn_puresky_1k.hdr
cmgen -x app/src/main/assets/environments --format=ktx --size=256 --extract-blur=0.08 belfast_sunset_puresky_1k.hdr
cmgen -x app/src/main/assets/environments --format=ktx --size=256 --extract-blur=0.08 shanghai_riverside_1k.hdr

matc --platform=mobile --api=opengl --api=vulkan -o app/src/main/assets/materials/terrain_pbr.filamat android/shaders/terrain_pbr.mat
matc --platform=mobile --api=opengl --api=vulkan -o app/src/main/assets/materials/water_pbr.filamat android/shaders/water_pbr.mat
matc --platform=mobile --api=opengl --api=vulkan -o app/src/main/assets/materials/sky_clouds.filamat android/shaders/sky_clouds.mat
```

---

## 6. Degradación, Fallbacks y Criterios de Aceptación (Given / When / Then)

- **Fallback 2D automático (`RowingSceneryCanvas.kt`):** Si el dispositivo, emulador o entorno de test (`LocalInspectionMode` / ausencia de superficie Filament/EGL compatible) falla al inicializar SceneView/Filament, `Rowing3DViewport` conmuta limpiamente al lienzo 2D sin crash ni pantalla negra.
- **Fallback sin assets `.filamat`/`.ktx`/`.glb`:** Cuando aún no existen binarios empaquetados en `app/src/main/assets/`, el motor usa automáticamente los shaders PBR por defecto de Filament, el cielo cubemap procedural + SH de 3 bandas y las geometrías suaves de `ProceduralPlaceholderMeshes`.
- `CA-3D-01`: **Dado** `ProceduralTerrainMeshBuilder.buildGridIndices()` y `buildWaterSurfaceMesh()`, **cuando** se verifican los triángulos generados en `Rowing3DEngineTest`, **entonces** el `100 %` mantiene winding CCW (`+Y`) y la lámina de agua cubre `148 m` continuos sin agujeros por *culling*.
- `CA-3D-02`: **Dado** un recorrido continuo a través de múltiples `WORLD_PERIOD_Z` (`1000 m`), **cuando** el bote cruza `z = 1000f`, **entonces** `Rowing3DMath.sampleTerrainHeight()` y los chunks recalculados empalman sin salto ni artefactos visibles.
- `CA-3D-03`: **Dado** `FilamentWorldController` inicializado en cualquier bioma, **cuando** se inspeccionan las entidades y la cámara de `BoatPhysicsController`, **entonces** no existe ninguna entidad de quilla/proa y la vista en primera persona queda limpia sobre el río.
- `CA-3D-04`: **Dado** un cambio de relación de aspecto de *portrait* (`< 1.0`) a *landscape* (`>= 1.0`), **cuando** se actualiza la cámara, **entonces** el FOV vertical se interpola dentro de `54.0°..68.0°` conservando el horizonte visible y el ritmo de palada.
