# [CHG-0022] Ola 3 — Mapa Anatómico Muscular, Índice de Preparación, Tendencias Corporales y Tarjeta Compartible

- **ID:** `CHG-0022`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`PLAN-0003`](../plans/PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md)

---

## 1. Contexto y objetivo

Convertir los datos longitudinales ya almacenados en `FitBudDatabase` (series de fuerza, zonas de pulso en remo, `BodyMeasurementEntry` y `HealthConnectDailySnapshot`) en **analíticas accionables** de recuperación, equilibrio muscular y progreso corporal sin necesidad de suscripciones ni servidores propios.

---

## 2. Resumen del cambio

1. **Mapa Anatómico Muscular y Fatiga (`MuscleHeatmap` / `MuscleVolumeDistribution`):**
   - Cálculo de series ponderadas por grupo muscular en ventanas `1S`, `1M`, `3M`, `1A` (`1.0` por serie en músculo primario, `0.5` en músculos secundarios, excluyendo `WARMUP`).
   - Representación visual SVG/Canvas frontal y posterior en Compose sobre escala cromática Obsidian → Volt, destacando desbalances empuje/tracción y estado de recuperación en las últimas `24–48 h` (`FRESH`, `RECOVERING`, `FATIGUED`).
2. **Índice de Preparación (*Readiness*) y Carga Aguda/Crónica (`ReadinessSnapshot`):**
   - Motor determinista (`0..100`) en `core/domain` combinando `HealthConnectDailySnapshot` (HRV RMSSD, sueño y FC reposo respecto a línea base propia) con la relación de carga aguda (`7 d`) vs crónica (`28 d`) (`acwr`).
   - Tarjeta diaria compacta en **Inicio** que además alimenta las recomendaciones inteligentes de `AiRecommendationEngine` sin exponer PII.
3. **Gráficas de Evolución Corporal y Comparativa de Periodos:**
   - Explotación visual del histórico temporal `BodyMeasurementEntry` (`peso`, `% grasa`, cintura, bíceps, pecho, muslo) en `Historial` / `Perfil`, junto con delta porcentual frente al periodo previo (`Periodo actual vs anterior`).
4. **Tarjeta Compartible Local-First (*Workout Share Card*):**
   - Generación on-device de una lámina PNG estilizada *Volt & Obsidian* al completar un entreno o récord (`título`, fecha, métricas clave, badges `PR` y silueta muscular activada) compartible vía `Intent.ACTION_SEND` de Android.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** `3` series `NORMAL` de *Press de banca* (`CHEST` primario, `TRICEPS` + `SHOULDERS` secundarios) y `2` series `WARMUP`,
  - **When** `MuscleVolumeDistribution` computa la ventana `1S`,
  - **Then** asigna `3.0` a `CHEST`, `1.5` a `TRICEPS`, `1.5` a `SHOULDERS` y `0.0` por las series de calentamiento.
- **CA-CHG-02:**
  - **Given** un atleta sin datos de Health Connect conectados,
  - **When** se calcula `ReadinessSnapshot` con sus últimos `28` días de entrenamientos locales,
  - **Then** el sistema estima un índice válido `0..100` basado en carga aguda/crónica sin fallo ni valores `NaN`.
