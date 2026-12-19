# [SPEC-0001] Conectividad de Dispositivos BLE/Wear OS y Perfil del Usuario

- **ID:** `SPEC-0001`
- **Título:** Descubrimiento de Dispositivos BLE/Wear OS, Gestión de Conexión, Perfil Corporal, Equipo e Integraciones
- **Estado:** `Approved`
- **Versión:** `2.2.0`
- **Fecha:** `2026-12-19`
- **Módulo Android asociado:** `android/feature/device-discovery`
- **ADRs / Protocolos / Specs relacionadas:** [`ADR-0001`](../../architecture/adr/ADR-0001-ble-stack-nordic-ble-ktx.md), [`ADR-0002`](../../architecture/adr/ADR-0002-encrypted-local-persistence-and-serialization.md), [`ADR-0003`](../../architecture/adr/ADR-0003-wearos-companion-architecture.md), [`ADR-0006`](../../architecture/adr/ADR-0006-optional-google-cloud-and-ai-integrations.md), [`ADR-0007`](../../architecture/adr/ADR-0007-room-migrations-and-preferences-persistence.md), [`PROTO-0001`](../../protocols/ble-ftms/PROTO-0001-ble-ftms.md), [`PROTO-0002`](../../protocols/ble-ftms/PROTO-0002-proform-sport-rl.md), [`PROTO-0003`](../../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`DOM-0001`](../../domain/canonical-domain-model.md), [`DOM-0003`](../../domain/training-programs-and-strength-model.md), [`UI-0001`](../../ui/navigation-and-design-system.md), [`CHG-0020`](../../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`CHG-0021`](../../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md), [`CHG-0025`](../../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md)

---

## 1. Contexto y objetivo

Para entrenar con FitBud el usuario gestiona en dos pestañas diferenciadas de `UI-0001` —alojadas conjuntamente en `android/feature/device-discovery` para respetar la correspondencia 1:1—:
1. **Pestaña `Dispositivos`:** descubrimiento, conexión simultánea y lista persistida de máquinas de fitness BLE (FTMS / ProForm Sport RL) y smartwatches (**Google Pixel Watch** con Wear OS).
2. **Pestaña `Perfil`:** perfil corporal y fisiológico completo (`UserPhysiologyProfile`, `BodyMeasurements`), preferencias globales (unidad `Métrico`/`Imperial`, tema `obsidian`/`day`), cuenta de Google, sincronización con Health Connect, respaldo en Google Drive e importación CSV de Hevy.

---

## 2. Alcance

### In-Scope (Incluido)
- **Descubrimiento y conectividad (`Dispositivos`):**
  - Flujo *just-in-time* de permisos Android 12+ (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `POST_NOTIFICATIONS`) sin solicitar permiso de ubicación.
  - Escaneo BLE unificado filtrando FTMS (`0x1826`), ProForm (`I_RW` / servicio propietario `00001533-...`) y **bandas pectorales HRM (`0x180D`)** con ventana activa de `10 s` y enfriamiento (`cooldown`) de `3 s` para evitar saturación GATT.
  - Detección de nodos Wear OS conectados con capacidad `fitbud_watch_telemetry` vía `CapabilityClient`.
  - Conexión simultánea multi-dispositivo (máquina + banda pectoral `0x180D` + smartwatch Wear OS, respetando la jerarquía `DOM-0002`) y lista persistida de dispositivos conocidos/habituales (`KnownDeviceEntity`) con reconexión rápida o eliminación.
  - Control de auto-pausa en máquinas de fitness.
  - Sin tarjetas de perfil corporal, selector de unidades ni visor/envío de logs BLE de depuración en la UI de producción (`CHG-0015`).
