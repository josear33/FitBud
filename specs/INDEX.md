# Índice Maestro de Especificaciones FitBud (`Spec-as-Source`)

- **Última actualización:** `2027-01-01`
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
| `DOM-0001` | Modelo de Dominio Canónico | `1.2.0` | `Approved` | [`canonical-domain-model.md`](./domain/canonical-domain-model.md) |
| `DOM-0002` | Motor de Fusión de Sensores y Acumuladores Monótonos | `1.0.0` | `Approved` | [`sensor-fusion-and-accumulators.md`](./domain/sensor-fusion-and-accumulators.md) |
| `DOM-0003` | Programas de Entrenamiento, Fuerza Pro, HIIT, Ghost Pacer y Planes Mixtos | `1.3.0` | `Approved` | [`training-programs-and-strength-model.md`](./domain/training-programs-and-strength-model.md) |

---

## 4. Funcionalidades (`specs/features/` ↔ `android/feature/` 1:1)

| ID | Feature | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `SPEC-0001` | Descubrimiento BLE (`FTMS`, `ProForm`, `0x180D`), Wear OS, Equipo y Perfil | `2.2.0` | `Approved` | [`SPEC-0001-device-discovery.md`](./features/device-discovery/SPEC-0001-device-discovery.md) |
| `SPEC-0002` | Remo en Vivo (3D Painterly, Ghost Pacer, FTP, Editor de Intervalos y BLE) | `2.1.0` | `Approved` | [`SPEC-0002-rowing-workout.md`](./features/rowing-workout/SPEC-0002-rowing-workout.md) |
| `SPEC-0003` | Fuerza Pro, HIIT/Circuitos, Audio Coach y Planes Mixtos | `2.2.0` | `Approved` | [`SPEC-0003-strength-workout.md`](./features/strength-workout/SPEC-0003-strength-workout.md) |
| `SPEC-0004` | Historial, Mapa Muscular, Readiness, Hevy CSV y Exportación JSON/TCX/FIT/Drive | `2.2.0` | `Approved` | [`SPEC-0004-unified-history-and-analytics.md`](./features/workout-history/SPEC-0004-unified-history-and-analytics.md) |

---

## 5. Protocolos Hardware y Plataformas

| ID | Protocolo | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `PROTO-0001` | BLE FTMS (`0x1826`) y HRM (`0x180D`) | `1.0.0` | `Approved` | [`PROTO-0001-ble-ftms.md`](./protocols/ble-ftms/PROTO-0001-ble-ftms.md) |
| `PROTO-0002` | ProForm Sport RL / 750R (BLE propietario iFIT) | `1.3.0` | `Approved` | [`PROTO-0002-proform-sport-rl.md`](./protocols/ble-ftms/PROTO-0002-proform-sport-rl.md) |
| `PROTO-0003` | Wear OS Pixel Watch (Health Services + Data Layer `v1`/`v2` + Tile) | `2.1.0` | `Approved` | [`PROTO-0003-wearos-pixel-watch.md`](./protocols/wearables/PROTO-0003-wearos-pixel-watch.md) |
| `PROTO-0004` | Google Auth, Health Connect Bidireccional, Drive/SAF Backup Semanal y Gemini AI | `1.5.0` | `Approved` | [`PROTO-0004-google-auth-health-connect-drive.md`](./protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md) |

---

## 6. Contratos Formales y Esquemas (`specs/contracts/`)

| Contrato | Descripción | Archivo |
| --- | --- | --- |
| `CONT-WEAR-001` | Mensajería JSON `v1` entre `:app` y `:wear` | [`wearos-telemetry-v1.schema.json`](./contracts/wearos-telemetry-v1.schema.json) |
| `CONT-WEAR-002` | Mensajería interactiva bidireccional `v2` entre `:app` y `:wear` | [`wearos-telemetry-v2.schema.json`](./contracts/wearos-telemetry-v2.schema.json) |
| `CONT-HIST-001` | Esquema formal de exportación de historial (`FitBudHistoryExportV1`) | [`history-export-v1.schema.json`](./contracts/history-export-v1.schema.json) |
| `CONT-AI-EXPORT-001` | Paquete JSON de respaldo Drive / SAF para AI Coach (`FitBudAiWorkoutExportV1`) | [`ai-workout-export-v1.schema.json`](./contracts/ai-workout-export-v1.schema.json) |
| `CONT-GEMINI-001` | Salida de Gemini REST API y generador local (`GeminiCoursePayload`) | [`gemini-rowing-course-v1.schema.json`](./contracts/gemini-rowing-course-v1.schema.json) |
| `CONT-HEVY-CSV-001` | Importación determinista CSV de Hevy (`workout_data` + `measurement_data`) | [`hevy-csv-import-v1.md`](./contracts/hevy-csv-import-v1.md) |

