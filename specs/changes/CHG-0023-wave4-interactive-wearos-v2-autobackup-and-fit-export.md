# [CHG-0023] Ola 4 — Wear OS Interactivo v2, Backup Automático Semanal y Exportación .tcx/.fit

- **ID:** `CHG-0023`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`CONT-WEAR-002`](../contracts/wearos-telemetry-v2.schema.json), [`PLAN-0004`](../plans/PLAN-0004-wave4-interactive-wearos-v2-and-portability.md)

---

## 1. Contexto y objetivo

Transformar el **Google Pixel Watch** (`android/wear`) de transmisor pasivo de pulso a un **compañero interactivo bidireccional** durante series de fuerza, intervalos HIIT y bloques de remo, y garantizar la portabilidad completa de datos sin fricción manual mediante copias programadas y exportación estándar de cardio.

---

## 2. Resumen del cambio

1. **Compañero Interactivo Wear OS (`PROTO-0003` `v2.0.0` + `CONT-WEAR-002`):**
   - **Fuerza en muñeca:** recepción en vivo de ejercicio activo, peso/reps objetivo y acción de completar serie (`CompleteSetAction`) directamente desde el reloj.
   - **Temporizador háptico bidireccional:** vibración al finalizar descanso en fuerza o `5 s` antes de cambiar de bloque/intervalo en remo/HIIT, con botones `+15 s` y `Saltar` en pantalla del reloj (`AdjustRestTimerAction`).
   - **Acceso rápido (`FitBudQuickTile`):** Tile Wear OS mostrando racha semanal y lanzamiento inmediato de sesión.
   - Retrocompatibilidad estricta con el contrato `v1` (`wearos-telemetry-v1.schema.json`) manteniendo límite `< 100 KB` de `MessageClient`.
2. **Backup Automático Periódico (`WorkManager`):**
   - Copia de seguridad semanal desatendida (`FitBudAiWorkoutExportV1`) hacia la carpeta SAF persistida (`driveFolderUri`) o Google Drive OAuth activo en `PROTO-0004`, respetando restricciones de batería/almacenamiento y con cola de reintento offline.
3. **Exportación Estándar `.tcx` y `.fit` (`SPEC-0004`):**
   - Exportación bajo demanda por sesión cardio/remo mediante Android SAF (`CreateDocument`) en formatos interoperables TCX (XML Garmin Training Center) y FIT binario para importar manualmente en Strava, Intervals.icu o Garmin Connect manteniendo el principio Local-First.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** una sesión de fuerza activa emparejada con Pixel Watch en protocolo `v2`,
  - **When** el usuario pulsa `✓ Completar serie` en el reloj,
  - **Then** el teléfono recibe `CompleteSetAction` sobre `/fitbud/v2/workout/action`, marca la serie en Room y devuelve el nuevo `RestTimerEvent` al reloj en `< 500 ms`.
- **CA-CHG-02:**
  - **Given** una sesión de remo de `2000 m` con muestras de distancia, velocidad, potencia, cadencia y FC,
  - **When** el usuario solicita exportar en `.tcx` mediante SAF,
  - **Then** se genera un XML TCX válido con trackpoints cronológicos UTC y totales coincidentes con `SessionSummary`.
