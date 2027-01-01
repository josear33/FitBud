# [TASK-0040] Limpieza de Entrenar, Conteo de Historial en Rutinas y Auditoría de Meta-Textos

- **ID:** `TASK-0040`
- **Spec origen:** [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0013`](../plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Retirar el botón `"HEVY ✓"` de `ENTRENAR`, sustituir `"Directo / FORMATO"` por el conteo real de veces realizada desde `WorkoutSessionEntity`, mostrar nombres legibles de ejercicios en el subtítulo de cada rutina, localizar los títulos de `OfflineCourseCatalog` y limpiar todos los meta-textos con `//` y jerga técnica en toda la app (`CA-CHG34-02`).

---

## 2. Archivos permitidos / alcance

- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/app/src/main/kotlin/com/fitbud/app/MeridianExploreSections.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeDailyCoachCard.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeKineticSections.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/seed/OfflineCatalogSeeds.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/ShareCardBitmapRenderer.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MuscleHeatmapCanvas.kt`
- `android/app/src/test/kotlin/com/fitbud/app/RoutineCardFormattersTest.kt`

---

## 3. Criterios de terminado (Definition of Done)

- [x] No aparece `"HEVY ✓"` en la cabecera de `ENTRENAR`.
- [x] Las tarjetas de rutina muestran `"Nueva"` / `"1 vez"` / `"N veces"` y nombres legibles del catálogo.
- [x] `Select-String` por `" // "` en Kotlin de UI devuelve `0` coincidencias.
- [x] `RoutineCardFormattersTest` valida el conteo, formateo y limpieza de IDs (`hevy-ex-...`, `ex_...`).
