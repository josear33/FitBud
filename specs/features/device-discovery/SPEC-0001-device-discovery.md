# [SPEC-0001] Descubrimiento de Dispositivos, Conectividad y Perfil Fisiológico

- **ID:** `SPEC-0001`
- **Título:** Descubrimiento de Dispositivos BLE/Wear OS, Gestión de Conexión y Perfil Fisiológico
- **Estado:** `Approved`
- **Versión:** `1.0.0`
- **Módulo Android asociado:** `android/feature/device-discovery`
- **ADRs / Protocolos relacionados:** `ADR-0001`, `ADR-0002`, `ADR-0003`, `PROTO-0001`, `PROTO-0002`, `PROTO-0003`, `DOM-0001`, `UI-0001`

---

## 1. Contexto y objetivo

Para entrenar con FitBud el usuario debe poder descubrir y emparejar de forma intuitiva tanto máquinas de fitness BLE (como la **ProForm Sport RL** o máquinas **FTMS**) como su smartwatch (**Google Pixel Watch** con Wear OS), así como configurar su perfil fisiológico y preferencias de unidades en la pestaña **Dispositivos & Perfil**.

---

## 2. Alcance

### In-Scope (Incluido)
- Flujo *just-in-time* de permisos Android 12+ (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `POST_NOTIFICATIONS`) sin solicitar permiso de ubicación.
- Escaneo BLE unificado filtrando FTMS (`0x1826`) y ProForm (`I_RW` / servicio propietario `00001533-...`).
- Detección de nodos Wear OS conectados con capacidad `fitbud_watch_telemetry` vía `CapabilityClient`.
- Conexión simultánea multi-dispositivo (máquina + wearable) y persistencia de dispositivos favoritos para reconexión rápida (sin loguear direcciones MAC crudas en producción).
- Configuración de `UserPhysiologyProfile` (`birthYear`, `weightKg`, `customMaxHeartRateBpm`, `restingHeartRateBpm`, personalización de zonas `Z1–Z5`) y preferencias (`kg`/`lb`, auto-pausa en máquinas).

### Out-of-Scope (Excluido explícitamente)
- Smart bands propietarias (Xiaomi Mi Band) y bandas pectorales dedicadas `0x180D` (quedan para v1.x).
- Autenticación con cuentas en la nube o backend remoto.

---

## 3. Historias de usuario

- **HU-01:** Como atleta en casa, quiero escanear y conectar simultáneamente mi máquina de remo ProForm Sport RL y mi Pixel Watch para ver ambos dispositivos listos antes de iniciar un recorrido.
- **HU-02:** Como usuario preocupado por su privacidad, quiero que la app me explique por qué pide permisos Bluetooth/Notificaciones y no pida ubicación innecesaria.
- **HU-03:** Como usuario habitual, quiero guardar mis dispositivos frecuentes y configurar mi peso, año de nacimiento/FC máx y unidad preferida (`kg`/`lb`) para que mis calorías, zonas HR y registros de fuerza sean precisos.

---

## 4. Requisitos funcionales

- **RF-01 (Gestión de permisos y estado de adaptador):** Antes de iniciar escaneo BLE, verificar `BLUETOOTH_SCAN` y `BLUETOOTH_CONNECT` (y estado encendido del adaptador Bluetooth). Si faltan permisos, mostrar pantalla explicativa con botón de solicitud y enlace a Ajustes si fueron denegados permanentemente.
- **RF-02 (Escaneo unificado BLE):** Descubrir en paralelo periféricos que anuncien Service UUID `0x1826` (`PROTO-0001`) y máquinas ProForm Sport RL (`PROTO-0002`, nombre prefijo `I_RW` o servicio `00001533-...`), mostrando nombre legible, categoría detectada e intensidad de señal (RSSI).
- **RF-03 (Descubrimiento Wear OS):** Consultar `CapabilityClient` buscando nodos alcanzables con `fitbud_watch_telemetry` (`PROTO-0003`) y mostrar estado de conexión y batería si el reloj está disponible.
- **RF-04 (Conexión simultánea y favoritos):** Permitir conectar independientemente hasta 1 máquina de fitness y 1 wearable de forma simultánea, reflejando `DeviceConnectionState` en tiempo real y permitiendo marcar dispositivos como favoritos para conexión automática en `1` toque desde el Hub `Entrenar`.
- **RF-05 (Perfil fisiológico y zonas HR):** Permitir editar `birthYear`, `weightKg`, `customMaxHeartRateBpm`, `restingHeartRateBpm` y umbrales `Z1–Z5`, mostrando en vivo la `effectiveMaxHeartRateBpm` calculada según `DOM-0001` (Tanaka o manual).
- **RF-06 (Preferencias globales):** Permitir conmutar unidad de peso de fuerza (`kg` / `lb`), activar/desactivar auto-pausa de máquina y elegir tema (`Oscuro` por defecto / `Claro` / `Sistema`).

