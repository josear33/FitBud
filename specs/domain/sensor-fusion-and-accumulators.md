# [DOM-0002] Motor de Fusión Multi-Sensor y Acumuladores Monotónicos

- **ID:** `DOM-0002`
- **Versión:** `1.0.0`
- **Estado:** `Approved`
- **Fecha:** `2026-11-28`
- **Depende de:** [`specs/domain/canonical-domain-model.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md) (`DOM-0001`)
- **Módulo derivado:** `android/core/domain`

---

## 1. Objetivo y alcance

Este documento especifica de forma determinista el comportamiento de dos componentes críticos de `android/core/domain`:
1. **`SensorFusionEngine`**: Arbitraje de fuentes simultáneas por categoría de métrica, control de caducidad (*staleness*), *failover* automático y *failback* determinista.
2. **`MonotonicCounterAccumulator`**: Cálculo seguro de métricas acumulativas (`DISTANCE`, `ENERGY_KCAL`, `STROKE_COUNT`) ante reinicios de contador tras reconexiones BLE, cambios de fuente y pausas de sesión.

Ambos componentes deben ser **100% puros y deterministas en JVM** (recibiendo el reloj monotónico por parámetro o interfaz `MonotonicClock`, sin depender de relojes del sistema operativo ni hardware real).

---

## 2. Matriz de prioridad por categoría de métrica

Cuando múltiples `DeviceSource` emiten muestras válidas para un mismo `MetricType`, el motor ordena las fuentes elegibles según la siguiente prioridad estática (de mayor a menor prioridad):

### 2.1 Constantes vitales (`HEART_RATE`, `SPO2`, `HRV_RMSSD`)
1. `SENSOR_HEART_RATE_STRAP` (banda pectoral dedicada)
2. `WEARABLE_SMARTWATCH` (ej. **Google Pixel Watch**)
3. `WEARABLE_SMART_BAND` (ej. Xiaomi Mi Band)
4. `FITNESS_MACHINE_*` (sensor de pulso integrado en máquina, si la máquina lo reporta)

### 2.2 Métricas mecánicas (`SPEED`, `POWER`, `CADENCE`, `DISTANCE`, `STROKE_COUNT`, `RESISTANCE_LEVEL`, `INCLINE_PERCENT`)
1. `FITNESS_MACHINE_*` (ej. **ProForm Sport RL**)
2. `SENSOR_CADENCE_POWER`
3. `WEARABLE_SMARTWATCH`
4. `WEARABLE_SMART_BAND`

### 2.3 Calorías (`ENERGY_KCAL`)
1. `WEARABLE_SMARTWATCH` / `WEARABLE_SMART_BAND` **cuando el mismo wearable dispone de `HEART_RATE` en estado `FRESH`** (priorizando `WEARABLE_SMARTWATCH` sobre `WEARABLE_SMART_BAND` en igualdad de condición).
2. `FITNESS_MACHINE_*` (ej. ProForm Sport RL).
3. `WEARABLE_SMARTWATCH` / `WEARABLE_SMART_BAND` **sin** pulso `FRESH`.

### 2.4 Regla de desempate
Si dos fuentes comparten el mismo rango de prioridad (por ejemplo, dos wearables de la misma categoría):
1. Gana la muestra con `monotonicNanos` más reciente.
2. Si existe empate exacto en `monotonicNanos`, gana el `DeviceId` menor en orden lexicográfico (desempate determinista).

---

## 3. Ventana de caducidad (*Staleness*), *Failover* y *Failback*

### 3.1 Umbrales canónicos de frescura (`StalenessWindow`)
Sea `ageMillis = (nowMonotonicNanos - sample.timestamp.monotonicNanos) / 1_000_000`:

| Grupo de métricas | `FRESH` | `STALE` | `EXPIRED` |
| --- | --- | --- | --- |
| **Instantáneas rápidas** (`HEART_RATE`, `SPEED`, `POWER`, `CADENCE`, `RESISTANCE_LEVEL`, `INCLINE_PERCENT`) | `ageMillis <= 5_000` | `5_000 < ageMillis <= 30_000` | `ageMillis > 30_000` |
| **Acumulativas y vitales lentas** (`DISTANCE`, `ENERGY_KCAL`, `STROKE_COUNT`, `SPO2`, `HRV_RMSSD`) | `ageMillis <= 10_000` | `10_000 < ageMillis <= 60_000` | `ageMillis > 60_000` |

### 3.2 Reglas de conmutación automática
1. **Titularidad nominal**: Se selecciona la fuente de mayor prioridad cuya última muestra válida esté en estado `FRESH` y cuyo estado de conexión sea `Connected`.
2. **Disparo de *Failover***: Si la fuente titular pasa a `Disconnected` / `Reconnecting` / `Failed`, o su última muestra supera el umbral `FRESH` (entra en `STALE` o `EXPIRED`), el motor busca la siguiente fuente en el ranking de prioridad que esté en estado `FRESH` (y `Connected`).
   - Si existe esa fuente alternativa `FRESH`, conmuta inmediatamente a ella y actualiza `ResolvedMetric.activeSourceId` y `activeSourceCategory`.
   - Si **no** existe ninguna fuente alternativa `FRESH`, el motor conserva temporalmente la última lectura en estado `STALE` hasta alcanzar `EXPIRED`; una vez superado `EXPIRED`, la métrica pasa a `null` (no disponible) en `LiveTelemetrySnapshot`.
3. **Regla de retorno (*Failback*)**: Cuando una fuente de mayor prioridad se reconecta y emite al menos **1 muestra válida en estado `FRESH`**, recupera inmediatamente la titularidad de la métrica de forma determinista.

---

## 4. Acumulador monotónico con detección de reinicio (`MonotonicCounterAccumulator`)

Aplica a las métricas de naturaleza `CUMULATIVE`: `DISTANCE`, `ENERGY_KCAL` y `STROKE_COUNT`.

### 4.1 Estado interno por par `(sourceDeviceId, metricType)`
```kotlin
AccumulatorSourceState(
    val isInitialized: Boolean = false,
    val lastRawValue: Double = 0.0
)
```
Y estado global de sesión por `metricType`: `sessionTotal: Double = 0.0`.

### 4.2 Reglas formales de actualización

1. **Inicialización (`!isInitialized`)**:
   - Si la sesión está en `Preparing` o `Paused`: se ignora para acumulación y se puede pre-inicializar `lastRawValue = raw` sin alterar `sessionTotal`.
   - En la primera lectura válida recibida en estado `Active`:
     - Si `raw == 0.0`: `isInitialized = true`, `lastRawValue = 0.0`, `sessionTotal += 0.0`.
     - Si la máquina ya traía un contador residual previo antes de empezar FitBud (`raw > 0.0`): se toma como línea base (`baseline`) fijando `lastRawValue = raw`, `isInitialized = true`, sin sumar ese valor preexistente a `sessionTotal` (toda sesión nueva de FitBud empieza en `0.0`).
     - *(Excepción de reconexión)*: si una fuente ya estaba `isInitialized = true` en esta sesión y vuelve tras desconexión con un primer valor `raw > 0.0` menor que `lastRawValue`, aplica la **Regla 3 (detección de reinicio)**.

2. **Incremento normal en `Active` (`raw >= lastRawValue`)**:
   - `delta = raw - lastRawValue`
   - `sessionTotal += delta`
   - `lastRawValue = raw`

3. **Detección de reinicio de contador en `Active` (`raw < lastRawValue`)**:
   - Indica que el hardware reinició su contador interno (p. ej. tras microcorte eléctrico o reconexión BLE).
   - El dominio interpreta que el nuevo tramo comenzó en `0.0`:
     - `delta = raw` (siempre que `raw >= 0.0`)
     - `sessionTotal += delta`
     - `lastRawValue = raw`
     - Emite el evento de dominio `CounterResetDetected(sourceDeviceId, metricType, previousRawValue, newRawValue, timestamp)`.
   - **Garantía**: `sessionTotal` es **estrictamente no decreciente** durante toda la sesión.

4. **Comportamiento durante `Paused`**:
   - Mientras `sessionState` sea `Paused(*)`, cualquier muestra entrante actualiza únicamente `lastRawValue = raw` **sin sumar `delta` a `sessionTotal`**.
   - Si durante la pausa la máquina se reinició (`raw < lastRawValue`), también se actualiza `lastRawValue = raw` sin sumar nada, de modo que al pulsar `ResumeSession` el nuevo incremento se mida limpiamente desde `lastRawValue`.

5. **Cambio de fuente titular en `ENERGY_KCAL` (*Failover* / *Failback*)**:
   - Cada fuente mantiene su propio `lastRawValue` independiente.
   - Al llegar una muestra válida de una fuente `S` en `Active`:
     - Todas las fuentes siguen actualizando su `lastRawValue` interno cuando emiten muestras para no perder la referencia de su contador.
     - **Solo** la fuente que es titular activa para `ENERGY_KCAL` en ese instante aporta su `delta` a `sessionTotal`, evitando duplicar o dar saltos de calorías cuando la máquina y el wearable acumulan desde valores distintos.

---

## 5. Vectores de verificación numérica (casos deterministas)

### Caso A: Fusión multi-sensor con corte y retorno (ProForm Sport RL + Pixel Watch)
Contexto: Sesión `ROWING` en estado `Active`. `ProForm` reporta `SPEED` y `HEART_RATE` (si tuviera receptor integrado); `Pixel Watch` reporta `HEART_RATE` y `ENERGY_KCAL`.

| `t (ms)` | Evento / Muestra entrante | Estado de `HEART_RATE` resuelto | Fuente activa |
| --- | --- | --- | --- |
| `1000` | `PixelWatch: HR=142`, `ProForm: HR=139` | `142 bpm` (`FRESH`) | `PixelWatch` (`WEARABLE_SMARTWATCH` > `FITNESS_MACHINE`) |
| `4000` | `ProForm: HR=145` (sin muestra nueva de Watch, edad Watch = `3000 ms <= 5000 ms`) | `142 bpm` (`FRESH`) | `PixelWatch` (sigue fresco) |
| `6500` | `ProForm: HR=148` (edad Watch = `5500 ms > 5000 ms`, pasa a `STALE`) | `148 bpm` (`FRESH`) | `ProForm` (*failover* automático) |
| `12000` | `PixelWatch` reconecta y emite `HR=151` | `151 bpm` (`FRESH`) | `PixelWatch` (*failback* automático) |

### Caso B: Reinicio de contador de distancia tras reconexión BLE en ProForm Sport RL

| `t (ms)` | Estado sesión | Lectura cruda `DISTANCE` (`m`) | `lastRawValue` antes | `delta` aplicado | `sessionTotal` (`m`) | Evento emitido |
| --- | --- | --- | --- | --- | --- | --- |
| `0` | `Active` | `0.0` | `-` (init) | `0.0` | `0.0` | `-` |
| `30000` | `Active` | `450.0` | `0.0` | `+450.0` | `450.0` | `-` |
| `38000` | `Active` *(reconexión BLE; máquina reinició a 0)* | `0.0` | `450.0` | `0.0` | `450.0` | `CounterResetDetected(450.0 -> 0.0)` |
| `48000` | `Active` | `150.0` | `0.0` | `+150.0` | `600.0` | `-` |

### Caso C: Pausa manual con inercia de volante en máquina de remo

| `t (ms)` | Estado sesión | Lectura cruda `DISTANCE` (`m`) | `lastRawValue` antes | `delta` aplicado | `sessionTotal` (`m`) |
| --- | --- | --- | --- | --- | --- |
| `0` | `Active` | `0.0` | `-` (init) | `0.0` | `0.0` |
| `60000` | `Active` | `500.0` | `0.0` | `+500.0` | `500.0` |
| `65000` | `Paused(MANUAL)` *(volante gira por inercia)* | `520.0` | `500.0` | `0.0` (ignorado en pausa) | `500.0` |
| `125000` | `Active` *(usuario reanuda y rema 30 m más)* | `550.0` | `520.0` | `+30.0` | `530.0` |

---

## 6. Criterios de aceptación (`Given / When / Then`) y trazabilidad

- **CA-FUS-01 (*Failover* y *Failback* determinista):**
  - **Given** una sesión con `Pixel Watch` (`HEART_RATE`) y `ProForm Sport RL` (`HEART_RATE`),
  - **When** el `Pixel Watch` deja de emitir muestras durante `> 5000 ms`,
  - **Then** `LiveTelemetrySnapshot.heartRate` conmuta a la `ProForm Sport RL`, y al recibir una nueva muestra del `Pixel Watch` vuelve automáticamente al reloj.
- **CA-FUS-02 (Prioridad de calorías dependiente de pulso):**
  - **Given** un wearable que emite `ENERGY_KCAL` sin tener `HEART_RATE` fresco, y una máquina `ProForm Sport RL` que emite `ENERGY_KCAL`,
  - **When** `SensorFusionEngine` resuelve la fuente de calorías,
  - **Then** prioriza a la máquina hasta que el wearable tenga `HEART_RATE` en estado `FRESH`.
- **CA-ACC-01 (Reinicio de contador BLE sin pérdida):**
  - **Given** `sessionTotal = 450.0 m` y `lastRawValue = 450.0 m` en `Active`,
  - **When** tras una reconexión BLE llega `DISTANCE = 15.0 m`,
  - **Then** se emite `CounterResetDetected`, `sessionTotal` pasa a `465.0 m` y `lastRawValue` pasa a `15.0 m`.
- **CA-ACC-02 (Inmunidad ante deriva en pausa):**
  - **Given** una sesión en `Paused(MANUAL)` con `sessionTotal = 500.0 m`,
  - **When** llegan lecturas de distancia `520.0 m` durante la pausa y `550.0 m` tras reanudar,
  - **Then** `sessionTotal` final es `530.0 m`.

| Requisito | Criterio de aceptación | Fixtures previstos (`verification/`) | Módulo destino |
| --- | --- | --- | --- |
| Matriz de prioridad y *staleness* | `CA-FUS-01`, `CA-FUS-02` | `verification/fixtures/domain-fusion/` | `android/core/domain` |
| Acumulador monotónico y pausas | `CA-ACC-01`, `CA-ACC-02` | `verification/fixtures/domain-accumulators/` | `android/core/domain` |
