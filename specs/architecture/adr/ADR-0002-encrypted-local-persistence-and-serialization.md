# [ADR-0002] Persistencia Local Cifrada (`Room + SQLCipher + Keystore`) y Serialización (`kotlinx.serialization`)

- **ID:** `ADR-0002`
- **Fecha:** `2026-11-28`
- **Estado:** `Accepted`
- **Specs afectadas:** [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`PROTO-0003`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`wearos-telemetry-v1.schema.json`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/contracts/wearos-telemetry-v1.schema.json)

---

## 1. Contexto

La constitución de FitBud (`specs/constitution.md`, Secciones 5 y 7) establece dos invariantes clave:
1. **Privacidad estricta desde la v1**: Las constantes vitales y métricas de entrenamiento almacenadas en el dispositivo deben estar cifradas en reposo (**SQLCipher** + **Android Keystore**) y protegidas frente a copias de seguridad automáticas (`android:allowBackup="false"`).
2. **Modelo Local-First Sync-Ready**: FitBud opera 100% offline, pero la base de datos y las entidades deben estar preparadas estructuralmente para sincronizar en el futuro con un backend/nube propio, además de soportar el contrato JSON de Wear OS (`wearos-telemetry-v1.schema.json`).

---

## 2. Decisión

1. **Motor de persistencia**: Utilizar **AndroidX Room** respaldado por **SQLCipher (`net.zetetic:sqlcipher-android`)** mediante `SupportOpenHelperFactory` dentro de `android/core/data`.
2. **Gestión de clave maestra con Android Keystore**:
   - En el primer arranque se genera una *passphrase* aleatoria criptográfica de `32` bytes (`SecureRandom`).
   - Dicha *passphrase* se cifra usando una clave simétrica **AES-256-GCM** no exportable alojada en **Android Keystore** (`KeyGenParameterSpec`), almacenando únicamente el texto cifrado y el IV en almacenamiento privado de la app (`DataStore` / archivo privado excluido de backups).
   - Al abrir la base de datos Room, se descifra la *passphrase* en memoria, se pasa a SQLCipher y se sobreescribe inmediatamente el `ByteArray` temporal con ceros (`fill(0)`).
3. **Serialización**: Utilizar **`kotlinx.serialization` (`kotlinx-serialization-json`)** en todo el proyecto para:
   - Serializar y validar los mensajes JSON UTF-8 del contrato Wear OS (`PROTO-0003`).
   - Serializar payloads de eventos de la futura cola de sincronización (`sync_outbox`).
4. **Esquema Sync-Ready en `android/core/data`**:
   - Claves primarias `TEXT` con los UUID/ULID generados en cliente (`SessionId`, `SegmentId`, `SampleId`, `DeviceId`).
   - Columnas de sincronización encapsuladas en entidades Room (sin contaminar `core/domain`): `sync_state` (`PENDING | SYNCED | CONFLICT`), `updated_at_utc_millis`, `deleted_at_utc_millis` (*soft-delete*) y tabla `sync_outbox` para encolar mutaciones cuando se active el backend remoto.
   - Persistencia incremental de `MetricSample` por lotes configurables durante la sesión para evitar pérdida de datos ante cierres inesperados.

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Room + SQLCipher + `kotlinx.serialization` (elegida)** | Cifrado AES-256 de BD completo probado en Android, integración nativa con `Flow` y KSP de Room, serialización multiplataforma en compile-time sin reflexión ni fricciones con R8. | Incremento de tamaño del APK por librerías nativas de SQLCipher (~3–5 MB). | **Elegida:** Cumple de raíz los invariantes de privacidad (`SQLCipher + Keystore`), Local-First y compatibilidad exacta con el contrato JSON de Wear OS. |
| **Room + SQLCipher + Moshi** | Buena integración en Android JVM. | Dependencia adicional de reflexión o codegen separado para Moshi; menos idiomático con Kotlin puro y `core/domain` que `kotlinx.serialization`. | Descartada frente a `kotlinx.serialization`. |
| **Room + SQLCipher + Protobuf** | Payloads binarios más compactos. | Requiere mantener archivos `.proto` y compilador `protoc` adicional; innecesario para payloads Wear OS de ~100 bytes a `1 Hz`. | Descartada para mantener simplicidad de contratos JSON legibles y auditables en `specs/contracts/`. |

---

## 4. Consecuencias

### Positivas
- Datos biométricos completamente ilegibles sin desbloqueo del dispositivo y credenciales del Keystore.
- Cero reflexión en serialización de mensajes Wear OS y compatibilidad directa con minificación R8.
- Transición limpia hacia futura sincronización con backend propio gracias a IDs cliente UUID/ULID, `sync_state` y *soft-delete*.

### Negativas / Costes
- Obliga a mantener pruebas instrumentadas/JVM de migración de esquemas Room desde la primera versión de base de datos y configuración explícita de reglas ProGuard/R8 para SQLCipher.

### Riesgos y mitigaciones
- **Riesgo:** Corrupción o pérdida de acceso a la clave de Keystore tras reinstalación o backup parcial del SO. → **Mitigación:** `android:allowBackup="false"` y reglas `dataExtractionRules` que excluyen tanto la BD `.db` como el blob de clave cifrada; manejo explícito de recuperación si el Keystore quedara invalidado.
