# [TASK-0012] Plan A (A1) — Inicio Unificado, Desafíos, `.tcx` SAF y Backup Semanal

- **ID:** `TASK-0012`
- **Spec origen:** [`CHG-0028`](../changes/CHG-0028-wave6-plan-a-ux-cohesion-and-last-mile-wiring.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md)
- **Plan origen:** [`PLAN-0007`](../plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Unificar la tarjeta protagonista de Coach Diario en Inicio (integrando *Readiness* y eliminando la recomendación duplicada), compactar conectividad, enlazar `SeasonChallengesScreen` con compartición PNG, conectar la exportación `.tcx` vía SAF en `MainActivity` y programar/cancelar `WeeklyAutoBackupWorker` desde `FitBudLiveRuntime` (`CA-CHG-01`, `CA-CHG-02`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/HomeDailyCoachCard.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/app/src/main/kotlin/com/fitbud/app/MainActivity.kt`
- `android/app/src/main/kotlin/com/fitbud/app/runtime/FitBudLiveRuntime.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `HomeDailyCoachCard` unifica Coach Diario + *Readiness* + acción secundaria `"Cambiar sugerencia"`.
- [x] Acceso directo a `SeasonChallengesScreen` desde Inicio con compartición PNG vía `FileProvider`.
- [x] Exportación `.tcx` conectada vía SAF (`CreateDocument`) usando `TcxWorkoutExporter` sin PII.
- [x] `WeeklyAutoBackupWorker` se programa/cancela al alternar el auto-backup de Drive.
- [x] Build, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` con `0` errores.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
