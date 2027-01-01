# [TASK-0038] Agua Espejo Recortada, Shaders `.filamat`, Fallback 2D y Verificación Completa

- **ID:** `TASK-0038`
- **Spec origen:** [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0012`](../plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Actualizar `PlanarReflectionController.kt` (`768×384` y recorte bajo plano de agua) y `FilamentWorldController.kt` (carga única de `water_normal.png`, Ghost Pacer low-poly activo y sincronización de clima por bioma), actualizar `water_pbr.mat`, `terrain_pbr.mat`, `sky_clouds.mat`, `prop_pbr.mat` y `arch_sign.mat`, recompilar los 5 `.filamat` con `matc v1.56.0`, alinear las 4 paletas luminosas de `RowingSceneryCanvas.kt` y superar `Rowing3DEngineTest`, `DynamicSkyMoodControllerTest`, `validate-specs.ps1` y Quality Gates de Gradle (`CA-CHG33-01..04`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/PlanarReflectionController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FilamentWorldController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingSceneryCanvas.kt`
- `android/shaders/{water_pbr,terrain_pbr,sky_clouds,prop_pbr,arch_sign}.mat`
- `android/app/src/main/assets/materials/{water_pbr,terrain_pbr,sky_clouds,prop_pbr,arch_sign}.filamat`
- `android/feature/rowing-workout/src/test/kotlin/com/fitbud/feature/rowingworkout/{Rowing3DEngineTest,DynamicSkyMoodControllerTest}.kt`

### Fuera de alcance (no tocar)
- `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `android/core/**`, `android/app/src/main/kotlin/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `water_pbr.mat` muestrea `waterNormal` con micro-ondas horizontales anisotrópicas, sin franja blanca gruesa de orilla ni estela delante de la cámara.
- [x] `terrain_pbr.mat` soporta los 4 `biomeId` (`0=Alpino`, `1=Cañón`, `2=Urbano`, `3=Fiordo`) y recorte opcional bajo plano de agua para el pase de reflejo.
- [x] Los 5 `.filamat` compilan limpiamente con `matc v1.56.0` (`--platform=mobile --api=opengl --api=vulkan`).
- [x] `validate-specs.ps1` y `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon` finalizan con `0` errores.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A.
- **Comandos de verificación:**
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
