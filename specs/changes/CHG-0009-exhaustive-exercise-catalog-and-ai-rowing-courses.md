# [CHG-0009] Catálogo Exhaustivo de Ejercicios (Orden Alfabético y Scroll Progresivo) y Generador IA de Recorridos de Remo

- **ID:** `CHG-0009`
- **Estado:** `Approved`
- **Fecha:** `2026-12-06`
- **Specs afectadas:** `SPEC-0002`, `SPEC-0003`, `DOM-0003`, `UI-0001`

---

## 1. Catálogo exhaustivo de ejercicios y carga incremental

1. **Base de datos pública integrada offline (`android/core/data/src/main/resources/fitbud_exercises_catalog.json`):**
   - Se incorpora la base de datos pública **`yuhonas/free-exercise-db`** (licencia *The Unlicense* / dominio público, `> 850` ejercicios) combinada con los ejercicios curados existentes de FitBud (manteniendo todos sus `exerciseId` originales e instrucciones).
   - Cada ejercicio se normaliza a `MuscleGroup`, `EquipmentType` y `ExerciseTrackingType` sin alterar el esquema de Room.
   - `WorkoutPersistenceRepository.ensureCatalogSeeded()` actualiza automáticamente instalaciones previas cuando `exerciseCatalogDao.countActive() < bundled.size` mediante `upsertAll`.
2. **Orden alfabético por defecto:**
   - Tanto `OfflineExerciseCatalog.defaultExercises()` como `StrengthSessionCoordinator` mantienen el catálogo y los resultados filtrados ordenados alfabéticamente (`A → Z`, insensible a mayúsculas).
3. **Carga progresiva por scroll en `Explorar`:**
   - `ExploreScreen` emite los ejercicios directamente en el `LazyColumn` principal mediante paginación incremental (`pageSize = 30`).
   - Al aproximarse al final de los elementos visibles durante el scroll, se cargan automáticamente los siguientes `30` ejercicios (y se reinicia la ventana al cambiar búsqueda o filtros de músculo/equipamiento), mostrando el estado `"Ordenado A–Z · Mostrando X de Y ejercicios"`.
   - El selector de ejercicios del editor de planes (`WorkoutPlanEditorScreen`) utiliza también un `LazyColumn` paginado sobre la lista ordenada alfabéticamente.

---

## 2. Generador automático de recorridos de remo con IA

1. **`AiRowingCourseGenerator` (`android/core/data/src/main/kotlin/com/fitbud/core/data/ai/`):**
   - Genera recorridos `MachineCourse` estructurados en bloques contiguos (`0.0 .. totalTargetValue`), con `normalizedIntensity` en `[0.15, 0.95]`, rangos de cadencia (`targetCadenceSpmRange`), indicaciones por bloque (`cueText`) y bioma 3D (`SceneryTheme`).
   - Cuando existe `BuildConfig.GEMINI_API_KEY`, consulta el modelo `gemini-2.5-flash` solicitando JSON estricto adaptado al objetivo, dificultad, tipo de progresión (`DISTANCE_BASED` / `TIME_BASED`) y perfil de FC del usuario; sin conexión o sin clave, utiliza un motor generativo local determinista adaptado al perfil.
   - Los recorridos generados ajustan automáticamente la resistencia de la máquina durante la sesión a través de `CourseResistanceController` y BLE (`FTMS` / `FitShow`).
2. **Experiencia UI en `Explorar → Recorridos de Remo`:**
   - Botón destacado **"Generar recorrido con IA"** que abre `AiRowingCourseDialog` para elegir objetivo (`Intervalos HIIT`, `Resistencia aeróbica`, `Umbral / Potencia`, `Fartlek piramidal`, `Recuperación activa`), modalidad (`Distancia` o `Tiempo`), objetivo numérico, dificultad y escenario 3D.
   - Los recorridos generados se añaden al catálogo visible en `RowingSessionCoordinator` con distintivo **`IA · AUTO-RESISTENCIA`** para poder iniciarlos de inmediato o añadirlos a un plan de entrenamiento.
