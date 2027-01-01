# [TASK-0035] Limpieza de Activos 3D Huérfanos y Entorno KTX de Fiordo Nórdico

- **ID:** `TASK-0035`
- **Spec origen:** [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0012`](../plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Eliminar de `android/app/src/main/assets/` los 25 modelos `.glb` huérfanos, `ATTRIBUTION_CC0.txt`, las 5 texturas JPG de terreno no muestreadas y `GlbPropCatalog.kt`, conservando `textures/water_normal.png` y generando los cubemaps estilizados `environments/fjord_ibl.ktx` y `environments/fjord_skybox.ktx` (además de regenerar paletas limpias si procede con `cmgen v1.56.0`) para cumplir `CA-CHG33-01` y `CA-CHG33-04`.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/assets/environments/fjord_ibl.ktx`
- `android/app/src/main/assets/environments/fjord_skybox.ktx`
- `android/app/src/main/assets/models/*` *(eliminar)*
- `android/app/src/main/assets/textures/{grass_albedo,grass_normal,rock_albedo,rock_normal,canyon_albedo}.jpg` *(eliminar)*
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/GlbPropCatalog.kt` *(eliminar)*

### Fuera de alcance (no tocar)
- `android/core/**`, `android/app/src/main/kotlin/**`, `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Eliminados los archivos `.glb` y las 5 texturas JPG de terreno sin uso, así como `GlbPropCatalog.kt`.
- [x] `textures/water_normal.png` intacto y `environments/{alpine,fjord,canyon,urban}_{ibl,skybox}.ktx` presentes y válidos.
- [x] Sin referencias rotas a `GlbPropCatalog` en el módulo `:feature:rowing-workout`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A (activos gráficos verificados por `Rowing3DEngineTest`).
- **Comandos de verificación:**
  - `.\gradlew.bat :feature:rowing-workout:testDebugUnitTest --no-daemon`
