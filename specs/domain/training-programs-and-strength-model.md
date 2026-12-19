# [DOM-0003] Modelo de Dominio de Programas de Máquina y Entrenamiento de Fuerza

- **ID:** `DOM-0003`
- **Versión:** `1.3.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-19`
- **Extiende:** [`DOM-0001`](./canonical-domain-model.md)
- **Módulo derivado:** `android/core/domain`
- **Constitución de referencia:** [`CONST-0001`](../constitution.md) (`v1.1.0`)
- **Cambios recientes:** [`CHG-0020`](../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md), [`CHG-0022`](../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md), [`CHG-0025`](../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md)

---

## 1. Principios y alcance

Este documento extiende el modelo canónico de [`DOM-0001`](./canonical-domain-model.md) en Kotlin puro (sin dependencias Android, Compose, BLE ni Room) para cubrir las dos grandes experiencias funcionales de entrenamiento:
1. **Recorridos guiados en máquinas de fitness** con control dinámico de resistencia, ajuste inteligente (*SmartAdjust*) y escenografía sincronizada.
2. **Entrenamiento de fuerza estructurado** con catálogo de ejercicios, rutinas en carpetas, series tipadas, superseries, temporizador de descanso, récords personales (PRs) y detección de cambios en plantilla.

### 1.1 Extensión de `WorkoutModality`
Se añaden `STRENGTH` e `HIIT` al enum canónico `WorkoutModality` definido en `DOM-0001`:
- `ROWING`, `TREADMILL`, `INDOOR_CYCLING`, `ELLIPTICAL`, `FREE_CARDIO`, **`STRENGTH`**, **`HIIT`**.

---

## 2. Modelo de recorridos guiados para máquinas

### 2.1 Tipos y enumeraciones
```kotlin
enum class CourseProgressionType {
    DISTANCE_BASED,
    TIME_BASED
}

enum class CourseDifficulty {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED
}

enum class SceneryTheme {
    ALPINE_LAKE,
    NORDIC_FJORD,
    CITY_RIVER,
    SUNSET_BAY
}

sealed interface SceneryMediaSource {
    data class Procedural2D(val theme: SceneryTheme) : SceneryMediaSource
    data class LocalVideo(val uri: String, val referenceSpeedMps: Double) : SceneryMediaSource
    data class RemoteVideo(val url: String, val referenceSpeedMps: Double) : SceneryMediaSource
}
```
- En v1, los recorridos incluidos utilizan `SceneryMediaSource.Procedural2D` (100% offline). Las variantes `LocalVideo` y `RemoteVideo` quedan modeladas desde ahora para habilitar reproducción de vídeo MP4/streaming en v1.1+ sin romper contratos ni esquemas.

### 2.2 Estructura de `MachineCourse` y `CourseBlock`
```kotlin
data class CourseBlock(
    val blockIndex: Int, // Base 0
    val label: String,
    val startOffset: Double, // Metros (DISTANCE_BASED) o segundos (TIME_BASED)
    val endOffset: Double,   // endOffset > startOffset
    val normalizedIntensity: Double, // Rango cerrado [0.0 .. 1.0]
    val targetCadenceSpmRange: ClosedRange<Double>? = null,
    val cueText: String? = null
)

data class MachineCourse(
    val courseId: String,
    val title: String,
    val description: String,
    val modality: WorkoutModality,
    val progressionType: CourseProgressionType,
    val totalTargetValue: Double, // Metros totales o segundos totales
    val difficulty: CourseDifficulty,
    val mediaSource: SceneryMediaSource,
    val blocks: List<CourseBlock>
)
```
**Invariantes de `MachineCourse`:**
- `blocks` no puede estar vacío; debe cubrir de forma contigua `[0.0, totalTargetValue]` sin huecos ni solapamientos (`blocks.first().startOffset == 0.0`, `blocks[i].endOffset == blocks[i+1].startOffset`, `blocks.last().endOffset == totalTargetValue`).
- `normalizedIntensity` debe pertenecer a `[0.0, 1.0]`.

