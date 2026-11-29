# [PROTO-0003] Wear OS Companion — Google Pixel Watch

- **ID:** `PROTO-0003`
- **Protocolo / Dispositivo:** Wear OS Companion (Google Pixel Watch)
- **Versión:** `1.0.0`
- **Estado:** `Approved`
- **Estándar base:** `Jetpack Health Services (ExerciseClient) + Wear OS Data Layer API (MessageClient + CapabilityClient)`
- **Módulos derivados:** `android/wear`, `android/core/wearable`
- **Contrato formal:** [`specs/contracts/wearos-telemetry-v1.schema.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/contracts/wearos-telemetry-v1.schema.json)
- **Referencias de dominio:** [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`DOM-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/sensor-fusion-and-accumulators.md)

---

## 1. Dispositivos objetivo y compatibilidad

- **Dispositivo de referencia v1:** **Google Pixel Watch** (Wear OS 3.5 / 4 / 5+), extensible a cualquier smartwatch Wear OS compatible con `androidx.health:health-services-client` (`ExerciseClient`) y Google Play Services Wearable Data Layer.
- **Arquitectura elegida:** **Híbrido eficiente**:
  1. `ExerciseClient` ejecutándose dentro de un **Foreground Service** en `android/wear` (`foregroundServiceType="health"`).
  2. Streaming en tiempo real (~`1 Hz`) hacia el teléfono vía **`MessageClient`**.
  3. **Buffer circular local** en el reloj para absorber microcortes Bluetooth/Data Layer y reenviar muestras perdidas en lotes deduplicados.

---

## 2. Transporte, capacidades y rutas Data Layer

### 2.1 Capacidades declaradas (`res/values/wear.xml`)
- En `android/wear`: `fitbud_watch_telemetry`
- En `android/app`: `fitbud_phone_receiver`

El teléfono descubre relojes emparejados activos mediante `CapabilityClient.getCapability("fitbud_watch_telemetry", FILTER_REACHABLE)`.

### 2.2 Rutas de mensajería (`MessageClient`)

| Dirección | Ruta (`MessageEvent.path`) | Frecuencia / Disparo | Tipo de mensaje (`schemaVersion = 1`) |
| --- | --- | --- | --- |
| Teléfono → Reloj | `/fitbud/v1/control/start` | Al iniciar sesión | `CONTROL_COMMAND` (`START` + `modality`) |
| Teléfono → Reloj | `/fitbud/v1/control/pause` | Al pausar sesión | `CONTROL_COMMAND` (`PAUSE`) |
| Teléfono → Reloj | `/fitbud/v1/control/resume` | Al reanudar sesión | `CONTROL_COMMAND` (`RESUME`) |
| Teléfono → Reloj | `/fitbud/v1/control/stop` | Al completar/descartar | `CONTROL_COMMAND` (`STOP`) |
| Teléfono → Reloj | `/fitbud/v1/control/ping` | Sonda de disponibilidad | `CONTROL_COMMAND` (`PING`) |
| Reloj → Teléfono | `/fitbud/v1/control/ack` | Respuesta inmediata a comando | `CONTROL_ACK` |
| Reloj → Teléfono | `/fitbud/v1/telemetry/live` | Máx. `1 Hz` en sesión activa | `TELEMETRY_LIVE` |
| Reloj → Teléfono | `/fitbud/v1/telemetry/batch` | Al reconectar si `bufferedSamples > 0` | `TELEMETRY_BATCH` (`1..50` muestras) |
| Reloj → Teléfono | `/fitbud/v1/status/state` | Cada `15 s` o cambio de sensor | `WATCH_STATUS` |

---

## 3. Ciclo de vida, captura y permisos en el reloj

### 3.1 Permisos obligatorios (`android/wear`)
- Lectura biométrica: `BODY_SENSORS` (y `READ_HEART_RATE` cuando aplique por nivel de API Wear OS) + `BODY_SENSORS_BACKGROUND` si aplica.
- Actividad física y notificación de servicio en primer plano: `ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_HEALTH`.

### 3.2 Mapeo de `WorkoutModality` → `ExerciseType`
| `WorkoutModality` (`DOM-0001`) | `ExerciseType` (`Health Services`) |
| --- | --- |
| `ROWING` | `ExerciseType.ROWING` (o `WORKOUT` si no soportado por el reloj tras consultar `ExerciseCapabilities`) |
| `TREADMILL` | `ExerciseType.RUNNING_TREADMILL` |
| `INDOOR_CYCLING` | `ExerciseType.BIKING_STATIONARY` |
| `ELLIPTICAL` | `ExerciseType.ELLIPTICAL` |
| `FREE_CARDIO` | `ExerciseType.WORKOUT` |

