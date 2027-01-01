# [PLAN-0016] Plan Técnico de Ergonomía de Fuerza, Voces Neuronales, Analítica Coach, Health Connect y Equipo

- **ID:** `PLAN-0016`
- **Estado:** `Completed`
- **Fecha:** `2027-01-01`
- **Cambio asociado:** [`CHG-0039`](../changes/CHG-0039-strength-ux-neural-voice-coach-analytics-health-and-gear.md)

## Arquitectura por fases

1. **Fase 1 (`TASK-0051`):** Specs (`CHG-0039`, `PLAN-0016`, `PROTO-0004 v1.5.0`, `INDEX.md`).
2. **Fase 2 (`TASK-0052`):** `MeridianFullScreenRestOverlay`, rediseño ergonómico de `MeridianRotaryWeightDrum`, mejoras de contraste/tamaño en `StrengthSetComponents`, desenfoque de fondo y FC/kcal en vivo en `StrengthWorkoutScreen` / `SplitHorizonStageCard`.
3. **Fase 3 (`TASK-0053`):** Generación de clips neuronales externos en `android/app/src/main/assets/audio_coach/`, `AudioCueCatalog` en `core:domain`, `ExternalNeuralTtsClient` y reproducción multinivel (`MediaPlayer` → Gemini TTS opcional → TTS HD en red) en `AudioCueEngine`.
4. **Fase 4 (`TASK-0054`):** Telemetría continua de FC y calorías en `WearTelemetryEngine` y `FitBudLiveRuntime`, permisos y mapeo `HealthExerciseSegmentMapper`, escritura/lectura bidireccional histórica en `HealthConnectReader`.
5. **Fase 5 (`TASK-0055`):** `CoachAnalyticsCharts` (`MeridianRadarChart`, `MeridianDonutChart`, `MeridianHistogramChart`, `MeridianBiomarkerTrendCard`), `CoachSummaryAnalytics` y `BiomarkerWindowSummary` en `WorkoutHistoryCoordinator`, migración de volumen/tiempo a `Resumen` y biomarcadores a `Cuerpo`.
6. **Fase 6 (`TASK-0056`):** `EquipmentInventoryModels`, persistencia en `AppPreferencesStore`, renombrado a `Equipo`, `EquipmentInventorySection` y retiro de ajustes de barra de `Audio Coach`.
