# [SPEC-0002] Entrenamiento Guiado en Máquina de Remo y Entorno 3D

- **ID:** `SPEC-0002`
- **Título:** Experiencia de Remo Guiado con Entorno 3D Filament PBR, HUD Compacto, IA y Control Dinámico de Resistencia
- **Estado:** `Approved`
- **Versión:** `2.0.0`
- **Fecha:** `2026-12-07`
- **Módulo Android asociado:** `android/feature/rowing-workout`
- **ADRs / Protocolos / Specs relacionadas:** [`ADR-0001`](../../architecture/adr/ADR-0001-ble-stack-nordic-ble-ktx.md), [`ADR-0003`](../../architecture/adr/ADR-0003-wearos-companion-architecture.md), [`ADR-0005`](../../architecture/adr/ADR-0005-filament-sceneview-3d-engine.md), [`PROTO-0001`](../../protocols/ble-ftms/PROTO-0001-ble-ftms.md), [`PROTO-0002`](../../protocols/ble-ftms/PROTO-0002-proform-sport-rl.md), [`PROTO-0003`](../../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`DOM-0001`](../../domain/canonical-domain-model.md), [`DOM-0002`](../../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../../domain/training-programs-and-strength-model.md), [`UI-0001`](../../ui/navigation-and-design-system.md), [`UI-0004`](../../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../../ui/UI-0005-filament-sceneview-3d-engine.md), [`CONT-GEMINI-001`](../../contracts/gemini-rowing-course-v1.schema.json)

---

## 1. Contexto y objetivo

Esta funcionalidad materializa el entrenamiento con **máquinas de fitness de remo** (como la **ProForm Sport RL** y remos **FTMS**) en una experiencia inmersiva offline-first sobre **Google Filament + SceneView** (`UI-0005`): recorridos estructurados (offline o generados con IA), ajuste automático y dinámico de resistencia, vista limpia de primera persona al nivel del agua reactiva al ritmo real de palada, ajuste inteligente (*SmartAdjust*), HUD compacto **Volt & Obsidian** (`UI-0004`) y fusión simultánea con constantes vitales del **Google Pixel Watch**.

---

## 2. Alcance

### In-Scope (Incluido)
- **Biblioteca offline y recorridos generados por IA (`MachineCourse`):**
  - **Por distancia (`DISTANCE_BASED`)**: p. ej. `2000 m`, `5000 m`.
  - **Por tiempo / intervalos (`TIME_BASED`)**: p. ej. `20 min HIIT`, `30 min Base Aeróbica`.
  - **Remo Libre**: sesión sin guion de bloques, con escenario abierto y control manual `-` / `+`.
  - **Generador IA (`AiRowingCourseGenerator`):** botón `"Generar recorrido con IA"` en `Explorar` (`AiRowingCourseDialog`) respaldado por Gemini (`CONT-GEMINI-001`) o motor local determinista; persistencia de recorridos creados en `AppPreferencesStore`.
- **Modal de detalle del recorrido en `Explorar` (`CHG-0001`):** descripción, dificultad, bioma, perfil gráfico de bloques, estadísticas de los **últimos 3 meses** (veces completado, distancia, ritmo medio `/500m`, FC media), inicio directo y añadido a cualquier `SavedWorkoutPlan`.
- **Pantalla de sesión en vivo adaptativa Portrait + Landscape (`UI-0004` v2.0.0 + `UI-0005` v3.3.0):**
  - Entorno **3D PBR sobre Google Filament + SceneView** (`Rowing3DViewport`) con 3 biomas (`ALPINE_LAKE`, `CANYON_RIVER`, `URBAN_WATERFRONT`), cielo cubemap 6 caras, nubes 3D, terreno asimétrico periódico, agua reflectante, flora/muelles instanciados, aves/avión y cámara en primera persona sin quilla ni proa. Se conserva `RowingSceneryCanvas.kt` únicamente como fallback 2D cuando Filament no pueda inicializar.
  - HUD translúcido `Volt & Obsidian` (`<= 22%` altura en vertical / `<= 26%` en horizontal) con cápsula superior de tiempo (pulsable para abrir controles de sesión) y panel inferior de 4 métricas (`RITMO / 500M`, `CADENCIA` + barra de fase de palada, `POTENCIA`, `DISTANCIA`), más modal de cancelación (guardar en historial o descartar) y retorno a `Inicio` sin perder la sesión activa.
