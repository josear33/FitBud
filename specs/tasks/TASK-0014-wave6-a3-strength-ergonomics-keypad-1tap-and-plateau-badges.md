# [TASK-0014] Plan A (A3) — Ergonomía Fuerza Pro: Celdas Táctiles `>= 48 dp`, 1-Tap Háptico y Badges Plateau/Deload

- **ID:** `TASK-0014`
- **Spec origen:** [`CHG-0028`](../changes/CHG-0028-wave6-plan-a-ux-cohesion-and-last-mile-wiring.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md)
- **Plan origen:** [`PLAN-0007`](../plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Unificar la entrada numérica en `StrengthWorkoutScreen` mediante celdas táctiles `>= 48 dp` que abren `CompactWorkoutKeypad` (evitando el teclado completo del sistema), elevar los chips `= Igualar` / `+ Progresar` a `>= 48 dp` con háptica y visibilizar badges accionables de `PlateauDeloadEngine` en la cabecera del ejercicio (`CA-CHG-04`, `CA-CHG-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutModels.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Peso y repeticiones usan celdas táctiles `>= 48 dp` enlazadas a `CompactWorkoutKeypad`.
- [x] Chips `= Igualar` y `+ Progresar` cumplen `>= 48 dp` con feedback háptico.
- [x] Badges de `PLATEAU_DETECTED` / `DELOAD_RECOMMENDED` visibles y accionables (`Swap` o `-10%` carga).
- [x] Build, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` con `0` errores.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
