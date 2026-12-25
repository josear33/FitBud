# [TASK-0016] Plan B — Motores Puros QoL, `QolPreferencesStore` y `FitBudHaptics`

- **ID:** `TASK-0016`
- **Spec origen:** [`CHG-0029`](../changes/CHG-0029-wave7-plan-b-qol-usability-and-ergonomics.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md)
- **Plan origen:** [`PLAN-0008`](../plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Crear los motores puros `SupersetFocusEngine`, `DaylightThemeResolver` y `SessionRecoveryEvaluator`, el store persistente `QolPreferencesStore` y el helper unificado `FitBudHaptics` junto con tests unitarios (`CA-CHG-02`, `CA-CHG-04`, `CA-CHG-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/qol/QolEngines.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/preferences/QolPreferencesStore.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/FitBudHaptics.kt`
- `android/core/domain/src/test/kotlin/com/fitbud/core/domain/qol/QolEnginesTest.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/*`, `android/wear/*`, `android/shaders/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Cero dependencias Android en `core/domain`.
- [x] `QolPreferencesStore` encapsula onboarding, toggles QoL, defaults por ejercicio y borrador de sesión sin PII.
- [x] Tests deterministas de `SupersetFocusEngine`, `DaylightThemeResolver` y `SessionRecoveryEvaluator` pasando.
- [x] `ktlintCheck`, `detekt`, tests y `validate-specs.ps1` en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A (motores puros deterministas)
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  - `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`
