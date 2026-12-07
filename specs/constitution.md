# Constitución del Proyecto FitBud

- **ID:** `CONST-0001`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Gobernanza de cambios:** Cualquier modificación requiere aprobación humana explícita.

Este documento define los principios rectores, invariantes técnicos, pila arquitectónica y reglas de gobernanza no negociables de **FitBud**. Toda especificación en `specs/` y toda implementación en `android/` deben cumplir estrictamente esta constitución.

---

## 1. Propósito, visión y alcance de la v1

**FitBud** es una aplicación Android orientada a la monitorización unificada de sesiones de ejercicio en tiempo real, combinando métricas mecánicas de máquinas de fitness con constantes vitales procedentes de wearables.

### Alcance prioritario v1
- **Máquinas de fitness BLE estándar (FTMS)**: Soporte para perfiles estándar de *Fitness Machine Service* (`0x1826`), incluyendo máquinas de remo, cintas de correr, bicicletas estáticas y elípticas.
- **Dispositivos de referencia obligatorios en v1**:
  - **ProForm Sport RL** (máquina de remo): La arquitectura debe soportar tanto perfiles BLE FTMS estándar como adaptadores específicos o propietarios de fabricante encapsulados detrás de puertos de dominio.
  - **Google Pixel Watch** mediante app compañera **Wear OS** (`android/wear`) conectada al teléfono para captura de constantes vitales durante la sesión.
- **Extensibilidad futura (v1.x+)**: Smart bands (por ejemplo, Xiaomi Mi Band) y sensores BLE dedicados (Heart Rate Service `0x180D`, CSC/CPS) contemplados de inicio en la arquitectura modular sin romper contratos existentes.

---

## 2. Principios Spec-as-Source (SDD)

1. **La especificación es la fuente de verdad**: `specs/` es la única fuente normativa del sistema; `android/` es un artefacto derivado y verificable. Si código y spec divergen, el código tiene un defecto (salvo que un cambio aprobado actualice primero la spec).
2. **Trazabilidad obligatoria**: Toda unidad de implementación en `android/` debe trazarse a una especificación (`SPEC-XXXX` / `PROTO-XXXX`), sus criterios de aceptación (`Given/When/Then`) y artefactos de validación en `verification/`.
3. **Cambios atómicos vía `specs/changes/`**: Todo cambio funcional, nueva métrica o modificación de protocolo se diseña y revisa primero como propuesta en `specs/changes/` o actualización explícita de `specs/` antes de modificar código.
4. **Separación normativa vs. informativa**: Solo `specs/` (excluyendo `specs/templates/`) es normativo; `verification/` valida cumplimiento; `android/` es derivado; `docs/` es estrictamente informativo.

---

## 3. Plataforma objetivo y pila tecnológica (Invariantes)

