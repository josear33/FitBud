# [TASK-0032] Ola 10 (Fase 4) — 04 Progreso (Bio-Atlas y Curva Topográfica), Perfil y Tarjeta Compartible

- **ID:** `TASK-0032`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Adaptar **`04 · PROGRESO`** (`WorkoutHistoryScreen.kt`), las gráficas de `FitBudCharts.kt`, la tarjeta exportable `ShareCardBitmapRenderer.kt` y las pantallas de **`PERFIL` / `EQUIPOS`** (`UserProfileScreen.kt`, `DeviceDiscoveryScreen.kt`) al lenguaje **FitBud Meridian**, preservando íntegramente la jerarquía de información aprobada en *Progreso* (`RF-MER-09`, `CA-MER-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/FitBudCharts.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/ShareCardBitmapRenderer.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/HevyImportAhaModal.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/SeasonChallengesScreen.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/UserProfileScreen.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/WorkoutSummarySheet.kt`

### Fuera de alcance (no tocar)
- `android/core/domain/**`, `android/core/ble/**`, `android/core/wearable/**`
- `android/feature/rowing-workout/**`, `android/shaders/**`, `android/app/src/main/assets/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `04 · PROGRESO` presenta cabecera `FITBUD // 04 · TELEMETRÍA & CUERPO`, selector `1 MES ▾`, botón compartir, interruptor mecánico `RESUMEN | CUERPO | SESIONES`, módulo `BALANCE MENSUAL` (`pineInk` + sello `electricLichen` + 3 celdas `Volumen | Sesiones | Remo 3D`), `ATLAS BIOMECÁNICO` dual en porcelana con barra rayada `EMPUJE % / TRACCIÓN %` y sellos por músculo, y `CURVA DE CARGA SEMANAL` en `glacierFjord` con área rayada a 45° y etiqueta de pico en `signalPersimmon`.
- [x] Cero pilas de 3 filas de filtros rectangulares y cero ejes/escalas degenerados (`MÁX 1 kg`, `P1..P5`).
- [x] `PERFIL` y `EQUIPOS` emplean módulos `MeridianFieldModule`, selector mecánico `Métrico | Imperial` y feedback modal breve (`ActionFeedbackNotice`) al guardar perfil, importar CSV de Hevy o sincronizar Health Connect / Drive.
- [x] `ShareCardBitmapRenderer.kt` genera la tarjeta PNG compartible con paleta y tipografía *Meridian* sin PII sensible.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/hevy/hevy_workouts_edge_cases.csv`, `verification/fixtures/google-integrations/ai-workout-export-sample.json`
- **Comandos de verificación:**
  - `.\gradlew.bat :feature:workout-history:testDebugUnitTest :feature:device-discovery:testDebugUnitTest ktlintCheck detekt --no-daemon`