### 2.3 `CourseResistanceController` (Mapeo de intensidad + SmartAdjust)
Componente puro JVM que traduce el progreso actual de la sesión y las interacciones manuales del usuario a un nivel discreto objetivo dentro del rango soportado por el hardware (`[minLevel, maxLevel]`, p. ej. `[1, 24]` en ProForm Sport RL o el rango `0x2AD6` en FTMS):

1. **Mapeo base de intensidad:**
   $$\text{baseLevel} = \operatorname{round}(\text{minLevel} + \text{normalizedIntensity} \times (\text{maxLevel} - \text{minLevel})).\operatorname{coerceIn}(\text{minLevel}, \text{maxLevel})$$
2. **SmartAdjust (`userOffsetSteps: Int`, inicial `0`):**
   - Si el usuario pulsa `+` o `-` durante el recorrido, el controlador actualiza `userOffsetSteps += delta` (donde `delta` suele ser `+1` o `-1`, acotando internamente para que el usuario no acumule un desplazamiento absurdo fuera del rango posible si ya está en tope, o manteniendo el offset explícito).
   - Para evitar desfases confusos en topes: si `baseLevel + userOffsetSteps + delta` excede `[minLevel, maxLevel]`, el ajuste manual en esa dirección queda acotado de modo que `effectiveLevel` no supere los límites físicos del hardware.
   - En cualquier bloque del recorrido, el nivel objetivo emitido a la máquina es:
     $$\text{effectiveLevel} = (\text{baseLevel} + \text{userOffsetSteps}).\operatorname{coerceIn}(\text{minLevel}, \text{maxLevel})$$
   - **`resetOffset()`**: restablece `userOffsetSteps = 0` y devuelve inmediatamente el `baseLevel` del bloque actual.
3. **Aviso anticipado de cambio (`UpcomingResistanceChange`):**
   - Emite `UpcomingResistanceChange(nextBlockIndex, nextBaseLevel, nextEffectiveLevel, secondsRemaining)` exactamente cuando falten **`<= 5.0` segundos** para entrar en el siguiente `CourseBlock` (si `nextEffectiveLevel != currentEffectiveLevel`):
     - En `TIME_BASED`: `secondsRemaining = block.endOffset - activeElapsedSeconds`.
     - En `DISTANCE_BASED`: cuando `currentSpeedMps > 0.05`, `secondsRemaining = (block.endOffset - sessionDistanceMeters) / currentSpeedMps`. Si `currentSpeedMps <= 0.05`, no se emite cuenta atrás estimada.

### 2.4 Liebre Virtual (`GhostPacerEngine`, `v1.2.0`)
```kotlin
enum class GhostPacerMode { OFF, PERSONAL_BEST, LAST_SESSION, TARGET_PACE_500M }

data class GhostPacerConfig(
    val mode: GhostPacerMode = GhostPacerMode.OFF,
    val targetPaceSecPer500m: Double? = null,
)

data class GhostPacerState(
    val ghostDistanceMeters: Double,
    val deltaMeters: Double, // > 0 atleta por delante, < 0 atleta por detrás
    val isAhead: Boolean,
)
```
- Dado `activeElapsedSeconds`, en modo `TARGET_PACE_500M` la distancia fantasma es `(500.0 / targetPaceSecPer500m) * activeElapsedSeconds`; en modos `PERSONAL_BEST` / `LAST_SESSION` interpola linealmente la curva de distancia grabada para ese recorrido.

### 2.5 Validador de Constructor de Recorridos (`CustomCourseBuilderValidator`)
- Garantiza partición contigua `[0.0 .. totalTargetValue]`, al menos `1` `CourseBlock`, `normalizedIntensity ∈ [0.15 .. 0.95]` y `targetCadenceSpmRange` válido (`min >= 10`, `max <= 60`).

---

## 3. Modelo de entrenamiento de fuerza

