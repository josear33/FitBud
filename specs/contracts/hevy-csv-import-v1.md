# [CONT-HEVY-CSV-001] Contrato de Importación CSV Hevy (`workout_data.csv` y `measurement_data.csv`)

- **ID:** `CONT-HEVY-CSV-001`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-29`
- **Módulos derivados:** `android/core/data` (`HevyCsvParser.kt`, `HevyCsvImporter.kt`, `HevyCsvModels.kt`), `android/core/ui` (`ExternalImportOverlay.kt`), `android/feature/workout-history`, `android/app`
- **Referencias:** [`CONST-0001`](../constitution.md), [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`CHG-0012`](../changes/CHG-0012-proform-telemetry-unlock-and-hevy-csv-import.md), [`CHG-0015`](../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md), [`CHG-0037`](../changes/CHG-0037-external-import-blocking-progress-and-dismissal.md)

---

## 1. Formato de `workout_data.csv` (14 columnas)

Codificación UTF-8 (con tolerancia a BOM `\uFEFF` en cabecera), separador `,` compatible con RFC 4180 (comillas dobles `"` escapando comas y saltos de línea internos).

```text
title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
```

### Reglas de mapeo e IDs deterministas
- **Agrupación de sesión:** Por par único `(title, start_time)`.
  - `sessionId = "hevy-w-" + sha256Prefix12(title + "|" + start_time)`
- **Ejercicio normalizado:** Por `exercise_title` (respetando orden de aparición).
  - `exerciseId = "hevy-ex-" + slugify(exercise_title)` (si coincide con el catálogo estándar de FitBud se reutiliza su `exerciseId`, preservando el mapa muscular).
- **Serie individual:**
  - `setId = "hevy-s-" + sha256Prefix8(sessionId + "|" + exerciseId) + "-" + set_index`
  - `set_type`: `normal` -> `NORMAL`, `warmup` -> `WARMUP`, `dropset` -> `DROPSET`, `failure` -> `FAILURE` (cualquier otro valor hace fallback a `NORMAL`).
  - Campos vacíos en `weight_kg`, `reps`, `distance_km`, `duration_seconds`, `rpe` o `superset_id` se parsean como `null` sin abortar la fila.
- **Extracción de planes reutilizables (`SavedWorkoutPlan`, `CHG-0015`):**
  - Agrupa todas las sesiones importadas por `title` de rutina y toma la sesión más reciente (mayor `startedAtUtcMillis`) para fijar los ejercicios en su orden original y sus series objetivo.
  - `planId = "hevy-plan-" + sha256Prefix12(normalizedTitle)`
  - Idempotencia garantizada: reimportar el mismo CSV produce exactamente los mismos `sessionId`, `setId`, `exerciseId` y `planId`, evitando duplicados en base de datos.

---

## 2. Formato de `measurement_data.csv` (17 columnas)

```text
date,weight_kg,fat_percent,neck_cm,shoulder_cm,chest_cm,left_bicep_cm,right_bicep_cm,left_forearm_cm,right_forearm_cm,abdomen_cm,waist_cm,hips_cm,left_thigh_cm,right_thigh_cm,left_calf_cm,right_calf_cm
```

### Reglas de mapeo e IDs deterministas
- **Identificador de registro temporal (`BodyMeasurementEntry`):**
  - `entryId = "hevy-m-" + recordedAtUtcMillis`
- Se importan las `16` métricas numéricas en unidades métricas SI (`kg`, `%`, `cm`), preservando tanto mediciones laterales izquierda/derecha como `abdomen_cm`, `waist_cm` y `hips_cm` (`DOM-0001`).
- Los campos vacíos se almacenan como `null`; las filas sin fecha válida se descartan con conteo informativo en el resumen de importación sin abortar el resto del fichero.
- La entrada cronológicamente más reciente actualiza los campos homónimos del perfil activo si aportan valores no nulos, conservando el `googleAccountJson` existente.

---

## 3. Vectores deterministas y criterios de verificación

- `verification/fixtures/hevy/hevy_workouts_sample.csv`
- `verification/fixtures/hevy/hevy_workouts_edge_cases.csv`
- `verification/fixtures/hevy/hevy_measurements_sample.csv`

---

## 4. Progreso bloqueante y descarte único del resumen (`CHG-0037`)

- `HevyCsvImporter.importCsv` y `WorkoutPersistenceRepository.importHevyCsv` aceptan un callback opcional `onProgress: (ExternalImportProgress) -> Unit = {}` y reportan avance por etapa y por registro en `Dispatchers.IO`.
- Mientras dura la lectura o la importación, la UI bloquea la app en segundo plano mediante `ExternalImportBlockingOverlay` (sin descarte por toque exterior, botón Atrás ni teclas de volumen).
- Al finalizar, el overlay se retira y, si se importaron nuevos entrenamientos (`workoutsImported > 0`), `HevyImportAhaModal` se muestra una sola vez; su descarte ejecuta `dismissHevyImportSummary()` limpiando `lastHevyImportSummary = null` para que no vuelva a reaparecer.
