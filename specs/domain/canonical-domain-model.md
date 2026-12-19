# [DOM-0001] Modelo de Dominio Canónico de FitBud

- **ID:** `DOM-0001`
- **Versión:** `1.2.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Módulo derivado:** `android/core/domain`
- **Constitución de referencia:** [`CONST-0001`](../constitution.md) (`v1.1.0`)
- **Glosario:** [`GLOSS-0001`](../product/domain-glossary.md)
- **Cambios recientes:** [`CHG-0020`](../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md), [`CHG-0022`](../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md)

---

## 1. Principios del modelo canónico

1. **Kotlin puro sin dependencias de plataforma**: Todo tipo definido en este documento vive en `android/core/domain` usando únicamente Kotlin stdlib y `kotlinx.coroutines`. Está prohibido importar clases de Android (`android.*`, `BluetoothDevice`, `Context`), Room, SQLCipher, Hilt o Compose.
2. **100% Local-First y Sync-Ready**: Todas las entidades se identifican con claves únicas generadas en cliente y marcas temporales duales, permitiendo operación offline inmediata y futura sincronización con backend propio sin refactorizar el dominio.
3. **Unidades canónicas SI**: Toda métrica que entra al dominio desde BLE FTMS, adaptadores propietarios (como ProForm Sport RL) o Wear OS (como Google Pixel Watch) debe llegar ya normalizada a las unidades SI especificadas en la Sección 6.
4. **Híbrido en telemetría**: El dominio conserva las muestras atómicas por fuente (`MetricSample`), proyecta una instantánea fusionada en vivo (`LiveTelemetrySnapshot`) y consolida un resumen inmutable al finalizar (`SessionSummary`).

---

## 2. Identificadores y tiempo (`Identifiers & Time`)

### 2.1 Identificadores fuertemente tipados
Todas las entidades usan identificadores generados en cliente (UUID v4 o ULID en representación `String` canónica) encapsulados en *value classes*:
- `SessionId(val value: String)`
- `DeviceId(val value: String)` — Identificador lógico interno/estable de FitBud; **nunca** debe ser la dirección MAC cruda de hardware expuesta en logs o contratos externos.
- `SampleId(val value: String)`
- `SegmentId(val value: String)`

**Regla:** Ninguna entidad de dominio ni contrato externo puede depender de IDs autoincrementales (`Long`) generados por SQLite/Room.

### 2.2 Marca temporal dual (`SampleTimestamp`)
```kotlin
SampleTimestamp(
    val monotonicNanos: Long,
    val wallClockUtcEpochMillis: Long
)
```
- `monotonicNanos`: Fuente autoritativa dentro de la sesión para calcular duraciones, intervalos entre muestras, ordenación intra-sesión y ventanas de caducidad (*staleness*). Es inmune a ajustes automáticos de hora o zonas horarias del teléfono.
- `wallClockUtcEpochMillis`: Instantánea UTC en milisegundos desde Unix epoch (`1970-01-01T00:00:00Z`) empleada para mostrar fecha/hora al usuario, exportar a Health Connect y sincronizar con la nube.

---

## 3. Dispositivos y fuentes (`DeviceSource` & `DeviceConnectionState`)

### 3.1 `DeviceCategory`
- `FITNESS_MACHINE_ROWER` (ej. **ProForm Sport RL**)
- `FITNESS_MACHINE_TREADMILL`
- `FITNESS_MACHINE_INDOOR_BIKE`
- `FITNESS_MACHINE_ELLIPTICAL`
- `WEARABLE_SMARTWATCH` (ej. **Google Pixel Watch** con Wear OS)
- `WEARABLE_SMART_BAND` (extensibilidad futura, ej. Xiaomi Mi Band)
- `SENSOR_HEART_RATE_STRAP` (banda pectoral BLE `0x180D`, activo en Ola 2 `CHG-0021`)
- `SENSOR_CADENCE_POWER` (extensibilidad futura, ej. sensor CSC/CPS)

### 3.2 `DeviceSource`
```kotlin
DeviceSource(
    val id: DeviceId,
    val displayName: String,
    val category: DeviceCategory,
    val protocolId: String,
    val capabilities: Set<MetricType>
)
```
- **Nota de privacidad:** `displayName` es el nombre legible mostrado al usuario (ej. `"ProForm Sport RL"`, `"Pixel Watch"`). Cualquier identificador hardware subyacente (como dirección MAC BLE o Node ID de Wear OS) se resuelve en `core/ble` o `core/wearable` mediante mapeo seguro y nunca se registra en logs de producción.

### 3.3 `DeviceConnectionState`
Máquina de estados observable por dispositivo:
- `Disconnected`
- `Scanning`
- `Connecting`
- `Connected`
- `Reconnecting(val attempt: Int, val nextRetryAtMonotonicNanos: Long)`
- `Failed(val error: ConnectionError)`

---

## 4. Entidad raíz `WorkoutSession` y máquina de estados

### 4.1 `WorkoutModality`
- `ROWING`
- `TREADMILL`
- `INDOOR_CYCLING`
- `ELLIPTICAL`
- `FREE_CARDIO`
- `STRENGTH` *(ver entidades específicas de fuerza, planes mixtos y recorridos guiados en [`DOM-0003`](./training-programs-and-strength-model.md))*
- `HIIT` *(circuitos e intervalos cronometrados `TABATA`, `EMOM`, `AMRAP`, `CUSTOM_INTERVALS` en `DOM-0003`)*

### 4.2 Flexibilidad de fuentes y conexión en caliente (*Hot-Attach*)
Una `WorkoutSession` **permite iniciar y progresar con cualquiera de estas combinaciones**:
1. **Máquina + Wearable** (escenario ideal: ej. ProForm Sport RL + Pixel Watch).
2. **Solo Máquina** (ej. ProForm Sport RL sin reloj conectado).
3. **Solo Wearable** (ej. entrenamiento libre o máquina no BLE con Pixel Watch).

Durante `Active` o `Paused`, el usuario o el sistema de reconexión pueden añadir, reconectar o desconectar un `DeviceSource` en caliente sin reiniciar ni perder la sesión.

### 4.3 `SessionState` y `PauseReason`
```kotlin
sealed interface SessionState {
    data object Preparing : SessionState
    data object Active : SessionState
    data class Paused(val reason: PauseReason) : SessionState
    data object Completed : SessionState
    data object Discarded : SessionState
}

