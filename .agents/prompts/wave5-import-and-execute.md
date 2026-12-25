# Prompt listo para pegar en Antigravity — FitBud (Cierre Olas 2/4 + Ola 5)

Copia y pega el siguiente bloque directamente en tu sesión de Antigravity con el workspace raíz de `FitBud` abierto:

```text
Actúa como ingeniero principal Android/Kotlin/Jetpack Compose y arquitecto SDD en este repositorio (`FitBud`).

Antes de editar ningún archivo, lee estrictamente en este orden:
1. `AGENTS.md` (reglas `Spec-as-Source` y jerarquía de verdad).
2. `specs/constitution.md`.
3. `.agents/rules/kotlin-compose-quality-and-style.md` (`ktlint` <= 120 chars, `detekt` `maxIssues: 0`, tokens reales `FitBudColors`/`FitBudDimens`/`FitBudIcons`, sin puntos `.` en nombres de test entre backticks).
4. `specs/INDEX.md`.
5. Los nuevos archivos de Ola 5 importados:
   - `specs/changes/CHG-0026-wave5a-daily-coach-hud-density-hevy-aha-and-plateau.md`
   - `specs/changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md`
   - `specs/plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md`
   - `specs/plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md`
   - `specs/tasks/TASK-0008-*` a `TASK-0011-*`
   - `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`

Objetivo y protocolo de ejecución paso a paso:

FASE 0 — Validación SDD inicial
- Ejecuta `pwsh -File tools/spec-validator/validate-specs.ps1` y confirma 0 errores.
- No modifiques `specs/constitution.md` ni ningún ADR `Accepted`.
- Pide confirmación explícita antes de cambiar `CHG-0026`, `CHG-0027`, `PLAN-0005` y `PLAN-0006` de `Draft` a `Approved` (salvo que te autorice a aprobarlos ya).

FASE 1 — Cerrar Ola 2 pendiente (base para ERG Zone Lock)
- Implementa `TASK-0003` (banda HRM BLE `0x180D` + dominio Ghost Pacer / FTP / CourseBuilder) y `TASK-0004` (Ghost Pacer 3D, CourseBuilder y FTP UI).
- Actualiza sus estados a `Done` en sus archivos y en `specs/INDEX.md` tras pasar los gates.

FASE 2 — Cerrar Ola 4 pendiente (base para Híbridos con hápticos)
- Implementa `TASK-0006` (Wear OS Interactivo `v2`, Tile, backup semanal WorkManager y exportación `.tcx`/`.fit`).
- Actualiza su estado a `Done` en su archivo y en `specs/INDEX.md` tras pasar los gates.

FASE 3 — Ejecutar Ola 5A (`CHG-0026` / `PLAN-0005`)
- `TASK-0008`: `DailyCoachEngine`, `PlateauDeloadEngine`, `computeOneTapOverload` reutilizando `ProgressiveOverloadAdvisor` en `StrengthProTools.kt`, `HudDensityMode` en `AppPreferencesStore` y tests deterministas contra `wave5-daily-coach-and-hybrid-vectors.json`.
- `TASK-0009`: `HomeDailyCoachCard.kt` (extraído de `FitBudApp.kt`), selector de densidad `IMMERSIVE / STANDARD / PRO` en `Rowing3DHud.kt`, fila Ghost Previous Set + 1-Tap en `StrengthWorkoutScreen.kt` y `HevyImportAhaModal.kt`.

FASE 4 — Ejecutar Ola 5B (`CHG-0027` / `PLAN-0006`)
- `TASK-0010`: `ErgZoneLockController`, `HybridWorkoutEngine` y `SeasonChallengeEngine` en `core/domain` + tests deterministas contra `wave5-daily-coach-and-hybrid-vectors.json`.
- `TASK-0011`: `DynamicSkyMoodController.kt` (interpolando uniformes existentes de `sky_clouds.mat` y `water_pbr.mat` sin asignaciones por frame), conexión en `HorizonAndSkyController.kt` / `FilamentWorldController.kt` / `RowingSessionCoordinator.kt`, orquestación híbrida en `FitBudLiveRuntime.kt` y `SeasonChallengesScreen.kt` reutilizando `ShareCardBitmapRenderer`.

Reglas estrictas en cada tarea:
- Código Kotlin, identificadores, comentarios, tests y commits en inglés; docs/specs en español.
- Cero dependencias Android en `core/domain` y cero dependencias horizontales entre módulos `feature/*`.
- Respeta exactamente los archivos permitidos y la sección "Fuera de alcance" de cada `TASK-XXXX`.
- No loguees PII ni lecturas biométricas crudas.
- Al terminar CADA tarea ejecuta desde `android/`:
  `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
  y desde la raíz:
  `pwsh -File tools/spec-validator/validate-specs.ps1`
- Avanza de una fase a la siguiente solo cuando el build, tests, `ktlintCheck`, `detekt` y el validador SDD pasen con 0 errores. Empieza ahora ejecutando la FASE 0 y reportando el plan breve antes de escribir código.
```
