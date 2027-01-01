# [PLAN-0012] Plan Técnico: Simulador 3D Diorama Low-Poly v5.0 en 4 Biomas, Agua Espejo Recortada y Limpieza de Activos

- **ID:** `PLAN-0012`
- **Spec origen:** [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Evolucionar el motor 3D Filament de `android/feature/rowing-workout` para clonar la calidad estética de la imagen de referencia alpina y extenderla simétricamente a **4 biomas** (`ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER`, `URBAN_WATERFRONT`), trabajando en frontera estrictamente disjunta respecto a `PLAN-0011` (rediseño UI/HUD 2D *FitBud Meridian*):
1. Limpiar los 25 `.glb` y 5 texturas JPG de terreno huérfanas (`~15 MB` de VRAM), eliminar `GlbPropCatalog.kt` y generar los cubemaps `.ktx` de `NORDIC_FJORD`.
2. Bajar la cámara a ras de agua (`camY ≈ 1.18 m`), cambiar el *tone mapper* a `ToneMapper.AgX()`, ajustar la bruma aérea multicapa, convertir `DynamicSkyMoodController` en un modulador sutil relativo al bioma, y añadir nubes 3D *low-poly* con sombreado direccional + anillos de macizos entrelazados + línea distante de árboles difuminada en `HorizonAndSkyController`.
3. Rediseñar la geometría *flat-shaded* (coníferas multicapa sin rayado par/impar en 3 bandas de profundidad, rocas talladas por planos + escollera ribereña, pórticos `KM` proporcionados con vallas de orilla y cartel de 3 tablones colgado debajo, arquitectura y flora de Cañón/Urbano/Fiordo, terreno Delaunay *jittered* con paredes de valle altas) y reemplazar las ~1.000 entidades sueltas por **Static Chunk Batching** (`1` malla estática combinada por chunk) + retirada de confeti/banderines/avión/boyas neón.
4. Elevar `PlanarReflectionController` a `768×384` evitando fugas de geometría bajo `y = 0`, reescribir `water_pbr.mat`, `terrain_pbr.mat`, `sky_clouds.mat` y `prop_pbr.mat`, recompilar los 5 `.filamat` con `matc v1.56.0`, alinear `RowingSceneryCanvas.kt` y verificar con `Rowing3DEngineTest` y Quality Gates.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo \| Modificar \| Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/app` | `src/main/assets/models/*`, `src/main/assets/textures/{grass,rock,canyon}_*.jpg` | `Eliminar` | Purgar activos `.glb` y texturas JPG no muestreadas por el pipeline *flat-shaded*. |
| `android/app` | `src/main/assets/environments/fjord_{ibl,skybox}.ktx`, `src/main/assets/materials/*.filamat` | `Nuevo / Modificar` | Entorno KTX de `NORDIC_FJORD` y shaders `.filamat` recompilados con `matc v1.56.0`. |
| `android/shaders` | `water_pbr.mat`, `terrain_pbr.mat`, `sky_clouds.mat`, `prop_pbr.mat`, `arch_sign.mat` | `Modificar` | Micro-rizado horizontal anisotrópico sin espuma blanca gruesa, relieve facetado 4 biomas, cielo limpio y recorte planar. |
| `android/feature/rowing-workout` | `engine3d/GlbPropCatalog.kt` | `Eliminar` | Eliminar catálogo `.glb` huérfano. |
| `android/feature/rowing-workout` | `Rowing3DBiome.kt`, `RowingSceneryCanvas.kt`, `Rowing3DViewport.kt` | `Modificar` | Añadir `NORDIC_FJORD("FIORDO")` 1:1 con `SceneryTheme`, sincronizar `DynamicSkyMood` con bioma y actualizar fallback 2D. |
| `android/feature/rowing-workout` | `engine3d/{Rowing3DMath,BoatPhysicsController,BiomeEnvironmentManager,DynamicSkyMoodController,HorizonAndSkyController}.kt` | `Modificar` | Paletas de 4 biomas, cámara baja, `AgX`, bruma multicapa, clima sutil relativo al bioma, nubes 3D, macizos dobles y línea arbórea lejana. |
| `android/feature/rowing-workout` | `engine3d/{FlatLowPolyMeshBuilder,ProceduralPlaceholderMeshes,ProceduralTerrainMeshBuilder,ArchSignTextureFactory,InstancedPropPool,DynamicParticlesAndAerialController,PlanarReflectionController,FilamentWorldController}.kt` | `Modificar` | Coníferas sin rayado, rocas por planos, pórtico `KM` colgante con vallas, terreno *jittered*, *Static Chunk Batching*, Ghost Pacer visible, limpieza de confeti/avión/boyas y reflejo `768×384` limpio. |
| `android/feature/rowing-workout` | `src/test/.../{Rowing3DEngineTest,DynamicSkyMoodControllerTest}.kt` | `Modificar` | Cobertura determinista JVM de los 4 biomas, cartel colgante, ausencia de huérfanos, *batching* y clima sutil. |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: ninguno (0 impacto en esquemas JSON/Wear/BLE).
- Protocolos en `specs/protocols/` implicados: ninguno.
- Frontera de coordinación con `PLAN-0011`: se preserva intacta la firma pública de `Rowing3DViewport` y el uso dinámico de `Rowing3DBiome.entries` para que `Rowing3DHud.kt` y `RowingLaunchSheet.kt` absorban `NORDIC_FJORD` sin conflictos de merge.

---

## 4. Secuencia de implementación

1. [`TASK-0035`](../tasks/TASK-0035-3d-assets-cleanup-and-fjord-environment.md) — Limpieza de activos huérfanos (`.glb`, texturas JPG, `GlbPropCatalog.kt`) y generación de `fjord_{ibl,skybox}.ktx`.
2. [`TASK-0036`](../tasks/TASK-0036-3d-camera-agx-atmosphere-and-clouds.md) — `Rowing3DBiome` (4 biomas), cámara a ras de agua, `ToneMapper.AgX()`, bruma aérea multicapa, `DynamicSkyMoodController` sutil relativo al bioma, nubes 3D iluminadas y horizonte con macizos dobles + cortina de árboles difuminada.
3. [`TASK-0037`](../tasks/TASK-0037-3d-lowpoly-geometry-4biomes-and-batching.md) — Terreno Delaunay *jittered*, coníferas multicapa en 3 bandas de profundidad, rocas por planos, pórticos `KM` colgantes con vallas en los 4 biomas, *Static Chunk Batching* y retirada de confeti/banderines/avión/boyas.
4. [`TASK-0038`](../tasks/TASK-0038-3d-water-shaders-tests-and-quality-gates.md) — `PlanarReflectionController` (`768×384` sin fugas sumergidas), shaders `.mat` → `.filamat` (`matc v1.56.0`), `RowingSceneryCanvas.kt`, tests unitarios y Quality Gates completos.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Aumento de triángulos por triplicar la densidad de árboles y escollera. — **Mitigación:** *Static Chunk Batching* agrupa cientos de props estáticos por chunk en 1 solo `VertexBuffer`/`IndexBuffer`, reduciendo los *draw calls* de ~1.000 a `< 15`.
- **Riesgo:** Geometría bajo `y = 0` visible en la cámara invertida de `PlanarReflectionController`. — **Mitigación:** Cota inferior limpia (`y >= -0.02 m`) en mallas ribereñas y descarte bajo plano de agua en `prop_pbr.mat` / `terrain_pbr.mat` cuando se renderiza bajo superficie o cámara espejada.
- **Riesgo:** Colisión de archivos con el agente paralelo de UI (`PLAN-0011`). — **Mitigación:** Ninguna tarea de `PLAN-0012` edita `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `core/ui` ni `app/*.kt`.

---

## 6. Estrategia de verificación

- Tests unitarios deterministas en JVM (`Rowing3DEngineTest`, `DynamicSkyMoodControllerTest`): validación de los 4 biomas, periodicidad `1000 m`, winding CCW, cartel `KM` colgado bajo travesaño, `>= 140` árboles por ciclo en 3 capas, `0` activos huérfanos y variación climática sutil.
- Validación normativa SDD: `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1` con `0` errores.
- Puerta de calidad Android completa: `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
