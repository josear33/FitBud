# [TASK-0036] 4 Biomas 3D, Cámara a Ras de Agua, Atmósfera `AgX`, Clima Sutil y Nubes 3D

- **ID:** `TASK-0036`
- **Spec origen:** [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0012`](../plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Incorporar `Rowing3DBiome.NORDIC_FJORD("FIORDO")` con mapeo 1:1 desde `SceneryTheme.NORDIC_FJORD`, configurar las 4 paletas pastel/editoriales en `Rowing3DMath.kt`, bajar la cámara a ras de agua en `BoatPhysicsController.kt`, activar `ToneMapper.AgX()` y perspectiva aérea multicapa en `BiomeEnvironmentManager.kt`, convertir `DynamicSkyMoodController.kt` en modulador sutil relativo al bioma (`CA-CHG33-03`) y añadir en `HorizonAndSkyController.kt` nubes 3D *low-poly* con sombreado direccional, doble anillo de macizos (`360 m` y `780 m`) y línea continua de árboles distantes difuminada en la bruma.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DBiome.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DViewport.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/Rowing3DMath.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/BoatPhysicsController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/BiomeEnvironmentManager.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/DynamicSkyMoodController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/HorizonAndSkyController.kt`

### Fuera de alcance (no tocar)
- `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `android/core/**`, `android/app/src/main/kotlin/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `Rowing3DBiome` incluye `NORDIC_FJORD` y `Rowing3DViewport` conserva intacta su firma pública.
- [x] `BiomeEnvironmentManager` usa `ToneMapper.AgX()`, carga `fjord_{ibl,skybox}.ktx` y sincroniza niebla con `DynamicSkyMoodController`.
- [x] `DynamicSkyMoodController` preserva el 100 % de la paleta canónica del bioma en `MAIN_WORK` y aplica variación sutil sin asignaciones en `onFrame`.
- [x] `HorizonAndSkyController` renderiza cúmulos de nubes 3D facetadas, doble cordillera y silueta arbórea lejana difuminada.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A (matemática y controladores puros verificados en JVM).
- **Comandos de verificación:**
  - `.\gradlew.bat :feature:rowing-workout:testDebugUnitTest --no-daemon`
