# [PLAN-0007] Plan Técnico Ola 6 — Plan A: Cohesión UX, Última Milla y Ergonomía

- **ID:** `PLAN-0007`
- **Spec origen:** [`CHG-0028`](../changes/CHG-0028-wave6-plan-a-ux-cohesion-and-last-mile-wiring.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Se ejecuta el Plan A completo en 4 tareas atómicas secuenciales sobre la arquitectura multi-módulo existente, sin añadir dependencias horizontales entre `feature/*` ni dependencias Android en `core/domain`, y reutilizando los motores ya verificados en las Olas 1–5 (`DailyCoachEngine`, `SeasonChallengeEngine`, `ErgZoneLockController`, `HybridWorkoutEngine`, `PlateauDeloadEngine`, `DynamicSkyMoodController`, `TcxWorkoutExporter` y `WeeklyAutoBackupWorker`).

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio | Propósito |
| --- | --- | --- | --- |
| `android/app` | `HomeDailyCoachCard.kt`, `FitBudApp.kt`, `MainActivity.kt`, `runtime/FitBudLiveRuntime.kt` | Modificar | A1: Home unificado, ruta a `SeasonChallengesScreen`, `.tcx` SAF, `WeeklyAutoBackupWorker` y puente de estado híbrido/3D. |
| `android/feature/rowing-workout` | `RowingLaunchSheet.kt`, `Rowing3DViewport.kt`, `Rowing3DHud.kt`, `RowingWorkoutScreen.kt` | Nuevo / Modificar | A2: Launch Sheet, `CourseBuilderScreen`, `skyPhase`/`ghostDeltaMeters`, badge `HR_SIGNAL_LOST` y hitbox `>= 48 dp`. |
| `android/feature/strength-workout` | `StrengthWorkoutScreen.kt`, `StrengthWorkoutModels.kt` | Modificar | A3: celdas táctiles `>= 48 dp` + `CompactWorkoutKeypad`, chips 1-tap con háptica y badges `PlateauDeloadEngine`. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt` | Modificar | A4: 3 sub-pestañas (`Resumen`, `Tendencias`, `Sesiones`), tarjeta expandible y enlace a Desafíos. |
| `android/feature/device-discovery` | `DeviceDiscoveryScreen.kt`, `UserProfileScreen.kt` | Modificar | A4: Cockpit de 3 Sensores y 4 sub-pestañas (`Cuenta`, `Cuerpo`, `Coach`, `Backups`). |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados: sin cambios de esquema (`CONT-WEAR-002`, `CONT-HIST-001`, `CONT-HEVY-CSV-001`).
- Protocolos implicados: [`PROTO-0001`](../protocols/ble-ftms/PROTO-0001-ble-ftms.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md).

---

## 4. Secuencia de implementación

1. `TASK-0012` — A1: Home unificado, acceso a Desafíos, `.tcx` SAF y `WeeklyAutoBackupWorker`.
2. `TASK-0013` — A2: `RowingLaunchSheet`, `CourseBuilderScreen` en Explorar, `skyPhase`/`ghostPacer` en 3D, `HR_SIGNAL_LOST` en HUD y sesiones híbridas.
3. `TASK-0014` — A3: Ergonomía táctil de Fuerza Pro (`>= 48 dp`, keypad unificado, háptica 1-tap y badges `PlateauDeloadEngine`).
4. `TASK-0015` — A4: Sub-tabs en Historial y Perfil + Cockpit de 3 Sensores en Dispositivos.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Límites estrictos de `detekt` (`LongMethod`, `LongParameterList`, `TooManyFunctions`) en pantallas grandes (`FitBudApp.kt`, `UserProfileScreen.kt`, `StrengthWorkoutScreen.kt`). — **Mitigación:** Extraer sub-composables pequeños (`<= 60` líneas) y agrupar callbacks/estado en `data class`.
- **Riesgo:** Cambios de firma en `Rowing3DViewport` / `RowingWorkoutScreen` rompiendo previews o tests existentes. — **Mitigación:** Añadir parámetros nuevos con valores por defecto retrocompatibles.
- **Riesgo:** Pérdida de estado al rotar pantalla al usar sub-pestañas o modales. — **Mitigación:** Usar `rememberSaveable` para la pestaña seleccionada en Historial y Perfil.

---

## 6. Estrategia de verificación

- Quality gate Gradle tras cada tarea: `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon` (y `:wear:assembleDebug` en cierre final).
- Validador SDD tras cada tarea: `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1` (`0` errores, `0` warnings).
