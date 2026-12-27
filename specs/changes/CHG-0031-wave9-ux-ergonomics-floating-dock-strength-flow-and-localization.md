# [CHG-0031] Mejoras UX/UI Ola 9 — Dock Flotante Inferior (Opción A), Fuerza v2 y Localización Completa

- **ID:** `CHG-0031`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Specs afectadas:** [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md), [`UI-0001`](../ui/navigation-and-design-system.md)

---

## 1. Motivación y alcance

Tras auditar la captura de uso real de FitBud (`02:34`), se identificaron colisiones sistemáticas del rail lateral flotante sobre controles y el teclado de Fuerza, fricción en el registro de series, exceso de niveles de cabecera/pestañas y fugas de enums en inglés. El usuario confirmó adoptar la **Opción A** (dock inferior flotante translúcido en pantallas estándar, manteniendo el rail compacto solo en Remo 3D) y ejecutar las 4 fases de mejora.

---

## 2. Cambios autorizados y restricciones

- **Permitido:** `android/core/ui/`, `android/app/src/main/kotlin/`, `android/feature/strength-workout/`, `android/feature/rowing-workout/`, `android/feature/workout-history/`, `android/feature/device-discovery/` (solo capa de presentación/coordinadores de UI).
- **Prohibido:** cambios en `core/domain`, `core/ble`, `core/wearable`, `engine3d/`, `Rowing3DViewport.kt`, `specs/constitution.md` o ADRs `Accepted`.

---

## 3. Criterios de aceptación

- `CA-UX9-01`: `KineticFloatingBottomDock` sustituye al rail lateral en pantallas estándar con etiquetas completas (`Inicio`, `Entrenar`, `Salud`, `Ajustes`) y cero solapes con botones, scroll o `ActiveSessionMiniBanner`.
- `CA-UX9-02`: `CompactWorkoutKeypad` v2 ofrece entrada numérica directa, eliminación de serie, selector directo de tipo (`Calent.`, `Normal`, `Drop`, `Fallo`) y nunca queda tapado.
- `CA-UX9-03`: Fuerza en vivo incluye escenario muscular colapsable, sincronización automática del hilo superior, tarjetas limpias sin cabecera obsoleta, menú `⋯ Opciones`, soporte real de peso corporal sin falsos PR y pastilla de descanso visible durante edición.
- `CA-UX9-04`: `Inicio`, `Entrenar`, `Salud` y `Ajustes` eliminan duplicaciones, contradicciones de conectividad, fechas `P1..P5`/`M1..M5` y formato `6902:11`.
- `CA-UX9-05`: Cero fugas de enums en inglés (`.primaryMuscle.name`, `.equipment.name`, `.difficulty.name`, `0x180D`, `measurement_data.csv`) en la UI visible.
- `CA-UX9-06`: `ktlintCheck`, `detekt`, `test`, `:app:assembleDebug`, `:wear:assembleDebug` y `validate-specs.ps1` en verde con 0 errores.
