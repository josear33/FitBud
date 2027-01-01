# [TASK-0039] Estados de Serie con Código de Color y Anatomía Dual Compacta

- **ID:** `TASK-0039`
- **Spec origen:** [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0013`](../plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar el código visual de 3 estados para series en `StrengthWorkoutScreen.kt` (completada esmeralda, en curso naranja señal + sello `"EN CURSO"`, pendiente caliza neutra), corregir el contraste de los chips `= Igualar` y `+2.5 kg`, añadir el modo `compactDual` (Anterior + Posterior simultáneos) en `DualMuscleEcorcheCanvas`, y compactar `SplitHorizonStageCard` (`126 dp`) sin huecos vacíos priorizando el músculo del ejercicio activo (`CA-CHG34-01`).

---

## 2. Archivos permitidos / alcance

- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MuscleHeatmapCanvas.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthSplitHorizonStage.kt`
- `android/feature/strength-workout/src/test/kotlin/com/fitbud/feature/strengthworkout/StrengthStageHighlightsTest.kt`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Los 3 estados de serie se distinguen de un vistazo tanto en tema Día como en tema Noche con `animateColorAsState`.
- [x] El chip `+2.5 kg` utiliza texto oscuro `#11241E` sobre Liquen `#C9F23A`.
- [x] `SplitHorizonStageCard` mide `126 dp` expandida (cero espacio vacío inferior) y muestra `FRONT` y `ESPALDA` a la vez.
- [x] `StrengthStageHighlightsTest` valida `computeStageMuscleHighlights` en ejercicios posteriores y fatiga acumulada.
