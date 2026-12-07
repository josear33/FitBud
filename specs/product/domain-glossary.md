# [GLOSS-0001] Glosario de Dominio y Lenguaje Ubicuo de FitBud

- **ID:** `GLOSS-0001`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Constitución de referencia:** [`CONST-0001`](../constitution.md) (`v1.1.0`)

---

## 1. Propósito

Este documento establece el **lenguaje ubicuo** oficial de FitBud. Todo término utilizado en especificaciones (`specs/`), pruebas (`verification/`) y código (`android/`) debe respetar exactamente las definiciones y nombres canónicos aquí recogidos.

---

## 2. Reglas de nomenclatura (Correspondencia 1:1)

1. **Correspondencia exacta con `android/core/domain`**: Cada término de negocio en español tiene un **único identificador canónico en inglés** (`PascalCase` para tipos/entidades/enums, `camelCase` para propiedades y métodos, `UPPER_SNAKE_CASE` para valores de enum).
2. **Prohibido usar sinónimos ambiguos en código**: Por ejemplo, no mezclar *Workout* / *Training* / *Exercise* para referirse a una sesión; en FitBud toda sesión se denomina `WorkoutSession`. Tampoco mezclar *Lap* / *Interval* / *Split* en los tipos de dominio: la entidad estructural única es `WorkoutSegment`.
3. **Unidades explícitas en identificadores cuando aporten claridad**: Por ejemplo, `speedMps`, `distanceMeters`, `heartRateBpm`, `durationMillis`, `monotonicNanos`.

---

## 3. Tabla maestra del lenguaje ubicuo

