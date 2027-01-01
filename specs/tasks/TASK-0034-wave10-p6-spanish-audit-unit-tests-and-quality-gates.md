# [TASK-0034] Ola 10 (Fase 6) — Auditoría 100 % Español, Tests Unitarios Meridian y Quality Gates Finales

- **ID:** `TASK-0034`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Completar la verificación integral de la Ola 10 (**FitBud Meridian**): auditar que no quede ningún enum técnico crudo ni cadena en inglés en las pantallas rediseñadas, añadir tests unitarios JVM deterministas para la matemática del tambor rotativo `MeridianRotaryWeightDrum` y formateadores *Meridian*, promover `CHG-0032` / `UI-0007` / `PLAN-0011` / `TASK-0029..0034` a sus estados de cierre y superar todos los Quality Gates (`validate-specs.ps1`, `ktlint`, `detekt`, tests unitarios y ensamblado `:app` + `:wear`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/FitBudDisplayLabels.kt`
- `android/core/ui/src/test/kotlin/com/fitbud/core/ui/MeridianDesignSystemTest.kt`
- `specs/changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md`
- `specs/ui/UI-0007-meridian-alpine-field-os-design-system.md`
- `specs/plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md`
- `specs/tasks/TASK-0029-*.md` .. `specs/tasks/TASK-0034-*.md`
- `specs/INDEX.md`

### Fuera de alcance (no tocar)
- `specs/constitution.md`, `specs/architecture/adr/**`
- `android/core/domain/**`, `android/core/ble/**`, `android/core/wearable/**`
- `android/feature/rowing-workout/**/engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `android/shaders/**`, `android/app/src/main/assets/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `MeridianDesignSystemTest.kt` verifica cuantización de `0,5 kg` / `1 lb` en el tambor rotativo, ratios de contraste WCAG AA de los pares principales `Meridian`, muestreo normalizado de curva de palada y ausencia de etiquetas crudas en `FitBudDisplayLabels`.
- [x] Cero ocurrencias visibles de `.name` de enums (`STRENGTH`, `ROWING`, `UPPER_BACK`, `MACHINE`) o textos placeholder/debug en la UI.
- [x] `validate-specs.ps1` reporta `0` errores y `0` advertencias.
- [x] Build completo en verde (`ktlintFormat`, `test`, `ktlintCheck`, `detekt`, `:app:assembleDebug`, `:wear:assembleDebug`).

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** Todos los fixtures vigentes en `verification/fixtures/` validados por `validate-specs.ps1`.
- **Comandos de verificación:**
  - `powershell -ExecutionPolicy Bypass -File .\tools\spec-validator\validate-specs.ps1`
  - `.\gradlew.bat ktlintFormat`
  - `.\gradlew.bat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`