---

## 7. Diseño UI y Renderizado 3D

| ID | Título | Versión | Estado | Archivo |
| --- | --- | --- | --- | --- |
| `UI-0001` | Arquitectura de Navegación y Sistema de Diseño | `3.0.0` | `Approved` | [`navigation-and-design-system.md`](./ui/navigation-and-design-system.md) |
| `UI-0002` | Sistema de Diseño *Volt & Obsidian* (M3, *histórico*) | `1.3.0` | `Approved` | [`UI-0002-volt-obsidian-design-system.md`](./ui/UI-0002-volt-obsidian-design-system.md) |
| `UI-0004` | HUD de Remo en Producción — *Volt & Obsidian* (*histórico*) | `2.1.0` | `Approved` | [`UI-0004-rowing-3d-hud-volt-obsidian.md`](./ui/UI-0004-rowing-3d-hud-volt-obsidian.md) |
| `UI-0005` | Motor Gráfico 3D Diorama *Low-Poly* en 4 Biomas (Google Filament + SceneView) | `5.2.0` | `Approved` | [`UI-0005-filament-sceneview-3d-engine.md`](./ui/UI-0005-filament-sceneview-3d-engine.md) |
| `UI-0006` | Sistema de Diseño *Kinetic Ribbon × Split Horizon* (*histórico*) | `1.1.0` | `Approved` | [`UI-0006-kinetic-ribbon-design-system.md`](./ui/UI-0006-kinetic-ribbon-design-system.md) |
| `UI-0007` | Sistema de Diseño *FitBud Meridian — Alpine Field OS* | `1.2.0` | `Approved` | [`UI-0007-meridian-alpine-field-os-design-system.md`](./ui/UI-0007-meridian-alpine-field-os-design-system.md) |

---

## 8. Planes Técnicos y Tareas Atómicas (`Olas 1–5`)

