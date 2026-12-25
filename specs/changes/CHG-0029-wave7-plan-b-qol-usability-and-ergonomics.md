# [CHG-0029] Ola 7 — Plan B: Calidad de Vida (QoL), Fricción Cero, Hápticos y Estados Vacíos Accionables

- **ID:** `CHG-0029`
- **Estado:** `Approved`
- **Fecha:** `2026-12-20`
- **Specs afectadas:** [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PLAN-0008`](../plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md)

---

## 1. Contexto y objetivo

Una vez cerrado el Plan A (cohesión UX, última milla y ergonomía táctil), el **Plan B** elimina la fricción repetitiva antes, durante y después de entrenar, incorporando onboarding guiado, recuperación ante cierres inesperados, resumen post-entreno celebratorio, gestos *swipe* con deshacer, alternancia automática de superseries, controles físicos (botones de volumen y hápticos diferenciados en Wear OS), modo *Auto-Día* y estados vacíos accionables.

---

## 2. Resumen del cambio

1. **B1 — Fricción cero antes, durante y después:**
   - **Onboarding guiado de 60 s (`OnboardingFlowDialog`):** 3 pasos (*Objetivo → Equipo / Hevy → Unidades + prueba de voz*) persistido en `QolPreferencesStore`.
   - **Resumen Post-Entreno celebratorio (`WorkoutSummarySheet`):** al finalizar sesión muestra duración, volumen/metros, PRs y progreso en desafío mensual, con acceso directo a compartir tarjeta PNG.
   - **Recuperación ante cierre inesperado (`ActiveSessionDraft` + `SessionRecoveryEvaluator`):** borrador local cifrado/privado con ventana de recuperación de `60 min` que ofrece reanudar la sesión interrumpida.
   - **Bloqueo táctil anti-sudor (*Sweat Lock*) en Remo 3D:** pulsación larga para bloquear/desbloquear toques accidentales sobre el HUD.
2. **B2 — Inteligencia cotidiana y controles físicos:**
   - **Gestos *Swipe* con *Undo* en Fuerza:** deslizar a la derecha completa la serie con háptica; deslizar a la izquierda la elimina mostrando banner `"Serie eliminada · Deshacer"`.
   - **Alternancia automática de Superseries (`SupersetFocusEngine`):** al completar una serie de un grupo, enfoca/hace scroll suave al compañero pendiente; botón rápido `"Superserie"` en la tarjeta del ejercicio.
   - **Historial rápido en línea:** tocar el nombre del ejercicio en `StrengthWorkoutScreen` abre sus últimas sesiones y 1RM estimado sin salir del entreno.
   - **Preferencias recordadas por ejercicio (`ExerciseRememberedPrefs`):** almacenamiento de descanso/barra por ejercicio en `QolPreferencesStore`.
   - **Botones físicos de volumen (opcional):** ajustan resistencia en remo (`±1`) o completan la siguiente serie pendiente en fuerza durante una sesión activa.
   - **Hápticos diferenciados en Wear OS (`WearHapticPattern`):** patrones `createWaveform` distintos para inicio/fin, serie completada (`✓`) y descanso `+15`.
3. **B3 — Accesibilidad, consistencia y estados vacíos:**
   - **Vocabulario háptico coherente (`FitBudHaptics`):** eventos `NUMERIC_TICK`, `SET_COMPLETED`, `PR_ACHIEVED`, `REST_FINISHED`, `BLOCK_CHANGE`.
   - **Tema Día automático (`DaylightThemeResolver`):** cambio opcional entre `07:00` y `19:00` para máxima legibilidad exterior.
   - **Estados vacíos accionables:** CTAs directos en Historial vacío, Dispositivos sin sensores conocidos y Explorar sin planes guardados.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** un usuario nuevo (`onboardingCompleted == false`) sin historial previo,
  - **When** abre la app por primera vez,
  - **Then** se muestra `OnboardingFlowDialog` en 3 pasos y al terminar persiste su objetivo/unidad sin volver a mostrarse.
- **CA-CHG-02:**
  - **Given** un borrador de sesión activa guardado hace `10 min` (`<= 60 min`),
  - **When** `SessionRecoveryEvaluator.isRecoverable(...)` evalúa la ventana temporal,
  - **Then** devuelve `true` y la app ofrece reanudar o descartar el borrador.
- **CA-CHG-03:**
  - **Given** una sesión de remo 3D activa con **Sweat Lock** activado mediante pulsación larga,
  - **When** el usuario toca accidentalmente la pantalla,
  - **Then** el overlay bloquea los toques y muestra cómo desbloquear manteniendo pulsado.
- **CA-CHG-04:**
  - **Given** un par de ejercicios en superserie (`A1` y `A2`) con series pendientes,
  - **When** el usuario completa una serie de `A1`,
  - **Then** `SupersetFocusEngine` devuelve el índice de `A2` para hacer scroll suave y alternar el foco automáticamente.
- **CA-CHG-05:**
  - **Given** el ajuste `Tema Día automático` activado y hora local `12:00`,
  - **When** `DaylightThemeResolver.shouldUseDayTheme(12, true)` se evalúa,
  - **Then** devuelve `true` aplicando el tema claro de alto contraste exterior (`UI-0002`).
- **CA-CHG-06:**
  - **Given** listas vacías en Historial, Dispositivos o Planes guardados,
  - **When** se renderizan dichas vistas,
  - **Then** muestran un estado vacío con CTA directo accionable (`>= 48 dp`).
