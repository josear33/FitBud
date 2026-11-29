# [PROTO-0002] ProForm Sport RL — Protocolo Propietario BLE

- **ID:** `PROTO-0002`
- **Protocolo / Dispositivo:** ProForm Sport RL (BLE propietario)
- **Versión:** `1.0.0`
- **Estado:** `Approved`
- **Estándar base:** `Protocolo propietario ProForm BLE (basado en referencia comunitaria cerrada QZ proformrower)`
- **Módulo derivado:** `android/core/ble`
- **Referencias de dominio:** [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`DOM-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/sensor-fusion-and-accumulators.md)

---

## 1. Dispositivos objetivo y compatibilidad

- **Dispositivo objetivo:** Máquina de remo **ProForm Sport RL** (`DeviceCategory.FITNESS_MACHINE_ROWER`).
- **Alcance funcional en v1:** Lectura de telemetría en tiempo real (cadencia, ritmo/velocidad, potencia, resistencia, distancia) **y** control activo de nivel de resistencia magnético (`1..24`).
- **Nota arquitectónica:** La ProForm Sport RL **no** expone el servicio estándar FTMS (`0x1826`) de fábrica. Su integración en FitBud es nativa mediante un adaptador dedicado en `android/core/ble` que expone la misma interfaz de dominio que las máquinas FTMS.

---

## 2. Transporte, servicios y UUIDs

- **Nombre BLE anunciado típico:** Prefijo `I_RW` (p. ej. `I_RW_...`).
- **Servicio BLE primario:** `00001533-1412-efde-1523-785feabcd123`

| Elemento | UUID (128-bit) | Propiedades GATT | Función |
| --- | --- | --- | --- |
| **Primary Service** | `00001533-1412-efde-1523-785feabcd123` | Primary Service | Canal único propietario de comando y telemetría. |
| **TX Write Characteristic** | `00001534-1412-efde-1523-785feabcd123` | `Write` | Envío de secuencia `btinit`, bucle de polling (`200 ms`) y comandos de resistencia. |
| **RX Notify Characteristic** | `00001535-1412-efde-1523-785feabcd123` | `Notify` | Recepción de tramas de telemetría (20 bytes) y confirmaciones. |
| **CCCD Descriptor (RX)** | `00002902-0000-1000-8000-00805F9B34FB` | `Write` | Escribir `0x01 0x00` para habilitar notificaciones en `1535`. |

---

## 3. Ciclo de vida de conexión, handshake (`btinit`) y bucle de polling

A diferencia de FTMS, la consola ProForm Sport RL **no transmite telemetría espontáneamente**: requiere un *handshake* inicial (`btinit`) seguido de un bucle continuo de sondeo (*host-polled loop*) cada `200 ms`.

### 3.1 Secuencia de conexión
1. Conectar al periférico BLE (`I_RW*`) y ejecutar `discoverServices()`.
2. Localizar el servicio `00001533-...` y las características `00001534-...` (Write) y `00001535-...` (Notify).
3. Habilitar notificaciones en `00001535-...` escribiendo `0x01 0x00` en su descriptor CCCD `0x2902`.
4. Ejecutar secuencialmente los **25 paquetes de `btinit`** (Sección 3.2) con pausa de **`400 ms`** tras cada envío.
5. Marcar el enlace como inicializado (`initDone = true`) y arrancar el temporizador de polling de **`200 ms`**.

### 3.2 Secuencia `btinit` para ProForm Sport RL (25 paquetes en orden estricto)

| Paso | Nombre | Payload Hexadecimal (exacto) | Esperar RX (`300 ms`) | Pausa posterior |
| --- | --- | --- | --- | --- |
| 1 | `initData1` | `FE 02 08 02` | No | `400 ms` |
| 2 | `initData2` | `FF 08 02 04 02 04 02 04 81 87 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 3 | `initData1` | `FE 02 08 02` | No | `400 ms` |
| 4 | `initData3` | `FF 08 02 04 02 04 14 04 80 98 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 5 | `initData1` | `FE 02 08 02` | No | `400 ms` |
| 6 | `initData4` | `FF 08 02 04 02 04 14 04 88 A0 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 7 | `initData5` | `FE 02 0A 02` | No | `400 ms` |
| 8 | `initData6` | `FF 0A 02 04 02 06 02 06 82 00 00 8A 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 9 | `initData5` | `FE 02 0A 02` | No | `400 ms` |
| 10 | `initData7` | `FF 0A 02 04 02 06 02 06 84 00 00 8C 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 11 | `initData1` | `FE 02 08 02` | No | `400 ms` |
| 12 | `initData8` | `FF 08 02 04 02 04 02 04 95 9B 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 13 | `initData9` | `FE 02 2C 04` | No | `400 ms` |
| 14 | `initData10_sport_rl` | `00 12 02 04 02 28 14 28 90 07 01 F2 F4 F4 F2 FE 08 00 1E 2A` | No | `400 ms` |
| 15 | `initData11_sport_rl` | `01 12 3C 4C 5A 66 90 88 A6 C2 E4 04 22 4E 98 B0 CE 1A 2C 7C` | No | `400 ms` |
| 16 | `initData12_sport_rl` | `FF 08 8A D6 20 98 02 00 00 00 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 17 | `noOpData4` | `FE 02 17 03` | No | `400 ms` |
| 18 | `noOpData5` | `00 12 02 04 02 13 14 13 02 0C 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 19 | `noOpData6` | `FF 05 00 80 01 00 B6 00 00 00 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 20 | `noOpData1` | `FE 02 19 03` | No | `400 ms` |
| 21 | `noOpData7_sport_rl` | `00 12 02 04 02 15 14 15 02 0E 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 22 | `noOpData8_sport_rl` | `FF 07 00 00 00 10 01 00 4A 00 00 00 00 00 00 00 00 00 00 00` | **Sí (`300 ms`)** | `400 ms` |
| 23 | `noOpData1` | `FE 02 19 03` | No | `400 ms` |
| 24 | `noOpData2` | `00 12 02 04 02 15 14 15 02 00 0F 00 10 00 C0 1C 4C 00 00 E0` | No | `400 ms` |
| 25 | `noOpData3` | `FF 07 00 00 00 10 00 08 6A 00 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |

### 3.3 Bucle periódico de polling (`200 ms`, `counterPoll = 0..5`)
Cada `200 ms` se escribe el siguiente paquete de la secuencia cíclica en `00001534-...`:

| `counterPoll` | Nombre | Payload Hexadecimal | Notas de control |
| --- | --- | --- | --- |
| `0` | `noOpData1` | `FE 02 17 03` | Cabecera bloque A |
| `1` | `noOpData2` | `00 12 02 04 02 13 14 13 02 00 0D 1C 9E 31 00 00 40 40 00 80` | Cuerpo bloque A |
| `2` | `noOpData3` | `FF 05 00 00 00 81 A2 00 00 00 00 00 00 00 00 00 00 00 00 00` | Cierre bloque A |
| `3` | `noOpData4` | `FE 02 19 03` | **Justo antes** de enviar `noOpData4`, si existe un `targetResistance (1..24)` pendiente y distinto al actual, ejecutar `forceResistance(level)`. |
| `4` | `noOpData5` | `00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00 00 00 00 00` | Cuerpo bloque B |
| `5` | `noOpData6` | `FF 07 00 00 00 00 E0 11 EB 00 00 00 00 00 00 00 00 00 00 00` | Cierre bloque B; reinicia `counterPoll = 0` |

---

## 4. Formato de tramas RX (`00001535-...`) y comandos TX de resistencia

Todas las tramas RX válidas tienen longitud exacta de **`20` octetos** y codificación **Little-Endian**. Cualquier paquete de longitud distinta se descarta de forma segura con error tipado `InvalidLengthError`.

### 4.1 Trama RX Tipo A — Cadencia y Ritmo/Velocidad
- **Firma de cabecera obligatoria:** `byte[0] == 0xFF`, `byte[1] == 0x11`, y `byte[2..9]` todos iguales a `0x00`.

| Offset (bytes) | Tamaño | Tipo | Campo | Regla de decodificación y validación |
| --- | --- | --- | --- | --- |
| `12` | `1` | `uint8` | `cadenceSpm` | Paladas por minuto (`spm`). |
| `13..14` | `2` | `uint16 LE` | `paceSecondsPer500m` | Segundos por 500 m (`(byte[14] << 8) \| byte[13]`). |

- **Guarda de artefacto:** Si `cadenceSpm == 0 && paceSecondsPer500m > 0`, **ignorar completamente la trama** (artefacto conocido de consola en reposo).
- **Conversión a SI (`DOM-0001`):**
  - `SPEED` (`m/s`) = `if (paceSecondsPer500m > 0) 500.0 / paceSecondsPer500m else 0.0` *(nota: equivalente exacto a `1800.0 / pace` km/h dividido entre `3.6`)*.

### 4.2 Trama RX Tipo B — Resistencia, Potencia y Distancia
- **Firma de cabecera obligatoria:**
  - `byte[0..4] == 00 12 01 04 02`
  - `byte[5] in {0x2E, 0x30, 0x31}`
  - `byte[12..19]` **NO** pueden ser todos `0xFF` (centinela de trama vacía / sin datos; ignorar si todos son `0xFF`).

| Offset (bytes) | Tamaño | Tipo | Campo | Regla de decodificación |
| --- | --- | --- | --- | --- |
| `11` | `1` | `uint8` | `rawResistanceByte` | Mapear mediante tabla de resistencia `1..24` (Sección 4.2.1). |
| `12..13` | `2` | `uint16 LE` | `powerWatts` | Potencia instantánea en vatios (`W`). |
| `14..15` | `2` | `uint16 LE` | `distanceMeters` | Distancia acumulada en **metros (`m`)** directos (`(byte[15] << 8) \| byte[14]`). |

#### 4.2.1 Tabla de decodificación de resistencia (`byte[11] → Nivel 1..24`)

| `byte[11]` (Hex) | Nivel | `byte[11]` (Hex) | Nivel | `byte[11]` (Hex) | Nivel | `byte[11]` (Hex) | Nivel |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `0x01` | `1` | `0x0B` | `7` | `0x14`, `0x15` | `13` | `0x1E` | `19` |
| `0x03` | `2` | `0x0C`, `0x0D` | `8` | `0x16` | `14` | `0x20` | `20` |
| `0x04` | `3` | `0x0E` | `9` | `0x18` | `15` | `0x22` | `21` |
| `0x06` | `4` | `0x10` | `10` | `0x19`, `0x1A` | `16` | `0x23` | `22` |
| `0x07`, `0x08` | `5` | `0x11` | `11` | `0x1B` | `17` | `0x25` | `23` |
| `0x09` | `6` | `0x13` | `12` | `0x1D` | `18` | `0x26`, `0x27` | `24` |

*(Cualquier valor no listado hace fallback seguro a nivel `1` y emite advertencia diagnóstica sin datos personales).*

### 4.3 Comandos TX de control de resistencia (`1..24`)
Para cambiar la resistencia al nivel `N ∈ [1..24]` en el paso `counterPoll == 3`:
1. Escribir paquete previo `unlock_res` (sin esperar respuesta): **`FE 02 0D 02`** (`4` bytes).
2. Escribir paquete de nivel (esperando notificación de respuesta, timeout `300 ms`) con estructura fija de `20` bytes:
   `FF 0D 02 04 02 09 14 09 02 01 04 [B11] [B12] 00 [CHK] 00 00 00 00 00`
   donde `CHK = (sum(bytes[6..13])) & 0xFF = (0x24 + B11 + B12) & 0xFF`.

| Nivel | `B11 B12` (Hex) | `CHK` | Nivel | `B11 B12` (Hex) | `CHK` | Nivel | `B11 B12` (Hex) | `CHK` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `1` | `76 01` | `9B` | `9` | `7C 0E` | `AE` | `17` | `81 1B` | `C0` |
| `2` | `17 03` | `3E` | `10` | `1C 10` | `50` | `18` | `22 1D` | `63` |
| `3` | `B8 04` | `E0` | `11` | `BD 11` | `F2` | `19` | `C2 1E` | `04` |
| `4` | `58 06` | `82` | `12` | `5E 13` | `95` | `20` | `63 20` | `A7` |
| `5` | `F9 07` | `24` | `13` | `FE 14` | `36` | `21` | `04 22` | `4A` |
| `6` | `9A 09` | `C7` | `14` | `9F 16` | `D9` | `22` | `A4 23` | `EB` |
| `7` | `3A 0B` | `69` | `15` | `40 18` | `7C` | `23` | `45 25` | `8E` |
| `8` | `DB 0C` | `0B` | `16` | `E0 19` | `1D` | `24` | `E6 26` | `30` |

---

## 5. Mapeo al modelo de dominio y estimaciones (`DOM-0001` / `DOM-0002`)

| Campo protocolo | `MetricType` | Conversión / Fuente | Calidad (`SampleQuality`) |
| --- | --- | --- | --- |
| `cadenceSpm` | `CADENCE` | `raw.toDouble()` (`spm`) | `VALID` |
| `paceSecondsPer500m` | `SPEED` | `if (raw > 0) 500.0 / raw else 0.0` (`m/s`) | `VALID` |
| `powerWatts` | `POWER` | `raw.toDouble()` (`W`) | `VALID` |
| `resistanceLevel` | `RESISTANCE_LEVEL` | Tabla `1..24` (`Double`) | `VALID` |
| `distanceMeters` | `DISTANCE` | `raw.toDouble()` (`m`), vía `MonotonicCounterAccumulator` | `VALID` |
| *(Derivado)* | `STROKE_COUNT` | Integración `cadenceSpm * (dtMillis / 60_000.0)` acumulada | `ESTIMATED` |
| *(Derivado)* | `ENERGY_KCAL` | Si `powerWatts > 0`: `(((0.048 * W + 1.19) * weightKg * 3.5) / 200.0) * (dtMillis / 60_000.0)` | `ESTIMATED` |

- **Peso para estimación calórica:** Se toma `UserPhysiologyProfile.weightKg`; si no está configurado, usar `75.0 kg` como valor por defecto explícito. Conforme a `DOM-0002`, si un wearable (Pixel Watch) emite calorías con pulso `FRESH`, el motor de fusión priorizará al wearable sobre esta estimación de máquina.

---

## 6. Reconexión, pérdida de señal y quirks

- **Re-inicialización obligatoria tras reconexión:** Si la conexión BLE cae y vuelve a establecerse, el adaptador **debe** re-habilitar CCCD `0x2902` y ejecutar de nuevo los 25 pasos de `btinit` antes de reanudar el bucle de `200 ms`.
- **Backoff de reconexión:** `1s → 2s → 4s → 8s → 16s → 30s` (tope `30s`).
- **Control de resistencia en consolas bloqueadas por firmware:** Algunas versiones de firmware de la consola Sport RL pueden ignorar silenciosamente escrituras en `1534` si la consola está en un programa interno de consola; el adaptador debe detectar que `byte[11]` no converge al nivel solicitado tras `3` ciclos de polling y notificar `ControlCommandUnconfirmed` sin bloquear la telemetría.

---

## 7. Vectores de prueba y fixtures (`verification/fixtures/`)

Vectores deterministas ubicados en [`verification/fixtures/proform-sport-rl/proform-sport-rl-vectors.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/verification/fixtures/proform-sport-rl/proform-sport-rl-vectors.json):
- `PF-RX-A-01`: Trama Tipo A válida (`26 spm`, ritmo `125 s/500m` → `4.0 m/s`).
- `PF-RX-A-02`: Trama Tipo A con `cadence = 0` y `pace > 0` (descartada por guarda de artefacto).
- `PF-RX-A-03`: Trama Tipo A en reposo (`0 spm`, `0 s/500m` → `Pace.Unavailable`).
- `PF-RX-B-01`: Trama Tipo B válida (resistencia `12`, potencia `185 W`, distancia `1420 m`).
- `PF-RX-B-02`: Trama Tipo B con centinela `FF..FF` (ignorada de forma segura).
- `PF-RX-ERR-01`: Trama de longitud inválida (`4` bytes → error tipado `INVALID_LENGTH`).
- `PF-TX-RES-01`, `PF-TX-RES-12`, `PF-TX-RES-24`: Comandos de escritura de resistencia con checksum verificado.
