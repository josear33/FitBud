# [TASK-0011] Orquestación Híbrida en Vivo, Ciclo Solar 3D en Filament y Pantalla de Desafíos (Ola 5B)

- **ID:** `TASK-0011`
- **Spec origen:** [`CHG-0027`](../changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md)
- **Plan origen:** [`PLAN-0006`](../plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Integrar `ErgZoneLockController` y `DynamicSkyMoodController` en el módulo de remo 3D (interpolando uniformes reales de `sky_clouds.mat` y `water_pbr.mat` sin asignaciones por frame), orquestar `HybridWorkoutEngine` en `FitBudLiveRuntime` y crear `SeasonChallengesScreen` con tarjetas compartibles vía `ShareCardBitmapRenderer` (`CA-CHG-01` a `CA-CHG-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/DynamicSkyMoodController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/HorizonAndSkyController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FilamentWorldController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingSessionCoordinator.kt`
- `android/app/src/main/kotlin/com/fitbud/app/runtime/FitBudLiveRuntime.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/SeasonChallengesScreen.kt`
- `android/feature/rowing-workout/src/test/kotlin/com/fitbud/feature/rowingworkout/DynamicSkyMoodControllerTest.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/proform/*`, `android/core/ble/ftms/*`, `android/wear/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Implementación alineada al 100% con `CHG-0027` y `UI-0005` (cero asignaciones por frame en bucle 3D).
- [x] Fallback seguro `HR_SIGNAL_LOST` visible en HUD.
- [x] Tests de módulo, `ktlintCheck`, `detekt` y ensamblado debug pasando.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `./gradlew ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `pwsh -File tools/spec-validator/validate-specs.ps1`
