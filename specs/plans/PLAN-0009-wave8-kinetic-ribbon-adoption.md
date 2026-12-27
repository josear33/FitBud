# [PLAN-0009] Plan Técnico Ola 8 — Adopción Kinetic Ribbon × Split Horizon

- **ID:** `PLAN-0009`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Estado:** `Completed`

---

## 1. Secuencia en 5 fases

1. `TASK-0020` — **Fase 1:** Tokens `KineticExtendedColors`, Google Fonts (`ui-text-google-fonts`), `FitBudIcons` geométricos, icono adaptativo (`ic_launcher_*`) y preferencia `thumbRailSide`.
2. `TASK-0021` — **Fase 2:** `KineticThumbRail`, `KineticGlassCard`, `KineticRibbonScaffold` (`62.dp` safe zone) y migración de navegación raíz en `FitBudApp.kt` (eliminando `NavigationBar`).
3. `TASK-0022` — **Fase 3:** Home (`ReadinessCrescentOrb`, carrusel de lanzamiento, `HomeDailyCoachCard`, tira de bienestar) y `Rowing3DHud` *Wings* con arco `Impulso // Recobro`.
4. `TASK-0023` — **Fase 4:** `DualMuscleEcorcheCanvas` (Anterior + Posterior), `StrengthSplitHorizonStage` (hilo de ejercicios + anillo coral 60 BPM) y cinta contextual en `StrengthWorkoutScreen`.
5. `TASK-0024` — **Fase 5:** Analítica, escaneo BLE lineal cinético, toggle de lado de cinta en Perfil, `ShareCardBitmapRenderer`, pantallas secundarias y `@Preview` en `360×640`, `412×915` y `800×360`.

---

## 2. Estrategia de verificación

- Tras cada fase: `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon` (y `:wear:assembleDebug` en cierre final) desde `android/` + `validate-specs.ps1` desde la raíz.
