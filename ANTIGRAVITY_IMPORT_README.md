# FitBud — Paquete SDD Ola 5 (listo para Antigravity)

Este archivo ZIP es un *overlay* diseñado para descomprimirse directamente sobre la raíz del repositorio `FitBud` (donde residen `AGENTS.md`, `specs/`, `android/` y `tools/`).

## Contenido incluido

- `specs/changes/CHG-0026-wave5a-daily-coach-hud-density-hevy-aha-and-plateau.md`
- `specs/changes/CHG-0027-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md`
- `specs/plans/PLAN-0005-wave5a-ux-cohesion-daily-coach-and-strength-flow.md`
- `specs/plans/PLAN-0006-wave5b-hybrid-erg-zone-lock-dynamic-sky-and-challenges.md`
- `specs/tasks/TASK-0008-wave5a-daily-coach-plateau-and-1tap-overload-domain.md`
- `specs/tasks/TASK-0009-wave5a-home-coach-hud-density-and-hevy-aha-ui.md`
- `specs/tasks/TASK-0010-wave5b-hybrid-engine-erg-zone-lock-and-challenges-domain.md`
- `specs/tasks/TASK-0011-wave5b-hybrid-ui-dynamic-sky-3d-and-challenge-cards.md`
- `specs/INDEX.md` *(versión actualizada con `PLAN-0005/0006`, `TASK-0008..0011` y `CHG-0026/0027` en `Draft`, conservando intactas todas las entradas previas)*
- `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json` *(vectores deterministas para Ola 5A y 5B)*
- `.agents/prompts/wave5-import-and-execute.md` *(prompt listo para pegar en Antigravity)*
- `ANTIGRAVITY_IMPORT_README.md` *(esta guía)*

## Pasos de importación

1. Descomprime `FitBud-Wave5-SDD-Pack.zip` en la **raíz de tu repo `FitBud`**, permitiendo sobrescribir `specs/INDEX.md` (o revisa el diff con `git diff specs/INDEX.md`).
2. Verifica la integridad SDD desde PowerShell en la raíz del repo:
   ```powershell
   pwsh -File tools/spec-validator/validate-specs.ps1
   ```
3. Abre `.agents/prompts/wave5-import-and-execute.md`, copia el bloque del prompt y pégalo en Antigravity.

## Notas técnicas verificadas contra el repo

- `CHG-0026` reutiliza la clase real existente `ProgressiveOverloadAdvisor` (`StrengthProTools.kt`), `ReadinessSnapshot` (`ReadinessEngine.kt`) y `MuscleGroupVolumeStat` (`MuscleHeatmapEngine.kt`).
- `CHG-0027` referencia los uniformes reales ya compilados en `android/shaders/sky_clouds.mat` (`zenithColor`, `horizonColor`, `sunGlowColor`, `sunColor`, `sunDir`, `cloudLightColor`, `cloudShadowColor`, `cloudCover`) y `android/shaders/water_pbr.mat` (`deepColor`, `shallowColor`, `foamColor`, `urbanShimmer`).
- Sin enlaces absolutos locales ni etiquetas externas de cita.
