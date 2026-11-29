# [SPEC-0004] Historial Unificado de Entrenamientos y Analíticas

- **ID:** `SPEC-0004`
- **Título:** Historial Unificado, Detalle de Sesión por Modalidad y Progresión por Ejercicio
- **Estado:** `Approved`
- **Versión:** `1.0.0`
- **Módulo Android asociado:** `android/feature/workout-history`
- **ADRs / Protocolos relacionados:** `ADR-0002`, `DOM-0001`, `DOM-0002`, `DOM-0003`, `UI-0001`

---

## 1. Contexto y objetivo

La pestaña **Historial** (`UI-0001`) consolida todos los entrenamientos completados en FitBud —tanto sesiones en máquinas de fitness (remo ProForm Sport RL / FTMS) como sesiones de fuerza— ofreciendo una línea temporal unificada filtrable, métricas semanales de adherencia y pantallas de detalle especializadas por modalidad más gráficas de progresión por ejercicio.

---

## 2. Alcance

### In-Scope (Incluido)
- Vista principal de historial cronológico descendente con filtros rápidos: **`Todos`**, **`Máquinas / Remo`** y **`Fuerza`**.
- Cabecera de resumen semanal: número de entrenamientos, racha de semanas activas consecutivas, tiempo total activo, distancia acumulada en máquinas y volumen acumulado en fuerza.
- Tarjetas de sesión adaptadas según modalidad (`ROWING`/máquinas vs `STRENGTH`), mostrando icono de FC media si hubo wearable conectado.
- **Pantalla de detalle de sesión de Remo / Máquinas**:
  - Resumen agregado (`activeDurationMillis`, distancia total, ritmo medio `/500m`, potencia media/máx, cadencia media, calorías, FC media/máx).
  - Gráficas temporales sobre `MetricSample` (velocidad/ritmo, potencia, resistencia y frecuencia cardíaca).
  - Tabla de `WorkoutSegment` (parciales de `500 m` o manuales) y desglose de tiempo en zonas `Z1–Z5`.
- **Pantalla de detalle de sesión de Fuerza**:
  - Duración, volumen total (`kg`/`lb`), total de series completadas, conteo de PRs logrados y bloque de FC/zonas si hubo Pixel Watch conectado.
  - Desglose completo de ejercicios realizados con sus series (`W`/`D`/`F`/normal, peso, reps, RPE y badges `PR`).
  - Resumen de volumen por grupo muscular (`MuscleGroup`).
- **Analítica de progresión por ejercicio de fuerza** (accesible desde detalle de ejercicio o catálogo):
  - Gráficas históricas de evolución de **Peso máximo**, **1RM estimado (Epley)** y **Volumen total por sesión**, más listado de récords históricos del ejercicio.
- Acciones sobre una sesión completada: editar título/notas, **repetir recorrido o rutina** (iniciando nueva sesión) y **eliminar sesión** (*soft-delete* compatible con futura sincronización).

### Out-of-Scope (Excluido explícitamente)
- Exportación directa a plataformas de terceros distintas de Health Connect (FIT/TCX/Strava) en v1.
- Comparativas sociales o tablas de clasificación.

---

## 3. Historias de usuario

- **HU-01:** Como usuario que combina remo y pesas durante la semana, quiero ver todo mi historial en un mismo sitio con filtros rápidos por tipo y resumen semanal.
- **HU-02:** Como remero, quiero inspeccionar mis parciales cada 500 m, la curva de vatios y cuánto tiempo pasé en cada zona de frecuencia cardíaca.
- **HU-03:** Como practicante de fuerza, quiero abrir cualquier ejercicio (ej. *Press de banca*) y ver mi gráfica histórica de 1RM estimado y peso máximo para comprobar si progreso.

---

## 4. Requisitos funcionales

