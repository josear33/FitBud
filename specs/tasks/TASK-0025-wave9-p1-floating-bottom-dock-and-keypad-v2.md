# [TASK-0025] Ola 9 (Fase 1) — Dock Inferior Flotante (Opción A) y Keypad v2

- **ID:** `TASK-0025`
- **Spec origen:** [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0010`](../plans/PLAN-0010-wave9-ux-overhaul-all-four-phases.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar `KineticFloatingBottomDock` en `KineticRibbonScaffold` (reservando `KineticThumbRail` solo para Remo 3D), actualizar `RootTab` a etiquetas completas, añadir `showBackButton` a `FitBudTopBar`, corregir `MÁX 0` en `MetricBarChart`, añadir `formatHumanDuration` y rediseñar `CompactWorkoutKeypad` v2 con entrada numérica directa.

---

## 2. Criterios de terminado

- [x] `KineticFloatingBottomDock` con `Inicio`, `Entrenar`, `Salud`, `Ajustes` completos y clearance inferior en `KineticRibbonScaffold`.
- [x] `LocalHasTopCornerRail` evita padding lateral innecesario cuando no hay rail en esquina superior.
- [x] `CompactWorkoutKeypad` v2 incluye teclado numérico directo, borrado opcional de serie y etiquetas `Calent. / Normal / Drop / Fallo`.
- [x] `FitBudTopBar(showBackButton = false)` soportado y `formatHumanDuration` añadido.
