# [CHG-0028] Ola 6 — Plan A: Cohesión UX, Última Milla Funcional, Ergonomía bajo Esfuerzo y Refactor IA

- **ID:** `CHG-0028`
- **Estado:** `Approved`
- **Fecha:** `2026-12-20`
- **Specs afectadas:** [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`PLAN-0007`](../plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md)

---

## 1. Contexto y objetivo

Tras completar las Olas 1–5, los motores de dominio, el ciclo solar 3D, los desafíos offline, el editor de intervalos y la exportación `.tcx`/backup semanal están implementados y verificados, pero presentan una brecha de **última milla UX**: controles desconectados de la navegación principal, tarjetas duplicadas en Inicio, scroll excesivo en Historial/Perfil y controles táctiles demasiado pequeños durante el esfuerzo físico. Este cambio ejecuta el **Plan A completo** para unificar y conectar toda la experiencia.

---

## 2. Resumen del cambio

1. **A1 — Inicio unificado, Desafíos, `.tcx` SAF y Backup Semanal:**
   - Unificar `HomeDailyCoachCard`, `ReadinessBadgeCard` y `RecommendationCard` en una única tarjeta protagonista de Coach Diario en **Inicio**, evitando recomendaciones duplicadas.
   - Compactar `TrainConnectivityRow` en un indicador de 3 sensores en cabecera con salto directo a **Dispositivos**.
   - Añadir acceso directo desde **Inicio** (y desde **Historial**) a `SeasonChallengesScreen` con compartición PNG de insignias completadas.
   - Conectar `onExportTcxSession` en `MainActivity` vía SAF (`CreateDocument`) usando `TcxWorkoutExporter`.
   - Programar/cancelar `WeeklyAutoBackupWorker` desde el interruptor de respaldo automático de Drive en `FitBudLiveRuntime`.
2. **A2 — Última milla en Remo 3D e Híbridos:**
   - Incorporar `RowingLaunchSheet` (bioma 3D, Ghost Pacer, ERG Zone Lock Zona 2/personalizado y FTP) antes de iniciar una sesión de remo 3D.
   - Exponer botón `"+ Crear recorrido"` en **Explorar** que abre `CourseBuilderScreen` y persiste los recorridos creados.
   - Conectar `skyPhase` y `ghostDeltaMeters` en `Rowing3DViewport` → `FilamentWorldController` para activar el ciclo solar dinámico y el carril del fantasma en vivo.
   - Mostrar aviso ámbar visible de `HR_SIGNAL_LOST` (`"FC perdida · Resistencia fijada"`) y píldora de estado híbrido en `Rowing3DHud`, ampliando el hitbox efectivo de los botones compactos a `>= 48 dp`.
   - Exponer acceso para lanzar una sesión híbrida (`HybridWorkoutEngine`: 500 m remo + fuerza) con transición automática entre overlays.
3. **A3 — Ergonomía táctil de Fuerza Pro:**
   - Sustituir `OutlinedTextField` de la tabla de series en `StrengthWorkoutScreen` por celdas táctiles (`>= 48 dp`) que abren `CompactWorkoutKeypad` sin tapar la pantalla con el teclado completo del sistema.
   - Elevar `= Igualar` y `+ Progresar` a chips táctiles `>= 48 dp` con confirmación háptica.
   - Mostrar badges discretos de `PlateauDeloadEngine` (`PLATEAU_DETECTED` / `DELOAD_RECOMMENDED`) en la cabecera del ejercicio con acceso rápido a *Swap* o ajuste `-10%` de carga.
4. **A4 — Arquitectura de información en Historial, Dispositivos y Perfil:**
   - Segmentar **Historial** en 3 sub-pestañas: `Resumen`, `Tendencias` y `Sesiones` (con tarjeta expandible y exportación `.tcx` / compartir PNG).
   - Incorporar un **Cockpit de 3 Sensores** en la parte superior de **Dispositivos** mostrando prioridad de fusión de FC (`Banda HRM P1` > `Wear OS P2`).
   - Segmentar **Perfil** en 4 sub-pestañas: `Cuenta`, `Cuerpo`, `Coach` y `Backups` (incluyendo estado explícito del respaldo semanal automático).

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** un usuario abriendo la pestaña **Inicio**,
  - **When** se renderiza `TrainHubScreen`,
  - **Then** se muestra una única tarjeta protagonista de Coach Diario con badge de *Readiness* integrado (sin `RecommendationCard` duplicada) y un acceso directo al desafío mensual activo.
- **CA-CHG-02:**
  - **Given** un usuario en **Historial** pulsando exportar `.tcx` en una sesión de remo,
  - **When** confirma la ruta en el selector SAF del sistema,
  - **Then** `MainActivity` escribe un archivo XML generado por `TcxWorkoutExporter` sin PII.
- **CA-CHG-03:**
  - **Given** un usuario que selecciona un recorrido de remo en **Explorar**,
  - **When** confirma `RowingLaunchSheet` con Ghost Pacer y ERG Zone Lock activados,
  - **Then** `RowingSessionCoordinator` aplica la configuración, el viewport 3D recibe `skyPhase` y `ghostDeltaMeters`, y si la FC se pierde (`HR_SIGNAL_LOST`) el HUD muestra el aviso ámbar de seguridad.
- **CA-CHG-04:**
  - **Given** un usuario en **Fuerza** tocando el peso o repeticiones de una serie,
  - **When** interactúa con la celda táctil (`>= 48 dp`) o con `= Igualar` / `+ Progresar`,
  - **Then** no se abre el teclado completo del sistema (se usa `CompactWorkoutKeypad`) y los chips 1-tap aplican el valor con feedback háptico.
- **CA-CHG-05:**
  - **Given** un ejercicio con `>= 3` sesiones consecutivas sin mejora de 1RM,
  - **When** se renderiza su tarjeta en `StrengthWorkoutScreen`,
  - **Then** muestra badge de estancamiento/descarga accionable vinculado a *Swap* o `-10%` de carga.
- **CA-CHG-06:**
  - **Given** un usuario navegando por **Historial**, **Dispositivos** y **Perfil**,
  - **When** alterna entre sub-pestañas (`Resumen`/`Tendencias`/`Sesiones` y `Cuenta`/`Cuerpo`/`Coach`/`Backups`),
  - **Then** cada vista organiza el contenido sin scroll monolítico y **Dispositivos** muestra el Cockpit de 3 Sensores con la jerarquía de FC activa.
