# [PLAN-0004] Plan Técnico Ola 4 — Wear OS Interactivo v2, Backup Automático Semanal y Exportación .tcx/.fit

- **ID:** `PLAN-0004`
- **Spec origen:** [`CHG-0023`](../changes/CHG-0023-wave4-interactive-wearos-v2-autobackup-and-fit-export.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Ampliar el protocolo bidireccional Data Layer (`/fitbud/v2/*`, [`CONT-WEAR-002`](../contracts/wearos-telemetry-v2.schema.json)) manteniendo compatibilidad total con `v1` para que `android/wear` muestre ejercicio activo, permita completar series, ajustar descansos y recibir alertas hápticas `5 s`; añadir además un trabajador periódico semanal `WorkManager` para backups SAF/Drive y exportadores locales `.tcx` y `.fit`.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/wearable` | `WearDataLayerContractV2.kt`, `WearInteractiveBridge.kt` | `Nuevo` | Serialización `v2` (`ActiveExerciseState`, `CompleteSetAction`, `RestTimerEvent`, `BlockChangeAlert`). |
| `android/wear` | `WearMainActivity.kt`, `WearActiveWorkoutUi.kt`, `FitBudQuickTileService.kt` | `Modificar` / `Nuevo` | Controles interactivos `✓`, `+15s`/`Saltar`, háptica `VibrationEffect` y Wear Tile. |
| `android/core/data` | `backup/WeeklyAutoBackupWorker.kt`, `export/TcxWorkoutExporter.kt`, `export/FitWorkoutExporter.kt` | `Nuevo` | Backup semanal `WorkManager` hacia SAF/Drive y exportación estándar cardio. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt` | `Modificar` | Selector de exportación `.tcx` / `.fit` por sesión vía SAF `CreateDocument`. |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: [`wearos-telemetry-v2.schema.json`](../contracts/wearos-telemetry-v2.schema.json) (`CONT-WEAR-002`) y [`wearos-telemetry-v1.schema.json`](../contracts/wearos-telemetry-v1.schema.json).
- Protocolos implicados: [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md) (`v2.0.0`) y [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md) (`v1.3.0`).

---

## 4. Secuencia de implementación

1. Implementar modelos/codecs JSON `v2` en `android/core/wearable` validados contra `wearos-v2-interactive-vectors.json` + UI interactiva y Tile en `android/wear` (`TASK-0006`).
2. Implementar `WeeklyAutoBackupWorker` (`WorkManager`) y exportadores `TcxWorkoutExporter` / `FitWorkoutExporter` en `android/core/data` conectados a `workout-history` (`TASK-0006`).

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Rebase del límite `100 KB` de `MessageClient` en Wear OS — **Mitigación:** Mensajes atómicos `v2` de un único objeto compacto `< 1 KB` sin incluir arrays históricos completos.
- **Riesgo:** Revocación externa de permisos SAF antes del backup semanal — **Mitigación:** Capturar `SecurityException`, registrar estado `NEEDS_REAUTH` en UI sin crashear y reencolar al recuperar permiso.

---

## 6. Estrategia de verificación

- Validación de contrato de todos los payloads en `verification/fixtures/wearos-pixel-watch/wearos-v2-interactive-vectors.json`.
- Tests unitarios deterministas de `TcxWorkoutExporter` (esquema XML, orden cronológico UTC, totales exactos) y compilación conjunta `:app:assembleDebug` + `:wear:assembleDebug`.
