# [PLAN-0008] Plan Técnico Ola 7 — Plan B: Calidad de Vida (QoL), Hápticos y Fricción Cero

- **ID:** `PLAN-0008`
- **Spec origen:** [`CHG-0029`](../changes/CHG-0029-wave7-plan-b-qol-usability-and-ergonomics.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Se implementa el Plan B en 4 tareas atómicas secuenciales respetando la jerarquía de módulos (`core/domain` puro JVM → `core/data` & `core/ui` → `feature/*` → `app` & `wear`).

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `qol/QolEngines.kt`, `qol/QolEnginesTest.kt` | Nuevo | `SupersetFocusEngine`, `DaylightThemeResolver`, `SessionRecoveryEvaluator`. |
| `android/core/data` | `preferences/QolPreferencesStore.kt` | Nuevo | Persistencia local de onboarding, toggles QoL, preferencias por ejercicio y borrador de sesión. |
| `android/core/ui` | `components/FitBudHaptics.kt` | Nuevo | Vocabulario háptico unificado para Compose. |
| `android/app` | `OnboardingFlowDialog.kt`, `WorkoutSummarySheet.kt`, `FitBudApp.kt`, `MainActivity.kt`, `runtime/FitBudLiveRuntime.kt` | Nuevo / Modificar | Onboarding, Resumen celebratorio, Recuperación, Volumen físico y Tema Día automático. |
| `android/feature/rowing-workout` | `Rowing3DHud.kt` | Modificar | *Sweat Lock* por pulsación larga. |
| `android/feature/strength-workout` | `StrengthSessionCoordinator.kt`, `StrengthWorkoutScreen.kt` | Modificar | *Swipe* con *Undo*, superseries con auto-scroll, historial rápido inline. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt` | Modificar | Estado vacío accionable. |
| `android/feature/device-discovery` | `UserProfileScreen.kt`, `DeviceDiscoveryScreen.kt` | Modificar | Toggles QoL y estado vacío accionable. |
| `android/wear` | `WearMainActivity.kt` | Modificar | Hápticos diferenciados (`VibrationEffect.createWaveform`). |

---

## 3. Cambios en contratos y esquemas

- Sin cambios de esquema JSON en `specs/contracts/` ni migraciones Room obligatorias (`QolPreferencesStore` usa `SharedPreferences` dedicado aislado de `AppPreferencesStore`).

---

## 4. Secuencia de implementación

1. `TASK-0016` — Motores puros `QolEngines.kt`, `QolPreferencesStore.kt`, `FitBudHaptics.kt` y tests unitarios.
2. `TASK-0017` — B1: `OnboardingFlowDialog`, `WorkoutSummarySheet`, recuperación de sesión y *Sweat Lock* 3D.
3. `TASK-0018` — B2: *Swipe* + *Undo*, superseries con auto-avance, historial rápido inline, botones de volumen y hápticos Wear OS.
4. `TASK-0019` — B3: Auto-Tema Día, toggles QoL en Perfil y estados vacíos accionables.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Límites de `detekt` (`TooManyFunctions`, `LongMethod`, `LongParameterList`) en `FitBudLiveRuntime.kt`, `StrengthSessionCoordinator.kt` y `UserProfileScreen.kt`. — **Mitigación:** Extraer helpers top-level y sub-composables pequeños (`<= 60` líneas).
- **Riesgo:** Conflictos de gesto horizontal *swipe* con el scroll vertical de `LazyColumn`. — **Mitigación:** Usar `detectHorizontalDragGestures` con umbral de disparo claro (`>= 96f` px) y reseteo suave al cancelar.

---

## 6. Estrategia de verificación

- Gate Gradle tras cada tarea: `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon` (y `:wear:assembleDebug` en `TASK-0018` y `TASK-0019`).
- Validador SDD tras cada tarea: `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1`.
