# [SPEC-0002] Entrenamiento Guiado en Máquina de Remo

- **ID:** `SPEC-0002`
- **Título:** Experiencia de Remo Guiado con Escenografía y Control Dinámico de Resistencia
- **Estado:** `Approved`
- **Versión:** `1.0.0`
- **Módulo Android asociado:** `android/feature/rowing-workout`
- **ADRs / Protocolos relacionados:** `ADR-0001`, `ADR-0003`, `PROTO-0001`, `PROTO-0002`, `PROTO-0003`, `DOM-0001`, `DOM-0002`, `DOM-0003`, `UI-0001`

---

## 1. Contexto y objetivo

Esta funcionalidad materializa la sección principal de entrenamiento con **máquinas de fitness** (arrancando por máquinas de remo como la **ProForm Sport RL** y remos **FTMS**). Reproduce una experiencia inmersiva 100% offline-first: ofrece recorridos estructurados con cambio dinámico y automático de resistencia, escenografía animada en pantalla reactiva al ritmo real de palada, ajuste inteligente (*SmartAdjust*) y fusión simultánea con constantes vitales del **Google Pixel Watch**.

---

## 2. Alcance

### In-Scope (Incluido)
- Biblioteca offline precargada de recorridos (`MachineCourse`):
  - **Por distancia (`DISTANCE_BASED`)**: p. ej. `2000 m`, `5000 m`.
  - **Por tiempo / intervalos (`TIME_BASED`)**: p. ej. `20 min HIIT`, `30 min Base Aeróbica`.
  - **Remo Libre**: sesión sin guion de bloques, con escenografía abierta y control manual `-` / `+`.
- Vista previa de recorrido con gráfica del perfil de intensidad, duración/distancia estimada, nivel de dificultad y estado de máquina/reloj.
- Pantalla de sesión en vivo adaptativa **Portrait + Landscape**:
  - Escenografía **2D procedural en Compose** (`SceneryMediaSource.Procedural2D`: `ALPINE_LAKE`, `NORDIC_FJORD`, `CITY_RIVER`, `SUNSET_BAY`) cuya velocidad de desplazamiento del paisaje, olas y estela de bote responde en tiempo real a `SPEED` (`m/s`) y `CADENCE` (`spm`).
  - HUD superpuesto con métricas en vivo: ritmo `/500m` (`Pace`), potencia (`W`), cadencia (`spm`), distancia acumulada (`m`), parcial actual (`500 m`), resistencia actual y frecuencia cardíaca + zona `Z1–Z5` (indicando la fuente activa, p. ej. Pixel Watch).
- Control automático de resistencia (`CourseResistanceController`, `DOM-0003`):
  - Mapeo de intensidad normalizada `[0.0..1.0]` a `1..24` (`PROTO-0002`) o rango `0x2AD6` (`PROTO-0001`).
  - Cuenta atrás visual de **`5 s`** antes de cada cambio de tramo (`UpcomingResistanceChange`).
  - **SmartAdjust**: botones grandes `-` / `+` (`>= 56 dp`) que aplican un offset relativo persistente a los tramos posteriores y botón `"Restablecer plan"`.
- Parciales automáticos de `500 m` (`AUTO_DISTANCE`) y botón de parcial manual (`MANUAL`).
- Ejecución respaldada por `WorkoutForegroundService` con notificación persistente, pausa manual y auto-pausa opcional configurable.

### Out-of-Scope (Excluido explícitamente)
- Reproducción de vídeo MP4 local o streaming online (`LocalVideo` / `RemoteVideo` quedan modelados en `DOM-0003` para v1.1+).
- Creador de recorridos personalizados por el usuario dentro de la app (v1.x).

---

## 3. Historias de usuario

- **HU-01:** Como usuario de una ProForm Sport RL, quiero elegir un recorrido guiado (por distancia o intervalos de tiempo) y que la app ajuste automáticamente la resistencia mientras veo avanzar la escenografía al ritmo de mis paladas.
- **HU-02:** Como usuario con Pixel Watch, quiero ver en tiempo real mi pulso y zona `Z1–Z5` sobre el HUD de remo, y que las calorías prioricen mi reloj automáticamente.
- **HU-03:** Como usuario en mitad de un tramo demasiado duro o suave, quiero pulsar `+` o `-` para adaptar el nivel (*SmartAdjust*) y que los siguientes tramos respeten ese ajuste relativo.

---

## 4. Requisitos funcionales

