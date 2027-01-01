# [TASK-0060] Compilación matc, Visual TDD y Quality Gates

- **ID:** `TASK-0060`
- **Plan:** [`PLAN-0017`](../plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md)
- **Estado:** `Done`

## Definición de Hecho (DoD)
- [x] Los 4 `.filamat` recompilados con `matc --platform=mobile --api=opengl --api=vulkan`.
- [x] Snapshot determinista de `ALPINE_LAKE` capturado en emulador y evaluado con `tools/verify-3d-scene.ps1` frente a la referencia adjunta.
- [x] `Rowing3DEngineTest.kt` actualizado para validar las nuevas expectativas de `CHG-0040`.
- [x] `validate-specs.ps1` (`0 warnings, 0 errors`) y Gradle (`ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`) en verde.
