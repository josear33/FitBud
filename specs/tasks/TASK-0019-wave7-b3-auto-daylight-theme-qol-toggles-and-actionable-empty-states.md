# [TASK-0019] Plan B (B3) — Auto-Tema Día, Toggles QoL en Perfil y Estados Vacíos Accionables

- **ID:** `TASK-0019`
- **Spec origen:** [`CHG-0029`](../changes/CHG-0029-wave7-plan-b-qol-usability-and-ergonomics.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0001`](../ui/navigation-and-design-system.md)
- **Plan origen:** [`PLAN-0008`](../plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Aplicar el cambio automático a Tema Día (`07:00–19:00`) en `MainActivity`, añadir tarjeta de toggles QoL en `UserProfileScreen` y convertir los estados vacíos de Historial, Dispositivos y Planes guardados en tarjetas accionables con CTAs `>= 48 dp` (`CA-CHG-05`, `CA-CHG-06`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/MainActivity.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/UserProfileScreen.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryScreen.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `MainActivity` aplica `DaylightThemeResolver` cuando `autoDaylightThemeEnabled` está activo.
- [x] `UserProfileScreen` muestra toggles de `Tema Día automático` y `Botones de volumen`.
- [x] Historial, Dispositivos y Planes guardados vacíos muestran CTAs `>= 48 dp`.
- [x] Build final `:app:assembleDebug` + `:wear:assembleDebug`, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