- **RF-01 (Listado unificado y filtros):** Mostrar todas las `WorkoutSession` en estado `Completed` (excluyendo registros con `deletedAtUtc != null`) ordenadas de más reciente a más antigua, con chips de filtro `Todos | Máquinas | Fuerza` y paginación eficiente desde Room.
- **RF-02 (Resumen y racha semanal):** Calcular en tiempo real para la semana calendario en curso (lunes–domingo): sesiones completadas, racha de semanas consecutivas con al menos `1` sesión, duración activa total, metros en máquinas y volumen de fuerza.
- **RF-03 (Detalle de sesión de máquina):** Cargar `SessionSummary`, `WorkoutSegment` y series de `MetricSample` de la sesión seleccionada, renderizando gráficas de líneas suavizadas y desglose de tiempo en `Z1–Z5`.
- **RF-04 (Detalle de sesión de fuerza):** Cargar `StrengthExerciseEntry` y `StrengthSetLog` ordenados, mostrar distribución por `MuscleGroup` y renderizar tarjetas de FC media/máx + calorías cuando existan muestras de wearable asociadas a la sesión.
- **RF-05 (Progresión por ejercicio):** Dado un `exerciseId`, consultar todas las sesiones `Completed` donde aparezca con al menos una serie `isCompleted && setType != WARMUP` y graficar evolución temporal de `MAX_WEIGHT`, `MAX_ESTIMATED_1RM` y volumen de sesión para ese ejercicio.
- **RF-06 (Gestión de sesión):** Permitir editar notas/título, lanzar acción *"Repetir entrenamiento"* (navegando a `rowing-workout` o `strength-workout` con el mismo recorrido/rutina) y eliminar con confirmación (*soft-delete* en `core/data` marcando `deletedAtUtc` y estado `PENDING` para futuro sync).

---

## 5. Requisitos no funcionales

- **RNF-01 (Rendimiento de lectura):** La carga de la primera página del historial debe completarse en `< 200 ms`; el cálculo de gráficas de una sesión con `3600` muestras (`1 hora` a `1 Hz`) debe usar *downsampling* determinista si supera `300` puntos en pantalla para mantener `60 fps`.
- **RNF-02 (Consistencia de unidades):** Respetar la preferencia global `kg` / `lb` en todas las tarjetas, detalles y gráficas de progresión sin alterar los valores almacenados en `kg`.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Historial vacío** | Primer uso sin sesiones completadas | Mostrar estado vacío motivador con accesos directos a `Remo` y `Fuerza`. |
| **Sesión de fuerza sin wearable o remo sin pulso** | No existen muestras `HEART_RATE` en la sesión | Ocultar limpiamente el bloque de gráficas/zonas de FC sin mostrar ceros erróneos. |
| **Borrado de última sesión con PR** | Usuario elimina una sesión que contenía récords | Al consultar progresión o futuras sesiones, los PRs históricos se recalculan sobre las sesiones activas restantes (`deletedAtUtc == null`). |

---

## 7. Contratos y modelos afectados

- Modelos de dominio (`specs/domain/`): `WorkoutSession`, `SessionSummary`, `WorkoutSegment`, `MetricSample`, `HeartRateZone` (`DOM-0001`), `StrengthExerciseEntry`, `StrengthSetLog`, `PersonalRecordType`, `StrengthAnalyticsEngine` (`DOM-0003`).
- Persistencia (`ADR-0002`): Consultas paginadas Room + *soft-delete* (`deletedAtUtc`).
- UI (`specs/ui/`): Pestaña 3 (`Historial`) de `UI-0001`.

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Filtrado unificado):**
  - **Given** existen `2` sesiones completadas de `ROWING` y `3` de `STRENGTH`,
  - **When** el usuario abre `Historial` y alterna entre los filtros `Todos`, `Máquinas` y `Fuerza`,
  - **Then** ve `5`, `2` y `3` tarjetas respectivamente, manteniendo el orden cronológico descendente.
- **CA-02 (Detalle de remo con splits y zonas):**
  - **Given** una sesión de `ROWING` completada de `2000 m` (`4` parciales de `500 m`) con muestras de `HEART_RATE` del Pixel Watch,
  - **When** el usuario abre su detalle,
  - **Then** visualiza los `4` parciales con ritmo/potencia por parcial, las gráficas de telemetría y la distribución en zonas `Z1–Z5`.
- **CA-03 (Progresión histórica y soft-delete):**
  - **Given** un ejercicio con `3` sesiones previas donde la más reciente tuvo un PR y es eliminada por el usuario,
  - **When** consulta la gráfica de progresión del ejercicio,
  - **Then** la sesión eliminada desaparece (*soft-delete*) y el récord vigente vuelve al máximo real de las `2` sesiones restantes.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03` | `CA-01`, `CA-02` | `verification/scenarios/` (historial multi-modalidad) | `android/feature/workout-history` |
| `RF-04`, `RF-05`, `RF-06` | `CA-03` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain`, `android/core/data`, `android/feature/workout-history` |
