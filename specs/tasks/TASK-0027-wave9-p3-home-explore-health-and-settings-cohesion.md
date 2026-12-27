# [TASK-0027] Ola 9 (Fase 3) — Cohesión en Inicio, Entrenar, Salud y Ajustes

- **ID:** `TASK-0027`
- **Spec origen:** [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0010`](../plans/PLAN-0010-wave9-ux-overhaul-all-four-phases.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Pulir jerarquía visual y reducir fricción en las 4 pantallas principales: `Inicio` (arco Readiness sin solape, conectividad Health Connect honesta, remos hidrodinámicos, Bio-Coach en violeta), `Entrenar` (pestañas `Planes | Remo | Ejercicios` y CTAs secundarios ligeros), `Salud` (menú `Datos ▾`, 2 filas de filtros, fechas reales en gráficos, `formatHumanDuration`, sin tabla duplicada, filtro de sesiones `< 30 s`) y `Ajustes` (cabecera única, botón de guardado solo en `Cuerpo`, `Métrico | Imperial`, escaneo BLE único y aviso calmado de Pixel Watch).

---

## 2. Criterios de terminado

- [x] `ReadinessCrescentOrb` sin solape entre arco y texto, con carga 7d contextualizada.
- [x] `ExploreScreen` convertido en `Entrenar` con 3 pestañas segmentadas sin flecha `←`.
- [x] `WorkoutHistoryScreen` sin `P1..P5` ni `M1..M5`, sin `RecentSessionsSummaryTable` y con toggle para pruebas `< 30 s`.
- [x] `Ajustes` sin doble cabecera, un solo botón de escaneo BLE y tarjetas limpias de constantes vitales.
