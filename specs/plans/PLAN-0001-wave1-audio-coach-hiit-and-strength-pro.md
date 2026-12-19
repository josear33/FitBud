# [PLAN-0001] Plan Técnico Ola 1 — HIIT/Circuitos, Audio Coach y Herramientas Pro de Fuerza

- **ID:** `PLAN-0001`
- **Spec origen:** [`CHG-0020`](../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Traducir los requisitos de Ola 1 a componentes puros JVM en `android/core/domain` (calculadora de discos, generador de calentamiento, swap de ejercicios, sobrecarga progresiva, máquina de estados HIIT y eventos `AudioCueEvent`) y orquestarlos en `android/feature/strength-workout` + `android/core/ui` + `android/core/data`, añadiendo un motor de audio no bloqueante (`AudioCueEngine`) con `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `strength/PlateCalculatorEngine.kt`, `WarmupSetGenerator.kt`, `ExerciseSwapEngine.kt`, `ProgressiveOverloadAdvisor.kt`, `hiit/HiitIntervalEngine.kt` | `Nuevo` | Lógica pura determinista sin dependencias Android (`DOM-0003`). |
| `android/core/data` | `preferences/AppPreferencesStore.kt`, `db/FitBudEntities.kt` | `Modificar` | Persistir `PlateInventory`, `BarbellProfile`, `AudioCoachPreferences`, `ExerciseNoteScope` y `HiitIntervalActivity`. |
| `android/core/ui` | `components/CompactWorkoutKeypad.kt`, `components/PlateCalculatorSheet.kt` | `Nuevo` | Componentes compartidos *Volt & Obsidian* con hitbox `>= 48–56 dp` (`UI-0002`). |
| `android/app` | `audio/AudioCueEngine.kt` | `Nuevo` | Gestión de `AudioManager` (*music ducking*), tonos `3-2-1`, TTS y háptica en sesión activa. |
| `android/feature/strength-workout` | `StrengthWorkoutScreen.kt`, `StrengthSessionCoordinator.kt`, `HiitTimerScreen.kt` | `Modificar` / `Nuevo` | Teclado compacto, Swap/Warmup/Notas 3 niveles en vivo y modo HIIT a pantalla completa. |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: extensión compatible de `history-export-v1.schema.json` cuando se añada exportación detallada de fases `HIIT`.
- Protocolos en `specs/protocols/` implicados: sincronización futura de eventos de temporizador vía `PROTO-0003` (`v2.0.0`).

---

## 4. Secuencia de implementación

1. Implementar tipos y motores puros en `android/core/domain` + tests unitarios contra `verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json` (`TASK-0001`).
2. Extender `AppPreferencesStore` y persistencia de notas fijadas/equipo en `android/core/data`.
3. Implementar `AudioCueEngine` con `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` y modo de teclado compacto + HIIT fullscreen (`TASK-0002`).

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Bloqueo del hilo de UI al inicializar `TextToSpeech` en Android — **Mitigación:** Inicialización asíncrona previa con fallback inmediato a pitidos cortos (`ToneGenerator` / audio WAV corto) y háptica si TTS no está listo.
- **Riesgo:** Regresión en accesibilidad de teclado compacto en pantallas pequeñas — **Mitigación:** Mantener área mínima `48.dp` (`56.dp` en botones críticos) y `@Preview` en `360×640dp` (`UI-0002`).

---

## 6. Estrategia de verificación

- Tests unitarios y de dominio (`core/domain`): validar `PlateCalculatorEngine`, `WarmupSetGenerator`, `ProgressiveOverloadAdvisor` y `HiitIntervalEngine` contra `plate-calculator-and-overload-vectors.json`.
- Quality Gates en `android/`: `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
