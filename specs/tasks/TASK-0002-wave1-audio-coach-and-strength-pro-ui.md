# [TASK-0002] Audio Coach (Music Ducking), Temporizador HIIT Fullscreen y UI Fuerza Pro (Ola 1)

- **ID:** `TASK-0002`
- **Spec origen:** [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md)
- **Plan origen:** [`PLAN-0001`](../plans/PLAN-0001-wave1-audio-coach-hiit-and-strength-pro.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar `AudioCueEngine` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, tonos `3-2-1`, TTS opcional y háptica), los composables `CompactWorkoutKeypad` / `PlateCalculatorSheet`, el flujo Swap/Warmup/Notas 3 niveles en `strength-workout` y el modo HIIT pantalla completa (`CA-04`, `CA-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/app/src/main/kotlin/com/fitbud/app/audio/AudioCueEngine.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/CompactWorkoutKeypad.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/PlateCalculatorSheet.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/HiitTimerScreen.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/**`
- `android/feature/rowing-workout/engine3d/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Hitbox mínima `>= 48.dp` (`>= 56.dp` en botones críticos) y tokens `FitBudColors`/`FitBudDimens` (`UI-0002`).
- [x] `AudioCueEngine` libera el foco de audio tras cada señal sin pausar Spotify/YouTube Music.
- [x] Temporizador HIIT legible a `2–3 m` respetando `WindowInsets.safeDrawing`.
- [x] Quality Gates Kotlin/Compose en verde.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
