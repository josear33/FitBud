# [TASK-0009] UI Home Coach Diario, Densidad HUD 3D, Fuerza 1-Tap y Modal Hevy Aha! Moment (Ola 5A)

- **ID:** `TASK-0009`
- **Spec origen:** [`CHG-0026`](../changes/CHG-0026-wave5a-daily-coach-hud-density-hevy-aha-and-plateau.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)
- **Plan origen:** [`PLAN-0005`](../plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Conectar en Compose la tarjeta protagonista `HomeDailyCoachCard`, el selector de densidad `IMMERSIVE / STANDARD / PRO` en `Rowing3DHud`, los controles rápidos `Ghost Previous Set + 1-Tap` en `StrengthWorkoutScreen` y el modal inmediato `HevyImportAhaModal` tras importar CSV (`CA-CHG-02`, `CA-CHG-03`, `CA-CHG-04`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/HomeDailyCoachCard.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/HevyImportAhaModal.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Implementación alineada al 100% con `CHG-0026` y tokens reales de `FitBudColors` / `FitBudDimens` / `FitBudIcons` (`UI-0002`).
- [x] Composables `<= 60` líneas, `WindowInsets.safeDrawing` / `statusBarsPadding()` respetados.
- [x] Sin lógica de negocio en composables (delegada en `core/domain`).
- [x] Sin logs de datos biométricos sensibles.
- [x] Compilación, `ktlintCheck`, `detekt` y tests en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `./gradlew ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