---

## 5. Requisitos no funcionales

- **RNF-01 (Latencia de descubrimiento):** Los dispositivos anunciados deben aparecer en la lista en `<= 2000 ms` desde el primer paquete advertisement recibido.
- **RNF-02 (Privacidad):** Prohibido loguear direcciones MAC reales o datos biométricos del perfil; los dispositivos guardados se almacenan dentro de la BD cifrada con SQLCipher (`ADR-0002`).
- **RNF-03 (Ahorro de batería):** El escaneo BLE activo debe detenerse automáticamente tras `20 s` de inactividad o al salir de la pantalla de escaneo.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Bluetooth apagado** | Usuario pulsa *Escanear* con Bluetooth desactivado | Mostrar banner accionable para activar Bluetooth sin iniciar escaneo. |
| **Permiso denegado permanentemente** | `shouldShowRequestPermissionRationale == false` tras denegación | Mostrar explicación clara y botón directo a Ajustes del sistema de la app. |
| **Pixel Watch emparejado sin app instalada** | Nodo Bluetooth conectado pero sin capability `fitbud_watch_telemetry` | Mostrar tarjeta guía indicando que falta instalar FitBud en el reloj Wear OS. |
| **Reconexión automática fallida** | Máquina apagada tras varios intentos de backoff (`30 s`) | Transicionar `DeviceConnectionState` a `Failed` con botón *Reintentar*, preservando la sesión. |

---

## 7. Contratos y modelos afectados

- Entidades de dominio (`specs/domain/`): `DeviceSource`, `DeviceCategory`, `DeviceConnectionState`, `UserPhysiologyProfile`, `HeartRateZone` (`DOM-0001`).
- Protocolos (`specs/protocols/`): `PROTO-0001`, `PROTO-0002`, `PROTO-0003`.
- Navegación (`specs/ui/`): Pestaña 4 (`Dispositivos & Perfil`) de `UI-0001`.

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01:**
  - **Given** permisos BLE concedidos y una ProForm Sport RL anunciando `I_RW` junto a un Pixel Watch con `fitbud_watch_telemetry`,
  - **When** el usuario abre la pantalla de descubrimiento,
  - **Then** ambos dispositivos aparecen listados en sus categorías (`FITNESS_MACHINE_ROWER` y `WEARABLE_SMARTWATCH`) y pueden conectarse simultáneamente.
- **CA-02:**
  - **Given** el usuario denegó el permiso `BLUETOOTH_SCAN`,
  - **When** intenta escanear dispositivos,
  - **Then** la app no crashea, muestra la justificación de privacidad sin pedir ubicación y ofrece reintento/Ajustes.
- **CA-03:**
  - **Given** el usuario introduce `birthYear = 1990` y `weightKg = 78.0`,
  - **When** guarda el perfil fisiológico,
  - **Then** los datos persisten cifrados en Room+SQLCipher y la UI muestra la FC máxima Tanaka (`183 bpm` en `2026`) y las zonas `Z1–Z5` resultantes.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03`, `RF-04` | `CA-01`, `CA-02` | `verification/scenarios/` (escaneo y permisos) | `android/feature/device-discovery` |
| `RF-05`, `RF-06` | `CA-03` | `verification/fixtures/` (perfil y zonas `DOM-0001`) | `android/feature/device-discovery` |
