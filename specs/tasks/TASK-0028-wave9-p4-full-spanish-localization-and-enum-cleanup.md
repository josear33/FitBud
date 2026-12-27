# [TASK-0028] Ola 9 (Fase 4) — Localización Completa al Español y Limpieza de Enums

- **ID:** `TASK-0028`
- **Spec origen:** [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0010`](../plans/PLAN-0010-wave9-ux-overhaul-all-four-phases.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Centralizar etiquetas en español en `FitBudDisplayLabels.kt` (`core:ui`) y eliminar toda fuga visible de enums crudos en inglés (`UPPER_BACK`, `KETTLEBELL`, `BEGINNER`, `ALPINE_LAKE`, `STRENGTH`, `ROWING`, `0x180D`, `measurement_data.csv`) en `app`, `strength-workout`, `rowing-workout`, `workout-history` y `device-discovery`.

---

## 2. Criterios de terminado

- [x] `FitBudDisplayLabels.kt` centraliza mapeo de equipo, modalidad, dificultad, escenario y formato numérico de series.
- [x] Cero ocurrencias visibles de `.primaryMuscle.name`, `.equipment.name`, `.difficulty.name`, `0x180D` o `measurement_data.csv` en UI.
- [x] `ktlintCheck`, `detekt`, `test`, `:app:assembleDebug`, `:wear:assembleDebug` y `validate-specs.ps1` en verde.
