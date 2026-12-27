# [PLAN-0010] Plan Técnico Ola 9 — Auditoría UX/UI en 4 Fases (Opción A)

- **ID:** `PLAN-0010`
- **Spec origen:** [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Estado:** `Completed`

---

## 1. Secuencia en 4 fases

1. `TASK-0025` — **Fase 1:** `KineticFloatingBottomDock` (Opción A), `FitBudTopBar` sin flecha raíz, `MetricBarChart` (`MÁX 0`), `formatHumanDuration` y `CompactWorkoutKeypad` v2 con teclado numérico directo.
2. `TASK-0026` — **Fase 2:** Fuerza en vivo v2 (sin rail lateral, escenario muscular colapsable, hilo auto-sincronizado, tarjetas limpias con `⋯ Opciones`, soporte peso corporal sin falsos PR, `Objetivo` accionable y `updateStrengthSetType`).
3. `TASK-0027` — **Fase 3:** Simplificación de `Inicio` (arco Readiness sin solapes, Health Connect honesto, remos hidrodinámicos, jerarquía de CTA), `Entrenar` (3 pestañas segmentadas), `Salud` (2 filas de filtros, menú `Datos ▾`, fechas reales, sin tabla duplicada, filtro pruebas `< 30 s`) y `Ajustes` (cabecera única, autoguardado/botón solo en `Cuerpo`, `Métrico | Imperial`, escaneo BLE único).
4. `TASK-0028` — **Fase 4:** Localización 100 % al español (`FitBudDisplayLabels.kt`), limpieza total de enums crudos y verificación global.

---

## 2. Estrategia de verificación

- Tras implementar: `ktlintFormat` (separado), luego `ktlintCheck detekt test :app:assembleDebug :wear:assembleDebug --no-daemon` en `android/` y `validate-specs.ps1` desde la raíz.
