# [PROTO-0001] Bluetooth SIG Fitness Machine Service (FTMS v1.0)

- **ID:** `PROTO-0001`
- **Protocolo / Dispositivo:** Bluetooth SIG Fitness Machine Service (FTMS v1.0)
- **Versión:** `1.0.0`
- **Estado:** `Approved`
- **Estándar base:** `BLE GATT (0x1826)`
- **Módulo derivado:** `android/core/ble`
- **Referencias de dominio:** [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`DOM-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/sensor-fusion-and-accumulators.md)

---

## 1. Dispositivos objetivo y compatibilidad

- **Categorías de dispositivo soportadas:**
  - `FITNESS_MACHINE_ROWER` (máquinas de remo con FTMS estándar)
  - `FITNESS_MACHINE_TREADMILL` (cintas de correr FTMS)
  - `FITNESS_MACHINE_INDOOR_BIKE` (bicicletas estáticas / rodillos FTMS)
  - `FITNESS_MACHINE_ELLIPTICAL` (elípticas / cross trainers FTMS)
- **Alcance funcional en v1:** Lectura de telemetría en tiempo real **y** control activo de la máquina mediante `Fitness Machine Control Point` (`0x2AD9`) (inicio, pausa/parada y ajuste de resistencia/inclinación/potencia objetivo cuando el perfil de la máquina lo soporte).
- **Nota de compatibilidad:** Las máquinas que no expongan el servicio GATT `0x1826` (como la **ProForm Sport RL**) se gestionan mediante su protocolo específico (ver [`PROTO-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/protocols/ble-ftms/PROTO-0002-proform-sport-rl.md)).

---

## 2. Transporte, servicios y UUIDs

UUID base Bluetooth SIG: `0000XXXX-0000-1000-8000-00805F9B34FB`.

| Elemento | UUID (16-bit) | Tipo / Propiedades GATT | Uso en FitBud |
| --- | --- | --- | --- |
| **Fitness Machine Service** | `0x1826` | Primary Service | Filtro principal de escaneo BLE y detección de máquinas FTMS. |
| **Fitness Machine Feature** | `0x2ACC` | `Read` | Capacidades de telemetría (4 bytes) y control soportado (4 bytes). |
| **Treadmill Data** | `0x2ACD` | `Notify` | Telemetría en tiempo real de cintas de correr. |
| **Cross Trainer Data** | `0x2ACE` | `Notify` | Telemetría en tiempo real de elípticas / cross trainers. |
| **Rower Data** | `0x2AD1` | `Notify` | Telemetría en tiempo real de máquinas de remo. |
| **Indoor Bike Data** | `0x2AD2` | `Notify` | Telemetría en tiempo real de bicicletas estáticas. |
| **Training Status** | `0x2AD3` | `Read`, `Notify` | Estado operativo del entrenamiento en la consola (opcional). |
| **Supported Inclination Range** | `0x2AD5` | `Read` | Límites min/max/paso de inclinación (`sint16` × 0.1%). |
| **Supported Resistance Level Range** | `0x2AD6` | `Read` | Límites min/max/paso de resistencia (`sint16` × 0.1). |
| **Fitness Machine Control Point** | `0x2AD9` | `Write`, `Indicate` | Envío de comandos de control y recepción de respuesta `0x80`. |
| **Fitness Machine Status** | `0x2ADA` | `Notify` | Eventos asíncronos de inicio, pausa, parada y cambios locales. |
| **CCCD Descriptor** | `0x2902` | `Write` | Habilitación de `Notify` (`0x01 0x00`) e `Indicate` (`0x02 0x00`). |

---

## 3. Ciclo de vida de conexión, emparejamiento y control