- **RF-01 (Catálogo y selección de recorridos):** Listar los recorridos precargados filtrables por tipo (`Distancia`, `Tiempo/HIIT`, `Remo Libre`) y dificultad (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`), mostrando su perfil visual de intensidad.
- **RF-02 (Flexibilidad de inicio):** Permitir iniciar la sesión con `Máquina + Pixel Watch`, `solo Máquina`, o `solo Pixel Watch` (modo libre con aviso de máquina no conectada y opción de *hot-attach*).
- **RF-03 (Escenografía reactiva 2D):** Renderizar una escena 2D animada a `60 fps` (cuando la velocidad > `0`) cuyo desplazamiento horizontal/paralaje y animación de remos/agua escalen proporcionalmente con `LiveTelemetrySnapshot.speedMps` y `cadence`, deteniéndose suavemente cuando el usuario deja de remar o entra en `Paused`.
- **RF-04 (HUD y diseño adaptativo Portrait/Landscape):** Mostrar en tiempo real: cronómetro activo, ritmo `/500m`, potencia (`W`), cadencia (`spm`), distancia total (`m`), progreso del recorrido (`%` o barra de bloques), resistencia actual (`nivel`) y bloque de pulso (`bpm`, `HeartRateZone`, icono de fuente activa y frescura). Al rotar el teléfono a horizontal, pasar automáticamente a modo *Landscape* inmersivo sin perder estado ni desconectar sensores.
- **RF-05 (Control dinámico + SmartAdjust + Aviso 5s):** Enviar el nivel calculado por `CourseResistanceController` al adaptador BLE (`PROTO-0002` / `PROTO-0001`) al entrar en cada `CourseBlock`, mostrar banner de cuenta atrás `5..1 s` antes del cambio, permitir ajuste `+`/`-` (`userOffsetSteps`) y mostrar chip `"Plan ajustado (+N / -N) · Restablecer"` cuando `userOffsetSteps != 0`.
- **RF-06 (Parciales y ciclo de vida):** Generar automáticamente un `WorkoutSegment` cada `500 m` en sesiones de remo (y permitir parcial manual), soportar Pausa/Reanudar/Finalizar/Descartar (`DOM-0001`), y mantener `WorkoutForegroundService` activo con persistencia incremental por lotes en `core/data`.

---

## 5. Requisitos no funcionales

- **RNF-01 (Latencia de HUD y control):** Actualización de instantánea `LiveTelemetrySnapshot` a `1 Hz` estable; comandos manuales de resistencia `+`/`-` encolados en `< 250 ms`.
- **RNF-02 (Resiliencia BLE y Wear):** Ante corte temporal de ProForm Sport RL o Pixel Watch, mostrar badge discreto `"Reconectando..."` sin congelar el cronómetro ni perder acumulados (`MonotonicCounterAccumulator`).
- **RNF-03 (Ergonomía táctil):** Botones `+`, `-` y `Pausa` con tamaño mínimo `56 dp` para manipulación cómoda durante el ejercicio.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Consola ProForm ignora cambio de resistencia** | Firmware en programa interno no confirma `byte[11]` tras `3` ciclos (`PROTO-0002`) | Mostrar aviso no bloqueante `"Resistencia en modo manual en consola"` y continuar telemetría con normalidad. |
| **Desconexión BLE durante recorrido** | Pérdida de señal de la máquina > `5 s` | `LiveTelemetrySnapshot` marca métricas mecánicas como `STALE`/`EXPIRED`, pausa comandos de resistencia pendientes y al reconectar absorbe reinicio de contador a 0 (`DOM-0002`) y re-aplica nivel del bloque actual. |
| **Pérdida temporal de Pixel Watch** | Reloj sin pulso `> 5 s` | Si la máquina reporta pulso, *failover* automático (`DOM-0002`); si no, muestra `-- bpm` y sigue registrando toda la sesión mecánica. |
| **Velocidad 0 en recorrido por distancia** | Usuario deja de remar antes de un cambio de tramo | El controlador no dispara cuenta atrás errónea (`Pace.Unavailable`); si auto-pausa está activa, entra en `Paused(AUTO_INACTIVITY)`. |

---

## 7. Contratos y modelos afectados

- Modelos de dominio (`specs/domain/`): `WorkoutSession`, `WorkoutSegment`, `LiveTelemetrySnapshot`, `Pace`, `MonotonicCounterAccumulator`, `SensorFusionEngine` (`DOM-0001`, `DOM-0002`), `MachineCourse`, `CourseBlock`, `CourseResistanceController`, `SceneryMediaSource` (`DOM-0003`).
- Protocolos (`specs/protocols/`): `PROTO-0001`, `PROTO-0002`, `PROTO-0003`.
- UI (`specs/ui/`): `UI-0001` (Portrait/Landscape adaptativo + paleta `Z1–Z5`).

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Cambio automático de resistencia con aviso 5 s):**
  - **Given** un recorrido `TIME_BASED` conectado a una ProForm Sport RL donde el bloque `2` (`intensidad 0.5 → nivel 13`) comienza en `t = 120 s`,
  - **When** el reloj activo alcanza `t = 115 s` y posteriormente `t = 120 s`,
  - **Then** en `t = 115 s` se muestra el aviso `"Nivel 13 en 5s"` y en `t = 120 s` se envía el comando TX de nivel `13` (`PROTO-0002`).
- **CA-02 (SmartAdjust relativo entre bloques):**
  - **Given** un usuario en nivel base `13` que pulsa `+` dos veces (`userOffsetSteps = +2`, nivel `15`),
  - **When** el recorrido avanza al siguiente bloque con nivel base `16` y luego el usuario pulsa `"Restablecer plan"`,
  - **Then** al entrar al nuevo bloque la app solicita nivel `18`, y tras restablecer vuelve al nivel base `16`.
- **CA-03 (Rotación Portrait ↔ Landscape y Foreground Service):**
  - **Given** una sesión de remo activa con ProForm Sport RL y Pixel Watch conectados,
  - **When** el usuario rota el dispositivo a horizontal o bloquea la pantalla durante `2 minutos`,
  - **Then** la sesión continúa capturando muestras en segundo plano sin perder distancia ni pulso y la UI adapta el HUD sobre la escenografía sin reiniciar la sesión.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03`, `RF-04` | `CA-03` | `verification/fixtures/proform-sport-rl/`, `wearos-pixel-watch/` | `android/feature/rowing-workout` |
| `RF-05`, `RF-06` | `CA-01`, `CA-02` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain`, `android/feature/rowing-workout` |