enum class PauseReason {
    MANUAL,
    AUTO_INACTIVITY
}
```
- **Auto-pausa opcional**: El modelo soporta `PauseReason.AUTO_INACTIVITY` cuando la máquina reporta ausencia de actividad mecánica durante un umbral configurable (desactivable por configuración del usuario; el control manual siempre prevalece).

### 4.4 Tabla de transiciones válidas

| Estado origen | Evento / Acción | Estado destino | Reglas asociadas |
| --- | --- | --- | --- |
| `Preparing` | `StartSession` | `Active` | Crea el primer `WorkoutSegment` (`index = 1`, `SESSION_DEFAULT`). Fija `startedAt`. |
| `Preparing` | `DiscardSession` | `Discarded` | Estado terminal sin resumen persistido en historial. |
| `Active` | `PauseSession(MANUAL)` | `Paused(MANUAL)` | Congela el cómputo de `activeDurationMillis` y los acumuladores monotónicos. |
| `Active` | `AutoInactivityTriggered` | `Paused(AUTO_INACTIVITY)` | Solo si `autoPauseEnabled = true`. |
| `Paused(*)` | `ResumeSession` | `Active` | Reanuda el reloj de duración activa y la acumulación desde el último valor crudo. |
| `Active` / `Paused(*)` | `CompleteSession` | `Completed` | Cierra el último `WorkoutSegment`, genera y persiste `SessionSummary` inmutable. |
| `Active` / `Paused(*)` | `DiscardSession` | `Discarded` | Estado terminal; marca la sesión como descartada sin generar `SessionSummary` válido. |

`Completed` y `Discarded` son **estados terminales inmutables**: ninguna muestra posterior puede modificar sus métricas.

### 4.5 Medición de tiempos de sesión
- `activeDurationMillis`: Suma exacta de los intervalos transcurridos en estado `Active` medidos con `monotonicNanos`. Excluye el tiempo en `Paused`.
- `elapsedDurationMillis`: Tiempo total transcurrido desde la primera transición a `Active` hasta la transición a `Completed` (incluye pausas).

---

## 5. Parciales e intervalos (`WorkoutSegment`)

El modelo incluye soporte estructural para parciales desde la v1:

```kotlin
enum class SegmentTrigger {
    SESSION_DEFAULT,
    MANUAL,
    AUTO_DISTANCE,
    AUTO_TIME
}

