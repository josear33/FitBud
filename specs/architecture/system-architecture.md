# [ARCH-0001] Arquitectura del Sistema FitBud

- **ID:** `ARCH-0001`
- **Versión:** `1.0.0`
- **Estado:** `Approved`
- **Fecha:** `2026-11-28`
- **Constitución de referencia:** [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md) (`v1.0.0`)
- **ADRs vinculados:** `ADR-0001`, `ADR-0002`, `ADR-0003`, `ADR-0004`

---

## 1. Visión general y topología de módulos

FitBud implementa una arquitectura modular limpia en `android/` con separación estricta entre **núcleo puro de dominio**, **adaptadores de hardware/datos**, **módulos verticales de funcionalidad (`feature/*`)** y **aplicaciones ensambladoras (`app` y `wear`)**.

- **Namespace raíz Kotlin:** `com.fitbud.*` (`com.fitbud.core.domain`, `com.fitbud.core.ble`, `com.fitbud.core.wearable`, `com.fitbud.core.data`, `com.fitbud.core.ui`, `com.fitbud.feature.<nombre>`, `com.fitbud.app`, `com.fitbud.wear`).
- **`applicationId` compartido:** Tanto `android/app` como `android/wear` utilizan exactamente `com.fitbud.app` y la misma clave de firma (requisito de Google Play Services Wearable Data Layer API para el enrutamiento `MessageClient` / `CapabilityClient`).
- **Correspondencia SDD 1:1:** Cada carpeta funcional bajo `specs/features/<feature>/` se materializa en un módulo Gradle `android/feature/<feature>/`.

---

## 2. Diagrama de dependencias legales

```mermaid
flowchart TD
    APP["android/app<br/>(App Móvil + Foreground Service + DI Root)"]
    WEAR["android/wear<br/>(App Wear OS + Health Services)"]
    FEAT["android/feature/*<br/>(Módulos verticales 1:1 con specs/features/)"]
    BLE["android/core/ble<br/>(Nordic BLE + Decoders FTMS / ProForm)"]
    WBL["android/core/wearable<br/>(Receptor Wear OS Data Layer + Deduplicación)"]
    DATA["android/core/data<br/>(Room + SQLCipher + Outbox + Health Connect)"]
    UI["android/core/ui<br/>(Material 3 Design System + Componentes)"]
    DOM["android/core/domain<br/>(Kotlin Puro JVM: Entidades, Fusión, Acumuladores, Puertos)"]

    APP --> FEAT
    APP --> BLE
    APP --> WBL
    APP --> DATA
    APP --> UI
    APP --> DOM

    FEAT --> DOM
    FEAT --> UI

    BLE --> DOM
    WBL --> DOM
    DATA --> DOM
    UI --> DOM
    WEAR --> DOM
```

---

## 3. Reglas de frontera prohibidas (*Boundary Enforcement*)

Toda violación a las siguientes reglas de dependencia se considera defecto arquitectónico bloqueante:

1. **`android/core/domain` sin dependencias externas de plataforma**: Prohibido importar `android.*`, `androidx.*`, `no.nordicsemi.*`, `Room`, `SQLCipher`, `Hilt` o `Compose`. Solo Kotlin stdlib y `kotlinx.coroutines`.
2. **Aislamiento horizontal entre features**: Un módulo `android/feature/A` **nunca** puede depender de `android/feature/B`. La navegación entre pantallas se desacopla mediante rutas/contratos ensamblados en `android/app`.
3. **Prohibido acceso directo de `feature/*` a infraestructura**: Los módulos `feature/*` no pueden depender de `android/core/ble`, `android/core/wearable` ni `android/core/data`; consumen únicamente casos de uso, puertos y modelos de `android/core/domain` más componentes de `android/core/ui`.
4. **Aislamiento de apps ensambladoras**: `android/wear` no puede depender de `android/app`, `core/ble`, `core/data` ni `core/ui`; comparte tipos puros mediante `android/core/domain`.
5. **Decoders aislados del stack GATT Android**: Los parsers binarios de `PROTO-0001` y `PROTO-0002` dentro de `android/core/ble` deben implementarse como clases/funciones Kotlin puras independientes de `BluetoothGatt` / `BleManager`, permitiendo su ejecución directa en tests JVM contra `verification/fixtures/`.

---

## 4. Flujo de datos en tiempo real durante una sesión

1. **Captura en hardware**:
   - La máquina de fitness (`ProForm Sport RL` vía `PROTO-0002` o máquinas `FTMS` vía `PROTO-0001`) emite notificaciones BLE hacia `android/core/ble`, donde los decoders puros validan tramas y normalizan a unidades SI (`DOM-0001`).
   - El `Google Pixel Watch` (`android/wear`, `PROTO-0003`) captura `HEART_RATE_BPM` (y `CALORIES_TOTAL` si está disponible) mediante `ExerciseClient` dentro de su Foreground Service y transmite por `MessageClient` hacia `android/core/wearable` (con buffer circular local de hasta `600` muestras ante microcortes).
2. **Orquestación en segundo plano**:
   - `WorkoutForegroundService` en `android/app` mantiene vivos los streams de `core/ble` y `core/wearable` con notificación persistente aunque la pantalla se apague.
3. **Fusión y acumulación determinista (`android/core/domain`)**:
   - `SensorFusionEngine` (`DOM-0002`) aplica la matriz de prioridad por categoría, evalúa `StalenessWindow` y gestiona *failover*/*failback* automático.
   - `MonotonicCounterAccumulator` integra métricas acumulativas (`DISTANCE`, `ENERGY_KCAL`, `STROKE_COUNT`), absorbiendo reinicios de contador tras reconexiones BLE y congelando totales durante `Paused`.
4. **Proyección UI y persistencia cifrada**:
   - Emisión reactiva de `LiveTelemetrySnapshot` (~`1 Hz`) hacia `android/feature/live-workout`.
   - Persistencia incremental por lotes de `MetricSample`, `WorkoutSegment` y `SessionSummary` en `android/core/data` (Room + SQLCipher cifrado con clave en Android Keystore, metadatos Sync-Ready).

---

## 5. Índice de ADRs aprobados

| ID | Decisión | Estado | Archivo |
| --- | --- | --- | --- |
| `ADR-0001` | Stack BLE con Nordic BLE Library (`ble-ktx`) detrás de puertos de dominio | `Accepted` | [`ADR-0001-ble-stack-nordic-ble-ktx.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/architecture/adr/ADR-0001-ble-stack-nordic-ble-ktx.md) |
| `ADR-0002` | Persistencia local cifrada (Room + SQLCipher + Keystore) y serialización (`kotlinx.serialization`) | `Accepted` | [`ADR-0002-encrypted-local-persistence-and-serialization.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/architecture/adr/ADR-0002-encrypted-local-persistence-and-serialization.md) |
| `ADR-0003` | Arquitectura de app compañera Wear OS (`minSdk = 30`, Pixel Watch) | `Accepted` | [`ADR-0003-wearos-companion-architecture.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/architecture/adr/ADR-0003-wearos-companion-architecture.md) |
| `ADR-0004` | Build Gradle multi-módulo con Version Catalog, `build-logic/` y Quality Gates | `Accepted` | [`ADR-0004-gradle-multimodule-and-quality-gates.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/architecture/adr/ADR-0004-gradle-multimodule-and-quality-gates.md) |
