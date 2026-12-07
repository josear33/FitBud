# Índice Maestro de Especificaciones FitBud (`Spec-as-Source`)

- **Última actualización:** `2026-12-07`
- **Validador automático:** [`tools/spec-validator/validate-specs.ps1`](../tools/spec-validator/validate-specs.ps1)

---

## 1. Constitución y Glosario

| ID | Título | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `CONST-0001` | Constitución de FitBud | `1.1.0` | `Approved` | [`constitution.md`](./constitution.md) |
| `GLOSS-0001` | Glosario de Dominio | `1.1.0` | `Approved` | [`domain-glossary.md`](./product/domain-glossary.md) |

---

## 2. Arquitectura y Decisiones Arquitectónicas (ADRs)

| ID | Título | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `ARCH-0001` | Arquitectura del Sistema FitBud | `1.1.0` | `Approved` | [`system-architecture.md`](./architecture/system-architecture.md) |
| `ADR-0001` | Stack BLE con Nordic BLE Library (`ble-ktx`) | — | `Accepted` | [`ADR-0001-ble-stack-nordic-ble-ktx.md`](./architecture/adr/ADR-0001-ble-stack-nordic-ble-ktx.md) |
| `ADR-0002` | Persistencia local cifrada (Room + SQLCipher + Keystore) y serialización | — | `Accepted` | [`ADR-0002-encrypted-local-persistence-and-serialization.md`](./architecture/adr/ADR-0002-encrypted-local-persistence-and-serialization.md) |
| `ADR-0003` | Arquitectura de app compañera Wear OS (`minSdk = 30`) | — | `Accepted` | [`ADR-0003-wearos-companion-architecture.md`](./architecture/adr/ADR-0003-wearos-companion-architecture.md) |
| `ADR-0004` | Build Gradle multi-módulo con Version Catalog y Quality Gates | — | `Accepted` | [`ADR-0004-gradle-multimodule-and-quality-gates.md`](./architecture/adr/ADR-0004-gradle-multimodule-and-quality-gates.md) |
| `ADR-0005` | Adopción de Google Filament + SceneView para Motor 3D de Remo | — | `Accepted` | [`ADR-0005-filament-sceneview-3d-engine.md`](./architecture/adr/ADR-0005-filament-sceneview-3d-engine.md) |
| `ADR-0006` | Integraciones Opcionales Google (Credential Manager, Drive/SAF, Gemini sin PII) | — | `Accepted` | [`ADR-0006-optional-google-cloud-and-ai-integrations.md`](./architecture/adr/ADR-0006-optional-google-cloud-and-ai-integrations.md) |
| `ADR-0007` | Estrategia de Migraciones Room (`v4`), `AppPreferencesStore` y Checkpoint WAL | — | `Accepted` | [`ADR-0007-room-migrations-and-preferences-persistence.md`](./architecture/adr/ADR-0007-room-migrations-and-preferences-persistence.md) |

---

## 3. Dominio Canónico

| ID | Título | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `DOM-0001` | Modelo de Dominio Canónico | `1.1.0` | `Approved` | [`canonical-domain-model.md`](./domain/canonical-domain-model.md) |
| `DOM-0002` | Motor de Fusión de Sensores y Acumuladores Monótonos | `1.0.0` | `Approved` | [`sensor-fusion-and-accumulators.md`](./domain/sensor-fusion-and-accumulators.md) |
| `DOM-0003` | Programas de Entrenamiento, Planes Mixtos y Fuerza | `1.1.0` | `Approved` | [`training-programs-and-strength-model.md`](./domain/training-programs-and-strength-model.md) |

---

## 4. Funcionalidades (`specs/features/` ↔ `android/feature/` 1:1)

| ID | Feature | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `SPEC-0001` | Descubrimiento y Emparejamiento Simultáneo + Perfil | `2.0.0` | `Approved` | [`SPEC-0001-device-discovery.md`](./features/device-discovery/SPEC-0001-device-discovery.md) |
| `SPEC-0002` | Experiencia de Remo en Vivo (Motor 3D, Recorridos IA y BLE) | `2.0.0` | `Approved` | [`SPEC-0002-rowing-workout.md`](./features/rowing-workout/SPEC-0002-rowing-workout.md) |
| `SPEC-0003` | Entrenamiento de Fuerza, Catálogo y Rutinas Mixtas | `2.0.0` | `Approved` | [`SPEC-0003-strength-workout.md`](./features/strength-workout/SPEC-0003-strength-workout.md) |
| `SPEC-0004` | Historial Unificado, Analíticas, Hevy CSV y Respaldo Drive/SAF | `2.0.0` | `Approved` | [`SPEC-0004-unified-history-and-analytics.md`](./features/workout-history/SPEC-0004-unified-history-and-analytics.md) |

