# [TASK-0018] Plan B (B2) — Swipe + Undo, Superseries, Historial Inline, Botones Volumen y Hápticos Wear OS

- **ID:** `TASK-0018`
- **Spec origen:** [`CHG-0029`](../changes/CHG-0029-wave7-plan-b-qol-usability-and-ergonomics.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md)
- **Plan origen:** [`PLAN-0008`](../plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Añadir gestos horizontales *Swipe-to-Complete* / *Swipe-to-Delete* con *Undo*, auto-avance de foco en superseries, diálogo inline de historial rápido por ejercicio, control opcional mediante botones físicos de volumen y patrones hápticos diferenciados en Wear OS (`CA-CHG-04`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthSessionCoordinator.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/MainActivity.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/wear/src/main/kotlin/com/fitbud/wear/WearMainActivity.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] *Swipe* derecha completa la serie con háptica; *swipe* izquierda elimina con banner *Undo*.
- [x] Superseries alternan automáticamente el foco/scroll al compañero pendiente.
- [x] Tocar el nombre del ejercicio muestra historial rápido (últimas sesiones y 1RM estimado).
- [x] Botones físicos de volumen (cuando están activados) controlan resistencia/siguiente serie.
- [x] Wear OS ejecuta patrones hápticos diferenciados (`createWaveform`).
- [x] Build `:app:assembleDebug` y `:wear:assembleDebug`, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