WorkoutSegment(
    val segmentId: SegmentId,
    val sessionId: SessionId,
    val index: Int, // Base 1
    val trigger: SegmentTrigger,
    val startTimestamp: SampleTimestamp,
    val endTimestamp: SampleTimestamp?, // null mientras el segmento está abierto
    val activeDurationMillis: Long,
    val distanceMeters: Double,
    val energyKcal: Double,
    val strokeCount: Int,
    val averagePowerWatts: Double?,
    val averageSpeedMps: Double?,
    val averageCadence: Double?,
    val averageHeartRateBpm: Int?,
    val maxHeartRateBpm: Int?
)
```
- **Invariante de contigüidad**: En una sesión `Active` o `Paused` existe exactamente un `WorkoutSegment` abierto (`endTimestamp == null`) cuyo `index` es el mayor. Al dispararse un nuevo parcial (`MANUAL`, cada `500 m` en remo o `1000 m` en cinta cuando está configurado `AUTO_DISTANCE`, o por tiempo `AUTO_TIME`), se cierra el segmento actual fijando su `endTimestamp` y se abre el segmento `index + 1` de manera atómica.

---

## 6. Catálogo de métricas, unidades SI y objeto de valor `Pace`

### 6.1 `MetricType`, unidades canónicas y rangos de sanitización

Cualquier muestra fuera del rango de sanitización válido **no debe provocar un crash** ni contaminar agregados: se descarta emitiendo el evento tipado `InvalidSampleDiscarded(sourceDeviceId, metricType, rawValue, reason)`.

| `MetricType` | Categoría | Naturaleza | Unidad SI canónica | Tipo Kotlin | Rango válido de sanitización |
| --- | --- | --- | --- | --- | --- |
| `HEART_RATE` | `VITAL` | `INSTANTANEOUS` | `bpm` (latidos/min) | `Int` | `[25 .. 240]` |
| `SPO2` | `VITAL` | `INSTANTANEOUS` | `%` (porcentaje) | `Double` | `[50.0 .. 100.0]` |
| `HRV_RMSSD` | `VITAL` | `INSTANTANEOUS` | `ms` | `Double` | `[1.0 .. 300.0]` |
| `SPEED` | `MECHANICAL` | `INSTANTANEOUS` | `m/s` | `Double` | `[0.0 .. 30.0]` |
| `POWER` | `MECHANICAL` | `INSTANTANEOUS` | `W` (vatios) | `Double` | `[0.0 .. 3000.0]` |
| `CADENCE` | `MECHANICAL` | `INSTANTANEOUS` | `spm` / `rpm` (ciclos/min) | `Double` | `[0.0 .. 250.0]` |
| `DISTANCE` | `MECHANICAL` | `CUMULATIVE` | `m` (metros) | `Double` | `>= 0.0` (finito, no NaN) |
| `STROKE_COUNT` | `MECHANICAL` | `CUMULATIVE` | `count` (paladas/ciclos) | `Int` | `>= 0` |
| `RESISTANCE_LEVEL` | `MECHANICAL` | `INSTANTANEOUS` | `level` (nivel adimensional) | `Double` | `[0.0 .. 100.0]` |
| `INCLINE_PERCENT` | `MECHANICAL` | `INSTANTANEOUS` | `%` (pendiente) | `Double` | `[-20.0 .. 40.0]` |
| `ENERGY_KCAL` | `ENERGY` | `CUMULATIVE` | `kcal` | `Double` | `>= 0.0` (finito, no NaN) |

*(Regla adicional de sanitización: valores `NaN` o `Infinite` en `Double` se consideran siempre inválidos).*

### 6.2 Objeto de valor puro `Pace`
Para evitar duplicidad de almacenamiento y desincronización entre velocidad y ritmo, el dominio almacena y fusiona únicamente `SPEED` en `m/s`, y deriva `Pace` como objeto de valor puro bajo demanda:

```kotlin
sealed interface Pace {
    data object Unavailable : Pace
    data class Available(val speedMps: Double) : Pace {
        val secondsPer500m: Double get() = 500.0 / speedMps
        val secondsPerKm: Double get() = 1000.0 / speedMps
        val kmPerHour: Double get() = speedMps * 3.6
    }
}
```
- **Umbral de reposo**: Si `speedMps` es `null`, `<= 0.0` o `< 0.05 m/s` (equivale a un ritmo más lento de `10000 s/500m`), `Pace.fromSpeed(speedMps)` devuelve `Pace.Unavailable`, evitando divisiones por cero o cifras absurdamente altas en pantalla.
- **Formato por modalidad**:
  - `ROWING` (ej. ProForm Sport RL): la UI muestra por defecto `secondsPer500m` (`mm:ss /500m`).
  - `TREADMILL`: la UI muestra por defecto `secondsPerKm` (`mm:ss /km`) y/o `kmPerHour`.
  - `INDOOR_CYCLING` / `ELLIPTICAL`: la UI muestra por defecto `kmPerHour`.

---

## 7. Modelo híbrido de telemetría

### 7.1 `MetricSample` (muestra atómica persistible)
```kotlin
enum class SampleQuality {
    VALID,
    ESTIMATED,
    LOW_CONFIDENCE
}

