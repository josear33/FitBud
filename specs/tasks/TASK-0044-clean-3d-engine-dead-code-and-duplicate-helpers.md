# [TASK-0044] Limpieza de Código Muerto en Motor 3D, Fuerza y Helpers Duplicados

- **ID:** `TASK-0044`
- **Spec origen:** [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0014`](../plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Eliminar `buildLowPolyCloudRingMesh` (y helpers huérfanos), `modelLoader` de `FilamentWorldDeps`, `computeDominantMuscleSets` y `ExerciseCatalogSection`, actualizar `Rowing3DEngineTest.kt` y delegar `muscleLabel`/`equipmentLabel` en `muscleLabelEs`/`equipmentLabelEs` de `core/ui` (`CA-CHG35-01`).

---

## 2. Criterios de terminado (Definition of Done)

- [x] Eliminada `buildLowPolyCloudRingMesh` y actualizado `Rowing3DEngineTest.kt`.
- [x] Retirado `modelLoader` de `FilamentWorldDeps` y llamadas innecesarias.
- [x] Eliminadas `computeDominantMuscleSets` y `ExerciseCatalogSection`.
- [x] Eliminados los `when` duplicados de `muscleLabel`/`equipmentLabel` en `StrengthWorkoutScreen.kt`.
