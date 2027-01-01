# [TASK-0041] Animaciones de Transición, Micro-Interacciones e Icono Retro-Tarjeta Meridian

- **ID:** `TASK-0041`
- **Spec origen:** [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0013`](../plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Añadir animaciones fluidas en transiciones de pantalla/pestaña/sub-pestaña/overlay, banners, cajones plegables, barras de progreso y pulsaciones táctiles (`spring`), y rediseñar `ic_launcher_{background,foreground,monochrome}.xml` con la identidad visual retro-tarjeta Meridian (`CA-CHG34-03`).

---

## 2. Archivos permitidos / alcance

- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/app/src/main/kotlin/com/fitbud/app/HomeKineticSections.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianPrimitives.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianFieldDock.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianWidgets.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/KineticThumbRail.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/app/src/main/res/drawable/ic_launcher_background.xml`
- `android/app/src/main/res/drawable/ic_launcher_foreground.xml`
- `android/app/src/main/res/drawable/ic_launcher_monochrome.xml`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Transiciones suaves `AnimatedContent` entre pestañas, sub-pestañas y overlays.
- [x] Pulsaciones con `spring` y `animateColorAsState` en keycaps, dock y conmutador mecánico.
- [x] Banners de sesión minimizada, deshacer serie y descanso entran/salen con `AnimatedVisibility`.
- [x] Icono adaptativo retro-tarjeta Meridian completo en variantes color y monocroma.