- **Perfil, unidades e integraciones (`Perfil`):**
  - Nombre de usuario, edad, sexo biológico, peso, altura, cintura, abdomen, caderas, % grasa corporal y perímetros corporales completos (bíceps, antebrazo, hombro, cuello, muslos y pantorrillas, incluyendo bilaterales izq./der.) en `Métrico` (`kg`/`cm`) o `Imperial` (`lb`/`in`) persistidos canónicamente en métrico.
  - Personalización de `customMaxHeartRateBpm`, `restingHeartRateBpm` y zonas `Z1–Z5` con cálculo automático Tanaka (`DOM-0001`).
  - Selector de tema visual (`Oscuro Volt & Obsidian` / `Modo Día`) y preferencias de **Audio Coach** (`AudioCoachPreferences`: pitidos alegres PCM, voz TTS con **4 personas de voz** —`Mujer`, `Hombre`, `Robot humanoide`, `Asexuado / Neutro`—, tono jovial, botón `"Probar voz"`, háptica y *music ducking*) más **Perfil de Equipo e Inventario de Discos** (`BarbellProfile`, `PlateInventory`) persistidos en `AppPreferencesStore` (`CHG-0025`).
  - Autenticación opcional con cuenta de Google (`CredentialManager` secuencial + selector real del sistema sin cuentas sintéticas), tarjeta de **Constantes Vitales en Vivo + Health Connect** (`PROTO-0003`/`PROTO-0004`, etiquetando fuente `"En vivo · Reloj"` vs `"Health Connect"`, peso/altura/% grasa sincronizados y refresco automático cada `20 s` mientras `Perfil` está visible), respaldo JSON (manual y programado semanal vía `WorkManager`) en carpeta seleccionada de Google Drive (`OpenDocumentTree` + REST `drive.file`) e importación CSV de Hevy (`workout_data.csv` y `measurement_data.csv`, `CONT-HEVY-CSV-001`).
  - Confirmación mediante modal breve auto-descartable (`AutoDismissNotificationModal`, `~2.2 s`) tras guardar perfil, iniciar sesión/fallo Google, sincronizar Health Connect, importar CSV o respaldar en Drive.

### Out-of-Scope (Excluido explícitamente)
- Smart bands propietarias (Xiaomi Mi Band) y protocolos ANT+ dedicados (quedan para futuras versiones).
- Servidor backend propietario multiusuario o mensajería social.

---

## 3. Historias de usuario

- **HU-01:** Como atleta en casa, quiero escanear y conectar simultáneamente mi máquina de remo ProForm Sport RL y mi Pixel Watch, manteniendo mis dispositivos habituales guardados para reconectar con un toque.
- **HU-02:** Como usuario preocupado por su privacidad, quiero que la app me explique por qué pide permisos Bluetooth/Notificaciones/Health Connect sin pedir ubicación innecesaria ni exponer datos en logs.
- **HU-03:** Como usuario habitual, quiero configurar mi nombre, medidas corporales completas, zonas cardíacas y unidad (`kg`/`cm` o `lb`/`in`) en `Perfil`, vincular Health Connect/Google Drive o importar mi histórico CSV sin perder mis datos al cerrar la app.

---

## 4. Requisitos funcionales

- **RF-01 (Gestión de permisos y estado de adaptador):** Antes de iniciar escaneo BLE, verificar `BLUETOOTH_SCAN` y `BLUETOOTH_CONNECT` (y estado encendido del adaptador Bluetooth). Si faltan permisos, mostrar explicación clara y acceso a Ajustes si fueron denegados permanentemente.
- **RF-02 (Escaneo unificado BLE con cooldown y `0x180D`):** Descubrir periféricos `0x1826` (`PROTO-0001`), máquinas ProForm (`PROTO-0002`, prefijo `I_RW` o servicio `00001533-...`) y bandas pectorales HRM (`0x180D`, `PROTO-0001`). Bloquear el botón *Escanear* durante `10 s` de escaneo + `3 s` de enfriamiento mostrando cuenta atrás (`CHG-0002` `#10`).
- **RF-03 (Descubrimiento Wear OS):** Consultar `CapabilityClient` buscando nodos alcanzables con `fitbud_watch_telemetry` (`PROTO-0003`) y mostrar estado de conexión y batería.
- **RF-04 (Conexión simultánea y dispositivos habituales):** Permitir conectar simultáneamente hasta 1 máquina de fitness, 1 banda pectoral `0x180D` y 1 smartwatch Wear OS, reflejando `DeviceConnectionState` en tiempo real y persistiendo dispositivos conocidos en `KnownDeviceEntity` para reconexión en 1 toque o eliminación.
- **RF-05 (Perfil corporal, unidades, equipo y Audio Coach en `Perfil`):** Permitir editar `UserPhysiologyProfile`, `BodyMeasurements` completos, `MeasurementUnitSystem` (`METRIC`/`IMPERIAL`), `PlateInventory`/`BarbellProfile`, `AudioCoachPreferences` y tema (`obsidian`/`day`) persistiendo en Room+SQLCipher y `AppPreferencesStore` sin perder `googleAccountJson`.
- **RF-06 (Integraciones Google, Health Connect y CSV en `Perfil`):** Permitir inicio de sesión con Google, consulta/actualización de `HealthConnectDailySnapshot`, selección de carpeta Drive (`OpenDocumentTree`), subida de `FitBudAiWorkoutExportV1` e importación de CSV Hevy con modal breve de confirmación (`CHG-0015`).

---

## 5. Requisitos no funcionales

