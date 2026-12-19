# [CHG-0020] Ola 1 — HIIT/Circuitos, Audio Coach Manos-Libres y Herramientas Pro de Fuerza

- **ID:** `CHG-0020`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`PLAN-0001`](../plans/PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md)

---

## 1. Contexto y objetivo

Incorporar capacidades clave inspiradas en **Hiitmi / HIITme** y **Hevy** para multiplicar la fluidez durante el entrenamiento diario sin romper el enfoque 100 % Local-First: entrenamientos de intervalos HIIT, guía sonora/háptica manos-libres con atenuación de música (*Audio Coach*) y utilidades avanzadas para registro rápido de fuerza.

---

## 2. Resumen del cambio

1. **Motor HIIT y Circuitos (`HiitIntervalEngine` / `DOM-0001` `WorkoutModality.HIIT`):**
   - Soporte nativo para protocolos `TABATA`, `EMOM`, `AMRAP` y `CUSTOM_INTERVALS`, tanto como sesión independiente como dentro de un `SavedWorkoutPlan` (`WorkoutPlanActivity.HiitIntervalActivity`).
   - Ciclo determinista `Calentamiento → Trabajo → Descanso → Descanso entre rondas → Enfriamiento`, junto con un **modo temporizador a pantalla completa de alto contraste** legible a `2–3 m`.
2. **Audio Coach Manos-Libres (`AudioCueEngine` + `AudioCoachPreferences`):**
   - Gestión de foco acústico Android mediante `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` para atenuar brevemente reproductores externos (Spotify, YouTube Music, podcasts) sin pausarlos.
   - Tres canales configurables en `Perfil` (`SPEC-0001`): pitidos diferenciados (`3-2-1` y transición), voz TTS opcional (*"Trabajo 40 segundos"*, *"Nivel 14 en 5 segundos"*) y vibración háptica sincronizada en teléfono y reloj.
3. **Herramientas Pro de Fuerza (`DOM-0003` + `SPEC-0003`):**
   - **Calculadora de Discos (`PlateCalculatorEngine`):** desglose óptimo de discos por lado según `BarbellProfile` (`20/15/10/7.5 kg` o en `lb`) e inventario disponible del usuario (`PlateInventory` configurado en `Perfil`).
   - **Sustitución rápida (`ExerciseSwapEngine`):** reemplazo en caliente de un ejercicio (solo hoy o permanente en el plan), ordenado por coincidencia de músculo primario y equipamiento disponible.
   - **Generador de calentamiento (`WarmupSetGenerator`):** inserción en 1 toque de series `WARMUP` escaladas al `50 % / 70 % / 85 %` del peso objetivo.
   - **Notas en 3 niveles (`ExerciseNoteScope`):** `EXERCISE_PINNED` (persiste entre rutinas para ese ejercicio), `ROUTINE_PINNED` (propia de la plantilla) y `SESSION_ONLY`.
   - **Sobrecarga Progresiva Guiada (`ProgressiveOverloadAdvisor`):** analiza el historial real, `targetRepRange` y último `RPE` (`<= 8.5`) para sugerir incrementos pequeños (`+2.5 kg` / `+1 rep`).
   - **Teclado deportivo compacto (`CompactWorkoutKeypad`):** botones `-2.5/+2.5`, `-1/+1`, selector rápido `W/N/D/F` y `RPE` (`UI-0002`).

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** una barra estándar de `20 kg`, un peso objetivo de `100 kg` e inventario con discos de `20, 10, 5, 2.5, 1.25 kg`,
  - **When** `PlateCalculatorEngine` calcula la carga por lado,
  - **Then** devuelve `[20.0, 20.0]` (`40.0 kg` por lado, exacto sin remanente).
- **CA-CHG-02:**
  - **Given** un protocolo `TABATA` (`20 s` trabajo / `10 s` descanso × `8` rondas) con `AudioCoachPreferences.duckMusic = true`,
  - **When** quedan `3 s` para terminar un bloque de trabajo,
  - **Then** `AudioCueEngine` emite el evento de cuenta atrás con solicitud de *ducking* y transiciona a `Rest` exactamente en `t = 20.0 s`.