| ID | Tipo | Estado | Archivo |
| --- | --- | --- | --- |
| `PLAN-0001` | Plan Ola 1 (HIIT, Audio Coach, Fuerza Pro) | `Approved` | [`PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md`](./plans/PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md) |
| `PLAN-0002` | Plan Ola 2 (Ghost Pacer 3D, FTP, Editor Remo, HRM `0x180D`) | `Approved` | [`PLAN-0002-wave2-ghost-pacer-ftp-course-builder-and-hrm.md`](./plans/PLAN-0002-wave2-ghost-pacer-ftp-course-builder-and-hrm.md) |
| `PLAN-0003` | Plan Ola 3 (Mapa Muscular, Readiness, Tendencias, Share PNG) | `Approved` | [`PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md`](./plans/PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md) |
| `PLAN-0004` | Plan Ola 4 (Wear OS Interactivo `v2`, Backup Semanal, `.tcx`/`.fit`) | `Approved` | [`PLAN-0004-wave4-interactive-wearos-v2-and-portability.md`](./plans/PLAN-0004-wave4-interactive-wearos-v2-and-portability.md) |
| `PLAN-0005` | Plan Ola 5A (Coach Diario, Densidad HUD 3D, 1-Tap Overload, Hevy Aha!, Plateau) | `Approved` | [`PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md`](./plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md) |
| `PLAN-0006` | Plan Ola 5B (Híbridos Guiados, ERG Zone Lock, Ciclo Solar 3D, Desafíos Offline) | `Approved` | [`PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md`](./plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md) |
| `PLAN-0007` | Plan Ola 6 (Plan A — Cohesión UX, Última Milla, Ergonomía Fuerza e IA) | `Completed` | [`PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md`](./plans/PLAN-0007-wave6-plan-a-ux-cohesion-and-ergonomics.md) |
| `PLAN-0008` | Plan Ola 7 (Plan B — Calidad de Vida QoL, Hápticos y Fricción Cero) | `Completed` | [`PLAN-0008-wave7-plan-b-qol-and-ux-delight.md`](./plans/PLAN-0008-wave7-plan-b-qol-and-ux-delight.md) |
| `PLAN-0009` | Plan Ola 8 (Adopción *Kinetic Ribbon × Split Horizon*) | `Completed` | [`PLAN-0009-wave8-kinetic-ribbon-adoption.md`](./plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md) |
| `PLAN-0010` | Plan Ola 9 (Auditoría UX/UI — Dock Flotante Opción A y 4 Fases) | `Completed` | [`PLAN-0010-wave9-ux-overhaul-all-four-phases.md`](./plans/PLAN-0010-wave9-ux-overhaul-all-four-phases.md) |
| `PLAN-0011` | Plan Ola 10 (Adopción Integral *FitBud Meridian — Alpine Field OS*) | `Completed` | [`PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md`](./plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md) |
| `PLAN-0012` | Plan Motor 3D Remo v5.0 (Diorama *Low-Poly* 4 Biomas + Fiordo + Agua Espejo) | `Completed` | [`PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md`](./plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md) |
| `PLAN-0013` | Plan Pulido UX/UI Meridian, Anatomía Dual, Animaciones, Luz/Skybox 3D e Icono | `Completed` | [`PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md`](./plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md) |
| `PLAN-0014` | Plan Auditoría: Limpieza de Código Muerto, Modularización y Saneamiento de Specs | `Completed` | [`PLAN-0014-codebase-and-specs-cleanup-and-modularization.md`](./plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md) |
| `PLAN-0015` | Plan Visual TDD 3D en Bucle Cerrado y Fidelidad Lineal de 4 Biomas | `Completed` | [`PLAN-0015-visual-tdd-and-4biome-fidelity.md`](./plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md) |
| `PLAN-0016` | Plan Ergonomía Fuerza, Voces Neuronales, Analítica Coach, Health Connect y Equipo | `Completed` | [`PLAN-0016-strength-ux-neural-voice-analytics-health-gear.md`](./plans/PLAN-0016-strength-ux-neural-voice-analytics-health-gear.md) |
| `PLAN-0017` | Plan Alpino Golden-Hour 3D (Shaders, Nubes 3D Low-Poly y Micro-Vegetación) | `Completed` | [`PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md`](./plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md) |
| `TASK-0001` | Tarea Ola 1 — Motores puros Fuerza Pro / HIIT + Datos | `Done` | [`TASK-0001-wave1-domain-plate-swap-overload-hiit.md`](./tasks/TASK-0001-wave1-domain-plate-swap-overload-hiit.md) |
| `TASK-0002` | Tarea Ola 1 — Audio Coach, HIIT Fullscreen y UI Fuerza Pro | `Done` | [`TASK-0002-wave1-audio-coach-and-strength-pro-ui.md`](./tasks/TASK-0002-wave1-audio-coach-and-strength-pro-ui.md) |
| `TASK-0003` | Tarea Ola 2 — BLE HRM `0x180D` y Dominio Ghost/FTP/Builder | `Done` | [`TASK-0003-wave2-ble-hrm-0x180d-and-ftp-ghost-domain.md`](./tasks/TASK-0003-wave2-ble-hrm-0x180d-and-ftp-ghost-domain.md) |
| `TASK-0004` | Tarea Ola 2 — Ghost Pacer 3D, CourseBuilder y FTP UI | `Done` | [`TASK-0004-wave2-ghost-pacer-3d-and-course-builder-ui.md`](./tasks/TASK-0004-wave2-ghost-pacer-3d-and-course-builder-ui.md) |
| `TASK-0005` | Tarea Ola 3 — Mapa Muscular, Readiness, Tendencias y Share Card | `Done` | [`TASK-0005-wave3-muscle-heatmap-readiness-and-share-card.md`](./tasks/TASK-0005-wave3-muscle-heatmap-readiness-and-share-card.md) |
| `TASK-0006` | Tarea Ola 4 — Wear OS Interactivo `v2`, Backup Semanal y `.tcx`/`.fit` | `Done` | [`TASK-0006-wave4-interactive-wearos-v2-autobackup-fit.md`](./tasks/TASK-0006-wave4-interactive-wearos-v2-autobackup-fit.md) |
| `TASK-0007` | Tarea Extra — Google Auth, Health Connect, Vitales en Vivo y Audio Coach 4 Voces | `Done` | [`TASK-0007-google-health-watch-vitals-and-voice-coach.md`](./tasks/TASK-0007-google-health-watch-vitals-and-voice-coach.md) |
| `TASK-0008` | Tarea Ola 5A — Motores Puros Coach Diario, Plateau/Deload y 1-Tap Overload | `Done` | [`TASK-0008-wave5a-daily-coach-plateau-and-1tap-overload-domain.md`](./tasks/TASK-0008-wave5a-daily-coach-plateau-and-1tap-overload-domain.md) |
| `TASK-0009` | Tarea Ola 5A — UI Home Coach Diario, Densidad HUD 3D, Fuerza 1-Tap y Hevy Aha! | `Done` | [`TASK-0009-wave5a-home-coach-hud-density-and-hevy-aha-ui.md`](./tasks/TASK-0009-wave5a-home-coach-hud-density-and-hevy-aha-ui.md) |
| `TASK-0010` | Tarea Ola 5B — Motores Puros Híbrido, ERG Zone Lock y Desafíos Offline | `Done` | [`TASK-0010-wave5b-hybrid-engine-erg-zone-lock-and-challenges-domain.md`](./tasks/TASK-0010-wave5b-hybrid-engine-erg-zone-lock-and-challenges-domain.md) |
| `TASK-0011` | Tarea Ola 5B — Orquestación Híbrida, Ciclo Solar 3D y Pantalla de Desafíos | `Done` | [`TASK-0011-wave5b-hybrid-ui-dynamic-sky-3d-and-challenge-cards.md`](./tasks/TASK-0011-wave5b-hybrid-ui-dynamic-sky-3d-and-challenge-cards.md) |
| `TASK-0012` | Tarea Ola 6 (A1) — Inicio Unificado, Desafíos, `.tcx` SAF y Backup Semanal | `Done` | [`TASK-0012-wave6-a1-unified-home-challenges-tcx-and-autobackup.md`](./tasks/TASK-0012-wave6-a1-unified-home-challenges-tcx-and-autobackup.md) |
| `TASK-0013` | Tarea Ola 6 (A2) — Launch Sheet Remo 3D, CourseBuilder, `HR_SIGNAL_LOST`, Ciclo Solar e Híbridos | `Done` | [`TASK-0013-wave6-a2-rowing-launch-sheet-course-builder-3d-mood-and-hybrid.md`](./tasks/TASK-0013-wave6-a2-rowing-launch-sheet-course-builder-3d-mood-and-hybrid.md) |
| `TASK-0014` | Tarea Ola 6 (A3) — Ergonomía Fuerza Pro, Keypad Táctil, 1-Tap Háptico y Badges Plateau | `Done` | [`TASK-0014-wave6-a3-strength-ergonomics-keypad-1tap-and-plateau-badges.md`](./tasks/TASK-0014-wave6-a3-strength-ergonomics-keypad-1tap-and-plateau-badges.md) |
| `TASK-0015` | Tarea Ola 6 (A4) — Sub-tabs en Historial/Perfil y Cockpit de 3 Sensores en Dispositivos | `Done` | [`TASK-0015-wave6-a4-history-profile-tabs-and-sensor-cockpit.md`](./tasks/TASK-0015-wave6-a4-history-profile-tabs-and-sensor-cockpit.md) |
| `TASK-0016` | Tarea Ola 7 — Motores Puros QoL, `QolPreferencesStore` y `FitBudHaptics` | `Done` | [`TASK-0016-wave7-qol-domain-engines-prefs-store-and-haptics.md`](./tasks/TASK-0016-wave7-qol-domain-engines-prefs-store-and-haptics.md) |
| `TASK-0017` | Tarea Ola 7 (B1) — Onboarding 60 s, Resumen Post-Entreno, Recuperación y Sweat Lock 3D | `Done` | [`TASK-0017-wave7-b1-onboarding-post-workout-summary-recovery-and-sweat-lock.md`](./tasks/TASK-0017-wave7-b1-onboarding-post-workout-summary-recovery-and-sweat-lock.md) |
| `TASK-0018` | Tarea Ola 7 (B2) — Swipe + Undo, Superseries, Historial Inline, Volumen y Hápticos Wear | `Done` | [`TASK-0018-wave7-b2-swipe-supersets-inline-history-volume-keys-and-wear-haptics.md`](./tasks/TASK-0018-wave7-b2-swipe-supersets-inline-history-volume-keys-and-wear-haptics.md) |
| `TASK-0019` | Tarea Ola 7 (B3) — Auto-Tema Día, Toggles QoL en Perfil y Estados Vacíos Accionables | `Done` | [`TASK-0019-wave7-b3-auto-daylight-theme-qol-toggles-and-actionable-empty-states.md`](./tasks/TASK-0019-wave7-b3-auto-daylight-theme-qol-toggles-and-actionable-empty-states.md) |
| `TASK-0020` | Tarea Ola 8 (Fase 1) — Tokens Kinetic Ribbon, Google Fonts, Iconografía, Launcher y `thumbRailSide` | `Done` | [`TASK-0020-wave8-f1-tokens-google-fonts-icons-launcher-and-rail-pref.md`](./tasks/TASK-0020-wave8-f1-tokens-google-fonts-icons-launcher-and-rail-pref.md) |
| `TASK-0021` | Tarea Ola 8 (Fase 2) — `KineticThumbRail`, `KineticRibbonScaffold` y Navegación Raíz | `Done` | [`TASK-0021-wave8-f2-kinetic-thumb-rail-scaffold-and-root-navigation.md`](./tasks/TASK-0021-wave8-f2-kinetic-thumb-rail-scaffold-and-root-navigation.md) |
| `TASK-0022` | Tarea Ola 8 (Fase 3) — Home *Readiness Crescent Orb* y Remo 3D *Wings HUD* | `Done` | [`TASK-0022-wave8-f3-home-crescent-readiness-and-rowing-wings-hud.md`](./tasks/TASK-0022-wave8-f3-home-crescent-readiness-and-rowing-wings-hud.md) |
| `TASK-0023` | Tarea Ola 8 (Fase 4) — Ecorché Dual Anterior/Posterior y Fuerza *Split-Horizon* | `Done` | [`TASK-0023-wave8-f4-dual-ecorche-and-strength-split-horizon.md`](./tasks/TASK-0023-wave8-f4-dual-ecorche-and-strength-split-horizon.md) |
| `TASK-0024` | Tarea Ola 8 (Fase 5) — Salud, Escaneo BLE Lineal, Perfil, `ShareCard` y Previews | `Done` | [`TASK-0024-wave8-f5-health-ble-profile-share-card-and-previews.md`](./tasks/TASK-0024-wave8-f5-health-ble-profile-share-card-and-previews.md) |
| `TASK-0025` | Tarea Ola 9 (Fase 1) — Dock Inferior Flotante (Opción A) y Keypad v2 | `Done` | [`TASK-0025-wave9-p1-floating-bottom-dock-and-keypad-v2.md`](./tasks/TASK-0025-wave9-p1-floating-bottom-dock-and-keypad-v2.md) |
| `TASK-0026` | Tarea Ola 9 (Fase 2) — Fuerza en Vivo Colapsable y Tarjetas Limpias | `Done` | [`TASK-0026-wave9-p2-strength-collapsible-stage-and-clean-cards.md`](./tasks/TASK-0026-wave9-p2-strength-collapsible-stage-and-clean-cards.md) |
| `TASK-0027` | Tarea Ola 9 (Fase 3) — Cohesión en Inicio, Entrenar, Salud y Ajustes | `Done` | [`TASK-0027-wave9-p3-home-explore-health-and-settings-cohesion.md`](./tasks/TASK-0027-wave9-p3-home-explore-health-and-settings-cohesion.md) |
| `TASK-0028` | Tarea Ola 9 (Fase 4) — Localización Completa al Español y Limpieza de Enums | `Done` | [`TASK-0028-wave9-p4-full-spanish-localization-and-enum-cleanup.md`](./tasks/TASK-0028-wave9-p4-full-spanish-localization-and-enum-cleanup.md) |
| `TASK-0029` | Tarea Ola 10 (Fase 1) — Tokens Meridian, Primitivos, `MeridianFieldDock` e Icono Adaptativo | `Done` | [`TASK-0029-wave10-p1-meridian-tokens-primitives-and-field-dock.md`](./tasks/TASK-0029-wave10-p1-meridian-tokens-primitives-and-field-dock.md) |
| `TASK-0030` | Tarea Ola 10 (Fase 2) — `01 Inicio` (Altímetro, Pase y Bento) y `02 Entrenar` (Patchbay y Cartuchos) | `Done` | [`TASK-0030-wave10-p2-home-cuaderno-diario-and-entrenar-cartridges.md`](./tasks/TASK-0030-wave10-p2-home-cuaderno-diario-and-entrenar-cartridges.md) |
| `TASK-0031` | Tarea Ola 10 (Fase 3) — Visor Anatómico en Porcelana y `03 Fuerza` con Tambor Rotativo | `Done` | [`TASK-0031-wave10-p3-porcelain-viewfinder-and-strength-rotary-drum.md`](./tasks/TASK-0031-wave10-p3-porcelain-viewfinder-and-strength-rotary-drum.md) |
| `TASK-0032` | Tarea Ola 10 (Fase 4) — `04 Progreso` (Bio-Atlas y Curva Rayada), `Perfil` y `ShareCard` | `Done` | [`TASK-0032-wave10-p4-progreso-bio-atlas-perfil-and-share-card.md`](./tasks/TASK-0032-wave10-p4-progreso-bio-atlas-perfil-and-share-card.md) |
| `TASK-0033` | Tarea Ola 10 (Fase 5) — Cabina `05 Remo 3D` Meridian (HUD 2D sin Rail Lateral) y Hojas 2D | `Done` | [`TASK-0033-wave10-p5-rowing-3d-meridian-cockpit-hud.md`](./tasks/TASK-0033-wave10-p5-rowing-3d-meridian-cockpit-hud.md) |
| `TASK-0034` | Tarea Ola 10 (Fase 6) — Auditoría 100 % Español, Tests Unitarios Meridian y Quality Gates | `Done` | [`TASK-0034-wave10-p6-spanish-audit-unit-tests-and-quality-gates.md`](./tasks/TASK-0034-wave10-p6-spanish-audit-unit-tests-and-quality-gates.md) |
| `TASK-0035` | Tarea Motor 3D v5.0 (1/4) — Limpieza de Activos Huérfanos y Entorno KTX Fiordo | `Done` | [`TASK-0035-3d-assets-cleanup-and-fjord-environment.md`](./tasks/TASK-0035-3d-assets-cleanup-and-fjord-environment.md) |
| `TASK-0036` | Tarea Motor 3D v5.0 (2/4) — 4 Biomas, Cámara Baja, `AgX`, Clima Sutil y Nubes 3D | `Done` | [`TASK-0036-3d-camera-agx-atmosphere-and-clouds.md`](./tasks/TASK-0036-3d-camera-agx-atmosphere-and-clouds.md) |
| `TASK-0037` | Tarea Motor 3D v5.0 (3/4) — Geometría Low-Poly 4 Biomas, Pórtico `KM` y Batching | `Done` | [`TASK-0037-3d-lowpoly-geometry-4biomes-and-batching.md`](./tasks/TASK-0037-3d-lowpoly-geometry-4biomes-and-batching.md) |
| `TASK-0038` | Tarea Motor 3D v5.0 (4/4) — Agua Espejo Recortada, Shaders `.filamat` y Verificación | `Done` | [`TASK-0038-3d-water-shaders-tests-and-quality-gates.md`](./tasks/TASK-0038-3d-water-shaders-tests-and-quality-gates.md) |
| `TASK-0039` | Tarea Pulido (1/4) — Estados de Serie y Anatomía Dual Compacta | `Done` | [`TASK-0039-strength-set-states-and-compact-dual-anatomy.md`](./tasks/TASK-0039-strength-set-states-and-compact-dual-anatomy.md) |
| `TASK-0040` | Tarea Pulido (2/4) — Limpieza de Entrenar, Historial en Rutinas y Meta-Textos | `Done` | [`TASK-0040-entrenar-history-count-and-metatext-cleanup.md`](./tasks/TASK-0040-entrenar-history-count-and-metatext-cleanup.md) |
| `TASK-0041` | Tarea Pulido (3/4) — Animaciones e Icono Retro-Tarjeta Meridian | `Done` | [`TASK-0041-app-animations-and-meridian-retro-card-icon.md`](./tasks/TASK-0041-app-animations-and-meridian-retro-card-icon.md) |
| `TASK-0042` | Tarea Pulido (4/4) — Luz Solar 3D, Sombras PCF, Skybox y Cartel KM al Derecho | `Done` | [`TASK-0042-rowing-3d-sunlight-shadows-skybox-and-signboard-uv.md`](./tasks/TASK-0042-rowing-3d-sunlight-shadows-skybox-and-signboard-uv.md) |
| `TASK-0043` | Tarea Auditoría (1/4) — Purga de Componentes UI Muertos y Toggle del Rail | `Done` | [`TASK-0043-purge-dead-legacy-ui-components-and-rail-toggle.md`](./tasks/TASK-0043-purge-dead-legacy-ui-components-and-rail-toggle.md) |
| `TASK-0044` | Tarea Auditoría (2/4) — Limpieza 3D, Fuerza y Helpers Duplicados | `Done` | [`TASK-0044-clean-3d-engine-dead-code-and-duplicate-helpers.md`](./tasks/TASK-0044-clean-3d-engine-dead-code-and-duplicate-helpers.md) |
| `TASK-0045` | Tarea Auditoría (3/4) — Modularización de `StrengthWorkoutScreen` y `FitBudApp` | `Done` | [`TASK-0045-modularize-fitbud-app-and-strength-screen.md`](./tasks/TASK-0045-modularize-fitbud-app-and-strength-screen.md) |
| `TASK-0046` | Tarea Auditoría (4/4) — Sincronización de Specs UI, `INDEX.md`, `README.md` | `Done` | [`TASK-0046-sync-ui-specs-index-and-readme.md`](./tasks/TASK-0046-sync-ui-specs-index-and-readme.md) |
| `TASK-0047` | Tarea Visual TDD (1/4) — Specs `CHG-0036` / `UI-0005 v5.2.0` y CLI | `Done` | [`TASK-0047-visual-verifier-cli-and-specs.md`](./tasks/TASK-0047-visual-verifier-cli-and-specs.md) |
| `TASK-0048` | Tarea Visual TDD (2/4) — Receta JSON, sRGB→Linear, Shaders y KTX | `Done` | [`TASK-0048-recipe-srgb-linear-shaders-and-ktx.md`](./tasks/TASK-0048-recipe-srgb-linear-shaders-and-ktx.md) |
| `TASK-0049` | Tarea Visual TDD (3/4) — Valle en V, Pórtico, Boyas Mate, Muelles y Sombras | `Done` | [`TASK-0049-valley-portal-buoys-docks-and-shadows.md`](./tasks/TASK-0049-valley-portal-buoys-docks-and-shadows.md) |
| `TASK-0050` | Tarea Visual TDD (4/4) — Modo Snapshot, Bucle Cerrado y Quality Gates | `Done` | [`TASK-0050-snapshot-mode-closed-loop-and-quality-gates.md`](./tasks/TASK-0050-snapshot-mode-closed-loop-and-quality-gates.md) |
| `TASK-0051` | Tarea `CHG-0039` (1/6) — Specs `CHG-0039`, `PLAN-0016` y `PROTO-0004 v1.5.0` | `Done` | [`TASK-0051-chg0039-specs-and-proto0004-v150.md`](./tasks/TASK-0051-chg0039-specs-and-proto0004-v150.md) |
| `TASK-0052` | Tarea `CHG-0039` (2/6) — Descanso Circular y Controles Ergonómicos de Fuerza | `Done` | [`TASK-0052-strength-rest-overlay-and-ergonomic-controls.md`](./tasks/TASK-0052-strength-rest-overlay-and-ergonomic-controls.md) |
| `TASK-0053` | Tarea `CHG-0039` (3/6) — Voces Neuronales Externas para el Coach Virtual | `Done` | [`TASK-0053-external-neural-coach-voices.md`](./tasks/TASK-0053-external-neural-coach-voices.md) |
| `TASK-0054` | Tarea `CHG-0039` (4/6) — Health Connect Bidireccional y Calorías Wear OS | `Done` | [`TASK-0054-bidirectional-health-connect-and-wear-calories.md`](./tasks/TASK-0054-bidirectional-health-connect-and-wear-calories.md) |
| `TASK-0055` | Tarea `CHG-0039` (5/6) — Progreso Coach (Resumen) y Biomarcadores (Cuerpo) | `Done` | [`TASK-0055-progress-coach-summary-and-biomarker-body.md`](./tasks/TASK-0055-progress-coach-summary-and-biomarker-body.md) |
| `TASK-0056` | Tarea `CHG-0039` (6/6) — Pestaña `Equipo` en Perfil e Inventario Completo | `Done` | [`TASK-0056-profile-equipo-tab-and-gear-inventory.md`](./tasks/TASK-0056-profile-equipo-tab-and-gear-inventory.md) |
| `TASK-0057` | Tarea `CHG-0040` (1/4) — Sol Golden-Hour, Cielo, Niebla y Nubes 3D Low-Poly | `Done` | [`TASK-0057-golden-hour-sun-sky-fog-and-3d-clouds.md`](./tasks/TASK-0057-golden-hour-sun-sky-fog-and-3d-clouds.md) |
| `TASK-0058` | Tarea `CHG-0040` (2/4) — Montañas Coherentes, Orilla Mate y Agua con Corredor Solar | `Done` | [`TASK-0058-alpine-terrain-horizon-and-water-sunpath.md`](./tasks/TASK-0058-alpine-terrain-horizon-and-water-sunpath.md) |
| `TASK-0059` | Tarea `CHG-0040` (3/4) — Espadañas de Ribera, Flora Densa y Rim Light en Props | `Done` | [`TASK-0059-shoreline-cattails-flora-and-prop-rimlight.md`](./tasks/TASK-0059-shoreline-cattails-flora-and-prop-rimlight.md) |
| `TASK-0060` | Tarea `CHG-0040` (4/4) — Compilación `matc`, Visual TDD y Quality Gates | `Done` | [`TASK-0060-matc-visual-tdd-and-quality-gates.md`](./tasks/TASK-0060-matc-visual-tdd-and-quality-gates.md) |