| Término en español | Identificador canónico (Inglés / Kotlin) | Definición exacta en FitBud |
| --- | --- | --- |
| **Sesión de entrenamiento** | `WorkoutSession` | Entidad raíz que agrupa un entrenamiento desde su preparación hasta su finalización o descarte, incluyendo fuentes participantes, segmentos, muestras atómicas y resumen final. |
| **Modalidad de entrenamiento** | `WorkoutModality` | Disciplina principal de la sesión (`ROWING`, `TREADMILL`, `INDOOR_CYCLING`, `ELLIPTICAL`, `FREE_CARDIO`). Determina métricas destacadas y formato de ritmo por defecto (ej. `/500m` en remo). |
| **Estado de sesión** | `SessionState` | Fase actual del ciclo de vida de una `WorkoutSession`: `Preparing`, `Active`, `Paused`, `Completed` o `Discarded`. |
| **Motivo de pausa** | `PauseReason` | Razón por la que la sesión entró en `Paused`: `MANUAL` (acción explícita del usuario) o `AUTO_INACTIVITY` (inactividad mecánica prolongada cuando la auto-pausa está habilitada). |
| **Parcial / Intervalo** | `WorkoutSegment` | Subdivisión temporal continua dentro de una `WorkoutSession` (p. ej. un parcial de `500 m` en remo, `1000 m` en cinta o un lap manual) con sus métricas agregadas propias. |
| **Disparador de parcial** | `SegmentTrigger` | Origen de creación de un `WorkoutSegment`: `SESSION_DEFAULT`, `MANUAL`, `AUTO_DISTANCE` o `AUTO_TIME`. |
| **Fuente de dispositivo** | `DeviceSource` | Dispositivo físico o lógico conectado o emparejado que aporta telemetría durante una sesión (máquina de fitness, smartwatch, smart band o sensor BLE). |
| **Categoría de dispositivo** | `DeviceCategory` | Clasificación funcional de un `DeviceSource` (`FITNESS_MACHINE_ROWER`, `FITNESS_MACHINE_TREADMILL`, `FITNESS_MACHINE_INDOOR_BIKE`, `FITNESS_MACHINE_ELLIPTICAL`, `WEARABLE_SMARTWATCH`, `WEARABLE_SMART_BAND`, `SENSOR_HEART_RATE_STRAP`, `SENSOR_CADENCE_POWER`). |
| **Estado de conexión** | `DeviceConnectionState` | Estado observable de conectividad de un dispositivo (`Disconnected`, `Scanning`, `Connecting`, `Connected`, `Reconnecting`, `Failed`). |
| **Muestra atómica** | `MetricSample` | Lectura elemental normalizada a unidad SI canónica, producida por un único `DeviceSource` en un instante determinado y etiquetada con su calidad. |
| **Tipo de métrica** | `MetricType` | Magnitud física o fisiológica medida (`HEART_RATE`, `SPO2`, `HRV_RMSSD`, `SPEED`, `POWER`, `CADENCE`, `DISTANCE`, `STROKE_COUNT`, `RESISTANCE_LEVEL`, `INCLINE_PERCENT`, `ENERGY_KCAL`). |
| **Marca temporal dual** | `SampleTimestamp` | Par inmutable `(monotonicNanos, wallClockUtc)` que combina tiempo monotónico del sistema (inmune a cambios de reloj) y marca UTC para sincronización y correlación. |
| **Instantánea de telemetría en vivo** | `LiveTelemetrySnapshot` | Proyección en tiempo real del estado fusionado de todas las métricas activas de la sesión en un instante dado, lista para renderizado en UI. |
| **Métrica resuelta** | `ResolvedMetric` | Valor actual de una métrica dentro de `LiveTelemetrySnapshot` acompañado de la fuente titular (`activeSourceId`, `activeSourceCategory`), su frescura (`MetricFreshness`) y marca temporal. |
| **Resumen de sesión** | `SessionSummary` | Agregado inmutable persistido cuando una `WorkoutSession` pasa a `Completed`, con totales acumulados, promedios, máximos, distribución en zonas de pulso y desglose por `WorkoutSegment`. |
| **Motor de fusión multi-sensor** | `SensorFusionEngine` | Componente puro de dominio que combina flujos concurrentes de múltiples `DeviceSource`, aplica prioridad por categoría, detecta caducidad y ejecuta *failover*/*failback* deterministas. |
| **Ventana de caducidad** | `StalenessWindow` | Umbral temporal máximo (`FRESH` / `STALE` / `EXPIRED`) tras el cual una fuente sin nuevas muestras deja de considerarse fresca y habilita el *fallback* a la siguiente fuente disponible. |
| **Acumulador monotónico** | `MonotonicCounterAccumulator` | Componente puro de dominio que integra contadores acumulativos de hardware (`DISTANCE`, `ENERGY_KCAL`, `STROKE_COUNT`), absorbe reinicios a cero tras reconexiones BLE y congela el total durante pausas. |
| **Ritmo** | `Pace` | Objeto de valor puro derivado de `SPEED` (`m/s`) que expresa la velocidad como tiempo por distancia (`secondsPer500m` en remo, `secondsPerKm` en cinta) o `kmPerHour`, devolviendo `Pace.Unavailable` en reposo. |
| **Perfil fisiológico** | `UserPhysiologyProfile` | Perfil local ligero del usuario (`birthYear`, `weightKg`, `customMaxHeartRateBpm`, `restingHeartRateBpm`, `customZones`) usado para calcular la FC máxima efectiva y zonas de pulso. |
| **Zona de frecuencia cardíaca** | `HeartRateZone` | Banda fisiológica de intensidad (`BELOW_Z1`, `Z1`–`Z5`) calculada por porcentaje sobre la FC máxima efectiva (fórmula de Tanaka por defecto o personalizada). |
| **Recorrido guiado de máquina** | `MachineCourse` | Programa estructurado por distancia o tiempo con bloques de intensidad relativa (`CourseBlock`) y fuente visual (`SceneryMediaSource`). |
| **Bloque de recorrido** | `CourseBlock` | Tramo contiguo de un `MachineCourse` con rango de inicio/fin, intensidad normalizada `[0.0..1.0]`, cadencia objetivo opcional e indicación textual. |
| **Fuente visual de escenografía** | `SceneryMediaSource` | Origen visual sincronizado con el ritmo de remo (`Procedural2D` offline en v1; `LocalVideo` / `RemoteVideo` en v1.1+). |
| **Controlador de resistencia de recorrido** | `CourseResistanceController` | Componente de dominio que mapea intensidad normalizada al rango del hardware, aplica *SmartAdjust* (`userOffsetSteps`) y dispara avisos de cambio a `5 s`. |
| **Definición de ejercicio** | `ExerciseDefinition` | Entrada del catálogo de fuerza (precargada o personalizada) con músculo primario, secundarios, equipamiento (`EquipmentType`) y `ExerciseTrackingType`. |
| **Tipo de registro de ejercicio** | `ExerciseTrackingType` | Esquema de captura por serie (`WEIGHT_REPS`, `BODYWEIGHT_REPS`, `WEIGHTED_BODYWEIGHT`, `ASSISTED_BODYWEIGHT`, `DURATION`, `WEIGHT_DURATION`). |
| **Carpeta de rutinas** | `RoutineFolder` | Agrupación lógica ordenable para organizar rutinas de fuerza (ej. *Empuje / Tirón / Pierna*). |
| **Rutina de fuerza** | `StrengthRoutine` | Plantilla reutilizable con ejercicios ordenados (`RoutineExerciseTemplate`), superseries, descansos y series objetivo. |
| **Serie registrada** | `StrengthSetLog` | Registro individual completado o pendiente en fuerza con carga en `kg`, repeticiones/duración, `StrengthSetType` (`WARMUP`, `NORMAL`, `DROP_SET`, `FAILURE`), `rpe` y `achievedPrTypes`. |
| **Tipo de serie** | `StrengthSetType` | Clasificación fisiológica de la serie (`WARMUP`, `NORMAL`, `DROP_SET`, `FAILURE`). |
| **Récord personal** | `PersonalRecordType` | Tipo de marca superada en un ejercicio (`MAX_WEIGHT`, `MAX_ESTIMATED_1RM`, `MAX_SET_VOLUME`). |
| **Motor analítico de fuerza** | `StrengthAnalyticsEngine` | Componente puro de dominio que calcula volumen efectivo, 1RM estimado (Epley), PRs excluyendo calentamiento y conversión `kg`/`lb`. |
| **Temporizador de descanso** | `RestTimerState` | Máquina de estados determinista del descanso entre series (`Idle`, `Running`, `Finished`) con ajustes de `±15 s` y salto. |
| **Plan de entrenamiento mixto** | `SavedWorkoutPlan` | Plantilla reutilizable y editable que ordena actividades de fuerza (`StrengthActivity`) y recorridos de máquina (`RowingCourseActivity`). |
| **Entrada de medidas corporales** | `BodyMeasurementEntry` | Registro cronológico cifrado con peso y perímetros corporales (`BodyMeasurements`) proveniente de entrada manual o importación CSV. |
| **Almacén de preferencias** | `AppPreferencesStore` | Almacenamiento local no biométrico (`SharedPreferences` privado) para unidad de peso, auto-pausa, tema visual, carpeta de Drive y cursos generados. |
| **Sistema visual Volt & Obsidian** | `UI-0002` | Sistema de diseño Material 3 propio de FitBud (fondo `#0E1012`, acento Volt `#D4FF00`, telemetría `#00E5FF`, Modo Día de alto contraste). |
| **Motor 3D Filament PBR** | `FilamentWorldController` | Subsistema gráfico sobre Google Filament + SceneView para renderizar el entorno procedural del río de remo en tiempo real sin quilla/proa. |
| **Exportación AI Coach / Drive** | `FitBudAiWorkoutExportV1` | Sobre JSON estructurado compatible con Google Drive (SAF/REST) que empaqueta historial, perfil resumido no-PII y contexto para coach de IA. |
| **Importación CSV de Hevy** | `HevyCsvImporter` | Importador idempotente desde `workout_data.csv` y `measurement_data.csv` capaz de reconstruir sesiones históricas, planes en `Explorar` y medidas corporales. |

---

## 4. Términos de referencia de hardware v1

- **ProForm Sport RL**: Máquina de remo de referencia en v1 (`DeviceCategory.FITNESS_MACHINE_ROWER`). Aporta métricas mecánicas de remo (distancia, tiempo/ritmo por 500 m, cadencia de palada en `spm`, potencia en `W`, conteo de paladas, calorías y resistencia, según capacidades expuestas por el protocolo).
- **Google Pixel Watch**: Smartwatch de referencia en v1 (`DeviceCategory.WEARABLE_SMARTWATCH`), integrado mediante la app compañera Wear OS (`android/wear`). Aporta principalmente constantes vitales (`HEART_RATE`, y opcionalmente `ENERGY_KCAL` o `SPO2`/`HRV_RMSSD` si el sensor/contrato los habilita).
