# [SPEC-0004] Historial Unificado, Cuadro de Mando, Exportación JSON/Drive e Importación CSV

- **ID:** `SPEC-0004`
- **Título:** Cuadro de Mando, Mapa Muscular, Readiness, Exportación JSON/TCX/FIT/Drive e Importación Hevy
- **Estado:** `Approved`
- **Versión:** `2.2.0`
- **Fecha:** `2026-12-19`
- **Módulo Android asociado:** `android/feature/workout-history`
- **ADRs / Protocolos / Contratos relacionados:** [`ADR-0002`](../../architecture/adr/ADR-0002-encrypted-local-persistence-and-serialization.md), [`ADR-0006`](../../architecture/adr/ADR-0006-optional-google-cloud-and-ai-integrations.md), [`ADR-0007`](../../architecture/adr/ADR-0007-room-migrations-and-preferences-persistence.md), [`DOM-0001`](../../domain/canonical-domain-model.md), [`DOM-0002`](../../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../../domain/training-programs-and-strength-model.md), [`PROTO-0004`](../../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`UI-0001`](../../ui/navigation-and-design-system.md), [`CONT-HIST-001`](../../contracts/history-export-v1.schema.json), [`CONT-AI-EXPORT-001`](../../contracts/ai-workout-export-v1.schema.json), [`CONT-HEVY-CSV-001`](../../contracts/hevy-csv-import-v1.md), [`CHG-0022`](../../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md), [`CHG-0023`](../../changes/CHG-0023-wave4-interactive-wearos-v2-autobackup-and-fit-export.md), [`CHG-0025`](../../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md)

---

## 1. Contexto y objetivo

La pestaña **Historial** (`UI-0001`) consolida todos los entrenamientos completados o importados en FitBud —sesiones en máquinas de remo (ProForm Sport RL / FTMS) y sesiones de fuerza— ofreciendo un **cuadro de mando visual multiventana**, calendario mensual en `Inicio`, exportación abierta en JSON, respaldo enriquecido en Google Drive para herramientas de IA e importación completa desde archivos CSV de Hevy.

---

## 2. Alcance

### In-Scope (Incluido)
- **Cuadro de mando visual y filtros combinados (`CHG-0001`, `CHG-0002` `#14`):**
  - Filtros de modalidad: **`Todos`**, **`Máquinas / Remo`** y **`Fuerza`**.
  - Selector de ventana temporal: **`1S` (`7 d`), `1M` (`30 d`), `3M` (`90 d`), `1A` (`365 d`), `Todo`**.
  - Tarjetas KPI agregadas (sesiones, tiempo total, volumen total, distancia en máquina, series/reps totales, racha semanal, calorías, FC media) y gráficas de barras `MetricBarChart` (evolución de volumen, duración, distribución muscular/zonas).
- **Registro detallado de cada sesión:** fecha/hora, duración activa, volumen total (`kg`/`lb`), título de recorrido guiado (si aplica), total de series y repeticiones, FC mínima/media/máxima y calorías estimadas.
- **Calendario del mes en curso en `Inicio` (`CHG-0015`):** `CurrentMonthCalendarCard` (`L M X J V S D`) resaltando el día actual y días entrenados con resumen interactivo al pulsar un día activo.
- **Analítica por ejercicio y telemetría de sesión:** gráficas de progresión (`MAX_WEIGHT`, `MAX_ESTIMATED_1RM` Epley, volumen) y *downsampling* determinista de telemetría (`<= 300` puntos) + desglose en zonas `Z1–Z5`.
- **Exportación abierta, interoperable y respaldo automático:**
  - Exportación completa local a archivo JSON (`FitBudHistoryExportV1`, `CONT-HIST-001`) mediante Android Storage Access Framework (`CreateDocument`).
  - **Exportación estándar `.tcx` / `.fit` (`CHG-0023`):** exportación por sesión cardio/remo mediante SAF para Strava, Intervals.icu o Garmin Connect sin nube intermedia.
  - Respaldo estructurado para AI Coach en Google Drive (`FitBudAiWorkoutExportV1`, `CONT-AI-EXPORT-001`, `PROTO-0004`) hacia carpeta SAF (`OpenDocumentTree`) o Drive REST API v3, más **programación semanal desatendida vía `WorkManager`**.
- **Analíticas avanzadas Ola 3 (`CHG-0022`):**
  - **Mapa Anatómico Muscular y Fatiga (`MuscleHeatmap`):** distribución frontal/posterior (`1.0` primario / `0.5` secundario), ratio empuje/tracción y recuperación muscular `24–48 h` (`FRESH`, `RECOVERING`, `FATIGUED`).
  - **Índice de Preparación (*ReadinessSnapshot* `0..100`):** carga aguda `7 d` vs crónica `28 d` + métricas de recuperación Health Connect alimentando `Inicio` y `AiRecommendationEngine`.
  - **Tendencias Corporales y Comparativa de Periodos:** gráficas sobre histórico `BodyMeasurementEntry` (`peso`, `% grasa`, perímetros) y delta porcentual `Periodo actual vs anterior`.
  - **Tarjeta Compartible Local-First:** generación on-device de PNG *Volt & Obsidian* compartible mediante Share Sheet de Android.
