# [PLAN-0006] Plan Técnico Ola 5B — Híbridos Guiados, ERG Zone Lock, Clima Dinámico 3D y Desafíos Offline

- **ID:** `PLAN-0006`
- **Spec origen:** [`CHG-0027`](../changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Se implementan tres motores puros en `android/core/domain` (`ErgZoneLockController`, `HybridWorkoutEngine`, `SeasonChallengeEngine`) y un controlador visual sin asignaciones por frame (`DynamicSkyMoodController`) en `android/feature/rowing-workout/engine3d/` que interpola los parámetros ya compilados en `sky_clouds.mat` y `water_pbr.mat` junto con `HorizonAndSkyController` y `FilamentWorldController`. `ErgZoneLockController` consume FC fusionada de `SensorFusionEngine` y genera ajustes regulados sobre `CourseResistanceController`.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/courses/ErgZoneLockController.kt` | `Nuevo` | Control de resistencia por zona de FC con media móvil `10 s`, histéresis `±3 bpm`, cooldown `15 s` y fallback `HR_SIGNAL_LOST` |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/programs/HybridWorkoutEngine.kt` | `Nuevo` | Máquina de estados Remo ↔ Fuerza con auto-pausa `0 spm` (`>= 95%` del bloque) y retorno `>= 12 spm` |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/analytics/SeasonChallengeEngine.kt` | `Nuevo` | Evaluación offline de retos mensuales contra `WorkoutSessionEntity` |
| `android/feature/rowing-workout` | `src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/DynamicSkyMoodController.kt` | `Nuevo` | Interpolación de uniformes de `sky_clouds.mat` y `water_pbr.mat` por fase de sesión |
| `android/feature/rowing-workout` | `src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/HorizonAndSkyController.kt` | `Modificar` | Exponer actualización de uniformes de cielo sin asignaciones por frame |
| `android/feature/rowing-workout` | `src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FilamentWorldController.kt` | `Modificar` | Conectar `DynamicSkyMoodController` con agua, cielo y luz direccional |
| `android/feature/rowing-workout` | `src/main/kotlin/com/fitbud/feature/rowingworkout/RowingSessionCoordinator.kt` | `Modificar` | Conectar `ErgZoneLockController` y estados de fase hacia el motor 3D |
| `android/app` | `src/main/kotlin/com/fitbud/app/runtime/FitBudLiveRuntime.kt` | `Modificar` | Orquestar transiciones de `HybridWorkoutEngine` entre Remo 3D, Fuerza y `AudioCueEngine` |
| `android/feature/workout-history` | `src/main/kotlin/com/fitbud/feature/workouthistory/SeasonChallengesScreen.kt` | `Nuevo` | Vista de retos mensuales y tarjeta exportable vía `ShareCardBitmapRenderer` |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: Sin cambios incompatibles; reutiliza [`CONT-HIST-001`](../contracts/history-export-v1.schema.json).
- Protocolos en `specs/protocols/` implicados: [`PROTO-0001`](../protocols/ble-ftms/PROTO-0001-ble-ftms.md), [`PROTO-0002`](../protocols/ble-ftms/PROTO-0002-proform-sport-rl.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md).

---

## 4. Secuencia de implementación

1. Verificar cierre de `TASK-0003` (banda HRM `0x180D`) y `TASK-0006` (Wear OS interactivo `v2`).
2. Implementar `ErgZoneLockController`, `HybridWorkoutEngine` y `SeasonChallengeEngine` en `core/domain` y probarlos contra `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`.
3. Integrar `ErgZoneLockController` en `RowingSessionCoordinator.kt` y exponer control/estado `HR_SIGNAL_LOST` en `Rowing3DHud.kt`.
4. Implementar `DynamicSkyMoodController` en `engine3d/` conectado a `HorizonAndSkyController.kt` y `FilamentWorldController.kt`.
5. Orquestar flujo híbrido en `FitBudLiveRuntime.kt` y crear `SeasonChallengesScreen.kt` reutilizando `ShareCardBitmapRenderer`.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Oscilaciones bruscas de resistencia BLE por picos de FC. — **Mitigación:** Media móvil `10 s`, histéresis `±3 bpm` y cooldown estricto `15 s`.
- **Riesgo:** Falsas transiciones en sesiones híbridas durante pausas cortas. — **Mitigación:** Exigir `>= 95%` del bloque antes de activar transición automática por `0 spm`.
- **Riesgo:** Presión de GC en renderizado 3D. — **Mitigación:** Reutilizar arrays/objetos `FloatArray(3)` prealocados dentro de `DynamicSkyMoodController`.

---

## 6. Estrategia de verificación

- Tests unitarios y de dominio (`core/domain`): `./gradlew :core:domain:test` validando vectores de `wave5-daily-coach-and-hybrid-vectors.json`.
- Tests de motor 3D y feature: `./gradlew :feature:rowing-workout:test :feature:workout-history:test :app:testDebugUnitTest`.
- Calidad y build: `./gradlew ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
- Validación SDD: `pwsh -File tools/spec-validator/validate-specs.ps1`.