1. **Descubrimiento (Android 12+ / `minSdk 31`)**:
   - Escaneo BLE con `ScanFilter` por Service UUID `0x1826` usando `BLUETOOTH_SCAN` (`neverForLocation`) y `BLUETOOTH_CONNECT`.
   - Clasificación inicial de `DeviceCategory` mediante *Service Data* de `0x1826` (si está presente en el *advertisement*) o una vez descubiertas las características de datos (`0x2AD1`, `0x2ACD`, `0x2AD2`, `0x2ACE`).
2. **Conexión y negociación GATT**:
   - Conectar con `autoConnect = false` en conexión inicial.
   - Solicitar negociación de MTU objetivo `>= 247` bytes (el parser debe tolerar MTU mínimo de `23` bytes mediante reensamblado de tramas con `More Data = 1`).
   - Ejecutar `discoverServices()`.
3. **Lectura de capacidades y suscripción secuencial**:
   - Todas las operaciones GATT se ejecutan **estrictamente serializadas** en cola (máximo 1 operación en vuelo; timeout por operación `3000 ms`).
   - Leer `0x2ACC` (*Fitness Machine Feature*) y, si existen, `0x2AD5` / `0x2AD6`.
   - Habilitar indicaciones en `0x2AD9` escribiendo `0x02 0x00` en su descriptor CCCD `0x2902`.
   - Habilitar notificaciones (`0x01 0x00` en CCCD `0x2902`) en la característica de datos de la máquina (`0x2AD1` / `0x2ACD` / `0x2AD2` / `0x2ACE`) y en `0x2ADA` (si existe).
4. **Secuencia obligatoria de control activo (`0x2AD9`)**:
   - Antes de emitir cualquier ajuste o comando de sesión, FitBud envía **`0x00` (Request Control)** y espera la indicación de confirmación `0x80 0x00 0x01` (`Success`).
   - Si la máquina responde `0x80 0x00 0x05` (*Control Not Permitted*), el dispositivo permanece operativo en modo **solo lectura de telemetría** y expone el fallo tipado al usuario sin cerrar la sesión.
5. **Desconexión limpia**:
   - Si el usuario finaliza la sesión, enviar `0x08 0x01` (Stop) si el control estaba concedido, deshabilitar notificaciones y cerrar `BluetoothGatt`.

---

## 4. Formato de tramas y decodificación

Todos los campos multibyte en FTMS (incluidos los *Flags*) usan codificación **Little-Endian**.

### 4.1 Regla invertida de Bit 0 (`More Data`) y desplazamiento dinámico
Los *offsets* de las características FTMS **no son fijos**: cada paquete comienza con un campo `Flags` seguido únicamente de los campos cuyos bits estén activos.

- **Bit 0 (`More Data`) tiene lógica invertida:**
  - `Bit 0 == 0`: El paquete contiene los campos base obligatorios inmediatamente después de `Flags` (`Stroke Rate` + `Stroke Count` en `0x2AD1`; `Instantaneous Speed` en `0x2ACD`, `0x2AD2` y `0x2ACE`) y cierra el registro actual.
  - `Bit 0 == 1`: Indica notificación fragmentada por límite de MTU; los campos base se omiten en este fragmento y se esperan más fragmentos hasta recibir uno con `Bit 0 == 0`. El parser acumula los campos parciales del mismo registro y emite al dominio al completarse el paquete final.

---

### 4.2 Rower Data (`0x2AD1`) — Flags `uint16` (2 octetos)