### 3.3 `DataType` solicitados y disponibilidad
- Obligatorio: `DataType.HEART_RATE_BPM` (`1 bpm`).
- Condicional (si está en `ExerciseCapabilities.supportedDataTypes`): `DataType.CALORIES_TOTAL` (`kcal`).
- Estados de `DataTypeAvailability` mapeados al contrato:
  - `ACQUIRING` → `ACQUIRING`
  - `AVAILABLE` → `AVAILABLE`
  - `UNAVAILABLE` / `UNAVAILABLE_DEVICE_OFF_BODY` → `UNAVAILABLE`

---

## 4. Formato de tramas, buffering ante microcortes y deduplicación

Todos los payloads viajan en **JSON UTF-8** conformes estrictamente a [`specs/contracts/wearos-telemetry-v1.schema.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/contracts/wearos-telemetry-v1.schema.json).

### 4.1 Numeración secuencial e idempotencia
- Cada muestra generada durante una `sessionId` recibe un `sequenceNumber` entero estrictamente creciente (base `1`).
- El receptor en `android/core/wearable` mantiene el conjunto de `sequenceNumber` ya procesados por `(sessionId, sourceDeviceId)` para garantizar **deduplicación idempotente** si un paquete llega tanto por `/telemetry/live` como por `/telemetry/batch`.

### 4.2 Buffer circular local en `android/wear`
- **Capacidad máxima:** **`600` muestras** (equivalente a `10 minutos` a `1 Hz`).
- **Política de saturación:** Cola FIFO acotada (*drop-oldest* si supera `600` muestras) para proteger memoria y almacenamiento del reloj en desconexiones largas.
- **Vaciado al reconectar:** Cuando el nodo teléfono vuelve a estar alcanzable, el reloj envía lotes `/fitbud/v1/telemetry/batch` de hasta **`50` muestras por mensaje** (manteniendo el tamaño muy por debajo del límite de `100 KB` de `MessageClient`) y elimina del buffer únicamente las muestras enviadas sin error.

---

## 5. Correlación temporal y mapeo al modelo de dominio (`DOM-0001`)

| Campo de contrato (`v1`) | `MetricType` destino | Reglas de marca temporal y mapeo |
| --- | --- | --- |
| `heartRateBpm` | `HEART_RATE` | Validado en rango `[25..240]`. Fuera de rango → `InvalidSampleDiscarded`. |
| `totalCaloriesKcal` | `ENERGY_KCAL` | Alimenta a `MonotonicCounterAccumulator`. Priorizado si `HEART_RATE` está `FRESH` (`DOM-0002`). |

### Regla de reloj monotónico para evitar deriva entre reloj y teléfono
- **`TELEMETRY_LIVE`**: El teléfono asigna `monotonicNanos = phoneMonotonicClock.nowNanos()` en la recepción y conserva `wallClockUtcEpochMillis` del frame.
- **`TELEMETRY_BATCH` (recuperación)**: Para que muestras históricas recuperadas tras un corte **no** aparezcan erróneamente como `FRESH` en `LiveTelemetrySnapshot`, el teléfono calcula `ageMillis = max(0L, phoneWallClockNowUtc - sample.wallClockUtcEpochMillis)` y asigna `monotonicNanos = phoneMonotonicClock.nowNanos() - (ageMillis * 1_000_000L)`. Así se insertan ordenadas en la serie histórica `MetricSample` sin falsos positivos de frescura en vivo.

---

## 6. Reconexión, optimización de batería y privacidad

- **Throttling estricto:** La tasa de emisión por `/fitbud/v1/telemetry/live` se limita a máximo **`1 Hz`** (1 frame/segundo) aunque el sensor óptico reporte ráfagas sub-segundo, preservando la batería del Pixel Watch.
- **Reintento de vaciado de buffer:** Backoff exponencial `1s → 2s → 4s → 8s → 16s → 30s` cuando `sendMessage` falla por desconexión temporal del nodo.
- **Privacidad en logs:** Queda prohibido registrar `heartRateBpm`, `sessionId` combinado con identificadores de usuario o el JSON crudo de telemetría en logs de producción.

---

## 7. Vectores de prueba y fixtures (`verification/fixtures/`)

Vectores deterministas ubicados en [`verification/fixtures/wearos-pixel-watch/wearos-vectors.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/verification/fixtures/wearos-pixel-watch/wearos-vectors.json):
- `WEAR-LIVE-01`: Trama `TELEMETRY_LIVE` nominal (`146 bpm`, `42.5 kcal`, `AVAILABLE`).
- `WEAR-BATCH-01`: Lote `TELEMETRY_BATCH` de recuperación con muestra duplicada (`seq 101` ya vista + `102, 103` nuevas).
- `WEAR-STATUS-01`: Heartbeat `WATCH_STATUS` (`ACQUIRING`, batería `82%`, buffer `0`).
- `WEAR-INVALID-01`: Trama sintácticamente válida con `heartRateBpm = 410` (debe descartarse en sanitización sin crash).
