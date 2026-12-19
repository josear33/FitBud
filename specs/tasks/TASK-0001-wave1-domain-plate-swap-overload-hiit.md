# [TASK-0001] Motores Puros de Fuerza Pro, HIIT e Integración de Datos (Ola 1)

- **ID:** `TASK-0001`
- **Spec origen:** [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`CHG-0020`](../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md)
- **Plan origen:** [`PLAN-0001`](../plans/PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar y testear en Kotlin JVM puro (`android/core/domain`) los motores `PlateCalculatorEngine`, `WarmupSetGenerator`, `ExerciseSwapEngine`, `ProgressiveOverloadAdvisor`, `HiitIntervalEngine` y los modelos `AudioCueEvent`/`AudioCoachPreferences`, junto con su persistencia en `android/core/data` (`SPEC-0003`, `CA-04`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/PlateCalculatorEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/StrengthProTools.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/hiit/HiitIntervalEngine.kt`
- `android/core/domain/src/test/kotlin/com/fitbud/core/domain/StrengthProAndHiitTest.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/preferences/AppPreferencesStore.kt`

### Fuera de alcance (no tocar)
- `android/feature/rowing-workout/**`
- `android/wear/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Implementación alineada al 100% con [`DOM-0003`](../domain/training-programs-and-strength-model.md) §3.8–§3.10 y [`PLAN-0001`](../plans/PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md).
- [x] Cero dependencias Android/Compose en `android/core/domain`.
- [x] Sin logs de datos biométricos sensibles ni pesos personales.
- [x] Tests unitarios pasando contra `plate-calculator-and-overload-vectors.json`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat :core:domain:test :core:data:test ktlintCheck detekt --no-daemon`