| Bit | Campo(s) | Condición | Tipo | Tamaño (B) | Resolución / Unidad nativa |
| --- | --- | --- | --- | --- | --- |
| `0` | **Stroke Rate** + **Stroke Count** | Presentes si `Bit 0 == 0` | `uint8` + `uint16` | `1 + 2` | `0.5 spm` (`raw * 0.5`), `1 stroke` |
| `1` | Average Stroke Rate | Presente si `Bit 1 == 1` | `uint8` | `1` | `0.5 spm` |
| `2` | Total Distance | Presente si `Bit 2 == 1` | `uint24` | `3` | `1 m` |
| `3` | Instantaneous Pace | Presente si `Bit 3 == 1` | `uint16` | `2` | `1 s / 500m` |
| `4` | Average Pace | Presente si `Bit 4 == 1` | `uint16` | `2` | `1 s / 500m` |
| `5` | Instantaneous Power | Presente si `Bit 5 == 1` | `sint16` | `2` | `1 W` |
| `6` | Average Power | Presente si `Bit 6 == 1` | `sint16` | `2` | `1 W` |
| `7` | Resistance Level | Presente si `Bit 7 == 1` | `sint16` | `2` | `1` (nivel adimensional) |
| `8` | Expended Energy (Total + /Hour + /Min) | Presente si `Bit 8 == 1` | `uint16 + uint16 + uint8` | `5` | `1 kcal`, `1 kcal/h`, `1 kcal/min` |
| `9` | Heart Rate | Presente si `Bit 9 == 1` | `uint8` | `1` | `1 bpm` |
| `10` | Metabolic Equivalent | Presente si `Bit 10 == 1` | `uint8` | `1` | `0.1 MET` |
| `11` | Elapsed Time | Presente si `Bit 11 == 1` | `uint16` | `2` | `1 s` |
| `12` | Remaining Time | Presente si `Bit 12 == 1` | `uint16` | `2` | `1 s` |
| `13–15` | Reservado (RFU) | Ignorar | `-` | `-` | `-` |

---

### 4.3 Treadmill Data (`0x2ACD`) — Flags `uint16` (2 octetos)

| Bit | Campo(s) | Condición | Tipo | Tamaño (B) | Resolución / Unidad nativa |
| --- | --- | --- | --- | --- | --- |
| `0` | **Instantaneous Speed** | Presente si `Bit 0 == 0` | `uint16` | `2` | `0.01 km/h` |
| `1` | Average Speed | Presente si `Bit 1 == 1` | `uint16` | `2` | `0.01 km/h` |
| `2` | Total Distance | Presente si `Bit 2 == 1` | `uint24` | `3` | `1 m` |
| `3` | Inclination + Ramp Angle | Presente si `Bit 3 == 1` | `sint16 + sint16` | `4` | `0.1 %`, `0.1 °` |
| `4` | Positive + Negative Elevation Gain | Presente si `Bit 4 == 1` | `uint16 + uint16` | `4` | `0.1 m`, `0.1 m` |
| `5` | Instantaneous Pace | Presente si `Bit 5 == 1` | `uint8` | `1` | `0.1 km/h` o `s/500m` según perfil; usar Speed como fuente primaria |
| `6` | Average Pace | Presente si `Bit 6 == 1` | `uint8` | `1` | Idem |
| `7` | Expended Energy (Total + /Hour + /Min) | Presente si `Bit 7 == 1` | `uint16 + uint16 + uint8` | `5` | `1 kcal`, `1 kcal/h`, `1 kcal/min` |
| `8` | Heart Rate | Presente si `Bit 8 == 1` | `uint8` | `1` | `1 bpm` |
| `9` | Metabolic Equivalent | Presente si `Bit 9 == 1` | `uint8` | `1` | `0.1 MET` |
| `10` | Elapsed Time | Presente si `Bit 10 == 1` | `uint16` | `2` | `1 s` |
| `11` | Remaining Time | Presente si `Bit 11 == 1` | `uint16` | `2` | `1 s` |
| `12` | Force on Belt + Power Output | Presente si `Bit 12 == 1` | `sint16 + sint16` | `4` | `1 N`, `1 W` |
| `13–15` | Reservado (RFU) | Ignorar | `-` | `-` | `-` |

---

### 4.4 Indoor Bike Data (`0x2AD2`) — Flags `uint16` (2 octetos)

