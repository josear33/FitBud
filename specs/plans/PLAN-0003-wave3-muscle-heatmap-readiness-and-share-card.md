# [PLAN-0003] Plan Técnico Ola 3 — Mapa Anatómico Muscular, Readiness, Tendencias y Share Card

- **ID:** `PLAN-0003`
- **Spec origen:** [`CHG-0022`](../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md), [`CHG-0025`](../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`DOM-0001`](../domain/canonical-domain-model.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Explotar el histórico relacional local de `FitBudDatabase` (`StrengthSetLogEntity`, `WorkoutSessionEntity`, `BodyMeasurementEntryEntity`) y `HealthConnectDailySnapshot` para derivar en `core/domain` el reparto de volumen muscular (`MuscleVolumeDistribution` 1.0/0.5), fatiga `24–48 h` y `ReadinessSnapshot` (`0..100`), renderizándolos en `workout-history`, `Inicio` y una tarjeta PNG generada 100 % en dispositivo.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `analytics/MuscleHeatmapEngine.kt`, `analytics/ReadinessEngine.kt` | `Nuevo` | Ponderación `1.0`/`0.5` por músculo, fatiga `< 48 h` y score `ReadinessSnapshot` ACWR. |
| `android/core/ui` | `components/MuscleHeatmapCanvas.kt`, `components/ReadinessBadgeCard.kt` | `Nuevo` | Silueta frontal/posterior vectorial *Volt & Obsidian* y tarjeta diaria. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt`, `ShareCardBitmapRenderer.kt` | `Modificar` / `Nuevo` | Gráficas de `BodyMeasurementEntry`, comparativa de periodos y generador PNG para Android Share Sheet. |
| `android/app` | `TrainHubScreen.kt` | `Modificar` | Integrar `ReadinessSnapshot` en **Inicio** y alimentar `AiRecommendationEngine`. |

---

## 3. Cambios en contratos y esquemas

- Contratos/Protocolos referenciados: [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md) (`HealthConnectDailySnapshot`), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md).

---

## 4. Secuencia de implementación

1. Implementar `MuscleHeatmapEngine` y `ReadinessEngine` en `android/core/domain` con cobertura contra fixtures (`TASK-0005`).
2. Construir `MuscleHeatmapCanvas`, tendencias corporales de `BodyMeasurementEntry` y renderizador PNG off-screen con `FileProvider` para compartir sin subir datos a la nube (`TASK-0005`).
3. Reparar Google Sign-In, ampliar Health Connect (`READ_HEIGHT`/`READ_BODY_FAT` + ventanas ampliadas + hidratación), propagar vitales en vivo del reloj Wear OS a `Perfil`, y añadir cuentas atrás/frases motivacionales de fuerza + 4 voces joviales (`TASK-0007`).

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Fuga de PII o datos privados al compartir tarjeta PNG — **Mitigación:** Mostrar únicamente nombre de sesión, métricas del entreno, PRs y mapa muscular sin correo ni ubicación.
- **Riesgo:** Usuarios sin Health Connect — **Mitigación:** Calcular `ReadinessSnapshot` deterministamente usando solo carga aguda `7 d` vs crónica `28 d` cuando no haya HRV/sueño.

---

## 6. Estrategia de verificación

- Tests unitarios en `core/domain` validando ponderación muscular (`MUSCLE-WEIGHTING-01`) y readiness (`READINESS-LOCAL-01`) en `plate-calculator-and-overload-vectors.json`.
- Quality Gates Kotlin/Compose (`ktlintCheck detekt test :app:assembleDebug`).
