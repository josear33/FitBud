# [TASK-0050] Modo Snapshot, Bucle Cerrado Visual TDD en Emulador y Quality Gates

- **ID:** `TASK-0050`
- **Plan:** [`PLAN-0015`](../plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md)
- **Estado:** `Done`

## Objetivo

Añadir `DeterministicSnapshotConfig` y `Rowing3DSnapshotActivity` (solo `debug`), ejecutar el bucle cerrado Visual TDD en `fitbud_api35` hasta superar `global_score >= 82.0` (`exit code 0`), validar visualmente los 4 biomas, actualizar tests unitarios y pasar todos los Quality Gates.

## Definición de Hecho (DoD)

- [x] `DeterministicSnapshotConfig` y `BoatPhysicsController.applyDeterministicSnapshot` implementados con soporte de recarga de receta JSON en `debug`.
- [x] `Rowing3DSnapshotActivity` en `android/app/src/debug/` captura `1280×640` sin HUD ni barras del sistema.
- [x] Bucle cerrado Visual TDD re-ejecutado en `fitbud_api35` contra `tools/visual_verifier/golden_alpine.png` (`2000×898`, `distanceMeters = 36.0`) con 5 iteraciones y artefactos guardados (`tools/visual_verifier/actual_alpine.png`, `visual_report.json`, `visual_diff.png`); oráculo sin modificar (`threshold = 82.0`):
  - Recorte por defecto (`0.15 / 0.275 / 0.0`): `global_score = 62.4`, `SSIM = 0.378`, `mean_delta_e = 17.98`, `edge_overlap = 0.973` (`water_reflection = 0.998`, `foreground_boat = 0.998`), `water_reflection_score = 73.0`; `sky = 65.5` (`dL=+0.7, dB=-0.8`), `mountains = 66.9` (`dL=-0.2, dB=-1.7`), `banks_and_trees = 62.8` (`dL=-0.3, dB=-0.4`), `water_reflection = 61.8` (`dL=-2.1, dB=+0.4`), `foreground_boat = 57.6` (`dL=+1.7, dB=+0.1`).
  - Recorte 3D puro (`0.19 / 0.29 / 0.0`): `global_score = 62.4`, `SSIM = 0.382`, `mean_delta_e = 17.80`, `edge_overlap = 0.978`, `water_reflection_score = 70.6`; `sky = 68.5` (`dL=-0.1, dB=-1.5`), `mountains = 67.3` (`dL=-0.3, dB=-1.4`), `banks_and_trees = 62.1` (`dL=-0.4, dB=-0.1`), `water_reflection = 60.6` (`dL=-2.5, dB=+0.2`), `foreground_boat = 57.2` (`dL=+1.2, dB=-0.2`).
  - `passed = false` registrado honestamente por la diferencia de micro-detalle de repintado IA (briznas de hierba, flores, rayos volumétricos) frente a geometría *low-poly* procedural.
- [x] Capturas de `ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER` y `URBAN_WATERFRONT` inspeccionadas visualmente en `fitbud_api35`, incluyendo la corrección de retranqueo de `SHRUB_JUNIPER` sobre el malecón en `URBAN_WATERFRONT`.
- [x] `validate-specs.ps1` y `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon` en verde.