- **Control automático de resistencia (`CourseResistanceController`, `DOM-0003`):** mapeo de `[0.0..1.0]` a `1..24` (`PROTO-0002`) o rango `0x2AD6` (`PROTO-0001`), cuenta atrás visual de `5 s`, **SmartAdjust** (`-` / `+` y `"Restablecer plan"`).
- **Resiliencia en vivo:** Parciales cada `500 m` (`AUTO_DISTANCE`) y manual (`MANUAL`), `WorkoutForegroundService` persistente, `FLAG_KEEP_SCREEN_ON` durante sesión activa y preservación completa ante rotación Portrait ↔ Landscape.

### Out-of-Scope (Excluido explícitamente)
- Reproducción de vídeo MP4 local o streaming online (`LocalVideo` / `RemoteVideo` quedan modelados en `DOM-0003` para versiones futuras).
- Editor manual gráfico de bloques de recorrido dentro de la app fuera del diálogo IA (`AiRowingCourseDialog`).

---

## 3. Historias de usuario

- **HU-01:** Como usuario de una ProForm Sport RL o remo FTMS, quiero elegir un recorrido guiado o generar uno adaptado con IA, y que la app ajuste automáticamente la resistencia mientras veo avanzar el río 3D al ritmo de mis paladas.
- **HU-02:** Como usuario con Pixel Watch, quiero ver en tiempo real mi pulso y zonas `Z1–Z5` registradas en la sesión, y que las calorías prioricen mi reloj automáticamente.
- **HU-03:** Como usuario en mitad de un tramo demasiado duro o suave, quiero adaptar la resistencia (*SmartAdjust*) y que los siguientes tramos respeten ese ajuste relativo, o cancelar la sesión eligiendo si guardar o descartar las métricas.

---

## 4. Requisitos funcionales

- **RF-01 (Catálogo, modal 3 meses y generador IA):** Listar recorridos precargados e IA filtrables por tipo (`Todos`, `Distancia`, `Tiempo`, `Remo Libre`) y dificultad; al pulsar un recorrido mostrar su modal con estadísticas de los últimos 3 meses y acciones `Iniciar recorrido` / `+ Entrenamiento`. Permitir crear recorridos con `AiRowingCourseGenerator` persistidos en `AppPreferencesStore`.
- **RF-02 (Flexibilidad de inicio):** Permitir iniciar la sesión con `Máquina + Pixel Watch`, `solo Máquina`, o `solo Pixel Watch` (con aviso no bloqueante de máquina desconectada y soporte *hot-attach*).
- **RF-03 (Entorno 3D Filament PBR sin quilla):** Renderizar el entorno 3D en `Rowing3DViewport` mediante **Google Filament + SceneView** (`UI-0005` v3.3.0) impulsado por `LiveTelemetrySnapshot.speedMps` y `cadenceSpm`, con desplazamiento infinito periódico sin GC en `onFrame`, *drag-to-look* orbital sin obstáculos en primer plano (`skiff_bow` eliminado) y fallback automático a `RowingSceneryCanvas` si EGL/Filament fallase.
- **RF-04 (HUD compacto Volt & Obsidian y rotación):** Mostrar la cápsula superior de cronómetro (con menú de resistencia/bioma/parcial/pausa/cancelar/finalizar al tocarla) y el panel inferior (`<= 22%` portrait / `<= 26%` landscape), preservando estado, bioma y sesión al rotar el dispositivo (`FLAG_KEEP_SCREEN_ON` activo mientras la sesión está en curso).
- **RF-05 (Control dinámico + SmartAdjust + Aviso 5s):** Enviar el nivel calculado por `CourseResistanceController` al adaptador BLE (`PROTO-0002` / `PROTO-0001`) al entrar en cada `CourseBlock`, mostrar cuenta atrás `5..1 s` antes del cambio, permitir `userOffsetSteps` (`-` / `+`) y botón de restablecimiento.
- **RF-06 (Parciales, cancelación y retorno a Inicio):** Generar automáticamente un `WorkoutSegment` cada `500 m` y permitir parcial manual, retorno a `Inicio` dejando la sesión minimizada en `ActiveSessionMiniBanner`, y cancelación voluntaria con opción de guardar métricas en historial (`min/avg/max HR`, calorías, parciales) o descartarlas.

---

## 5. Requisitos no funcionales