- **Importación CSV de Hevy (`CHG-0012`, `CHG-0015`, `CONT-HEVY-CSV-001`):**
  - Importación idempotente vía `OpenDocument` de `workout_data.csv` (sesiones de fuerza, series, ejercicios custom `hevy-ex-<slug>` y reconstrucción automática de planes `hevy-plan-<hash>` hacia `Explorar`) y `measurement_data.csv` (`BodyMeasurementEntryEntity` + mezcla de valores más recientes en `UserPhysiologyProfile`).
- **Acciones por sesión:** repetir entrenamiento, compartir tarjeta PNG, exportar `.tcx`/`.fit` y eliminar (*soft-delete* con `deletedAtUtc` y actualización de récords).

### Out-of-Scope (Excluido explícitamente)
- Sincronización OAuth automática con APIs de terceros no especificadas (p. ej. subida directa en la nube a Strava sin archivo `.tcx`/`.fit`).
- Comparativas sociales públicas o tablas de clasificación entre usuarios.

---

## 3. Historias de usuario

- **HU-01:** Como usuario que combina remo y fuerza, quiero analizar mi evolución en ventanas de `1S`, `1M`, `3M`, `1A` o `Todo` desde un cuadro de mando visual y revisar en el calendario mensual qué días entrené.
- **HU-02:** Como usuario que viene de Hevy, quiero importar mi histórico `workout_data.csv` y `measurement_data.csv` sin duplicados para conservar mis récords, rutinas y medidas en FitBud.
- **HU-03:** Como atleta que analiza sus datos con herramientas externas o coach de IA, quiero exportar todo mi historial en JSON abierto o respaldarlo directamente en mi carpeta de Google Drive.

---

## 4. Requisitos funcionales

- **RF-01 (Listado unificado, filtros y ventanas temporales):** Mostrar todas las `WorkoutSession` activas (`deletedAtUtc == null`) ordenadas de forma descendente, filtrables combinadamente por modalidad (`ALL | MACHINES | STRENGTH`) y ventana temporal (`WEEK_1 | MONTH_1 | MONTH_3 | YEAR_1 | ALL`).
- **RF-02 (Cuadro de mando KPI, gráficas y calendario mensual):** Calcular `PeriodAnalyticsSummary` (sesiones, duración, volumen, series, reps, distancia, calorías y buckets `volumeBuckets`/`durationBuckets`) y alimentar `CurrentMonthCalendarCard` en `Inicio`.
- **RF-03 (Detalle de sesión de máquina y telemetría):** Cargar `WorkoutSegment` y `MetricSample`, aplicando *downsampling* determinista (`TelemetryDownsampler`) a `<= 300` puntos y calculando distribución `Z1–Z5`.
- **RF-04 (Progresión histórica y marcas reales):** Dado un `exerciseId`, calcular evolución histórica de `MAX_WEIGHT`, `MAX_ESTIMATED_1RM` y volumen sobre sesiones activas (`setType != WARMUP`), sirviendo además de única fuente para la columna *Anterior* y PRs reales en fuerza (`CHG-0015`).
- **RF-05 (Exportación JSON/TCX/FIT y respaldo Drive/WorkManager):** Generar JSON conforme a `FitBudHistoryExportV1` (`CONT-HIST-001`), `.tcx`/`.fit` por sesión cardio vía SAF y `FitBudAiWorkoutExportV1` (`CONT-AI-EXPORT-001`) manual o semanal (`WorkManager`) en Drive/SAF (`PROTO-0004`).
- **RF-06 (Importación idempotente de Hevy CSV):** Parsear `workout_data.csv` y `measurement_data.csv` conforme a `CONT-HEVY-CSV-001` usando IDs deterministas (`hevy-w-*`, `hevy-s-*`, `hevy-m-*`, `hevy-plan-*`), mostrando confirmación mediante `AutoDismissNotificationModal`.
- **RF-07 (Gestión de sesión):** Permitir repetir entrenamiento y eliminar (*soft-delete* marcando `deletedAtUtc` y `syncState = PENDING`).

---

## 5. Requisitos no funcionales

