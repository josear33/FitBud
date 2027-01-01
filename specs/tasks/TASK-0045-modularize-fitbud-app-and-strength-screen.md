# [TASK-0045] Modularización de `StrengthWorkoutScreen.kt` y `FitBudApp.kt`

- **ID:** `TASK-0045`
- **Spec origen:** [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md)
- **Plan origen:** [`PLAN-0014`](../plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Dividir `StrengthWorkoutScreen.kt` en 3 archivos cohesivos (`StrengthWorkoutScreen.kt`, `StrengthSetComponents.kt`, `StrengthExerciseCatalogUi.kt`) y `FitBudApp.kt` en 4 archivos cohesivos (`FitBudApp.kt`, `FitBudHomeTab.kt`, `FitBudExploreTab.kt`, `FitBudWorkoutOverlays.kt`) sin cambiar comportamiento funcional (`CA-CHG35-02`).

---

## 2. Criterios de terminado (Definition of Done)

- [x] `StrengthWorkoutScreen.kt` dividido en 3 archivos limpios cumpliendo `ktlint` y `detekt`.
- [x] `FitBudApp.kt` dividido en 4 archivos limpios cumpliendo `ktlint` y `detekt`.
- [x] Todos los tests unitarios y compilaciones debug pasan sin errores.
