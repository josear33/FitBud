# [TASK-0021] Ola 8 (Fase 2) — `KineticThumbRail`, `KineticRibbonScaffold` y Navegación Raíz

- **ID:** `TASK-0021`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0009`](../plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Crear `KineticThumbRail`, `KineticGlassCard` y `KineticRibbonScaffold` (con *safe-zone padding* de `62.dp`) y migrar `FitBudApp.kt` eliminando completamente `NavigationBar` inferior a favor de los 4 nodos fijos (`Inicio`, `Entrenamiento`, `Salud`, `Configuración`).

---

## 2. Criterios de terminado

- [x] `KineticThumbRail.kt` implementado con soporte `RIGHT`/`LEFT`, `>= 48.dp` táctil, háptica y micro-escala `0.94f`.
- [x] Cero referencias residuales a `NavigationBar` en `android/`.
- [x] `RootTab` migrado a `HOME`, `TRAIN`, `HEALTH`, `SETTINGS` con `SettingsHubScreen` (`Perfil` / `Dispositivos`).
- [x] Gates Gradle y `validate-specs.ps1` en verde.