- **RNF-01 (Rendimiento de lectura y exportación):** Carga inicial del cuadro de mando en `< 200 ms`; *downsampling* determinista de `3600` muestras a `<= 300` puntos para mantener `60 fps`.
- **RNF-02 (Consistencia de unidades):** Respetar la preferencia global `METRIC` (`kg`) / `IMPERIAL` (`lb`) en tarjetas, gráficas y cuadro de mando sin modificar los valores canónicos en `kg` almacenados en Room.
- **RNF-03 (Idempotencia ante reimportación):** Reimportar un mismo archivo CSV de Hevy no debe generar sesiones, series, planes ni mediciones duplicadas.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Historial vacío en ventana seleccionada** | Primer uso o ventana `1S` sin entrenamientos | Mostrar estado vacío limpio y métricas en `0` sin dividir por cero en gráficas. |
| **Sesión sin wearable de pulso** | No existen muestras `HEART_RATE` en la sesión | Mostrar `--` en FC mín./med./máx. y ocultar el desglose de zonas `Z1–Z5`. |
| **Borrado de sesión con PR histórico** | Usuario elimina una sesión que contenía récords | Al consultar progresión o futuras sesiones, los récords y columna *Anterior* se recalculan sobre las sesiones activas restantes (`deletedAtUtc == null`). |
| **CSV de Hevy con BOM UTF-8, comas internas o filas incompletas** | Usuario selecciona archivo CSV corrupto parcial o en idioma español/inglés | Parsear BOM, comillas RFC-4180 y meses ES/EN; descartar filas inválidas de forma segura o reportar `HevyCsvType.UNKNOWN` sin crashear. |

---

## 7. Contratos y modelos afectados

- Contratos: `history-export-v1.schema.json` (`CONT-HIST-001`), `ai-workout-export-v1.schema.json` (`CONT-AI-EXPORT-001`), `hevy-csv-import-v1.md` (`CONT-HEVY-CSV-001`).
- Persistencia (`ADR-0002`, `ADR-0007`): `FitBudDatabase v4` (`WorkoutSessionEntity`, `StrengthSetLogEntity`, `SavedWorkoutPlanEntity`, `BodyMeasurementEntryEntity`), `HistoryJsonExporter`, `HevyCsvImporter`.
- UI: Pestaña `Historial` y `CurrentMonthCalendarCard` en `UI-0001`.

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Filtrado por modalidad y ventanas temporales):**
  - **Given** existen `5` sesiones distribuidas entre `-2 d`, `-20 d` y `-200 d` (mezclando `ROWING` y `STRENGTH`),
  - **When** el usuario alterna modalidad (`ALL` / `MACHINES` / `STRENGTH`) y ventana (`1S`, `1M`, `Todo`),
  - **Then** `visibleSessions` y `PeriodAnalyticsSummary` (totales + `volumeBuckets`/`durationBuckets`) reflejan exactamente las sesiones activas de ese corte.
- **CA-02 (Detalle de remo con splits y downsampling):**
  - **Given** una sesión de `ROWING` de `2000 m` con `3600` muestras a `1 Hz`,
  - **When** el usuario abre su detalle,
  - **Then** visualiza los parciales de `500 m`, series reducidas a `<= 300` puntos y distribución en zonas `Z1–Z5`.
- **CA-03 (Progresión histórica y soft-delete):**
  - **Given** un ejercicio con `3` sesiones previas donde la más reciente tuvo un PR y es eliminada,
  - **When** consulta la gráfica de progresión del ejercicio,
  - **Then** la sesión eliminada desaparece (*soft-delete*) y el récord vigente vuelve al máximo real de las `2` sesiones restantes.
- **CA-04 (Importación CSV de Hevy idempotente y exportación JSON):**
  - **Given** archivos `workout_data.csv` y `measurement_data.csv` válidos importados dos veces consecutivas,
  - **When** se completa la segunda importación y luego el usuario exporta JSON (`FitBudHistoryExportV1`),
  - **Then** no se duplican sesiones ni mediciones, se generan los planes `hevy-plan-<hash>` en `Explorar` y el JSON exportado cumple `CONT-HIST-001`.
- **CA-05 (Mapa anatómico muscular, Readiness, tendencias corporales y Share Card sin PII):**
  - **Given** sesiones activas de fuerza y remo en los últimos `28` días y registros opcionales de `BodyMeasurementEntry`,
  - **When** el usuario abre `MuscleHeatmap` en `Historial`, consulta `Evolución Corporal`, revisa `ReadinessBadgeCard` en `Inicio` o pulsa `Compartir`,
  - **Then** el mapa colorea músculos primarios (`1.0`) y secundarios (`0.5`), marca fatiga `< 48 h`, muestra deltas frente al periodo previo, calcula `ReadinessSnapshot ∈ [0..100]` alimentando `AiRecommendationEngine` y genera un PNG `1080×1350` *Volt & Obsidian* vía `FileProvider` sin PII ni subida a la nube.
- **CA-06 (Exportación `.tcx` y backup semanal `WorkManager`):**
  - **Given** una sesión de `ROWING` con muestras UTC y un destino SAF/Drive configurado,
  - **When** el usuario exporta a `.tcx` o se ejecuta el trabajador semanal programado,
  - **Then** el archivo TCX incluye trackpoints válidos coherentes con `SessionSummary` y el backup JSON queda guardado sin duplicar sesiones.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03` | `CA-01`, `CA-02`, `CA-05` | `verification/fixtures/domain-strength-and-courses/`, `domain-waves/` | `android/feature/workout-history`, `android/core/domain` |
| `RF-04`, `RF-05`, `RF-06`, `RF-07` | `CA-03`, `CA-04`, `CA-06` | `verification/fixtures/hevy/`, `google-integrations/` | `android/core/data`, `android/feature/workout-history` |