MetricSample(
    val sampleId: SampleId,
    val sessionId: SessionId,
    val sourceDeviceId: DeviceId,
    val sourceCategory: DeviceCategory,
    val metricType: MetricType,
    val numericValue: Double, // Para Int se almacena su representación exacta y se expone tipada
    val timestamp: SampleTimestamp,
    val quality: SampleQuality
)
```
Cada muestra conserva su origen (`sourceDeviceId`) para auditoría, re-procesamiento de resúmenes o análisis posterior por fuente.

### 7.2 `LiveTelemetrySnapshot` y `ResolvedMetric`
Proyección en memoria emitida a la UI (frecuencia nominal `1 Hz` o ante actualización de alta prioridad):

```kotlin
enum class MetricFreshness {
    FRESH,
    STALE,
    EXPIRED
}

data class ResolvedMetric<T>(
    val value: T,
    val activeSourceId: DeviceId,
    val activeSourceCategory: DeviceCategory,
    val freshness: MetricFreshness,
    val updatedAtMonotonicNanos: Long
)
```
`LiveTelemetrySnapshot` contiene para la sesión activa:
- `sessionId`, `sessionState`, `activeDurationMillis`, `elapsedDurationMillis`, `currentSegmentIndex`
- `heartRate: ResolvedMetric<Int>?`
- `spo2: ResolvedMetric<Double>?`
- `hrvRmssd: ResolvedMetric<Double>?`
- `speedMps: ResolvedMetric<Double>?`
- `derivedPace: Pace` (calculado desde `speedMps?.value`)
- `powerWatts: ResolvedMetric<Double>?`
- `cadence: ResolvedMetric<Double>?`
- `resistanceLevel: ResolvedMetric<Double>?`
- `inclinePercent: ResolvedMetric<Double>?`
- `totalDistanceMeters: Double` (desde `MonotonicCounterAccumulator`)
- `totalEnergyKcal: Double` (desde `MonotonicCounterAccumulator`)
- `totalStrokeCount: Int` (desde `MonotonicCounterAccumulator`)
- `currentHeartRateZone: HeartRateZone?`
- `connectedSources: List<DeviceConnectionStatus>`

### 7.3 `SessionSummary` (resumen persistido al completar)
Calculado de manera determinista al pasar a `Completed`:
- `sessionId`, `modality`, `startedAtUtc`, `endedAtUtc`
- `activeDurationMillis`, `elapsedDurationMillis`
- `totalDistanceMeters`, `totalEnergyKcal`, `totalStrokeCount`
- `averageSpeedMps`, `maxSpeedMps`, `averagePace: Pace`
- `averagePowerWatts`, `maxPowerWatts`
- `averageCadence`, `maxCadence`
- `averageHeartRateBpm`, `maxHeartRateBpm`, `minHeartRateBpm`
- `timeInZonesMillis: Map<HeartRateZone, Long>`
- `participatingSources: List<DeviceSource>`
- `segments: List<WorkoutSegment>`

---

## 8. Perfil fisiológico (`UserPhysiologyProfile`), Medidas Corporales y Zonas de Pulso (`HeartRateZone`)

### 8.1 `UserPhysiologyProfile`, `BodyMeasurements` y `UnitConverters` (`v1.1.0`)
Todo valor corporal y métrico se almacena internamente en unidades SI métricas (`kg`, `cm`) y se convierte para visualización mediante `UnitConverters`:

```kotlin
enum class BiologicalSex { UNSPECIFIED, MALE, FEMALE, OTHER }