---

## 5. Protocolos Hardware y Plataformas

| ID | Protocolo | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `PROTO-0001` | BLE FTMS (`0x1826`) y HRM (`0x180D`) | `1.0.0` | `Approved` | [`PROTO-0001-ble-ftms.md`](./protocols/ble-ftms/PROTO-0001-ble-ftms.md) |
| `PROTO-0002` | ProForm Sport RL / 750R (BLE propietario iFIT) | `1.3.0` | `Approved` | [`PROTO-0002-proform-sport-rl.md`](./protocols/ble-ftms/PROTO-0002-proform-sport-rl.md) |
| `PROTO-0003` | Wear OS Pixel Watch (Health Services + Data Layer) | `1.0.0` | `Approved` | [`PROTO-0003-wearos-pixel-watch.md`](./protocols/wearables/PROTO-0003-wearos-pixel-watch.md) |
| `PROTO-0004` | Google Auth, Health Connect, Drive/SAF Backup y Gemini AI | `1.2.0` | `Approved` | [`PROTO-0004-google-auth-health-connect-drive.md`](./protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md) |

---

## 6. Contratos Formales y Esquemas (`specs/contracts/`)

| Contrato | Descripción | Archivo |
| --- | --- | --- |
| Wear OS Telemetry Wire Contract `v1` | Mensajería JSON entre `:app` y `:wear` | [`wearos-telemetry-v1.schema.json`](./contracts/wearos-telemetry-v1.schema.json) |
| History Export `v1` (`FitBudHistoryExportV1`) | Esquema formal de exportación de historial | [`history-export-v1.schema.json`](./contracts/history-export-v1.schema.json) |
| AI Workout Export `v1` (`FitBudAiWorkoutExportV1`) | Paquete JSON de respaldo Drive / SAF para AI Coach | [`ai-workout-export-v1.schema.json`](./contracts/ai-workout-export-v1.schema.json) |
| Gemini Rowing Course `v1` (`GeminiCoursePayload`) | Salida de Gemini REST API y generador local | [`gemini-rowing-course-v1.schema.json`](./contracts/gemini-rowing-course-v1.schema.json) |
| `CONT-HEVY-CSV-001` | Importación determinista CSV de Hevy (`workout_data` + `measurement_data`) | [`hevy-csv-import-v1.md`](./contracts/hevy-csv-import-v1.md) |

---

## 7. Diseño UI y Renderizado 3D

| ID | Título | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `UI-0001` | Arquitectura de Navegación y Sistema de Diseño | `2.0.0` | `Approved` | [`navigation-and-design-system.md`](./ui/navigation-and-design-system.md) |
| `UI-0002` | Sistema de Diseño *Volt & Obsidian* (M3) | `1.2.0` | `Approved` | [`UI-0002-volt-obsidian-design-system.md`](./ui/UI-0002-volt-obsidian-design-system.md) |
| `UI-0004` | HUD de Remo en Producción — *Volt & Obsidian* | `2.0.0` | `Approved` | [`UI-0004-rowing-3d-hud-volt-obsidian.md`](./ui/UI-0004-rowing-3d-hud-volt-obsidian.md) |
| `UI-0005` | Motor Gráfico 3D Fotorrealista (Google Filament + SceneView) | `3.3.0` | `Approved` | [`UI-0005-filament-sceneview-3d-engine.md`](./ui/UI-0005-filament-sceneview-3d-engine.md) |

---

## 8. Registro de Cambios Activos e Históricos (`Superseded`)

- **Cambios activos (`Approved`):** `CHG-0001`, `CHG-0002`, `CHG-0006`, `CHG-0007`, `CHG-0009`, `CHG-0012`, `CHG-0014`, `CHG-0015`, `CHG-0016` bajo [`specs/changes/`](./changes/).
- **Documentos sustituidos (`Superseded` — solo referencia histórica):**
  - [`SPEC-BLE-IFIT-RES-001`](./protocols/ble-ftms/SPEC-BLE-IFIT-RES-001-proform-ifit-resistance.md) → sustituido por [`PROTO-0002`](./protocols/ble-ftms/PROTO-0002-proform-sport-rl.md)
  - [`UI-0003`](./ui/UI-0003-3d-procedural-rowing-engine-gles20.md) → sustituido por [`UI-0005`](./ui/UI-0005-filament-sceneview-3d-engine.md)
  - Cambios históricos marcados `Superseded`: `CHG-0003`, `CHG-0004`, `CHG-0005`, `CHG-0008`, `CHG-0010`, `CHG-0011`, `CHG-0013`.
