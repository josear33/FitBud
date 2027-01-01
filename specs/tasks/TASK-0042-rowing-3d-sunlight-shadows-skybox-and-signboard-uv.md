# [TASK-0042] Motor 3D de Remo — Luz Solar, Sombras PCF, Skybox Realista y Cartel KM al Derecho

- **ID:** `TASK-0042`
- **Spec origen:** [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0013`](../plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Corregir la inversión vertical del texto en los pórticos `KM`, orientar el sol frontal-oblicuamente con mayor contraste frente al IBL, activar sombras PCF en `View`, aligerar la niebla aérea (sincronizada en reflejo planar), restaurar praderas verdes soleadas en `terrain_pbr.mat`, retirar `cloudsEntity`, mejorar `sky_clouds.mat` con cúmulos y cirros sombreados, regenerar los 8 `.ktx` a `128 px` (desde HDR `1024×512`) y recompilar ambos `.filamat` con `matc v1.56.0` (`CA-CHG34-04`).

---

## 2. Archivos permitidos / alcance

- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ArchSignTextureFactory.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/Rowing3DMath.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/BiomeEnvironmentManager.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/PlanarReflectionController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/HorizonAndSkyController.kt`
- `android/shaders/terrain_pbr.mat`
- `android/shaders/sky_clouds.mat`
- `android/app/src/main/assets/materials/{terrain_pbr,sky_clouds}.filamat`
- `android/app/src/main/assets/environments/*_{ibl,skybox}.ktx`
- `android/feature/rowing-workout/src/test/kotlin/com/fitbud/feature/rowingworkout/Rowing3DEngineTest.kt`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `ArchSignTextureFactory.buildSignboardMesh()` mapea vértices superiores a `v = 1f` e inferiores a `v = 0f`.
- [x] Los 4 biomas usan luz solar frontal (`sunDirection.z < 0f`), `sunIntensity >= 120_000f`, `iblIntensity <= 20_000f` y niebla ligera sincronizada en `PlanarReflectionController`.
- [x] `HorizonAndSkyController` elimina la malla flotante `cloudsEntity`.
- [x] `terrain_pbr.filamat`, `sky_clouds.filamat` y los 8 `.ktx` `128 px` se recompilan y validan con `Rowing3DEngineTest`.
