# [TASK-0031] Ola 10 (Fase 3) — Visor Anatómico en Porcelana y 03 Fuerza con Tambor Rotativo Acoplado

- **ID:** `TASK-0031`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Evolucionar `MuscleHeatmapCanvas.kt` al acabado escultórico en **porcelana marfil sobre escenario `#FFFFFF` con retículas de visor** (modo dual completo y modo busto compacto), crear el controlador inferior 100 % opaco `MeridianRotaryWeightDrum.kt` con tira de descanso integrada, y rediseñar `StrengthWorkoutScreen.kt` bajo el formato reglado de **FitBud Meridian** (`RF-MER-08`, `CA-MER-04`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MuscleHeatmapCanvas.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianRotaryWeightDrum.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/CompactWorkoutKeypad.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthSplitHorizonStage.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthProSheets.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/HiitTimerScreen.kt`

### Fuera de alcance (no tocar)
- `android/core/domain/**`, `android/core/ble/**`, `android/core/wearable/**`
- `android/feature/rowing-workout/**`, `android/shaders/**`, `android/app/src/main/assets/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `MuscleHeatmapCanvas.kt` renderiza la anatomía en acabado porcelana marfil de alto contraste sobre `#FFFFFF` dentro de `MeridianViewfinderBox` (`⌜ ⌝ ⌞ ⌟`), iluminando grupos activos en `signalPersimmon` / `glacierFjord` y ofreciendo variante compacta de busto para `03 · FUERZA`.
- [x] `StrengthWorkoutScreen.kt` muestra cabecera con tecla `<`, `EJERCICIO X DE N`, cronómetro `pineInk` + LED `electricLichen`, tecla `FIN`, barra de progreso segmentada por bloques, cabezal partido Pino/Porcelana (colapsable), libro reglado de series (`SER | ANTERIOR | KG | REPS | OK`) con sellos `+KG`/PR inline y módulo `SIGUIENTE + 1RM EST.`.
- [x] `MeridianRotaryWeightDrum.kt` es 100 % opaco, integra en su borde superior la tira `DESCANSO MM:SS` (`-15S / +15S / SALTAR ⏭`), permite ajuste continuo con ticks hápticos (`0,5 kg` / `1 lb`) **y** entrada numérica exacta al tocar la cifra, gestiona ejercicios de peso corporal sin falsos PR y respeta `navigationBarsPadding()`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat :core:ui:testDebugUnitTest :feature:strength-workout:testDebugUnitTest ktlintCheck detekt --no-daemon`
