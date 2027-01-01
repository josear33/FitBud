# [CHG-0038] Carga Muscular Progresiva en Entrenamiento y Atlas Reactivo por Periodo

- **ID:** `CHG-0038`
- **Estado:** `Approved`
- **Fecha:** `2026-12-29`
- **Specs afectadas:** [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)

---

## 1. Contexto y causas raíz

Se detectaron varios fallos que impedían apreciar la actualización real del diagrama anatómico:

1. **Durante el entrenamiento de fuerza (`StrengthSplitHorizonStage.kt`):**
   - `computeLiveMuscleIntensities` normalizaba cada músculo respecto al máximo de la sesión (`raw / maxVal`), por lo que la primera serie completada saltaba directamente al `100 %` y las siguientes no incrementaban la carga visible. Además contabilizaba series `WARMUP` y no ponderaba los músculos secundarios con `0.5`.
   - `computeStageMuscleHighlights` atenuaba la fatiga acumulada a `<= 0.38f` y forzaba siempre el músculo primario del ejercicio activo a `1.0f` incluso antes de completar series.
   - Marcar una serie no sincronizaba `activeEntryIndex` cuando el usuario tocaba un ejercicio visible debajo del primero.
2. **En Progreso / Historial (`WorkoutHistoryCoordinator.kt`, `WorkoutHistoryScreen.kt`, `MuscleHeatmapCanvas.kt`):**
   - La cabecera de `MuscleHeatmapCard` mostraba siempre el texto estático `"CARGA MUSCULAR · 7 DÍAS"` al cambiar entre `1S`, `1M`, `3M`, `1A` y `Todo`.
   - `MuscleHeatmapEngine.compute` normalizaba siempre al máximo absoluto de la ventana, haciendo que la saturación del mapa fuera idéntica al ampliar la ventana sobre los mismos músculos dominantes; además la lista truncaba a los 3 primeros músculos.
   - `FitBudLiveRuntime` observaba `observeRecentSessions(limit = 500)`, recortando el historial antiguo en `1A` y `Todo`.
   - `MuscleHeatmapCanvas` no mapeaba `ABDUCTORS` ni distribuía `FULL_BODY` sobre siluetas compuestas.
   - `HevyExerciseClassifier` evaluaba `"pecho"` antes que `"jalon al pecho"` (clasificando jalones de dorsal como pecho) y carecía de varios términos comunes en español/inglés.

---

## 2. Resumen del cambio

1. **Carga progresiva real durante el entrenamiento (`feature:strength-workout`):**
   - `computeLiveMuscleIntensities` filtra `WARMUP`, pondera `1.0` primario / `0.5` secundario y escala de forma monótona cada músculo contra `max(seriesPlanificadas, 4.0)` entre `0.24` y `1.0` conforme se completan series.
   - `computeStageMuscleHighlights` preserva al `100 %` la carga acumulada real de la sesión y solo aplica una vista previa sutil (`0.16` primario / `0.09` secundario) para los músculos todavía sin series completadas del ejercicio activo.
   - Al marcar/desmarcar una serie en `StrengthWorkoutScreen`, `activeEntryIndex` se sincroniza con ese ejercicio.
2. **Atlas anatómico reactivo al periodo y sin truncamiento (`core:domain`, `core:data`, `core:ui`, `feature:workout-history`, `app`):**
   - `MuscleHeatmapEngine.compute` añade el parámetro opcional `minFullScaleSets: Double = 0.0` (`10.0` en `1S`, `24.0` en `1M`, `0.0` en `3M`/`1A`/`Todo`).
   - Nuevo `observeAllActiveSessions()` en `WorkoutSessionDao` y `WorkoutPersistenceRepository`, consumido por `FitBudLiveRuntime`.
   - `MuscleHeatmapCard` recibe `periodLabel` dinámico (`7 DÍAS`, `1 MES`, `3 MESES`, `1 AÑO`, `HISTÓRICO`, `IMPORTADO`) y muestra los **5** músculos principales.
   - `WorkoutHistoryScreen` sincroniza cabecera de balance, título de curva y tarjeta anatómica con `historyPeriodTag(state.timeWindow)`.
   - `MuscleHeatmapCanvas` añade regiones de `ABDUCTORS` y expande `FULL_BODY` sobre grupos principales.
   - `HevyExerciseClassifier` antepone reglas específicas multipalabra (`"jalon al pecho"`, `"curl de piernas"`, `"peso muerto"`, `"hip thrust"`) y amplía el diccionario anatómico.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG38-01 (Carga progresiva en entrenamiento):**
  - **Given** una sesión de fuerza con ejercicios de distintos músculos y series `WARMUP` + `NORMAL`,
  - **When** el usuario completa `0, 1, 2, 3, 4` series de trabajo,
  - **Then** las series `WARMUP` no suman carga, el ejercicio activo muestra vista previa sutil antes de la primera serie, su intensidad crece de forma monótona en cada serie marcada y la carga acumulada de ejercicios previos no se atenúa.
- **CA-CHG38-02 (Actualización por periodo en historial):**
  - **Given** sesiones registradas en distintas ventanas (`1S`, `1M`, `3M`, `1A`, `Todo`),
  - **When** el usuario cambia `HistoryTimeWindow`,
  - **Then** `muscleHeatmap`, las intensidades normalizadas, el balance empuje/tracción y la etiqueta de periodo se actualizan fielmente sin truncar a 500 sesiones.
- **CA-CHG38-03 (Clasificación anatómica y Quality Gates):**
  - **Given** nombres de ejercicios en español/inglés (`"Jalón al pecho agarre cerrado"`, `"Sentadilla"`, `"Peso muerto"`),
  - **When** se ejecutan los tests unitarios, `validate-specs.ps1` y Gradle Quality Gates,
  - **Then** se clasifican en el grupo muscular correcto y todas las verificaciones pasan en verde.
