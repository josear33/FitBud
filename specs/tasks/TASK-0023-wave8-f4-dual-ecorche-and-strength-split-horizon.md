# [TASK-0023] Ola 8 (Fase 4) — Ecorché Dual Anterior/Posterior y Fuerza *Split-Horizon*

- **ID:** `TASK-0023`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0009`](../plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Actualizar `MuscleHeatmapCanvas.kt` al ecorché dual Anterior + Posterior (acero azulado + Fresnel cian + calor térmico coral), añadir `StrengthSplitHorizonStage.kt` (hilo de ejercicios + anillo coral de descanso 60 BPM) y cinta contextual en `StrengthWorkoutScreen.kt`, adaptando sheets y `HiitTimerScreen.kt`.

---

## 2. Criterios de terminado

- [x] `DualMuscleEcorcheCanvas` anima suavemente intensidad muscular en ambas vistas (sin tendones/fascias).
- [x] `StrengthWorkoutScreen.kt` muestra hilo de ejercicios, escenario muscular dual + anillo coral y cinta contextual (`+ Serie`, `Notas`, `Listo`).
- [x] `CompactWorkoutKeypad`, `PlateCalculatorSheet`, `StrengthProSheets` y `HiitTimerScreen` adoptan tokens Kinetic Ribbon.
- [x] Gates Gradle y `validate-specs.ps1` en verde.
