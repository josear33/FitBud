# [TASK-0017] Plan B (B1) — Onboarding 60 s, Resumen Post-Entreno, Recuperación y Sweat Lock 3D

- **ID:** `TASK-0017`
- **Spec origen:** [`CHG-0029`](../changes/CHG-0029-wave7-plan-b-qol-usability-and-ergonomics.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)
- **Plan origen:** [`PLAN-0008`](../plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar el onboarding guiado en 3 pasos, el modal celebratorio post-entreno con tarjeta PNG compartible, la recuperación de borradores de sesión interrumpida y el bloqueo táctil anti-sudor (*Sweat Lock*) en `Rowing3DHud` (`CA-CHG-01`, `CA-CHG-02`, `CA-CHG-03`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/OnboardingFlowDialog.kt`
- `android/app/src/main/kotlin/com/fitbud/app/WorkoutSummarySheet.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt`
- `android/app/src/main/kotlin/com/fitbud/app/runtime/FitBudLiveRuntime.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `OnboardingFlowDialog` de 3 pasos se muestra solo cuando `onboardingCompleted == false` y no hay historial.
- [x] `WorkoutSummarySheet` celebra el cierre con métricas clave y botón de compartir PNG.
- [x] Recuperación de borrador (`<= 60 min`) ofrece reanudar o descartar.
- [x] *Sweat Lock* en `Rowing3DHud` se activa/desactiva por pulsación larga.
- [x] Build, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
