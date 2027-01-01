# [PLAN-0014] Plan Técnico: Limpieza de Código Muerto, Modularización y Saneamiento de Specs

- **ID:** `PLAN-0014`
- **Spec origen:** [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Ejecutar la limpieza y refactorización estructural derivada de la auditoría técnica en 4 tareas atómicas sin alterar ningún comportamiento funcional ni contrato de dominio/BLE/Wear/Room:

1. Purgar componentes heredados muertos de `android/core/ui/`, tokens sin uso de `FitBudTheme.kt`, la rama `bustOnly` y el ajuste sin efecto del rail lateral en `UserProfileScreen.kt` / `StrengthWorkoutScreen.kt` / `FitBudApp.kt`.
2. Eliminar código muerto del motor 3D (`buildLowPolyCloudRingMesh`, `modelLoader` en `FilamentWorldDeps`) y de Fuerza (`computeDominantMuscleSets`, `ExerciseCatalogSection`), deduplicando los mapeos de etiquetas de músculo/equipo.
3. Modularizar `StrengthWorkoutScreen.kt` (`1.609` → 3 archivos) y `FitBudApp.kt` (`2.400` → 4 archivos) dentro de sus paquetes actuales.
4. Alinear `UI-0001` (`v3.0.0`), `UI-0007` (`v1.2.0`), notas de evolución de `UI-0002`/`UI-0004`/`UI-0006`, `specs/INDEX.md` y `README.md`, y retirar el prompt puntual de Ola 5.

---

## 2. Secuencia de implementación

1. [`TASK-0043`](../tasks/TASK-0043-purge-dead-legacy-ui-components-and-rail-toggle.md) — Purga de componentes UI heredados muertos, tokens sin uso y toggle del rail lateral.
2. [`TASK-0044`](../tasks/TASK-0044-clean-3d-engine-dead-code-and-duplicate-helpers.md) — Limpieza de código muerto 3D, Fuerza y helpers duplicados.
3. [`TASK-0045`](../tasks/TASK-0045-modularize-fitbud-app-and-strength-screen.md) — Modularización de `StrengthWorkoutScreen.kt` y `FitBudApp.kt`.
4. [`TASK-0046`](../tasks/TASK-0046-sync-ui-specs-index-and-readme.md) — Saneamiento de specs, `INDEX.md`, `README.md` y `.agents/`.

---

## 3. Estrategia de verificación

- `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1` (`0` errores, `0` advertencias).
- `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon` en `android/` (`BUILD SUCCESSFUL`).
- Búsqueda de referencias residuales a los símbolos eliminados (`0` coincidencias en producción).
