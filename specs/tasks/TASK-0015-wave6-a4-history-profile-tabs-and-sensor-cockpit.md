# [TASK-0015] Plan A (A4) — Sub-pestañas en Historial/Perfil y Cockpit de 3 Sensores en Dispositivos

- **ID:** `TASK-0015`
- **Spec origen:** [`CHG-0028`](../changes/CHG-0028-wave6-plan-a-ux-cohesion-and-last-mile-wiring.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md)
- **Plan origen:** [`PLAN-0007`](../plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Reorganizar **Historial** en 3 sub-pestañas (`Resumen`, `Tendencias`, `Sesiones` con tarjetas expandibles y enlace a Desafíos), añadir el **Cockpit de 3 Sensores** con prioridad explícita de FC en **Dispositivos**, y segmentar **Perfil** en 4 sub-pestañas (`Cuenta`, `Cuerpo`, `Coach`, `Backups` con estado del respaldo semanal automático) (`CA-CHG-06`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryScreen.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/UserProfileScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] **Historial** segmentado en `Resumen`, `Tendencias` y `Sesiones` con acceso a `SeasonChallengesScreen` y detalle expandible por sesión.
- [x] **Dispositivos** muestra el Cockpit de 3 Sensores (`Máquina BLE`, `Banda HRM`, `Reloj Wear OS`) con prioridad de FC.
- [x] **Perfil** segmentado en `Cuenta`, `Cuerpo`, `Coach` y `Backups` (incluyendo estado de respaldo semanal automático).
- [x] Build final `:app:assembleDebug` + `:wear:assembleDebug`, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` con `0` errores.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
