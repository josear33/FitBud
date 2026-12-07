# [ARCH-0001] Arquitectura del Sistema FitBud

- **ID:** `ARCH-0001`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Constitución de referencia:** [`CONST-0001`](../constitution.md) (`v1.1.0`)
- **ADRs vinculados:** [`ADR-0001`](./adr/ADR-0001-ble-stack-nordic-ble-ktx.md), [`ADR-0002`](./adr/ADR-0002-encrypted-local-persistence-and-serialization.md), [`ADR-0003`](./adr/ADR-0003-wearos-companion-architecture.md), [`ADR-0004`](./adr/ADR-0004-gradle-multimodule-and-quality-gates.md), [`ADR-0005`](./adr/ADR-0005-filament-sceneview-3d-engine.md), [`ADR-0006`](./adr/ADR-0006-optional-google-cloud-and-ai-integrations.md), [`ADR-0007`](./adr/ADR-0007-room-migrations-and-preferences-persistence.md)

---

## 1. Visión general y topología de módulos

FitBud implementa una arquitectura modular limpia en `android/` con separación clara entre **núcleo puro de dominio**, **adaptadores de hardware/datos**, **módulos verticales de funcionalidad (`feature/*`)** y **aplicaciones ensambladoras (`app` y `wear`)**.

- **Namespace raíz Kotlin:** `com.fitbud.*` (`com.fitbud.core.domain`, `com.fitbud.core.ble`, `com.fitbud.core.wearable`, `com.fitbud.core.data`, `com.fitbud.core.ui`, `com.fitbud.feature.<nombre>`, `com.fitbud.app`, `com.fitbud.wear`).
- **`applicationId` compartido:** Tanto `android/app` como `android/wear` utilizan exactamente `com.fitbud.app` y la misma clave de firma (requisito de Google Play Services Wearable Data Layer API para el enrutamiento `MessageClient` / `CapabilityClient`).
- **Correspondencia SDD 1:1:** Cada carpeta funcional bajo `specs/features/<feature>/` se materializa en un módulo Gradle `android/feature/<feature>/` (`device-discovery`, `rowing-workout`, `strength-workout`, `workout-history`).

---

## 2. Diagrama de dependencias legales

```mermaid
flowchart TD
    APP["android/app<br/>(App Móvil + Foreground Service + DI Root)"]
    WEAR["android/wear<br/>(App Wear OS + Health Services)"]
    FEAT["android/feature/*<br/>(Módulos verticales 1:1 con specs/features/)"]
    BLE["android/core/ble<br/>(Nordic BLE + Decoders FTMS / ProForm)"]
    WBL["android/core/wearable<br/>(Receptor Wear OS Data Layer + Deduplicación)"]
    DATA["android/core/data<br/>(Room v4 + SQLCipher + AppPreferencesStore + Drive/Gemini/Health Connect)"]
    UI["android/core/ui<br/>(Volt &amp; Obsidian Design System + Componentes)"]
    DOM["android/core/domain<br/>(Kotlin Puro JVM: Entidades, Fusión, Acumuladores, Puertos)"]

    APP --> FEAT
    APP --> BLE
    APP --> WBL
    APP --> DATA
    APP --> UI
    APP --> DOM

    FEAT --> DOM
    FEAT --> UI
    FEAT --> DATA
    FEAT --> BLE
    FEAT --> WBL

    BLE --> DOM
    WBL --> DOM
    DATA --> DOM
    UI --> DOM
    WEAR --> DOM
```

---

## 3. Reglas de frontera (*Boundary Enforcement*)

Toda violación a las siguientes reglas de dependencia se considera defecto arquitectónico bloqueante:

1. **`android/core/domain` 100 % JVM puro**: Prohibido importar `android.*`, `androidx.*`, `no.nordicsemi.*`, `Room`, `SQLCipher`, `Hilt`, `SceneView` o `Compose`. Solo Kotlin stdlib y `kotlinx.coroutines`.
2. **Aislamiento horizontal entre features**: Un módulo `android/feature/A` **nunca** puede depender de `android/feature/B`. La navegación entre pantallas (`Inicio`, `Explorar`, `Historial`, `Dispositivos`, `Perfil` y flujos en vivo) se desacopla mediante rutas ensambladas en `android/app`.
3. **Acceso de `feature/*` a adaptadores (`core:data`, `core:ble`, `core:wearable`) — Opción A pragmática**: Para permitir coordinadores de pantalla y pruebas modulares sin inflar interfaces espejo innecesarias, cada módulo `feature/*` puede consumir interfaces/repositorios concretos de `core:data`, `core:ble` y `core:wearable` (además de `core:domain` y `core:ui`), **siempre que**:
   - la lógica de negocio pura (fusión, zonas, acumuladores, planes y validaciones) resida en `core:domain` o en helpers puros testables en JVM; y
   - ninguna regla ni estado BLE/SQLite se duplique entre features.
