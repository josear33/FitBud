# [TASK-0030] Ola 10 (Fase 2) — Pantallas Raíz 01 Inicio (Cuaderno Diario y Bento) y 02 Entrenar (Patchbay y Cartuchos)

- **ID:** `TASK-0030`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Rediseñar e integrar en `android/app` las vistas **`01 · INICIO`** y **`02 · ENTRENAR`** junto con la hoja rápida del botón `+` de `MeridianFieldDock` (`RF-MER-05..07`, `CA-MER-02`, `CA-MER-03`), conectando todos los flujos reales de `FitBudLiveRuntime` sin alterar la lógica de dominio.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeKineticSections.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeDailyCoachCard.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeMonthlyCalendar.kt`
- `android/app/src/main/kotlin/com/fitbud/app/WorkoutPlanEditorScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/OnboardingFlowDialog.kt`

### Fuera de alcance (no tocar)
- `android/core/domain/**`, `android/core/ble/**`, `android/core/wearable/**`
- `android/feature/rowing-workout/**/engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `android/shaders/**`, `android/app/src/main/assets/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `01 · INICIO` presenta cabecera `FITBUD // 01 · CUADERNO DIARIO`, módulo héroe `pineInk` de biodisponibilidad con barra altimétrica rayada y 3 celdas (`Sueño | VFC | FC Reposo`), pase troquelado `MeridianPerforatedTicket` para AI Coach y fila **Bento asimétrica de 2 columnas** (tarjeta `REMO 3D` con retículas + matriz mensual perforada de 7 columnas con código cromático Fuerza / Remo / Doble / Hoy).
- [x] `02 · ENTRENAR` utiliza `MeridianMechanicalSwitch` (`RUTINAS | REMO 3D | EQUIPOS`), consola *Patchbay* BLE (`pineInk`) con estado honesto en vivo, cartuchos numerados con lomo vertical (`01`, `02`), barra rayada y tecla `▶` de inicio inmediato, más tarjeta panorámica de expedición Remo 3D.
- [x] La tecla `+` de `MeridianFieldDock` despliega una hoja *Meridian* de lanzamiento rápido (Fuerza libre, Remo 3D, HIIT o Nuevo plan).
- [x] Cero solapes con `ActiveSessionMiniBanner` ni con barras del sistema (`WindowInsets.safeDrawing`).

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A.
- **Comandos de verificación:**
  - `.\gradlew.bat :app:testDebugUnitTest ktlintCheck detekt --no-daemon`
