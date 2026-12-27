# [TASK-0026] Ola 9 (Fase 2) — Fuerza en Vivo Colapsable y Tarjetas Limpias

- **ID:** `TASK-0026`
- **Spec origen:** [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0010`](../plans/PLAN-0010-wave9-ux-overhaul-all-four-phases.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Eliminar la cinta lateral bloqueante en Fuerza, añadir escenario muscular colapsable, sincronización automática del hilo superior, tarjetas limpias sin cabecera obsoleta, menú `⋯ Opciones`, soporte real de peso corporal sin falsos PR, `Objetivo` con botón `Aplicar`, selección directa de tipo de serie (`updateStrengthSetType`) y badge de descanso visible al editar.

---

## 2. Criterios de terminado

- [x] Sin `KineticThumbRail` bloqueante en `StrengthWorkoutScreen`; `Finalizar` en barra superior.
- [x] `SplitHorizonStageCard` colapsable (colapsado por defecto y auto-colapsable al hacer scroll o abrir keypad).
- [x] Hilo superior sincronizado automáticamente con scroll y nombres en hasta 2 líneas.
- [x] `SetTableHeaderRow` eliminada, `⋯ Opciones` consolidado y peso corporal mostrado correctamente sin `— kg` ni falsos PR.
- [x] `updateStrengthSetType` cableado desde `FitBudLiveRuntime` hasta `CompactWorkoutKeypad`.
