# [CHG-0027] Ola 5B — Entrenamientos Híbridos Guiados, ERG Zone Lock (Zona 2), Clima Dinámico 3D y Desafíos Offline

- **ID:** `CHG-0027`
- **Estado:** `Approved`
- **Fecha:** `2026-12-20`
- **Specs afectadas:** [`DOM-0002`](../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`PLAN-0006`](../plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md)

---

## 1. Contexto y objetivo

Diferenciar a FitBud para atletas híbridos (estilo Hyrox / *cross-training* indoor) conectando el remo BLE con bloques de fuerza en una sola sesión fluida, automatizando la resistencia según frecuencia cardíaca (`ERG Zone Lock`), modulando la atmósfera 3D con un ciclo solar reactivo a la fase del entrenamiento y añadiendo retención local-first con desafíos mensuales offline.

---

## 2. Resumen del cambio

1. **Entrenamientos Híbridos Guiados (`HybridWorkoutEngine` + `DOM-0003`):**
   - Máquina de estados determinista (`ROWING_BLOCK`, `TRANSITION_READY`, `STRENGTH_BLOCK`, `COMPLETED`) que alterna bloques de `ROWING` (p. ej. `500 m`) y `STRENGTH` / `HIIT` (p. ej. `3 ejercicios`) dentro de una única sesión.
   - Transición automática sin manos: al cumplir al menos `95%` del objetivo del bloque de remo y detectar `0 spm` durante `>= 5 s`, pausa el reloj de remo, anuncia por `AudioCueEngine` la estación de fuerza y conmuta a la vista de fuerza/HIIT; al retomar la remada (`>= 12 spm`), regresa al viewport 3D.
   - Si el usuario detiene la remada por debajo del `95%` del bloque (p. ej. pausa breve para beber agua), permanece en `ROWING_BLOCK` salvo confirmación manual.
2. **ERG Zone Lock — Control de Resistencia por FC (`ErgZoneLockController` + `SPEC-0002`):**
   - Modo activable (`Zona 2 Automática` o rango `[minBpm, maxBpm]` personalizado) alimentado por la FC fusionada de `SensorFusionEngine` (priorizando banda HRM `0x180D` de `PLAN-0002` sobre Wear OS).
   - Evalúa una media móvil de `10 s` con histéresis de `±3 bpm` y enfriamiento (*cooldown*) de `15 s` entre ajustes `±1` aplicados sobre `CourseResistanceController` (respetando `[minLevel, maxLevel]`).
   - *Fallback* seguro: si la FC se considera perdida (`stale > 10 s`), congela la resistencia actual y emite estado `HR_SIGNAL_LOST` al HUD sin fallos silenciosos.
3. **Ciclo Solar y Clima Dinámico 3D (`DynamicSkyMoodController` + `UI-0005`):**
   - Interpola sin asignaciones por frame los uniformes ya existentes en `android/shaders/sky_clouds.mat` (`zenithColor`, `horizonColor`, `sunGlowColor`, `sunColor`, `sunDir`, `cloudLightColor`, `cloudShadowColor`, `cloudCover`) y `android/shaders/water_pbr.mat` (`deepColor`, `shallowColor`, `foamColor`, `urbanShimmer`) según la fase (`WARMUP`, `MAIN_WORK`, `PEAK_INTERVAL`, `COOLDOWN`).
4. **Desafíos de Temporada Offline (`SeasonChallengeEngine` + `SPEC-0004`):**
   - Retos mensuales locales (p. ej. *50.000 m en Cañón*, *100 toneladas mensuales*, *12 sesiones híbridas*) evaluados contra `WorkoutSessionEntity` en Room sin requerir servidor.
   - Al alcanzar `COMPLETED`, habilita la exportación de tarjeta/insignia PNG reutilizando `ShareCardBitmapRenderer`.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** una sesión híbrida en `ROWING_BLOCK (500 m)` con `502 m` acumulados (`>= 95%`),
  - **When** la cadencia permanece en `0 spm` durante `5 s`,
  - **Then** `HybridWorkoutEngine` transiciona a `STRENGTH_BLOCK`, emite aviso de voz y preserva los `502 m` acumulados.
- **CA-CHG-02:**
  - **Given** `ErgZoneLockController` en rango `135..145 bpm`, resistencia actual `8`, límites `1..24` y `20 s` desde el último ajuste,
  - **When** la media móvil de FC de `10 s` alcanza `149 bpm` (`> 145 + 3`),
  - **Then** emite ajuste `-1` (nueva resistencia `7`) y reinicia la ventana de cooldown de `15 s`.
- **CA-CHG-03:**
  - **Given** `ErgZoneLockController` activo con resistencia `8` y antigüedad de muestra FC de `12 s` (`> 10 s`),
  - **When** se ejecuta el siguiente tick de evaluación,
  - **Then** mantiene la resistencia en `8` (`deltaSteps = 0`) y devuelve estado `HR_SIGNAL_LOST`.
- **CA-CHG-04:**
  - **Given** una sesión de remo 3D en transición de `WARMUP` a `COOLDOWN`,
  - **When** `DynamicSkyMoodController` interpola el estado visual,
  - **Then** actualiza los uniformes existentes de `sky_clouds.mat` y `water_pbr.mat` de forma continua sin crear objetos por frame.
- **CA-CHG-05:**
  - **Given** sesiones persistidas en el mes en curso que suman `51.200 m` de remo,
  - **When** `SeasonChallengeEngine` evalúa el desafío mensual de `50.000 m`,
  - **Then** devuelve `COMPLETED` (`progressRatio = 1.0`) y desbloquea la tarjeta compartible PNG.