### 3.1 Catálogo de ejercicios
```kotlin
enum class MuscleGroup {
    CHEST, UPPER_BACK, LATS, LOWER_BACK, SHOULDERS,
    BICEPS, TRICEPS, FOREARMS,
    QUADRICEPS, HAMSTRINGS, GLUTES, CALVES, ADDUCTORS, ABDUCTORS,
    CORE, FULL_BODY, CARDIO
}

enum class EquipmentType {
    BARBELL, DUMBBELL, MACHINE, CABLE, BODYWEIGHT,
    KETTLEBELL, RESISTANCE_BAND, SMITH_MACHINE, EZ_BAR, OTHER
}

enum class ExerciseTrackingType {
    WEIGHT_REPS,
    BODYWEIGHT_REPS,
    WEIGHTED_BODYWEIGHT,
    ASSISTED_BODYWEIGHT,
    DURATION,
    WEIGHT_DURATION
}

data class ExerciseDefinition(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: Set<MuscleGroup>,
    val equipment: EquipmentType,
    val trackingType: ExerciseTrackingType,
    val isCustom: Boolean,
    val instructions: String? = null
)
```

### 3.2 Carpetas y Rutinas (`RoutineFolder`, `StrengthRoutine`)
```kotlin
data class RoutineFolder(
    val folderId: String,
    val name: String,
    val sortOrder: Int
)

data class TemplateSetSpec(
    val orderIndex: Int,
    val setType: StrengthSetType,
    val targetWeightKg: Double? = null,
    val targetReps: Int? = null,
    val targetRepRange: IntRange? = null,
    val targetDurationSeconds: Int? = null
)

data class RoutineExerciseTemplate(
    val templateItemId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val defaultRestSeconds: Int? = null,
    val targetSets: List<TemplateSetSpec>,
    val notes: String? = null
)

data class StrengthRoutine(
    val routineId: String,
    val folderId: String? = null,
    val name: String,
    val notes: String? = null,
    val exercises: List<RoutineExerciseTemplate>,
    val createdAtUtcEpochMillis: Long,
    val updatedAtUtcEpochMillis: Long
)
```

### 3.3 Registro en vivo (`StrengthExerciseEntry`, `StrengthSetLog`, `PersonalRecordType`)
```kotlin
enum class StrengthSetType {
    WARMUP,
    NORMAL,
    DROP_SET,
    FAILURE
}

enum class PersonalRecordType {
    MAX_WEIGHT,
    MAX_ESTIMATED_1RM,
    MAX_SET_VOLUME
}

data class StrengthSetLog(
    val setId: String,
    val orderIndex: Int,
    val setType: StrengthSetType,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val rpe: Double? = null, // Opcional: rango [6.0 .. 10.0] en pasos de 0.5
    val isCompleted: Boolean = false,
    val completedAtUtcEpochMillis: Long? = null,
    val achievedPrTypes: Set<PersonalRecordType> = emptySet()
)

data class StrengthExerciseEntry(
    val entryId: String,
    val sessionId: SessionId,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val restTimerSeconds: Int? = null,
    val notes: String? = null,
    val sets: List<StrengthSetLog>
)
```
**Validación de campos:**
- `weightKg >= 0.0`, `reps >= 0`, `durationSeconds >= 0`.
- Si `rpe != null`, debe estar en `[6.0 .. 10.0]` y ser múltiplo de `0.5` (`(rpe * 2.0) % 1.0 == 0.0`).

### 3.4 `StrengthAnalyticsEngine` (puro JVM)
1. **Unidades SI y conversión de presentación**:
   - Todo peso se almacena internamente en **`kg`**.
   - Factor oficial para presentación en `lb`: `1 kg = 2.2046226218 lb` (`1 lb = 0.45359237 kg`).
2. **Regla de exclusión de calentamiento y pendientes**:
   - Las series con `isCompleted == false` o `setType == StrengthSetType.WARMUP` quedan **excluidas** tanto del cálculo de volumen total como de la evaluación de PRs.