- **RNF-01 (Latencia de descubrimiento):** Los dispositivos anunciados deben aparecer en la lista en `<= 2000 ms` desde el primer paquete advertisement recibido.
- **RNF-02 (Privacidad):** Prohibido loguear direcciones MAC reales o datos biométricos del perfil; todos los registros corporales e históricos se cifran con SQLCipher (`ADR-0002`) y las preferencias no biométricas viven en `AppPreferencesStore` (`ADR-0007`).
- **RNF-03 (Ahorro de batería y estabilidad GATT):** El escaneo BLE activo se detiene automáticamente al agotar la ventana de `10 s` o al salir de la pantalla, aplicando `3 s` de cooldown antes de reescanear.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Bluetooth apagado** | Usuario pulsa *Escanear* con Bluetooth desactivado | Mostrar banner accionable para activar Bluetooth sin iniciar escaneo. |
| **Permiso denegado permanentemente** | `shouldShowRequestPermissionRationale == false` tras denegación | Mostrar explicación clara y botón directo a Ajustes del sistema de la app. |
| **Pixel Watch emparejado sin app instalada** | Nodo Bluetooth conectado pero sin capability `fitbud_watch_telemetry` | Mostrar tarjeta guía indicando que falta instalar FitBud en el reloj Wear OS. |
| **Reconexión automática fallida** | Máquina apagada tras varios intentos de backoff (`30 s`) | Transicionar `DeviceConnectionState` a `Failed` con botón *Reintentar*, preservando la sesión. |
| **Guardado de perfil tras sesión Google activa** | Usuario modifica peso, medidas o unidad teniendo cuenta Google vinculada | Preservar `googleAccountJson` existente en `UserPhysiologyProfileEntity` (`CHG-0015`). |

---

## 7. Contratos y modelos afectados

- Entidades de dominio: `DeviceSource`, `DeviceCategory`, `DeviceConnectionState`, `UserPhysiologyProfile`, `BodyMeasurements`, `BodyMeasurementEntry`, `UnitConverters`, `HeartRateZone` (`DOM-0001`).
- Preferencias y migraciones: `AppPreferencesStore`, `FitBudDatabase v4` (`ADR-0007`).
- Protocolos: `PROTO-0001`, `PROTO-0002`, `PROTO-0003`, `PROTO-0004`.
- Navegación y UI: Pestañas `Dispositivos` y `Perfil` en `UI-0001`, tema en `UI-0002`.

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01:**
  - **Given** permisos BLE concedidos y una ProForm Sport RL anunciando `I_RW` junto a un Pixel Watch con `fitbud_watch_telemetry`,
  - **When** el usuario abre `Dispositivos` y pulsa *Escanear*,
  - **Then** ambos dispositivos aparecen listados en sus categorías (`FITNESS_MACHINE_ROWER` y `WEARABLE_SMARTWATCH`), el botón muestra cuenta atrás `10 s + 3 s` y ambos pueden conectarse simultáneamente.
- **CA-02:**
  - **Given** el usuario denegó el permiso `BLUETOOTH_SCAN`,
  - **When** intenta escanear dispositivos,
  - **Then** la app no crashea, muestra la justificación de privacidad sin pedir ubicación y ofrece reintento/Ajustes.
- **CA-03:**
  - **Given** el usuario introduce `birthYear = 1990`, `weightKg = 78.0`, perímetros corporales y cambia a `IMPERIAL` en `Perfil`,
  - **When** guarda y reinicia la aplicación,
  - **Then** todos los datos persisten cifrados sin pérdida (conservando `googleAccountJson` si existe) y la UI convierte al vuelo `lb`/`in` manteniendo la FC máxima Tanaka (`183 bpm` en `2026`).
- **CA-04 (Banda pectoral `0x180D` simultánea y perfil de equipo / Audio Coach):**
  - **Given** una ProForm Sport RL, un Pixel Watch y una banda pectoral BLE anunciando `0x180D`, además de `PlateInventory` y `AudioCoachPreferences` configurados en `Perfil`,
  - **When** el usuario conecta los dispositivos simultáneamente y reinicia la app,
  - **Then** `SensorFusionEngine` prioriza la banda `0x180D` sobre el reloj para `HEART_RATE` y las preferencias de equipo/audio persisten en `AppPreferencesStore`.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02`, `RF-03`, `RF-04` | `CA-01`, `CA-02` | `verification/scenarios/` (escaneo, cooldown y permisos) | `android/feature/device-discovery` |
| `RF-05`, `RF-06` | `CA-03` | `verification/fixtures/google-integrations/`, `verification/fixtures/hevy/` | `android/core/data`, `android/feature/device-discovery` |