- **RNF-01 (Latencia de HUD y control):** Actualización de instantánea `LiveTelemetrySnapshot` a `1 Hz` estable; comandos de resistencia `-`/`+` encolados en `< 250 ms`.
- **RNF-02 (Resiliencia BLE y Wear):** Ante corte temporal de ProForm Sport RL o Pixel Watch, mostrar badge `"Reconectando..."` sin congelar el cronómetro ni perder acumulados (`MonotonicCounterAccumulator`).
- **RNF-03 (Presupuesto gráfico 3D y táctil):** Cero asignaciones GC en `onFrame`, resolución dinámica activa (`0.70f..1.0f`) y controles táctiles críticos `>= 48–56 dp` sin bloquear gestos orbitales sobre el viewport 3D.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Consola ProForm ignora cambio de resistencia** | Firmware en programa interno no confirma `byte[11]` tras `3` ciclos (`PROTO-0002`) o estado `ReadOnlyUnauthorized` | Mostrar aviso no bloqueante `"Resistencia en modo manual en consola"` y continuar telemetría con normalidad. |
| **Desconexión BLE durante recorrido** | Pérdida de señal de la máquina > `5 s` | `LiveTelemetrySnapshot` marca métricas mecánicas como `STALE`/`EXPIRED`, pausa comandos de resistencia pendientes y al reconectar absorbe reinicio a 0 (`DOM-0002`) y re-aplica el nivel del bloque actual. |
| **Fallo o ausencia de `.filamat` / `.glb` o GPU sin Filament** | Assets CC0 externos aún no empaquetados o fallo de inicialización nativa | Usar materiales PBR nativos y `ProceduralPlaceholderMeshes`; si Filament no inicializa, conmutar automáticamente a `RowingSceneryCanvas` 2D. |
| **Velocidad 0 en recorrido por distancia** | Usuario deja de remar antes de un cambio de tramo | El controlador no dispara cuenta atrás errónea (`Pace.Unavailable`); si auto-pausa está activa, entra en `Paused(AUTO_INACTIVITY)`. |

---

## 7. Contratos y modelos afectados

- Modelos de dominio: `WorkoutSession`, `WorkoutSegment`, `LiveTelemetrySnapshot`, `Pace`, `MonotonicCounterAccumulator`, `SensorFusionEngine` (`DOM-0001`, `DOM-0002`), `MachineCourse`, `CourseBlock`, `CourseResistanceController`, `SceneryMediaSource`, `SavedWorkoutPlan` (`DOM-0003`).
- Contratos y protocolos: `PROTO-0001`, `PROTO-0002`, `PROTO-0003`, `CONT-GEMINI-001`.
- UI: `UI-0001`, `UI-0004` (`v2.0.0`), `UI-0005` (`v3.3.0`).

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Cambio automático de resistencia con aviso 5 s):**
  - **Given** un recorrido `TIME_BASED` conectado a una ProForm Sport RL donde el bloque `2` (`intensidad 0.5 → nivel 13`) comienza en `t = 120 s`,
  - **When** el reloj activo alcanza `t = 115 s` y posteriormente `t = 120 s`,
  - **Then** en `t = 115 s` se muestra el aviso `"Nivel 13 en 5s"` y en `t = 120 s` se envía el comando TX de nivel `13` (`PROTO-0002`).
- **CA-02 (SmartAdjust relativo entre bloques):**
  - **Given** un usuario en nivel base `13` que pulsa `+` dos veces (`userOffsetSteps = +2`, nivel `15`),
  - **When** el recorrido avanza al siguiente bloque con nivel base `16` y luego pulsa `"Restablecer plan"`,
  - **Then** al entrar al nuevo bloque la app solicita nivel `18`, y tras restablecer vuelve al nivel base `16`.
- **CA-03 (Rotación Portrait ↔ Landscape, 3D sin quilla y Foreground Service):**
  - **Given** una sesión de remo activa en `Rowing3DViewport` con ProForm Sport RL y Pixel Watch conectados,
  - **When** el usuario rota el dispositivo a horizontal o regresa temporalmente a `Inicio`,
  - **Then** el entorno 3D Filament continúa renderizando sin quilla/proa ni pérdida de estado, la sesión sigue activa en `WorkoutForegroundService` y aparece `ActiveSessionMiniBanner` cuando está minimizada.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03`, `RF-04` | `CA-03` | `verification/fixtures/proform-sport-rl/`, `wearos-pixel-watch/`, `google-integrations/` | `android/feature/rowing-workout`, `android/core/data` |
| `RF-05`, `RF-06` | `CA-01`, `CA-02` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain`, `android/feature/rowing-workout` |
