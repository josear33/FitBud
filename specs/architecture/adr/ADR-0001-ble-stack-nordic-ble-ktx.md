# [ADR-0001] Stack BLE con Nordic BLE Library (`ble-ktx`) detrás de puertos de dominio

- **ID:** `ADR-0001`
- **Fecha:** `2026-11-28`
- **Estado:** `Accepted`
- **Specs afectadas:** [`PROTO-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/protocols/ble-ftms/PROTO-0001-ble-ftms.md), [`PROTO-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/protocols/ble-ftms/PROTO-0002-proform-sport-rl.md), [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md)

---

## 1. Contexto

FitBud requiere conectividad BLE simultánea, estable y tolerante a reconexiones con máquinas de fitness heterogéneas en Android 12+ (`minSdk = 31`, `targetSdk = 35`):
- Máquinas estándar **FTMS (`0x1826`)** con negociación de MTU, habilitación secuencial de CCCD (`Notify` e `Indicate`), reensamblado de paquetes divididos (`More Data = 1`) y comandos de control síncrono-asíncronos en `0x2AD9` (`Request Control` → indicación `0x80`).
- La máquina de remo **ProForm Sport RL** (`PROTO-0002`), cuyo protocolo propietario iFit exige una secuencia estricta de inicialización de `25` paquetes (`btinit` con pausas de `400 ms`) y un bucle continuo de sondeo cada `200 ms` intercalado con comandos de resistencia de `20` bytes.

El stack nativo `BluetoothGatt` de Android es propenso a condiciones de carrera (descarte silencioso de operaciones concurrentes, *GATT error 133*, callbacks en hilos Binder y diferencias entre fabricantes de SoC). Además, `specs/constitution.md` exige que los parsers de tramas puedan verificarse 100% en JVM contra `verification/fixtures/` sin hardware ni SDK de Android.

---

## 2. Decisión

1. Adoptar **Nordic Semiconductor Android BLE Library (`no.nordicsemi.android:ble-ktx`)** dentro de `android/core/ble` para gestionar conexiones GATT, cola serializada de comandos, `Notify`/`Indicate`, negociación de MTU, timeouts y políticas de reconexión.
2. Utilizar el escáner nativo moderno de Android (`BluetoothLeScanner` con `ScanFilter` y `BLUETOOTH_SCAN` `neverForLocation` en `minSdk = 31`) envuelto tras un puerto de escaneo en `android/core/domain`.
3. **Aislamiento obligatorio**: Ningún tipo de `no.nordicsemi.android.*` ni `android.bluetooth.*` puede salir de `android/core/ble`. Toda interacción con el resto de la app ocurre a través de puertos e interfaces definidas en `android/core/domain`.
4. **Parsers desacoplados**: Los decoders binarios (`FtmsRowerDecoder`, `FtmsTreadmillDecoder`, `FtmsBikeDecoder`, `FtmsCrossTrainerDecoder`, `ProFormSportRlCodec`, etc.) se implementan como componentes puros en Kotlin sin referencia a `BleManager` ni `Context`, ejecutables directamente en tests unitarios JVM sobre `verification/fixtures/`.

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Nordic BLE Library (`ble-ktx`) (elegida)** | Cola GATT serializada probada en producción, soporte nativo de `Indicate`/`Notify`/CCCD, `suspend`/Flow con `ble-ktx`, manejo maduro de timeouts y quirks Android. | Dependencia específica de Android (no KMP). | **Elegida:** FitBud v1 es Android puro (`minSdk 31`) y requiere máxima fiabilidad inmediata para las colas complejas de `0x2AD9` y `btinit` de ProForm Sport RL. |
| **JuulLabs Kable** | API moderna 100% Coroutines/Flow y multiplataforma (KMP). | Control de colas GATT complejas, tiempos entre escrituras y quirks específicos de Android menos maduro que Nordic para hardware fitness propietario. | Descartada por menor madurez frente a quirks Android en protocolos propietarios con *polling* intensivo. |
| **Wrapper propio sobre `BluetoothGatt`** | Cero dependencias externas. | Alto riesgo de reimplementar manualmente colas GATT, manejo de hilos, MTU y errores 133; mayor coste de mantenimiento. | Descartada para evitar deuda técnica y errores de bajo nivel en BLE. |

---

## 4. Consecuencias

### Positivas
- Eliminación de colisiones de operaciones GATT gracias a la cola serializada interna de `BleManager`.
- Integración limpia con Coroutines/Flow mediante `ble-ktx`, encajando con `LiveTelemetrySnapshot` y reconexión con backoff exponencial.
- Pruebas deterministas rápidas en JVM para toda la decodificación y construcción de tramas binarias.

### Negativas / Costes
- Acoplamiento de `android/core/ble` al ecosistema Android (aceptable al estar contenido en un único módulo detrás de puertos de `core/domain`).

### Riesgos y mitigaciones
- **Riesgo:** Acoplar accidentalmente lógica de negocio o estado de sesión dentro de subclases de `BleManager`. → **Mitigación:** `BleManager` solo expone flujos crudos de tramas/estados de conexión y recibe comandos tipados; toda fusión, acumulación y máquina de estados de sesión reside en `android/core/domain`.