---

## 9. Registro de Cambios Activos e Históricos (`Superseded`)

- **Cambios activos (`Approved`):** `CHG-0001`, `CHG-0002`, `CHG-0006`, `CHG-0007`, `CHG-0009`, `CHG-0012`, `CHG-0014`, `CHG-0015`, `CHG-0016`, `CHG-0019`, `CHG-0020`, `CHG-0021`, `CHG-0022`, `CHG-0023`, `CHG-0024`, `CHG-0025`, `CHG-0026`, `CHG-0027`, `CHG-0028`, `CHG-0029`, `CHG-0030`, `CHG-0031`, `CHG-0032`, `CHG-0033`, `CHG-0034`, `CHG-0035`, `CHG-0036`, `CHG-0037`, `CHG-0038`, `CHG-0039`, `CHG-0040` bajo [`specs/changes/`](./changes/).
- **Documentos sustituidos (`Superseded` — solo referencia histórica):**
  - [`SPEC-BLE-IFIT-RES-001`](./protocols/ble-ftms/SPEC-BLE-IFIT-RES-001-proform-ifit-resistance.md) → sustituido por [`PROTO-0002`](./protocols/ble-ftms/PROTO-0002-proform-sport-rl.md)
  - [`UI-0003`](./ui/UI-0003-3d-procedural-rowing-engine-gles20.md) → sustituido por [`UI-0005`](./ui/UI-0005-filament-sceneview-3d-engine.md)
  - Cambios históricos marcados `Superseded`: `CHG-0003`, `CHG-0004`, `CHG-0005`, `CHG-0008`, `CHG-0010`, `CHG-0011`, `CHG-0013`, `CHG-0017`, `CHG-0018`.