3. **Volumen de una serie (`calculateSetVolumeKg`)** según `ExerciseTrackingType`:
   - `WEIGHT_REPS`: `(weightKg ?: 0.0) * (reps ?: 0)`
   - `WEIGHTED_BODYWEIGHT`: `((bodyWeightKg ?: 0.0) + (weightKg ?: 0.0)) * (reps ?: 0)` (si no hay `bodyWeightKg`, usa `weightKg ?: 0.0`).
   - `ASSISTED_BODYWEIGHT`: `max(0.0, (bodyWeightKg ?: 0.0) - (weightKg ?: 0.0)) * (reps ?: 0)`
   - `BODYWEIGHT_REPS`: `(bodyWeightKg ?: 0.0) * (reps ?: 0)` (para métricas de volumen efectivo si existe peso corporal; `0.0` en carga externa).
   - `DURATION` / `WEIGHT_DURATION`: `0.0` (no aplica volumen peso × repeticiones; contabiliza tiempo bajo tensión en `durationSeconds`).
4. **1RM estimado (Fórmula de Epley)**:
   - Aplica cuando `weightKg > 0.0` y `reps in 1..30` en tipos con peso y repeticiones:
     $$\text{estimated1RmKg} = \begin{cases} \text{weightKg} & \text{si } \text{reps} = 1 \\ \text{weightKg} \times \left(1.0 + \frac{\text{reps}}{30.0}\right) & \text{si } 2 \le \text{reps} \le 30 \end{cases}$$
   - Para `reps > 30` o `reps <= 0` no se calcula 1RM estimado (`null`).
5. **Detección de PRs (`evaluatePersonalRecords`)**:
   - Compara cada serie elegible (`isCompleted && setType != WARMUP`) contra el mejor registro histórico previo de ese `exerciseId` (y contra las series previas de la propia sesión):
     - `MAX_WEIGHT`: `weightKg > historicalBestWeightKg`
     - `MAX_ESTIMATED_1RM`: `estimated1RmKg > historicalBest1RmKg`
     - `MAX_SET_VOLUME`: `setVolumeKg > historicalBestSetVolumeKg`
   - Nota: En el **primer** entrenamiento registrado para un ejercicio sin historial previo, la mejor serie válida establece la línea base inicial; los PRs se destacan a partir de sesiones posteriores (o dentro de la sesión cuando se supera un récord ya establecido en el historial).

### 3.5 `RoutineDiffDetector`
Al completar una `WorkoutSession` de modalidad `STRENGTH` iniciada desde una `StrengthRoutine`:
- Compara la lista ordenada de ejercicios, `supersetGroupId`, número de series, tipos de serie y valores de peso/repeticiones de las series completadas frente a `StrengthRoutine.exercises`.
- Devuelve `RoutineDiffResult(hasStructuralChanges: Boolean, hasValueChanges: Boolean, shouldPromptUpdate: Boolean)` para que la UI pregunte al usuario si desea actualizar la rutina original.

### 3.6 `RestTimerState` (`v1.3.0`, `CHG-0025`)
```kotlin
enum class RestTimerKind { BETWEEN_SETS, BETWEEN_EXERCISES }

sealed interface RestTimerState {
    data object Idle : RestTimerState
    data class Running(
        val exerciseId: String,
        val totalSeconds: Int,
        val remainingSeconds: Int,
        val restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS
    ) : RestTimerState
    data class Finished(
        val exerciseId: String,
        val restKind: RestTimerKind = RestTimerKind.BETWEEN_SETS
    ) : RestTimerState
}
```
- Acciones deterministas: `start(exerciseId, seconds, restKind = RestTimerKind.BETWEEN_SETS)`, `adjust(deltaSeconds /* +15 o -15; mínimo 0 */)`, `skip()`.
- Al completar la última serie pendiente de un ejercicio cuando existe al menos otro ejercicio pendiente en la sesión, se activa `RestTimerKind.BETWEEN_EXERCISES`.

### 3.7 Entrenamientos Guardados Mixtos (`SavedWorkoutPlan`, `v1.1.0`)
Para combinar en una misma sesión ejercicios de fuerza y recorridos de máquina (remo):