| Bit | Campo(s) | Condición | Tipo | Tamaño (B) | Resolución / Unidad nativa |
| --- | --- | --- | --- | --- | --- |
| `0` | **Instantaneous Speed** | Presente si `Bit 0 == 0` | `uint16` | `2` | `0.01 km/h` |
| `1` | Average Speed | Presente si `Bit 1 == 1` | `uint16` | `2` | `0.01 km/h` |
| `2` | Instantaneous Cadence | Presente si `Bit 2 == 1` | `uint16` | `2` | `0.5 rpm` |
| `3` | Average Cadence | Presente si `Bit 3 == 1` | `uint16` | `2` | `0.5 rpm` |
| `4` | Total Distance | Presente si `Bit 4 == 1` | `uint24` | `3` | `1 m` |
| `5` | Resistance Level | Presente si `Bit 5 == 1` | `sint16` | `2` | `1` (nivel adimensional) |
| `6` | Instantaneous Power | Presente si `Bit 6 == 1` | `sint16` | `2` | `1 W` |
| `7` | Average Power | Presente si `Bit 7 == 1` | `sint16` | `2` | `1 W` |
| `8` | Expended Energy (Total + /Hour + /Min) | Presente si `Bit 8 == 1` | `uint16 + uint16 + uint8` | `5` | `1 kcal`, `1 kcal/h`, `1 kcal/min` |
| `9` | Heart Rate | Presente si `Bit 9 == 1` | `uint8` | `1` | `1 bpm` |
| `10` | Metabolic Equivalent | Presente si `Bit 10 == 1` | `uint8` | `1` | `0.1 MET` |
| `11` | Elapsed Time | Presente si `Bit 11 == 1` | `uint16` | `2` | `1 s` |
| `12` | Remaining Time | Presente si `Bit 12 == 1` | `uint16` | `2` | `1 s` |
| `13–15` | Reservado (RFU) | Ignorar | `-` | `-` | `-` |

---

### 4.5 Cross Trainer Data (`0x2ACE`) — Flags `uint24` (3 octetos)

| Bit | Campo(s) | Condición | Tipo | Tamaño (B) | Resolución / Unidad nativa |
| --- | --- | --- | --- | --- | --- |
| `0` | **Instantaneous Speed** | Presente si `Bit 0 == 0` | `uint16` | `2` | `0.01 km/h` |
| `1` | Average Speed | Presente si `Bit 1 == 1` | `uint16` | `2` | `0.01 km/h` |
| `2` | Total Distance | Presente si `Bit 2 == 1` | `uint24` | `3` | `1 m` |
| `3` | Step Rate + Average Step Rate | Presente si `Bit 3 == 1` | `uint16 + uint16` | `4` | `1 spm`, `1 spm` |
| `4` | Stride Count | Presente si `Bit 4 == 1` | `uint16` | `2` | `0.1 strides` |
| `5` | Positive Elevation Gain | Presente si `Bit 5 == 1` | `uint16` | `2` | `0.1 m` |
| `6` | Negative Elevation Gain | Presente si `Bit 6 == 1` | `uint16` | `2` | `0.1 m` |
| `7` | Inclination + Ramp Angle | Presente si `Bit 7 == 1` | `sint16 + sint16` | `4` | `0.1 %`, `0.1 °` |
| `8` | Resistance Level | Presente si `Bit 8 == 1` | `sint16` | `2` | `0.1` o `1` (según `0x2AD6`) |
| `9` | Instantaneous Power + Average Power | Presente si `Bit 9 == 1` | `sint16 + sint16` | `4` | `1 W`, `1 W` |
| `10` | Expended Energy (Total + /Hour + /Min) | Presente si `Bit 10 == 1` | `uint16 + uint16 + uint8` | `5` | `1 kcal`, `1 kcal/h`, `1 kcal/min` |
| `11` | Heart Rate | Presente si `Bit 11 == 1` | `uint8` | `1` | `1 bpm` |
| `12` | Metabolic Equivalent | Presente si `Bit 12 == 1` | `uint8` | `1` | `0.1 MET` |
| `13` | Elapsed Time | Presente si `Bit 13 == 1` | `uint16` | `2` | `1 s` |
| `14` | Remaining Time | Presente si `Bit 14 == 1` | `uint16` | `2` | `1 s` |
| `15` | Movement Direction | Flag en `Flags` | `boolean` | `0` | `0 = Forward`, `1 = Backward` |
| `16–23` | Reservado (RFU) | Ignorar | `-` | `-` | `-` |

