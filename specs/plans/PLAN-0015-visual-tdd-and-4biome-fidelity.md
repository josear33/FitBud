# [PLAN-0015] Plan Técnico: Visual TDD 3D en Bucle Cerrado y Fidelidad Lineal de 4 Biomas

- **ID:** `PLAN-0015`
- **Spec origen:** [`CHG-0036`](../changes/CHG-0036-visual-tdd-and-4biome-linear-fidelity.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Cerrar de forma determinista y automatizable la brecha visual del simulador de remo 3D en los 4 biomas (`ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER`, `URBAN_WATERFRONT`) manteniendo la forma de bote para el Ghost Pacer y ejecutando el bucle cerrado Visual TDD en el emulador `fitbud_api35`:

1. Instalar la herramienta CLI dual (`verify_3d_scene.py` + `Verify3DScene.java` + `verify-3d-scene.ps1`) y extraer `tools/visual_verifier/golden_alpine.png` desde `tools/reference.jpeg` (preservando `tools/reference.jpeg` y `tools/actual.png`).
2. Introducir `assets/scenes/alpine_rowing_recipe.json` + `RowingSceneRecipe.kt`, conversión `sRGB -> Linear`, recompilar `terrain_pbr.filamat`, `water_pbr.filamat`, `sky_clouds.filamat` y regenerar los 8 `.ktx` `128 px` con `cmgen`.
3. Rediseñar el perfil del valle en V, ajustar cámara (`camY = 1.52f`, `fovDeg = 50.0`), distancia del pórtico `KM 1.0` (`~58 m`), eliminar vallas laterales excesivas en `BRIDGE_ALPINE`, añadir `PropArchetype.CHANNEL_MARKER` mate y pares de muelles simétricos antes de los pórticos, ceñir AABBs de chunk y calibrar sombras PCF.
4. Añadir `DeterministicSnapshotConfig` + `Rowing3DSnapshotActivity` (solo `debug`), iterar `alpine_rowing_recipe.json` en `fitbud_api35` hasta obtener `global_score >= 82.0` (`exit code 0`), validar visualmente los 4 biomas y pasar todos los Quality Gates.

---

## 2. Secuencia de implementación

1. [`TASK-0047`](../tasks/TASK-0047-visual-verifier-cli-and-specs.md) — Especificaciones `CHG-0036` / `UI-0005 v5.2.0` y herramienta CLI de verificación visual.
2. [`TASK-0048`](../tasks/TASK-0048-recipe-srgb-linear-shaders-and-ktx.md) — Receta paramétrica JSON, conversión sRGB→Linear en los 4 biomas, recompilación de shaders y regeneración `.ktx`.
3. [`TASK-0049`](../tasks/TASK-0049-valley-portal-buoys-docks-and-shadows.md) — Valle en V, pórtico limpio, boyas mate `CHANNEL_MARKER`, muelles simétricos, AABB ceñido y sombras PCF.
4. [`TASK-0050`](../tasks/TASK-0050-snapshot-mode-closed-loop-and-quality-gates.md) — `DeterministicSnapshotConfig`, `Rowing3DSnapshotActivity`, bucle cerrado Visual TDD en emulador, tests unitarios y Quality Gates.

---

## 3. Estrategia de verificación

- `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1` (`0` warnings, `0` errors).
- `powershell -ExecutionPolicy Bypass -File tools\verify-3d-scene.ps1 -Ref tools\visual_verifier\golden_alpine.png -Actual tools\visual_verifier\actual_alpine.png -Threshold 82.0` (`exit code 0`).
- Inspección visual de capturas del emulador para los 4 biomas (`ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER`, `URBAN_WATERFRONT`).
- `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon` en `android/` (`BUILD SUCCESSFUL`).