4. **Aislamiento de apps ensambladoras**: `android/wear` no puede depender de `android/app`, `core/ble`, `core/data` ni `core/ui`; comparte tipos puros exclusivamente mediante `android/core/domain`.
5. **Decoders aislados del stack GATT Android**: Los parsers binarios de `PROTO-0001` y `PROTO-0002` dentro de `android/core/ble` deben implementarse como clases/funciones Kotlin puras independientes de `BluetoothGatt` / `BleManager`, permitiendo su ejecución directa en tests JVM contra `verification/fixtures/`.

---

## 4. Flujo de datos en tiempo real y persistencia

1. **Captura en hardware**:
   - La máquina de fitness (`ProForm Sport RL / 750R` vía `PROTO-0002` o máquinas `FTMS` vía `PROTO-0001`) emite notificaciones BLE hacia `android/core/ble`, donde los decoders puros validan tramas y normalizan a unidades SI (`DOM-0001`).
   - El `Google Pixel Watch` (`android/wear`, `PROTO-0003`) captura `HEART_RATE_BPM` (y `CALORIES_TOTAL` si está disponible) mediante `ExerciseClient` dentro de su Foreground Service y transmite por `MessageClient` hacia `android/core/wearable` (con buffer circular local de hasta `600` muestras ante microcortes).
2. **Orquestación en segundo plano**:
   - `WorkoutForegroundService` en `android/app` mantiene vivos los streams de `core/ble` y `core/wearable` con notificación persistente aunque la pantalla se apague.
3. **Fusión y acumulación determinista (`android/core/domain`)**:
   - `SensorFusionEngine` (`DOM-0002`) aplica la matriz de prioridad por categoría, evalúa `StalenessWindow` y gestiona *failover*/*failback* automático.
   - `MonotonicCounterAccumulator` integra métricas acumulativas (`DISTANCE`, `ENERGY_KCAL`, `STROKE_COUNT`), absorbiendo reinicios de contador tras reconexiones BLE y congelando totales durante `Paused`.
4. **Proyección UI, renderizado 3D y persistencia cifrada**:
   - Emisión reactiva de `LiveTelemetrySnapshot` (~`1 Hz`) hacia `android/feature/rowing-workout` (motor Filament + SceneView [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md) y HUD [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)) y `android/feature/strength-workout`.
   - Persistencia incremental cifrada en `FitBudDatabase` (`version = 4`, Room + SQLCipher con clave en Android Keystore, `12` entidades) acompañada de `AppPreferencesStore` para preferencias/Rutas SAF y ejecución explícita de `checkpointToDisk()` (`PRAGMA wal_checkpoint(TRUNCATE)`) en `MainActivity.onStop()`.

---

## 5. Índice de ADRs aprobados

| ID | Decisión | Estado | Archivo |
| --- | --- | --- | --- |
| `ADR-0001` | Stack BLE con Nordic BLE Library (`ble-ktx`) detrás de puertos de dominio | `Accepted` | [`ADR-0001-ble-stack-nordic-ble-ktx.md`](./adr/ADR-0001-ble-stack-nordic-ble-ktx.md) |
| `ADR-0002` | Persistencia local cifrada (Room + SQLCipher + Keystore) y serialización (`kotlinx.serialization`) | `Accepted` | [`ADR-0002-encrypted-local-persistence-and-serialization.md`](./adr/ADR-0002-encrypted-local-persistence-and-serialization.md) |
| `ADR-0003` | Arquitectura de app compañera Wear OS (`minSdk = 30`, Pixel Watch) | `Accepted` | [`ADR-0003-wearos-companion-architecture.md`](./adr/ADR-0003-wearos-companion-architecture.md) |
| `ADR-0004` | Build Gradle multi-módulo con Version Catalog, `build-logic/` y Quality Gates | `Accepted` | [`ADR-0004-gradle-multimodule-and-quality-gates.md`](./adr/ADR-0004-gradle-multimodule-and-quality-gates.md) |
| `ADR-0005` | Adopción de Google Filament + SceneView para renderizado 3D de remo | `Accepted` | [`ADR-0005-filament-sceneview-3d-engine.md`](./adr/ADR-0005-filament-sceneview-3d-engine.md) |
| `ADR-0006` | Integraciones opcionales Google (Credential Manager, Drive REST/SAF, Gemini AI sin PII) | `Accepted` | [`ADR-0006-optional-google-cloud-and-ai-integrations.md`](./adr/ADR-0006-optional-google-cloud-and-ai-integrations.md) |
| `ADR-0007` | Estrategia de migraciones Room (`v4`), `AppPreferencesStore` y checkpoint WAL seguro | `Accepted` | [`ADR-0007-room-migrations-and-preferences-persistence.md`](./adr/ADR-0007-room-migrations-and-preferences-persistence.md) |
