# [CHG-0035] Auditoría Técnica: Purga de Código Muerto, Modularización y Saneamiento de Especificaciones

- **ID:** `CHG-0035`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Specs afectadas:** [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan técnico asociado:** [`PLAN-0014`](../plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md)

---

## 1. Contexto y objetivo

Tras completar las olas de rediseño *FitBud Meridian* (`CHG-0032`), el motor 3D *low-poly* de 4 biomas (`CHG-0033`) y el pulido UX/UI (`CHG-0034`), la auditoría técnica detectó deuda acumulada en tres frentes:

1. **Código muerto y ajustes sin efecto en `android/`:** componentes heredados de *Volt & Obsidian* y *Kinetic Ribbon* sin llamadores (`ReadinessBadgeCard.kt`, `KineticThumbRail`, `KineticFloatingBottomDock`, `HudPanel`, `SciFiHudBackground`, `techGridBackground`, `HeartRateZonePill`, `ExerciseCatalogSection`, `computeDominantMuscleSets`, `buildLowPolyCloudRingMesh`), parámetros no usados (`modelLoader` en `FilamentWorldDeps`, `bustOnly` en `DualMuscleEcorcheCanvas`, `railSide`), tokens muertos en `FitBudTheme.kt`, duplicación de etiquetas `muscleLabel`/`equipmentLabel` en `StrengthWorkoutScreen.kt` y el interruptor sin efecto `"Cinta rápida de Remo 3D a la izquierda"` en `UserProfileScreen.kt`.
2. **Archivos monolíticos de difícil mantenimiento:** `FitBudApp.kt` (`2.400` líneas) y `StrengthWorkoutScreen.kt` (`1.609` líneas).
3. **Deriva documental y contradicciones en `specs/` y `README.md`:** `UI-0001` seguía describiendo 5 pestañas Material 3 y colores *Volt & Obsidian*; `UI-0007` §4.2 conservaba la mención `FITBUD // 01..05` contradictoria con §4.5 y referenciaba `UI-0005 v4.1.0`; `UI-0002`, `UI-0004` y `UI-0006` apuntaban a versiones intermedias; `README.md` mantenía instrucciones previas a inicializar Gradle; y `.agents/prompts/wave5-import-and-execute.md` seguía como artefacto puntual de Ola 5.

---

## 2. Resumen del cambio

1. **Purga de UI obsoleta y toggle muerto (`TASK-0043`):** eliminación de `ReadinessBadgeCard.kt`, limpieza de `KineticThumbRail.kt`, `FitBudComponents.kt`, `FitBudDisplayLabels.kt`, `MuscleHeatmapCanvas.kt`, `FitBudTheme.kt` y `FitBudCharts.kt`, más retirada del toggle `"Cinta rápida de Remo 3D a la izquierda"` y del parámetro `railSide` (manteniendo `QolPreferencesStore` retrocompatible mediante `ignoreUnknownKeys = true`).
2. **Limpieza 3D y deduplicación en Fuerza (`TASK-0044`):** eliminación de `buildLowPolyCloudRingMesh` (sustituido por `sky_clouds.mat` en `CHG-0034`), retirada de `modelLoader` en `FilamentWorldDeps`, eliminación de `computeDominantMuscleSets` y `ExerciseCatalogSection`, y delegación de etiquetas de músculo/equipo a `muscleLabelEs`/`equipmentLabelEs` de `core/ui`.
3. **Modularización sin cambios funcionales (`TASK-0045`):** división de `StrengthWorkoutScreen.kt` en 3 archivos (`StrengthWorkoutScreen.kt`, `StrengthSetComponents.kt`, `StrengthExerciseCatalogUi.kt`) y `FitBudApp.kt` en 4 archivos (`FitBudApp.kt`, `FitBudHomeTab.kt`, `FitBudExploreTab.kt`, `FitBudWorkoutOverlays.kt`).
4. **Saneamiento de specs y docs (`TASK-0046`):** actualización de `UI-0001` a `v3.0.0`, `UI-0007` a `v1.2.0`, notas de evolución de `UI-0002`/`UI-0004`/`UI-0006` hacia `UI-0007` (manteniendo `Approved` para preservar trazabilidad histórica), actualización de `INDEX.md` y `README.md`, y retirada de `.agents/prompts/wave5-import-and-execute.md`.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG35-01 (Cero código muerto auditado):**
  - **Given** el árbol `android/` tras la limpieza,
  - **When** se busca cualquier referencia a los símbolos retirados (`ReadinessBadgeCard`, `ReadinessCrescentOrb`, `KineticThumbRail`, `KineticFloatingBottomDock`, `buildLowPolyCloudRingMesh`, `computeDominantMuscleSets`, `ExerciseCatalogSection`, `isRailOnLeft`, `onToggleRailSide`),
  - **Then** existen `0` referencias activas en código de producción.
- **CA-CHG35-02 (Modularización sin regresiones):**
  - **Given** la división de `FitBudApp.kt` y `StrengthWorkoutScreen.kt`,
  - **When** se ejecuta `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`,
  - **Then** el build y todos los tests unitarios/estáticos finalizan con `BUILD SUCCESSFUL`.
- **CA-CHG35-03 (Consistencia Spec-as-Source):**
  - **Given** `UI-0001 v3.0.0`, `UI-0007 v1.2.0`, `UI-0002`, `UI-0004`, `UI-0006`, `INDEX.md` y `README.md` actualizados,
  - **When** se ejecuta `validate-specs.ps1`,
  - **Then** informa `0` errores y `0` advertencias.
