# [TASK-0043] Purga de Componentes UI Heredados Muertos y Toggle Sin Efecto del Rail

- **ID:** `TASK-0043`
- **Spec origen:** [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0014`](../plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Eliminar `ReadinessBadgeCard.kt`, el código muerto de `KineticThumbRail.kt`, `FitBudComponents.kt`, `FitBudDisplayLabels.kt`, `MuscleHeatmapCanvas.kt` (`bustOnly`), tokens obsoletos de `FitBudTheme.kt`, la llamada no-op `.kineticRailTopSafePadding()` en `FitBudCharts.kt` y el interruptor sin efecto `"Cinta rápida de Remo 3D a la izquierda"` (`CA-CHG35-01`).

---

## 2. Criterios de terminado (Definition of Done)

- [x] Eliminado `ReadinessBadgeCard.kt`.
- [x] Purgados `KineticThumbRail`, `KineticFloatingBottomDock`, `LocalKineticRailSide`, `LocalHasTopCornerRail`, `kineticRailTopSafePadding`, `KineticRailSide`.
- [x] Purgados `techGridBackground`, `SciFiHudBackground`, `HudPanel`, `HeartRateZonePill`, `formatHumanDuration` (si 0 usos), `bustOnly` y tokens muertos verificados de `FitBudTheme.kt`.
- [x] Retirado el toggle del rail en `UserProfileScreen.kt` y parámetros muertos `railSide` / `isRailOnLeft` / `onToggleRailSide` sin romper `QolPreferencesStore`.
