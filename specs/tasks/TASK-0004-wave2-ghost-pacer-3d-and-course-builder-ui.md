# [TASK-0004] Ghost Pacer 3D en Filament, Editor Visual de Recorridos y Calibración FTP (Ola 2)

- **ID:** `TASK-0004`
- **Spec origen:** [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0002`](../plans/PLAN-0002-wave2-ghost-pacer-ftp-course-builder-and-hrm.md)
- **Estado:** `Todo`

---

## 1. Objetivo atómico

Renderizar el bote fantasma en carril paralelo dentro de `FilamentWorldController` con cero asignaciones en `onFrame`, añadir la píldora delta + zona `P1–P5` al HUD (`UI-0004` `v2.1.0`) e incorporar `CourseBuilderScreen` y flujos Test 2000m/Ramp en `rowing-workout` (`CA-04`, `CA-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/CourseBuilderScreen.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FilamentWorldController.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingSessionCoordinator.kt`
- `android/feature/rowing-workout/src/test/kotlin/com/fitbud/feature/rowingworkout/Rowing3DEngineTest.kt`

### Fuera de alcance (no tocar)
- `android/feature/strength-workout/**`
- `android/wear/**`

---

## 3. Criterios de terminado (Definition of Done)

- [ ] `Rowing3DHud` mantiene presupuesto `<= 22 %` (*portrait*) / `<= 26 %` (*landscape*) sin bloquear *drag-to-look*.
- [ ] `FilamentWorldController` posiciona al bote fantasma reutilizando buffers preasignados (0 GC).
- [ ] `CourseBuilder` persiste recorridos validados en `AppPreferencesStore`.
- [ ] `Rowing3DEngineTest` y Quality Gates pasando al 100 %.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/ghost-pacer-and-ftp-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat :feature:rowing-workout:test ktlintCheck detekt :app:assembleDebug --no-daemon`
