# [TASK-0010] Motores Puros Híbrido (Remo+Fuerza), ERG Zone Lock y Desafíos Offline (Ola 5B)

- **ID:** `TASK-0010`
- **Spec origen:** [`CHG-0027`](../changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md), [`DOM-0002`](../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md)
- **Plan origen:** [`PLAN-0006`](../plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar en `android/core/domain` los controladores deterministas `ErgZoneLockController` (media móvil `10 s`, histéresis `±3 bpm`, cooldown `15 s`, fallback `HR_SIGNAL_LOST`), `HybridWorkoutEngine` (auto-pausa `0 spm` con umbral `>= 95%` y retorno `>= 12 spm`) y `SeasonChallengeEngine` (`CA-CHG-01`, `CA-CHG-02`, `CA-CHG-03`, `CA-CHG-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/courses/ErgZoneLockController.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/programs/HybridWorkoutEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/analytics/SeasonChallengeEngine.kt`
- `android/core/domain/src/test/kotlin/com/fitbud/core/domain/Wave5bHybridAndZoneLockTest.kt`

### Fuera de alcance (no tocar)
- `android/feature/*`, `android/app/*`, `android/wear/*`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Implementación alineada al 100% con `CHG-0027` y `PLAN-0006`.
- [x] Cero dependencias Android en `core/domain`.
- [x] Sin logs de constantes vitales crudas.
- [x] Tests unitarios cubriendo histéresis, cooldown, pérdida de FC, transiciones híbridas y cálculo de desafíos contra `wave5-daily-coach-and-hybrid-vectors.json`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`
- **Comandos de verificación:**
  - `./gradlew :core:domain:test ktlintCheck detekt`
