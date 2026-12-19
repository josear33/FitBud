# [TASK-0005] Mapa Anatómico Muscular, Readiness, Tendencias Corporales y Share Card PNG (Ola 3)

- **ID:** `TASK-0005`
- **Spec origen:** [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`DOM-0001`](../domain/canonical-domain-model.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md)
- **Plan origen:** [`PLAN-0003`](../plans/PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar `MuscleHeatmapEngine`, `ReadinessEngine`, la silueta anatómica `MuscleHeatmapCanvas`, las gráficas de evolución corporal sobre `BodyMeasurementEntry` y el renderizador local PNG *Volt & Obsidian* vía Share Sheet (`SPEC-0004` `CA-05`).

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/analytics/MuscleHeatmapEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/analytics/ReadinessEngine.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MuscleHeatmapCanvas.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/ShareCardBitmapRenderer.kt`
- `android/feature/workout-history/src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`

### Fuera de alcance (no tocar)
- `android/core/ble/**`
- `android/feature/rowing-workout/engine3d/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Ponderación `1.0` primario / `0.5` secundario excluyendo `WARMUP`, y fatiga `< 48 h`.
- [x] `ReadinessSnapshot` funciona al 100 % tanto con `HealthConnectDailySnapshot` como solo con carga local `7d/28d`.
- [x] Tarjeta PNG compartida localmente vía `FileProvider` sin subir datos ni exponer PII.
- [x] Tests unitarios pasando contra `plate-calculator-and-overload-vectors.json`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/plate-calculator-and-overload-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