---

### 4.6 Fitness Machine Control Point (`0x2AD9`) — Comandos y respuestas

| Opcode | Procedimiento | Parámetros (Little-Endian) | Escala / Notas |
| --- | --- | --- | --- |
| `0x00` | `Request Control` | Sin parámetros | Obligatorio antes de comandos de control. |
| `0x01` | `Reset` | Sin parámetros | Reinicia parámetros de control en la máquina. |
| `0x02` | `Set Target Speed` | `uint16` (`2 B`) | `0.01 km/h` (ej. `10.00 km/h` = `0xE8 0x03`). |
| `0x03` | `Set Target Inclination` | `sint16` (`2 B`) | `0.1 %` (ej. `5.0 %` = `0x32 0x00`). |
| `0x04` | `Set Target Resistance Level` | `uint8` (`1 B`) | `0.1` según FTMS v1.0 (ej. `5.0` = `0x32`). Ver *Quirks* por hardware que espera `sint16`. |
| `0x05` | `Set Target Power` | `sint16` (`2 B`) | `1 W` (ej. `200 W` = `0xC8 0x00`). |
| `0x07` | `Start or Resume` | Sin parámetros | Inicia o reanuda la sesión en la consola. |
| `0x08` | `Stop or Pause` | `uint8` (`1 B`) | `0x01` = Stop, `0x02` = Pause. |

**Formato de indicación de respuesta (`0x80`):** `[0x80, RequestOpCode, ResultCode]` (más parámetro opcional si aplica):
- `0x01`: `Success`
- `0x02`: `Op Code Not Supported`
- `0x03`: `Invalid Parameter`
- `0x04`: `Operation Failed`
- `0x05`: `Control Not Permitted`

**Validación de longitud:** Si el buffer recibido es más corto que el tamaño mínimo requerido por el `Flags` activo o está vacío, el parser **no lanza excepción** y devuelve un resultado tipado `TruncatedPayloadError`.

---

## 5. Mapeo al modelo de dominio (`DOM-0001` / `DOM-0002`)

| Campo FTMS | `MetricType` destino | Conversión a unidad SI canónica | Notas |
| --- | --- | --- | --- |
| `Instantaneous Speed` (`uint16 * 0.01 km/h`) | `SPEED` | `raw * 0.01 / 3.6 = raw / 360.0` (`m/s`) | `Pace` se deriva en dominio. |
| `Rower Instantaneous Pace` (`uint16 s/500m`) | `SPEED` | `if (raw > 0) 500.0 / raw else 0.0` (`m/s`) | Evita división por cero en reposo. |
| `Stroke Rate` (`uint8 * 0.5 spm`) | `CADENCE` | `raw * 0.5` (`spm`) | En `0x2AD1`. |
| `Bike Cadence` (`uint16 * 0.5 rpm`) | `CADENCE` | `raw * 0.5` (`rpm`) | En `0x2AD2`. |
| `Cross Trainer Step Rate` (`uint16 spm`) | `CADENCE` | `raw.toDouble()` (`spm`) | En `0x2ACE`. |
| `Stroke Count` / `Stride Count` | `STROKE_COUNT` | `raw` (`0x2AD1`) / `round(raw * 0.1)` (`0x2ACE`) | Acumulado vía `MonotonicCounterAccumulator`. |
| `Total Distance` (`uint24 m`) | `DISTANCE` | `raw.toDouble()` (`m`) | Acumulado vía `MonotonicCounterAccumulator`. |
| `Instantaneous Power` (`sint16 W`) | `POWER` | `raw.toDouble()` (`W`) | Valores `< 0` sanitizados a descarte/0 según rango. |
| `Resistance Level` | `RESISTANCE_LEVEL` | `raw.toDouble()` | Escala validada contra `0x2AD6`. |
| `Inclination` (`sint16 * 0.1%`) | `INCLINE_PERCENT` | `raw * 0.1` (`%`) | Validada contra `0x2AD5`. |
| `Total Energy` (`uint16 kcal`) | `ENERGY_KCAL` | `raw.toDouble()` (`kcal`) | Ignorar valor centinela `0xFFFF`. |
| `Heart Rate` (`uint8 bpm`) | `HEART_RATE` | `raw` (`bpm`) | Ignorar `0` / `0xFF`; prioridad inferior a wearable (`DOM-0002`). |