```kotlin
data class PlannedStrengthSet(
    val setId: String,
    val orderIndex: Int,
    val setType: StrengthSetType = StrengthSetType.NORMAL,
    val weightKg: Double? = null,
    val reps: Int? = QuickStrengthDefaults.DEFAULT_REPS,
)

sealed interface WorkoutPlanActivity {
    val activityId: String
    val orderIndex: Int

    data class StrengthActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val exerciseId: String,
        val restBetweenSetsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_SETS_SECONDS,
        val restBetweenRepsSeconds: Int = QuickStrengthDefaults.DEFAULT_REST_BETWEEN_REPS_SECONDS,
        val restAfterExerciseSeconds: Int = 0,
        val sets: List<PlannedStrengthSet>,
    ) : WorkoutPlanActivity

    data class RowingCourseActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val courseId: String,
    ) : WorkoutPlanActivity

    data class HiitIntervalActivity(
        override val activityId: String,
        override val orderIndex: Int,
        val hiitPlan: HiitIntervalPlan,
    ) : WorkoutPlanActivity
}

data class SavedWorkoutPlan(
    val planId: String,
    val name: String,
    val activities: List<WorkoutPlanActivity>,
    val createdAtUtcEpochMillis: Long,
    val updatedAtUtcEpochMillis: Long,
)
```
- **Valores rápidos por defecto (`QuickStrengthDefaults`):** `4` series × `12` reps, `90 s` de descanso entre series y `0 s` entre repeticiones/al terminar, peso inicial `null` (editable inline en cualquier momento).
- **Invariantes para recorridos generados por IA (`AiRowingCourseGenerator`):** Todo `MachineCourse` generado por IA o motor local debe cumplir partición contigua `[0.0 .. totalTargetValue]`, `normalizedIntensity ∈ [0.15 .. 0.95]` y `targetCadenceSpmRange` válido sin huecos entre bloques.

### 3.8 Herramientas Pro de Fuerza (`CHG-0020`, `CHG-0022`)
```kotlin
enum class ExerciseNoteScope { EXERCISE_PINNED, ROUTINE_PINNED, SESSION_ONLY }

data class BarbellProfile(val barId: String, val name: String, val weightKg: Double)
data class PlateInventory(val availablePlatesKg: List<Double>, val defaultBarId: String)
data class PlateBreakdown(val perSidePlatesKg: List<Double>, val achievedTotalKg: Double, val remainderKg: Double)

data class OverloadSuggestion(val suggestedWeightKg: Double?, val suggestedReps: Int?, val rationale: String)
```
- **`PlateCalculatorEngine`:** Algoritmo greedy determinista por lado que calcula `perSidePlatesKg` dado un peso objetivo, `BarbellProfile` y `PlateInventory` en `kg` o `lb`.
- **`WarmupSetGenerator`:** Genera 3 series `WARMUP` al `50 %` (`× 8`), `70 %` (`× 5`) y `85 %` (`× 3`) del peso objetivo redondeadas al incremento mínimo del inventario.
- **`ExerciseSwapEngine`:** Dado un `exerciseId` y el catálogo offline, ordena sustitutos por mismo `primaryMuscle` y `EquipmentType` disponible (`SESSION_ONLY` o `PERMANENT_PLAN`).
- **`ProgressiveOverloadAdvisor`:** Si las últimas series efectivas completadas alcanzan o superan el límite superior de `targetRepRange` con `rpe == null || rpe <= 8.5`, sugiere `+2.5 kg` (o `+1/+2 reps`).
- **`MuscleVolumeDistribution`:** Pondera series completadas (`setType != WARMUP`) con peso `1.0` en `primaryMuscle` y `0.5` en cada `secondaryMuscles`.

### 3.9 Motor HIIT y Circuitos (`HiitProtocolType`, `HiitIntervalPlan`, `CHG-0020`)
```kotlin
enum class HiitProtocolType { TABATA, EMOM, AMRAP, CUSTOM_INTERVALS }

data class HiitIntervalPlan(
    val hiitId: String,
    val name: String,
    val protocol: HiitProtocolType,
    val warmupSeconds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
    val rounds: Int,
    val cycles: Int = 1,
    val restBetweenCyclesSeconds: Int = 0,
    val cooldownSeconds: Int = 0,
    val roundLabels: List<String> = emptyList(),
)
```

