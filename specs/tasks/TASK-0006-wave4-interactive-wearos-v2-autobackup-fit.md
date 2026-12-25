# [TASK-0006] Wear OS Interactivo v2, Tile, Backup Semanal WorkManager y Exportación .tcx/.fit (Ola 4)

- **ID:** `TASK-0006`
- **Spec origen:** [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`CONT-WEAR-002`](../contracts/wearos-telemetry-v2.schema.json)
- **Plan origen:** [`PLAN-0004`](../plans/PLAN-0004-wave4-interactive-wearos-v2-and-portability.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar los contratos interactivos Wear OS `v2` (`/fitbud/v2/*`), `FitBudQuickTileService`, alertas hápticas en `android/wear`, el trabajador periódico semanal `WeeklyAutoBackupWorker` y los exportadores `.tcx` / `.fit` vía SAF (`CA-06`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/wearable/src/main/kotlin/com/fitbud/core/wearable/WearDataLayerContractV2.kt`
- `android/wear/src/main/kotlin/com/fitbud/wear/WearMainActivity.kt`
- `android/wear/src/main/kotlin/com/fitbud/wear/FitBudQuickTileService.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/backup/WeeklyAutoBackupWorker.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/export/TcxWorkoutExporter.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`

### Fuera de alcance (no tocar)
- `android/feature/rowing-workout/engine3d/**`
- `android/core/ble/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Retrocompatibilidad completa con paquetes `v1` (`wearos-telemetry-v1.schema.json`).
- [x] Payloads `v2` validados contra `wearos-v2-interactive-vectors.json` (`< 100 KB`).
- [x] Exportación `.tcx`/`.fit` y backup semanal respetando `WindowInsets`, SAF y privacidad `CONST-0001`.
- [x] Build exitoso de `:app:assembleDebug` y `:wear:assembleDebug`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/wearos-pixel-watch/wearos-v2-interactive-vectors.json`, `verification/fixtures/google-integrations/ai-workout-export-sample.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`