---

## 6. Reconexión, pérdida de señal y límites de tasa

- **Timeouts:** Conexión `10_000 ms`; descubrimiento de servicios `5_000 ms`; comando `0x2AD9` `3_000 ms`; silencio de datos > `5_000 ms` marca frescura `STALE` en `DOM-0002`.
- **Backoff exponencial:** Reintentos automáticos a `1s → 2s → 4s → 8s → 16s → 30s` (tope `30s`) mientras la sesión siga en `Active` o `Paused`.
- **Re-adquisición de control:** Tras cada reconexión exitosa y re-suscripción de CCCD, el adaptador debe volver a enviar `0x00` (*Request Control*) antes de ejecutar nuevos comandos de ajuste.

---

## 7. Peculiaridades conocidas de hardware (*Quirks*)

1. **Discrepancia `0x04` (`uint8` vs `sint16`)**: Aunque FTMS v1.0 define `Set Target Resistance Level` (`0x04`) como `uint8` (`1 byte`, escala `0.1`), algunas consolas basadas en la *Test Suite* esperan `sint16` (`2 bytes LE`). Si el envío `uint8` recibe `0x80 0x04 0x03` (*Invalid Parameter*), el cliente debe reintentar una sola vez en formato `sint16 LE` y memorizar el modo para la conexión activa.
2. **Centinelas "No disponible"**: En `Total Energy` (`0xFFFF`), `Heart Rate` (`0x00` o `0xFF`) o `Instantaneous Pace` (`0xFFFF`), esos valores centinela significan ausencia de lectura y deben omitirse sin emitir `InvalidSampleDiscarded` espurio ni romper el acumulador.
3. **Pausa entre escrituras CCCD**: Algunas pilas BLE embebidas descartan habilitaciones simultáneas; serializar cada escritura CCCD esperando `onDescriptorWrite`.

---

## 8. Vectores de prueba y fixtures (`verification/fixtures/`)

Todos los vectores deterministas sin hardware se encuentran en [`verification/fixtures/ble-ftms/ftms-vectors.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/verification/fixtures/ble-ftms/ftms-vectors.json):
- `FTMS-ROW-01`: Trama completa `0x2AD1` de 20 bytes (`Bit 0 = 0`).
- `FTMS-ROW-02`: Trama dividida `0x2AD1` (`Bit 0 = 1`, sin campos base).
- `FTMS-ROW-03`: Trama truncada `0x2AD1` (manejo de error sin crash).
- `FTMS-TRD-01`: Trama `0x2ACD` con velocidad, distancia, inclinación y pulso.
- `FTMS-BIKE-01`: Trama `0x2AD2` con velocidad, cadencia, distancia, resistencia y potencia.
- `FTMS-XT-01`: Trama `0x2ACE` con flags de 3 octetos (`uint24`) y dirección forward.
- `FTMS-CP-01..05`: Vectores de comandos y respuestas de `0x2AD9`.