- **Android móvil (`android/app`)**: Android 12+ (`minSdk = 31`, `targetSdk = 35`), aprovechando el modelo moderno de permisos Bluetooth (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`) sin requerir ubicación obligatoria y con soporte sólido para Health Connect.
- **Wear OS (`android/wear`)**: App compañera para Pixel Watch / Wear OS comunicada con el teléfono mediante **Wear OS Data Layer API** (las versiones exactas de SDK Wear OS y sensores se formalizarán en ADR/protocolo).
- **Lenguaje y sistema de build**: 100% **Kotlin** con **Gradle Kotlin DSL** (`.kts`) y Version Catalog centralizado (`android/gradle/libs.versions.toml`).
- **UI**: **Jetpack Compose** + **Material 3** siguiendo flujo de datos unidireccional (**UDF**: `ViewModel` + `StateFlow` inmutable).
- **Concurrencia y streams**: **Kotlin Coroutines** y `Flow` / `StateFlow` / `SharedFlow` para telemetría en tiempo real.
- **Inyección de dependencias**: **Hilt**.
- **Persistencia local**: **Room** sobre SQLite cifrado con **SQLCipher** y gestión de claves protegida mediante **Android Keystore**.
- **Capa BLE**: Librería BLE madura (**Nordic BLE Library** o **Kable**; selección definitiva a formalizar en `ADR-0001`), siempre encapsulada detrás de interfaces de dominio para no filtrar tipos de librería al resto del sistema.

---

## 4. Invariantes de arquitectura modular

1. **`android/core/domain`**: Kotlin puro **sin dependencias del SDK de Android, BLE, Room ni frameworks de UI** (únicamente Kotlin stdlib y `kotlinx.coroutines`). Aloja entidades, unidades canónicas (SI), reglas de fusión multi-sensor, puertos (interfaces) y casos de uso.
2. **`android/core/ble`**: Escaneo BLE, gestión de conexiones GATT, adaptadores FTMS y propietarios (incluido ProForm Sport RL), máquina de estados de reconexión y parsers binarios.
3. **`android/core/wearable`**: Comunicación con **Wear OS Data Layer** (Pixel Watch) y futuros adaptadores de smart bands.
4. **`android/core/data`**: Implementación de repositorios, Room + SQLCipher, metadatos de sincronización, integración con Health Connect y futura capa de sincronización remota.
5. **`android/core/ui`**: Sistema de diseño Material 3 / Compose, componentes reutilizables y formateadores de métricas.
6. **`android/feature/<nombre>`**: Módulos verticales de funcionalidad con correspondencia estricta **1:1** respecto a `specs/features/<nombre>/`. Quedan prohibidas las dependencias horizontales directas entre módulos `feature/`; las fronteras legales con los módulos `:core:*` se detallan en [ARCH-0001](./architecture/system-architecture.md).
7. **`android/app` y `android/wear`**: Puntos de entrada ensambladores (configuración DI, navegación raíz, Foreground Service y ciclo de vida).

---

## 5. Modelo de datos: Local-First preparado para sincronización en la nube

- **Local-First por diseño**: FitBud opera al 100% sin conexión a internet; la base de datos local cifrada es la fuente operativa durante cualquier entrenamiento.
- **Sync-Ready desde el diseño inicial** (preparado para un futuro backend/nube propio):
  - **Identificadores generados en cliente**: Todas las entidades persistentes usan identificadores globalmente únicos e inmutables generados en cliente (UUID/ULID), sin acoplar el dominio ni contratos externos a IDs autoincrementales locales de SQLite.
  - **Doble marca temporal en muestras y eventos**: Reloj monotónico (`elapsedRealtimeNanos`) para duración e intervalos intra-sesión inmunes a cambios de hora del sistema + marca UTC (`Instant`) para correlación y sincronización.
  - **Metadatos de sincronización desacoplados**: Las tablas de persistencia contemplan estado de sincronización (`PENDING`, `SYNCED`, `CONFLICT`), `updatedAtUtc`, borrado lógico (*soft-delete* `deletedAtUtc`) y patrón *outbox* cuando se habilite la nube, manteniendo limpio `core/domain`.
- **Integraciones externas opcionales (Opt-In):** Las integraciones opcionales con **Android Health Connect**, **Google Auth (Credential Manager)**, **Google Drive (`drive.file`)** y **Gemini REST API** requieren especificación previa (`PROTO-0004`, `ADR-0006`) y consentimiento explícito del usuario. En ningún caso comprometen la operación 100 % offline del núcleo ni envían datos PII o biométricos crudos en *prompts* de IA.

---

## 6. Conectividad, segundo plano y resiliencia de hardware

1. **Foreground Service obligatorio en sesión activa**: Mientras exista un entrenamiento activo, la app debe ejecutar un **Foreground Service** con notificación persistente (declarando los tipos de servicio en primer plano adecuados en Android 12–15+, p. ej. `connectedDevice` / `health`) para sostener la captura BLE/Wear con la pantalla apagada o en segundo plano.
2. **Reconexión automática con backoff exponencial**: Tanto BLE como Wear OS deben implementar reconexión automática con **backoff exponencial** acotado y exponer una máquina de estados explícita por dispositivo (`Disconnected`, `Scanning`, `Connecting`, `Connected`, `Reconnecting`, `Failed`).
3. **Persistencia incremental**: Las muestras y eventos de sesión se persisten de forma incremental/por lotes durante el entrenamiento para evitar pérdida de datos ante cortes de señal, cierre inesperado o agotamiento de batería.
4. **Coexistencia multi-dispositivo y fusión**: El sistema soporta múltiples fuentes simultáneas (ej. máquina de remo ProForm Sport RL + Pixel Watch), normalizando todas las métricas a unidades SI y aplicando reglas deterministas de prioridad definidas en `specs/domain/`.

---

## 7. Privacidad y seguridad de datos de salud

1. **Cifrado en reposo obligatorio desde v1**: La base de datos Room debe estar cifrada desde el inicio con **SQLCipher** y su clave maestra protegida en **Android Keystore**.
2. **Bloqueo de copias de seguridad no controladas**: Configurar `android:allowBackup="false"` y excluir explícitamente bases de datos y preferencias sensibles en `dataExtractionRules` / `fullBackupContent`.
3. **Cero datos biométricos ni PII en logs**: Queda estrictamente prohibido registrar en logs de producción constantes vitales (frecuencia cardíaca, SpO₂, etc.), identificadores personales, direcciones MAC reales sin enmascarar ni payloads identificables.
4. **Permisos granulares y consentimiento explícito**: Solicitud *just-in-time* de permisos Bluetooth (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`), Wear y Health Connect con explicación clara de finalidad, y consentimiento explícito antes de cualquier exportación o sincronización externa.

