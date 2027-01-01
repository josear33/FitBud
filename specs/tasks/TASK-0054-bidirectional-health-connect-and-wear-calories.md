# [TASK-0054] Health Connect Bidireccional y Telemetría en Vivo desde Wear OS

- **ID:** `TASK-0054`
- **Plan:** [`PLAN-0016`](../plans/PLAN-0016-strength-ux-neural-voice-analytics-health-gear.md)
- **Estado:** `Done`

## Definición de Hecho (DoD)
- [x] Emisión en vivo de FC y calorías desde `WearTelemetryEngine` y mapeo de modalidad (`ROWING_MACHINE` / `STRENGTH_TRAINING`).
- [x] `HealthExerciseSegmentMapper`, permisos en `AndroidManifest.xml`, escritura enriquecida de sesiones y vitales, y lectura histórica de biomarcadores (`365 d`).
- [x] `liveCaloriesKcal` visible durante fuerza y preferido sobre la fórmula estimada al guardar la sesión.
