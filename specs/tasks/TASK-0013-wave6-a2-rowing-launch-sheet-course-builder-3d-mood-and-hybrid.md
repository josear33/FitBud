# [TASK-0013] Plan A (A2) — Launch Sheet Remo 3D, `CourseBuilder`, `HR_SIGNAL_LOST`, Ciclo Solar e Híbridos

- **ID:** `TASK-0013`
- **Spec origen:** [`CHG-0028`](../changes/CHG-0028-wave6-plan-a-ux-cohesion-and-last-mile-wiring.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0007`](../plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Crear `RowingLaunchSheet` (bioma, Ghost Pacer, ERG Zone Lock y FTP), exponer `CourseBuilderScreen` desde Explorar, conectar `skyPhase`/`ghostDeltaMeters` al viewport 3D, mostrar badge `HR_SIGNAL_LOST` y hitbox `>= 48 dp` en `Rowing3DHud`, y habilitar el lanzamiento/orquestación visible de sesiones híbridas (`CA-CHG-03`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingLaunchSheet.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DViewport.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingWorkoutScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `RowingLaunchSheet` permite elegir bioma, Ghost Pacer, ERG Zone Lock y FTP antes de iniciar remo 3D.
- [x] Botón `"+ Crear recorrido"` en Explorar abre `CourseBuilderScreen` y persiste recorridos creados.
- [x] `skyPhase` y `ghostDeltaMeters` conectados a `FilamentWorldController` sin asignaciones por frame.
- [x] Badge ámbar `HR_SIGNAL_LOST` visible en HUD y controles compactos con hitbox `>= 48 dp`.
- [x] Acción de lanzamiento de sesión híbrida conectada a `FitBudLiveRuntime`.
- [x] Build, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` con `0` errores.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