---

## 8. Convenciones de código, idioma y documentación

- **Política de marcas externas:** La identidad visual, textos y catálogo propio de FitBud no deben usar marcas comerciales de terceros. Solo se permiten nombres de terceros cuando designan protocolos hardware reales soportados (p. ej. ProForm / iFIT BLE) o importadores explícitos de datos del usuario (p. ej. importador CSV de Hevy).
- **Inglés**: Código fuente Kotlin, scripts de tooling, nombres de paquetes, clases, funciones, variables, comentarios técnicos en código, tests automatizados y mensajes de commit (siguiendo *Conventional Commits*).
- **Español**: Especificaciones funcionales y de protocolos (`specs/`), ADRs, guías operativas (`README.md`, `AGENTS.md`) y documentación informativa (`docs/`).

---

## 9. Estrategia de verificación y Quality Gates (Estricto)

1. **Verificación determinista sin hardware físico**: Toda la lógica en `android/core/domain` y todos los decoders/adaptadores en `android/core/ble` y `android/core/wearable` deben ser verificables en JVM sin dispositivos físicos conectados.
2. **Fixtures deterministas obligatorios**: Todo protocolo especificado en `specs/protocols/` debe contar con vectores de prueba en `verification/fixtures/` (tramas válidas, flags parciales, valores límite y payloads corruptos).
3. **Análisis estático bloqueante**: El build debe configurar **ktlint** (formato y estilo) y **detekt** (calidad, complejidad y reglas estáticas) como comprobaciones obligatorias.
4. **Puerta de cierre obligatoria (Definition of Done)**: Ninguna tarea o cambio en `android/` puede darse por completado sin que pasen los tests unitarios (`./gradlew test`), los tests de contrato aplicables (`verification/contracts/`) y los checks estáticos (`ktlintCheck`, `detekt`).

---

## 10. Gobernanza para agentes de IA

1. **Aprobación humana obligatoria para documentos constitucionales y ADRs**: Ningún agente puede modificar `specs/constitution.md` ni ningún ADR en estado `Accepted` sin autorización explícita del usuario.
2. **Escalado ante ambigüedad**: Si falta un requisito, un offset/UUID de protocolo (por ejemplo en ProForm Sport RL) o una regla de prioridad, el agente debe detener la implementación y solicitar o proponer la aclaración en la spec primero.
3. **Respeto estricto de fronteras modulares**: Prohibido introducir dependencias de Android/BLE/Room en `core/domain` o crear dependencias directas entre módulos `feature/`.
4. **Trazabilidad explícita**: Todo cambio o entrega debe referenciar el ID de spec, protocolo, ADR o tarea que lo autoriza.