enum class MeasurementUnitSystem { METRIC, IMPERIAL }

data class BodyMeasurements(
    val waistCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val leftBicepCm: Double? = null,
    val rightBicepCm: Double? = null,
    val chestCm: Double? = null,
    val forearmCm: Double? = null,
    val leftForearmCm: Double? = null,
    val rightForearmCm: Double? = null,
    val shoulderCm: Double? = null,
    val neckCm: Double? = null,
    val abdomenCm: Double? = null,
    val hipsCm: Double? = null,
    val thighCm: Double? = null,
    val leftThighCm: Double? = null,
    val rightThighCm: Double? = null,
    val calfCm: Double? = null,
    val leftCalfCm: Double? = null,
    val rightCalfCm: Double? = null,
)

data class BodyMeasurementEntry(
    val entryId: String,
    val recordedAtUtcMillis: Long,
    val weightKg: Double? = null,
    val measurements: BodyMeasurements = BodyMeasurements(),
    val source: String = "manual",
)

UserPhysiologyProfile(
    val birthYear: Int? = null,
    val weightKg: Double? = null,
    val customMaxHeartRateBpm: Int? = null,
    val restingHeartRateBpm: Int? = null,
    val customZones: HeartRateZoneConfig? = null,
    val displayName: String = "",
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val heightCm: Double? = null,
    val bodyMeasurements: BodyMeasurements = BodyMeasurements(),
    val unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
)
```
- **Conversores canónicos (`UnitConverters`):** `1 in = 2.54 cm`, `1 kg = 2.2046226218 lb` (`kgToDisplay`, `displayToKg`, `weightUnitLabel`).

### 8.2 Cálculo de FC máxima efectiva (`effectiveMaxHeartRateBpm`)
1. Si `customMaxHeartRateBpm` está informado (en rango `[100 .. 230]`), se usa directamente (`isEstimated = false`).
2. En caso contrario, si `birthYear` está informado, se calcula `age = currentYear - birthYear` y se aplica la **fórmula de Tanaka**:
   $$\text{FC}_{\max} = \operatorname{round}(208.0 - 0.7 \times \text{age})$$
   con acotamiento de seguridad `[100 .. 220]` (`isEstimated = true`).
3. Si no hay `customMaxHeartRateBpm` ni `birthYear`, se utiliza un valor por defecto de `190 bpm` (`isEstimated = true`).

### 8.3 Zonas canónicas (`HeartRateZone`)
Por defecto las 5 zonas se calculan por porcentaje sobre `effectiveMaxHeartRateBpm` (pudiendo ser personalizadas en `customZones` manteniendo intervalos contiguos sin huecos ni solapamientos):

| Zona | Etiqueta | Intervalo (% de `effectiveMaxHeartRateBpm`) |
| --- | --- | --- |
| `BELOW_Z1` | Por debajo de Z1 | `< 50%` |
| `Z1` | Recuperación | `[50%, 60%)` |
| `Z2` | Base aeróbica | `[60%, 70%)` |
| `Z3` | Tempo / Aeróbico | `[70%, 80%)` |
| `Z4` | Umbral | `[80%, 90%)` |
| `Z5` | Máximo | `>= 90%` |

### 8.4 Calibración FTP de Remo y Zonas de Potencia (`RowingFtpProfile`, `PowerZone`)
```kotlin
enum class PowerZone(val label: String) { P1("Recuperación"), P2("Base"), P3("Tempo"), P4("Umbral"), P5("Anaeróbico") }

