# [CHG-0026] Ola 5A — Coach Diario Unificado, Densidad HUD 3D, Sobrecarga 1-Tap, Hevy Aha! Moment y Detector de Estancamiento

- **ID:** `CHG-0026`
- **Estado:** `Approved`
- **Fecha:** `2026-12-20`
- **Specs afectadas:** [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`PLAN-0005`](../plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md)

---

## 1. Contexto y objetivo

Unificar la experiencia entre el simulador de remo 3D y el registro de fuerza bajo un hilo conductor diario, reducir la fricción durante el registro de series de fuerza, maximizar la retención inmediata tras importar datos desde Hevy y ayudar a prevenir sobrecargas mediante detección determinista de estancamiento (*plateau*) y recomendación de semana de descarga (*deload*).

---

## 2. Resumen del cambio

1. **Home "Coach Diario" (`DailyCoachEngine` + `UI-0001`):**
   - Motor puro en `android/core/domain/analytics/` que cruza `ReadinessSnapshot` (`ReadinessEngine`: niveles `OPTIMAL`, `MODERATE`, `LOW`), `MuscleGroupVolumeStat` (`MuscleHeatmapEngine`: niveles `FRESH`, `RECOVERING`, `FATIGUED`) e historial reciente (últimos 7 días) para emitir una `DailyCoachRecommendation` con modalidad recomendada, motivo breve y CTA de inicio en 1 toque.
   - Incluye estado *cold-start* para usuarios sin historial (sugiere evaluación inicial o importación CSV de Hevy).
   - La pantalla de inicio presenta `HomeDailyCoachCard` como tarjeta protagonista sobre el calendario mensual.
2. **Modos de Densidad del HUD de Remo 3D (`HudDensityMode` + `UI-0004`):**
   - Selector de 1 toque en el HUD (`IMMERSIVE`, `STANDARD`, `PRO`) persistido en `AppPreferencesStore`.
   - `IMMERSIVE`: únicamente ritmo `/500 m` y barra de progreso del bloque. `STANDARD`: métricas principales actuales. `PRO`: telemetría completa (watios, cadencia `spm`, FC/zona, resistencia y delta Ghost Pacer).
3. **Ghost Previous Set y Sobrecarga Progresiva 1-Tap (`SPEC-0003`):**
   - Cada fila de serie activa muestra la referencia de la sesión anterior (p. ej. `80 kg × 8`) y acciones rápidas de 1 toque (`= Igualar` o `+ Progresar`: `+2.5 kg` o consolidación según `ProgressiveOverloadAdvisor` en `StrengthProTools.kt`) sin obligar a abrir `CompactWorkoutKeypad`.
4. **Onboarding Hevy "Aha! Moment" (`SPEC-0004`):**
   - Al completar `HevyCsvImporter.importCsv(...)` con `type == WORKOUTS` y `workoutsImported > 0`, se muestra un resumen modal inmediato (`HevyImportAhaModal`) con sesiones importadas, tonelaje total, top 3 récords personales (PRs) detectados y vista previa de `MuscleHeatmapCanvas`.
5. **Detección de Estancamiento y Deload Automático (`PlateauDeloadEngine` + `DOM-0003`):**
   - Identifica ejercicios con `>= 3` sesiones consecutivas sin mejora de 1RM estimado (`<= 0%`) marcándolos como `PLATEAU_DETECTED`, y racha de fatiga acumulada (`ReadinessSnapshot.score < 50` durante `>= 3` días seguidos) marcando `DELOAD_RECOMMENDED` (`-20%` volumen / `-10%` carga sugerida).

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** un usuario con `ReadinessSnapshot.score = 68` y fatiga `FATIGUED` en cuádriceps e isquios en `MuscleHeatmapEngine`,
  - **When** `DailyCoachEngine` evalúa la recomendación diaria,
  - **Then** propone una sesión de Tren Superior o Remo Aeróbico suave (Zona 2) y excluye sesiones intensas de piernas.
- **CA-CHG-02:**
  - **Given** una sesión de remo 3D activa en modo `STANDARD`,
  - **When** el usuario pulsa el control de densidad del HUD,
  - **Then** alterna a `IMMERSIVE` ocultando tarjetas secundarias sin interrumpir el renderizado Filament ni perder el estado del recorrido, y persiste `hudDensityMode` en `AppPreferencesStore`.
- **CA-CHG-03:**
  - **Given** un ejercicio de fuerza con historial previo (`80 kg × 8`, rango objetivo `6..8`, RPE `7.5`) en `StrengthWorkoutScreen`,
  - **When** el usuario pulsa la acción `1-Tap + Progresar`,
  - **Then** aplica `ProgressiveOverloadAdvisor` (`82.5 kg × 6`) sin abrir `CompactWorkoutKeypad` y deja la serie lista para confirmar en un toque adicional.
- **CA-CHG-04:**
  - **Given** un archivo CSV válido de Hevy (`workout_data.csv`) importado mediante `HevyCsvImporter`,
  - **When** finaliza la persistencia en Room con `workoutsImported > 0`,
  - **Then** la UI abre inmediatamente `HevyImportAhaModal` mostrando sesiones, volumen total, PRs detectados y mapa de calor muscular poblado.
- **CA-CHG-05:**
  - **Given** 3 sesiones consecutivas de Press Banca sin mejora de 1RM estimado (`<= 0%`),
  - **When** `PlateauDeloadEngine` evalúa la serie temporal del ejercicio,
  - **Then** devuelve estado `PLATEAU_DETECTED` y expone recomendación accionable de variación o semana de descarga.
