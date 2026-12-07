# [PROTO-0002] ProForm Sport RL — Protocolo Propietario BLE

- **ID:** `PROTO-0002`
- **Protocolo / Dispositivo:** ProForm Sport RL / 750R (`I_RW*`, BLE propietario iFIT)
- **Versión:** `1.3.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Estándar base:** `Protocolo propietario ProForm BLE (referencia QZ proformrower.cpp incl. 750R/Sport RL e issue #5529)`
- **Módulo derivado:** `android/core/ble`
- **Referencias:** [`CONST-0001`](../../constitution.md), [`DOM-0001`](../../domain/canonical-domain-model.md), [`DOM-0002`](../../domain/sensor-fusion-and-accumulators.md), [`CHG-0012`](../../changes/CHG-0012-proform-telemetry-unlock-and-hevy-csv-import.md), [`CHG-0015`](../../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md) *(absorbe y sustituye a `SPEC-BLE-IFIT-RES-001`)*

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
| **TX Write Characteristic** | `00001534-1412-efde-1523-785feabcd123` | `Write` / `Write No Response` | Envío serializado de `btinit`, polling (`200 ms`) y control de resistencia (sin CCCD). Prioriza `WRITE_TYPE_NO_RESPONSE` si la bitmask GATT lo soporta; con respaldo `onCharacteristicWrite` o retardo determinista `>= 50 ms`. |
| **RX Notify Characteristic** | `00001535-1412-efde-1523-785feabcd123` | `Notify` | Recepción de tramas de telemetría (20 bytes) y confirmaciones. |
| **CCCD Descriptor (RX)** | `00002902-0000-1000-8000-00805F9B34FB` | `Write` | Escribir `0x01 0x00` para habilitar notificaciones en `1535`. |

---

## 3. Ciclo de vida de conexión, handshake (`btinit`) y bucle de polling

A diferencia de FTMS, la consola ProForm Sport RL **no transmite telemetría espontáneamente**: requiere un *handshake* inicial (`btinit`) seguido de un bucle continuo de sondeo (*host-polled loop*) cada `200 ms`.

### 3.1 Secuencia de conexión, máquina de estados (`IfitControllerState`) y negociación (`DEFAULT` / `SPORT_RL` / `ROWER_750R`)

```text
[Disconnected] ──(GATT Connected + RX Subscribed)──> [Initializing (0x81..0x95 + Auto 0x90)]
      ^                                                         │
      │                                           ┌─────────────┴─────────────┐
      │                                     (ACK 0x90 == 0x02)        (ACK 0x90 == 0x04 todas)
      │                                           v                           v
 (Disconnect) <───────────────────────────── [Ready] <──(post-enable)   [ReadOnlyUnauthorized]
                                           │       ^                      (Solo telemetría TX read)
                           (setResistance) │       │ (EOF / ACK + debounce)
                                           v       │
                                       [WritingChunks]
```

1. **Detener el escaneo BLE activo** antes de iniciar GATT para evitar contención en Android que retrasa >5 s el enlace.
2. Conectar al periférico BLE (`I_RW*`) con **`autoConnect = false`** y timeout explícito (`10 s`), y ejecutar `discoverServices()`.
3. Localizar el servicio `00001533-...` y las características `00001534-...` (Write) y `00001535-...` (Notify).
4. Habilitar notificaciones en `00001535-...` escribiendo `0x01 0x00` en su descriptor CCCD `0x2902`.
5. Ejecutar la fase de descubrimiento (`6` comandos `initData1..8`: `0x81`, `0x80`, `0x88`, `0x82`, `0x84`, `0x95`) esperando la respuesta EOF (`bytes[0] == 0xFF`).
6. Auto-negociar el bloque **`0x90` (Enable/Activación)** probando en orden: clave personalizada de `36` bytes (si está configurada), `DEFAULT` (checksum `0x55`), `SPORT_RL` (checksum `0x00`) y `ROWER_750R` (checksum `0xCB`).
   - **Privacidad de logs BLE (`CONST-0001` §7.3, `CHG-0015`):** Los logs hexadecimales crudos de TX/RX (`0x1534`/`0x1535`, fragmentos `0x90` y diagnóstico `FitnessMachineBleClient`) están restringidos a builds `DEBUG` (`BuildConfig.DEBUG`) y **nunca** deben emitirse en builds de producción (`release`) ni contener identificadores personales ni direcciones MAC persistentes en claro.
   - Si una variante responde ACK `0x90` con estado `0x02` (`OK`), o devuelve una respuesta multipaquete válida sin rechazo explícito (`status != 0x04`), se fija ese perfil activo, se envían los paquetes `post-enable` correspondientes y el controlador pasa a `Ready`.
   - Si todas las variantes reciben rechazo explícito `0x90` con estado `0x04` (p. ej. consolas modernas con clave por unidad derivada del número de serie, QZ issue #5529), se completan los `post-enable` básicos no bloqueantes para mantener viva la telemetría y el controlador pasa a `ReadOnlyUnauthorized` sin enviar escrituras de resistencia rechazadas (`02 08`).
   - **Prohibición crítica de tramas bloqueantes (`FW 0.1.061`):** Tras un `0x90` aceptado (`DEFAULT` en `I_RW`), queda **estrictamente prohibido** enviar `noOpData5..8` (`02 0C ... 00 80 01 00` de retención ni `02 0E ... 10 01 00` de sesión gestionada por app), ya que congelan el registro local de consola (`watts`, `spm`, `distancia`, `tiempo` permanecen en `0`). En su lugar se envía únicamente la secuencia post-enable no bloqueante: limpiar pausa (`02 0C ... 00 80 00 00`, chk `0xB5`), activar sesión (`02 05 ... 10 00 00`, chk `0x37`) y poll inicial (`02 00 0F ...`, chk `0x6A`).
7. **Serialización (`BleCommandQueue`) y bucle único (`200 ms`):**
   - Todo mensaje TX comienza con cabecera de transporte de 4 bytes `FE 02 <Length> <PacketCount>` (`PacketCount = ceil((4 + Length) / 20.0)`), seguido de segmentos exactos de 20 bytes con padding `0x00`.
   - Toda espera `waitForRxMs` se arma antes del último fragmento y se desbloquea únicamente al recibir una trama RX EOF (`bytes[0] == 0xFF`); los fragmentos de cabecera (`FE 02 ...`) o intermedios (`00 12`, `01 12`) no desbloquean prematuramente la espera.
   - Los cambios de resistencia solicitados desde UI pasan por un *debounce* de **`250 ms`** y se inyectan exclusivamente dentro del bucle cíclico de polling (`200 ms`) para evitar colisiones TX/RX.

### 3.2 Secuencia `btinit` para ProForm Sport RL (`DEFAULT` / `SPORT_RL`, 24 paquetes no bloqueantes)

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
| 14 | `initData10` | Bloque `0x90` candidato (`DEFAULT`, `SPORT_RL`, `ROWER_750R` o clave custom) | No | `400 ms` |
| 15 | `initData11` | Continuación `0x90` | No | `400 ms` |
| 16 | `initData12` | EOF `0x90` con checksum | **Sí (`300 ms`)** | `400 ms` |
| 17 | `clearHold1` | `FE 02 17 03` | No | `400 ms` |
| 18 | `clearHold2` | `00 12 02 04 02 13 14 13 02 0C 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 19 | `clearHold3` | `FF 05 00 80 00 00 B5 00 00 00 00 00 00 00 00 00 00 00 00 00` | No | `400 ms` |
| 20 | `releaseSession1` | `FE 02 10 02` | No | `400 ms` |
| 21 | `releaseSession2` | `FF 10 02 04 02 0C 14 0C 02 05 00 00 00 00 10 00 00 37 00 00` | **Sí (`300 ms`)** | `400 ms` |
| 22 | `noOpData1` | `FE 02 19 03` | No | `400 ms` |
| 23 | `noOpData2` | `00 12 02 04 02 15 14 15 02 00 0F 00 10 00 C0 1C 4C 00 00 E0` | No | `400 ms` |
| 24 | `noOpData3` | `FF 07 00 00 00 10 00 08 6A 00 00 00 00 00 00 00 00 00 00 00` | **Sí (`300 ms`)** | `400 ms` |

### 3.3 Bucle periódico de polling (`200 ms`) e inyección sincronizada
Cada `200 ms` se escribe el siguiente grupo de la secuencia cíclica en `00001534-...` esperando la finalización EOF (`0xFF`) de RX (`<= 250 ms`) antes del siguiente comando:

#### Perfil estándar (`DEFAULT` / `SPORT_RL`, bloques A y B):
| Grupo | Nombre | Payloads Hexadecimales | Notas de control |
| --- | --- | --- | --- |
| `0` | `noOpData1..3` | `FE 02 17 03`, `00 12 02 04 02 13 14 13 02 00 0D 1C 9E 31 00 00 40 40 00 80`, `FF 05 00 00 00 81 A2 00...` | Bloque A (`counterPoll 0..2`) |
| `1` | `noOpData4..6` | `FE 02 19 03`, `00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00...`, `FF 07 00 00 00 00 E0 11 EB 00...` | Bloque B (`counterPoll 3..5`). En `SPORT_RL`, inyectar `forceResistance(level)` inmediatamente **antes** del Grupo `1` (tras respetar el *debounce* de `250 ms`). En `DEFAULT`, inmediatamente **después** de `noOpData4`. |

#### Perfil `ROWER_750R` (`proform_rower_750r`):
| Grupo | Nombre | Payloads Hexadecimales | Notas de control |
| --- | --- | --- | --- |
| `0` | `poll1..3` | `FE 02 18 03`, `00 12 02 04 02 14 14 14 02 00 0E 1C 96 31 00 10 40 40 00 80`, `FF 06 00 00 00 81 60 0C 00...` | Bloque A 750R |
| `1` | `poll4..6` | `FE 02 19 03`, `00 12 02 04 02 15 14 15 02 00 0F 80 00 40 00 00...`, `FF 07 00 00 00 10 80 11 9B 00...` | Bloque B 750R; inyectar `forceResistance(level)` inmediatamente **después** del Grupo `1` (`counterPoll == 5`). |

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

### 4.3 Trama RX de confirmación ACK (`FF 09`) y fragmentos multipaquete (`750R`)
1. **Trama ACK estándar (`FF 09`):**
   - Firma: `byte[0] == 0xFF`, `byte[1] == 0x09`, `byte[2..5] == 01 04 02 05`, `byte[7] == 0x05`, con checksum válido `sum(byte[6..9]) & 0xFF == byte[10]`.
   - `byte[8]` = `command` (`0x90` Enable, `0x02` Write/Read, etc.).
   - `byte[9]` = `status`: `0x02` (`OK`), `0x04` (`REJECTED`, p. ej. fallo de clave o checksum en `0x90`), `0x08` (`UNAUTHORIZED`, sesión sin `0x90` válido).
2. **Reensamblador multipaquete `ROWER_750R` (`ProformRowerTelemetryParser`, commit QZ `ae134852`):**
   - Activo únicamente cuando el perfil negociado es `ROWER_750R` para no sobrescribir `cadenceSpm` ni `speedMps` en `SPORT_RL`/`DEFAULT`.
   - Cabecera `FE 02 32 04` (`50` bytes en `4` fragmentos: `FE 02`, `00 12`, `01 12`, `FF 0E`) con firma `01 04 02 2E 14 2E 02 02` y checksum `sum(body[4..48]) & 0xFF == body[49]`:
     - `strokeCount` = `uint16 LE(body[46..47])`
     - `cadenceSpm` = `uint8(body[48])`
   - Cabecera `FE 02 21 03` (`33` bytes en `3` fragmentos: `FE 02`, `00 12`, `FF 0F`) con firma `01 04 02 1D 14 1D 02 02` y checksum `sum(body[4..31]) & 0xFF == body[32]`:
     - `paceSecondsPer500m` = `uint16 LE(body[27..28])`
     - `speedMps` = `if (pace > 0) 500.0 / pace else 0.0` (equivalente exacto a `1800.0 / pace` km/h dividido entre `3.6`).
   - Las tramas estándar `1F` (`FE 02 23 03`, `35` bytes) quedan excluidas del decodificador de ritmo `750R`.
   - Los fragmentos intermedios de transporte (`FE 02 ...`, `00 12 ...` no-TypeB, `01 12 ...`, `FF <len>`) se clasifican como `IFIT_PROTOCOL_FRAGMENT` sin generar errores falsos en diagnóstico.

### 4.4 Comandos TX de control de resistencia (`1..24`)
Para cambiar la resistencia al nivel `N ∈ [1..24]` dentro del ciclo de polling:
1. Escribir paquete previo `unlock_res`: **`FE 02 0D 02`** (`4` bytes).
2. Escribir paquete de nivel (`20` bytes) esperando ACK EOF (`<= 300 ms`) con checksum `CHK = sum(bytes[6..13]) & 0xFF`:
   - **`SPORT_RL` y `DEFAULT` (niveles `1..24`):** `FF 0D 02 04 02 09 14 09 02 01 04 [B11] [B12] 00 [CHK] 00 00 00 00 00` (la consola `I_RW` desbloqueada con `DEFAULT_ENABLE` acepta toda la tabla `SPORT_RL_LEVEL_CODES` en niveles `1..24` sin requerir plantilla especial en `1..3`).
   - **`ROWER_750R` (`res_table`):** misma plantilla `02 01 04` con pares `9F 01 .. FF 26` (Sección 4.4.1).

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

#### 4.4.1 Tabla TX de resistencia para perfil `ROWER_750R` (`1..24`)

| Nivel | `B11 B12` (Hex) | `CHK` | Nivel | `B11 B12` (Hex) | `CHK` | Nivel | `B11 B12` (Hex) | `CHK` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `1` | `9F 01` | `C4` | `9` | `9F 0E` | `D1` | `17` | `9F 1B` | `DE` |
| `2` | `3F 03` | `66` | `10` | `3F 10` | `73` | `18` | `3F 1D` | `80` |
| `3` | `DF 04` | `07` | `11` | `DF 11` | `14` | `19` | `DF 1E` | `21` |
| `4` | `7F 06` | `A9` | `12` | `7F 13` | `B6` | `20` | `7F 20` | `C3` |
| `5` | `1F 08` | `4B` | `13` | `1F 15` | `58` | `21` | `1F 22` | `65` |
| `6` | `BF 09` | `EC` | `14` | `BF 16` | `F9` | `22` | `BF 23` | `06` |
| `7` | `5F 0B` | `8E` | `15` | `5F 18` | `9B` | `23` | `5F 25` | `A8` |
| `8` | `FF 0C` | `2F` | `16` | `FF 19` | `3C` | `24` | `FF 26` | `49` |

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

- **Re-inicialización obligatoria tras reconexión:** Si la conexión BLE cae y vuelve a establecerse, el adaptador **debe** re-habilitar CCCD `0x2902` y ejecutar de nuevo los 24 pasos de `btinit` antes de reanudar el bucle de `200 ms`.
- **Backoff de reconexión:** `1s → 2s → 4s → 8s → 16s → 30s` (tope `30s`).
- **Control de resistencia en consolas bloqueadas por firmware:** Algunas versiones de firmware de la consola Sport RL pueden ignorar silenciosamente escrituras en `1534` si la consola está en un programa interno de consola; el adaptador debe detectar que `byte[11]` no converge al nivel solicitado tras `3` ciclos de polling y notificar `ControlCommandUnconfirmed` sin bloquear la telemetría.

---

## 7. Vectores de prueba y criterios de aceptación (`verification/fixtures/`)

Vectores deterministas ubicados en [`proform-sport-rl-vectors.json`](../../../verification/fixtures/proform-sport-rl/proform-sport-rl-vectors.json):
- `PF-RX-A-01`: Trama Tipo A válida (`26 spm`, ritmo `125 s/500m` → `4.0 m/s`).
- `PF-RX-A-02`: Trama Tipo A con `cadence = 0` y `pace > 0` (descartada por guarda de artefacto).
- `PF-RX-A-03`: Trama Tipo A en reposo (`0 spm`, `0 s/500m` → `Pace.Unavailable`).
- `PF-RX-B-01`: Trama Tipo B válida (resistencia `12`, potencia `185 W`, distancia `1420 m`).
- `PF-RX-B-02`: Trama Tipo B con centinela `FF..FF` (ignorada de forma segura).
- `PF-RX-ERR-01`: Trama de longitud inválida (`4` bytes → error tipado `INVALID_LENGTH`).
- `PF-TX-RES-01`, `PF-TX-RES-12`, `PF-TX-RES-24`: Comandos de escritura de resistencia con checksum verificado.
- `PF-RX-ACK-90-OK`, `PF-RX-ACK-90-REJ`, `PF-RX-ACK-02-OK`, `PF-RX-ACK-02-UNAUTH`: Tramas de respuesta ACK iFIT (incluidas capturas reales de `425364-PP`).
- `PF-750R-STROKE-01`, `PF-750R-PACE-01`: Secuencias multipaquete `750R` (`50 B` paladas/cadencia y `33 B` ritmo/velocidad).
- `PF-750R-TX-RES-01`, `PF-750R-TX-RES-12`, `PF-750R-TX-RES-24`: Comandos de resistencia `750R`.

### Criterios de aceptación
- `CA-PF-01`: **Dado** un dispositivo `I_RW*` que responde `0x90 ACK 0x02` en la negociación, **cuando** finalizan los `24` paquetes `btinit` no bloqueantes, **entonces** la consola continúa actualizando métricas reales (`spm`, `W`, `m`) sin quedar congelada (`FW 0.1.061`) y el controlador entra en estado `Ready`.
- `CA-PF-02`: **Dado** múltiples cambios rápidos de resistencia en UI (`< 250 ms`), **cuando** el usuario desliza de nivel `4` a `14`, **entonces** `BleCommandQueue` aplica *debounce* de `250 ms` y despacha únicamente el comando final sincronizado dentro del ciclo de polling esperando ACK EOF (`0xFF`).
- `CA-PF-03`: **Dado** una consola con todas las variantes `0x90` rechazadas (`0x04`), **cuando** termina la negociación, **entonces** el controlador pasa a `ReadOnlyUnauthorized`, mantiene viva la telemetría de solo lectura y no encola comandos `02 08`.