data class RowingFtpProfile(
    val ftpWatts: Double,
    val thresholdPaceSecPer500m: Double,
    val testedAtUtcMillis: Long,
    val testProtocol: String, // "TEST_2000M" | "RAMP_TEST_15M" | "MANUAL"
)
```
- Las zonas `P1–P5` particionan la potencia actual respecto a `ftpWatts`: `P1 < 55%`, `P2 [55%, 75%)`, `P3 [75%, 90%)`, `P4 [90%, 105%)`, `P5 >= 105%`.

### 8.5 Índice de Preparación Diaria y Recuperación Muscular (`ReadinessSnapshot`, `MuscleRecoveryStatus`)
```kotlin
enum class RecoveryLevel { LOW, MODERATE, OPTIMAL }
enum class MuscleRecoveryStatus { FRESH, RECOVERING, FATIGUED }

data class ReadinessSnapshot(
    val score0To100: Int,
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val acwr: Double, // Acute:Chronic Workload Ratio
    val recoveryLevel: RecoveryLevel,
)
```
- `MuscleRecoveryStatus` clasifica cada `MuscleGroup` según sesiones completadas en las últimas `24–48 h` y carga de series efectivas (`CHG-0022`).

---

## 9. Frontera Local-First / Sync-Ready (Dominio vs Datos)

- **Responsabilidad de `android/core/domain`**: Entidades puras, IDs UUID/ULID, `SampleTimestamp` dual y casos de uso sin noción de red, HTTP, colas de envío ni tablas SQL.
- **Responsabilidad de `android/core/data`**: Envuelve/mapea las entidades de dominio en entidades Room cifradas con SQLCipher añadiendo metadatos de sincronización (`syncState: PENDING | SYNCED | CONFLICT`, `updatedAtUtcEpochMillis`, `deletedAtUtcEpochMillis` y tabla `sync_outbox`), de modo que activar el futuro backend en la nube no requiera modificar el dominio canónico.

---

## 10. Criterios de aceptación (`Given / When / Then`) y trazabilidad

- **CA-DOM-01 (Sesión flexible y conexión en caliente):**
  - **Given** una `WorkoutSession` en estado `Active` iniciada únicamente con un `WEARABLE_SMARTWATCH` (Pixel Watch),
  - **When** se conecta una máquina `FITNESS_MACHINE_ROWER` (ProForm Sport RL) durante el entrenamiento,
  - **Then** la sesión incorpora el nuevo `DeviceSource` sin reiniciar `activeDurationMillis` ni los acumulados ya registrados.
- **CA-DOM-02 (Derivación segura de `Pace` en remo):**
  - **Given** una muestra `SPEED = 3.333333 m/s` procedente de ProForm Sport RL,
  - **When** se deriva `Pace.fromSpeed(speedMps)`,
  - **Then** `secondsPer500m` es aproximadamente `150.0` (`02:30 /500m`), y si `speedMps = 0.0` devuelve `Pace.Unavailable`.
- **CA-DOM-03 (Sanitización sin crash):**
  - **Given** una trama corrupta que produce `HEART_RATE = 410 bpm` o `SPEED = Double.NaN`,
  - **When** entra al dominio,
  - **Then** la muestra se descarta, se emite `InvalidSampleDiscarded` y el `LiveTelemetrySnapshot` conserva el último estado válido sin interrumpir la sesión.
- **CA-DOM-04 (Cálculo de FC máx por Tanaka y zonas):**
  - **Given** un `UserPhysiologyProfile` con `birthYear = 1990` en el año `2026` (`age = 36`) y sin `customMaxHeartRateBpm`,
  - **When** se evalúa `effectiveMaxHeartRateBpm` y una lectura de `146 bpm`,
  - **Then** `effectiveMaxHeartRateBpm = 183 bpm` (`round(208 - 25.2) = 183`), `146 / 183 ≈ 79.78%` y la zona resultante es `HeartRateZone.Z3`.

| Requisito / Concepto | Criterio de aceptación | Módulo destino |
| --- | --- | --- |
| Sesión flexible y estados | `CA-DOM-01` | `android/core/domain` |
| Catálogo métrico SI y `Pace` | `CA-DOM-02`, `CA-DOM-03` | `android/core/domain` |
| Perfil fisiológico y zonas HR | `CA-DOM-04` | `android/core/domain` |