### 3.10 Audio Coach Manos-Libres (`AudioCueEvent`, `AudioCoachPreferences`, `CHG-0025`)
```kotlin
enum class AudioCueType { COUNTDOWN_3_2_1, WORK_START, REST_START, BLOCK_CHANGE_5S, REST_FINISHED, SESSION_COMPLETE }

enum class AudioCoachVoicePersona { FEMALE, MALE, HUMANOID_ROBOT, GENDER_NEUTRAL }

data class VoicePersonaAcousticProfile(
    val pitch: Float,
    val speechRate: Float,
    val chimeBaseFrequencyHz: Double,
    val roboticHarmonics: Boolean = false,
)

data class AudioCoachPreferences(
    val enableBeeps: Boolean = true,
    val enableVoiceTts: Boolean = true,
    val enableHaptics: Boolean = true,
    val duckMusic: Boolean = true, // AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    val voicePersona: AudioCoachVoicePersona = AudioCoachVoicePersona.FEMALE,
    val energeticTone: Boolean = true,
)
```
- **`StrengthRestCueEngine`:** Emite `COUNTDOWN_3_2_1` (`"Tres"`, `"Dos"`, `"Uno"`) cuando `remainingSeconds ∈ {3, 2, 1}` y al finalizar el descanso emite `REST_FINISHED` con frases motivacionales cortas y animadas en español (sin `"Hit me!"`), diferenciando `BETWEEN_SETS` y `BETWEEN_EXERCISES`.
- **Perfiles acústicos joviales (`energetic = true`):** `FEMALE` (`pitch = 1.18`, `rate = 1.12`), `MALE` (`pitch = 0.88`, `rate = 1.10`), `HUMANOID_ROBOT` (`pitch = 0.72`, `rate = 1.04`, armónicos robóticos), `GENDER_NEUTRAL` (`pitch = 1.03`, `rate = 1.12`).

---

## 4. Criterios de aceptación (`Given / When / Then`) y trazabilidad

- **CA-PRG-01 (Mapeo de intensidad y SmartAdjust en recorrido):**
  - **Given** un bloque con `normalizedIntensity = 0.5` en ProForm Sport RL (`1..24`),
  - **When** `CourseResistanceController` calcula el nivel base (`13`) y el usuario aplica `+2` (*SmartAdjust*),
  - **Then** el nivel efectivo es `15`, el bloque siguiente con `normalizedIntensity = 0.25` (`base = 7`) pasa automáticamente a `9`, y al llamar `resetOffset()` vuelve a `7`.
- **CA-PRG-02 (Exclusión de calentamiento y fórmula Epley en fuerza):**
  - **Given** una serie `WARMUP` de `60 kg × 10` y una serie `NORMAL` completada de `100 kg × 10` en `Press de banca`,
  - **When** `StrengthAnalyticsEngine` calcula volumen y 1RM estimado,
  - **Then** el volumen total es `1000.0 kg` (excluye `WARMUP`) y el 1RM estimado es `133.333... kg`.
- **CA-PRG-03 (Detección de cambios en plantilla de rutina):**
  - **Given** una sesión iniciada desde una `StrengthRoutine` de 3 series donde el usuario añade una 4.ª serie o cambia el peso objetivo,
  - **When** finaliza la sesión,
  - **Then** `RoutineDiffDetector` devuelve `shouldPromptUpdate = true`.

| Requisito | Criterio de aceptación | Fixtures previstos (`verification/`) | Módulo destino |
| --- | --- | --- | --- |
| `CourseResistanceController` y SmartAdjust | `CA-PRG-01` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain` |
| `StrengthAnalyticsEngine` y `RoutineDiffDetector` | `CA-PRG-02`, `CA-PRG-03` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain` |
