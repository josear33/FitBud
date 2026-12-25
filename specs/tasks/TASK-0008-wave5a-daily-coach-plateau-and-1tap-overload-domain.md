# [TASK-0008] Motores Puros Coach Diario, Detector de Estancamiento y Sobrecarga 1-Tap (Ola 5A)

- **ID:** `TASK-0008`
- **Spec origen:** [`CHG-0026`](../changes/CHG-0026-wave5a-daily-coach-hud-density-hevy-aha-and-plateau.md), [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md)
- **Plan origen:** [`PLAN-0005`](../plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar y testear en `android/core/domain` y `android/core/data` la lógica pura de recomendación diaria (`DailyCoachEngine`), detección de estancamiento/deload (`PlateauDeloadEngine`), helper de sobrecarga 1-tap apoyado en `ProgressiveOverloadAdvisor` y la persistencia de `HudDensityMode` (`CA-CHG-01`, `CA-CHG-03`, `CA-CHG-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/analytics/DailyCoachEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/PlateauDeloadEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/StrengthProTools.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/preferences/AppPreferencesStore.kt`
- `android/core/domain/src/test/kotlin/com/fitbud/core/domain/analytics/DailyCoachAndPlateauTest.kt`

### Fuera de alcance (no tocar)
- `android/feature/*`, `android/app/*`, `android/wear/*`, `android/core/ble/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Implementación alineada al 100% con `CHG-0026` y `PLAN-0005`.
- [x] Sin lógica de negocio fuera de `core/domain` ni dependencias Android en motores puros.
- [x] Sin logs de datos biométricos sensibles ni hacks fuera de spec.
- [x] Cumplimiento de `ktlint` (líneas <= 120 chars) y `detekt` (`maxIssues: 0`).
- [x] Tests unitarios creados contra `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json` (sin puntos `.` en nombres entre *backticks*) y pasando.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `./gradlew :core:domain:test :core:data:test ktlintCheck detekt`
  - `pwsh -File tools/spec-validator/validate-specs.ps1`
