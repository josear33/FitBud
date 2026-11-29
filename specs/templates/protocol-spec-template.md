# [PROTO-XXXX] Nombre del protocolo o dispositivo

- **ID:** `PROTO-XXXX`
- **Protocolo / Dispositivo:** `<Ej. BLE FTMS Rowing Machine / Xiaomi Mi Band HR / Wear OS Vital Stream>`
- **Estado:** `Draft | Review | Approved | Deprecated`
- **Estándar base:** `BLE GATT | Wear OS Data Layer | Propietario | Health Connect`

---

## 1. Dispositivos objetivo y compatibilidad

- **Categoría de dispositivo:** `<Máquina de remo / Cinta de correr / Smartwatch / Smart band>`
- **Modelos o perfiles de referencia:** `<Ej. Concept2 PM5, Pixel Watch 4, Mi Band 8/9>`
- **Versiones de firmware / SO cubiertas:** `<Detalle o "Por confirmar">`

---

## 2. Transporte, servicios y UUIDs / APIs

| Elemento | UUID / Identificador / Canal | Propiedades (Read / Notify / Write / Capability) | Notas |
| --- | --- | --- | --- |
| `<Servicio>` | `<0x1826 / UUID completo>` | `-` | `<Descripción>` |
| `<Característica>` | `<0x2AD1 / UUID completo>` | `Notify` | `<Frecuencia esperada>` |

---

## 3. Ciclo de vida de conexión, emparejamiento y autenticación

1. **Descubrimiento / Filtros de escaneo:** `<Service UUIDs, manufacturer data, nombre>`
2. **Conexión y negociación:** `<MTU objetivo, PHY, descubrimiento de servicios>`
3. **Emparejamiento / Auth (si aplica):** `<Bonding BLE, clave de autenticación propietaria, handshake Wear OS>`
4. **Suscripción y flujo activo:** `<Orden de habilitación de CCCD / notificaciones>`
5. **Desconexión limpia:** `<Liberación de recursos GATT>`

---

## 4. Formato de tramas y decodificación

Especificación exacta a nivel de bit/byte o esquema estructurado:
- **Endianness:** `Little-Endian` (estándar BLE) / `Big-Endian` / `JSON / Protobuf`
- **Estructura de flags:**

| Bit(s) | Campo | Condición de presencia |
| --- | --- | --- |
| `0` | `<Flag>` | `<Significado cuando vale 0 o 1>` |

- **Tabla de campos:**

| Offset (bytes) | Tamaño | Tipo | Escala / Unidad nativa | Campo | Regla de validación |
| --- | --- | --- | --- | --- | --- |
| `0` | `2` | `uint16` | `-` | `Flags` | Obligatorio |

---

## 5. Mapeo al modelo de dominio (`specs/domain/`)

| Campo de protocolo | Entidad / Campo de dominio | Conversión de unidades | Prioridad ante múltiples fuentes |
| --- | --- | --- | --- |
| `<Campo protocolo>` | `<MetricSample.heartRateBpm>` | `<1:1 / factor escala>` | `<Ej. Priorizar wearable sobre máquina si ambos emiten pulso>` |

---

## 6. Reconexión, pérdida de señal y límites de tasa

- **Timeouts:** `<Conexión, descubrimiento de servicios, silencio de notificaciones>`
- **Política de backoff / reintento:** `<Intervalos, máximo de intentos, estado expuesto>`
- **Control de tasa / backpressure:** `<Throttling o buffering si la tasa supera X Hz>`

---

## 7. Peculiaridades conocidas de hardware (Quirks)

- `<Ej. Dispositivo X envía notificaciones fragmentadas en 2 paquetes si MTU < 23>`
- `<Ej. Dispositivo Y requiere pausa de 200 ms entre escrituras de CCCD>`

---

## 8. Vectores de prueba y fixtures (`verification/fixtures/`)

| ID Vector | Archivo en `verification/fixtures/` | Descripción del payload (hex o JSON) | Resultado esperado |
| --- | --- | --- | --- |
| `VEC-01` | `verification/fixtures/...` | `<Trama nominal completa>` | `<Valores decodificados esperados>` |
| `VEC-02` | `verification/fixtures/...` | `<Trama truncada / flags inválidos>` | `<Error tipado sin crash>` |
