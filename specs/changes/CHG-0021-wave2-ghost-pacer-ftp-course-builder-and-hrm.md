# [CHG-0021] Ola 2 — Ghost Pacer 3D, Tests FTP de Remo, Editor de Intervalos y Banda HRM 0x180D

- **ID:** `CHG-0021`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0002`](../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`PLAN-0002`](../plans/PLAN-0002-wave2-ghost-pacer-ftp-course-builder-and-hrm.md)

---

## 1. Contexto y objetivo

Elevar la experiencia de remo en vivo (`SPEC-0002` + `UI-0005`) al nivel de plataformas especializadas (**EXR**, **Concept2 ErgData**) habilitando competición contra liebre virtual 3D, calibración fisiológica de potencia/ritmo, creación manual de recorridos por intervalos y lectura de bandas pectorales BLE de alta precisión durante el remo.

---

## 2. Resumen del cambio

1. **Liebre Virtual / Bote Fantasma 3D (`GhostPacerEngine` + `UI-0005` §7):**
   - Modos seleccionables antes o al iniciar recorrido: `OFF`, `PERSONAL_BEST` (mejor sesión previa en ese recorrido), `LAST_SESSION` y `TARGET_PACE_500M` (ritmo objetivo manual).
   - Cálculo determinista en `core/domain` de `GhostPacerState(ghostDistanceMeters, deltaMeters, isAhead)` y renderizado sin asignaciones por frame en carril paralelo (`offsetX = +4.5 m`), acompañado de una píldora delta compacta en el HUD (`+12 m` en Volt / `-6 m` en Alerta).
2. **Tests FTP / 2000 m y Zonas de Potencia (`RowingFtpProfile`, `P1–P5`):**
   - Recorridos dedicados de evaluación (**Test 2000 m** y **Ramp Test 15 min**) que derivan `ftpWatts` y `thresholdPaceSecPer500m`, generando 5 zonas `PowerZone` (`P1 Recovery .. P5 Anaerobic`) para escalar la intensidad de entrenamientos y mostrar la zona activa.
3. **Editor Visual de Recorridos de Remo (`CourseBuilder`):**
   - Constructor visual en `Explorar` para diseñar sesiones estructuradas por distancia o tiempo (pirámides, `8 × 500 m`, bloques mixtos), configurando intensidad/resistencia, cadencia `spm` y bioma 3D, validado por `CustomCourseBuilderValidator` y persistido en `AppPreferencesStore`.
4. **Activación de Bandas Pectorales BLE HRM `0x180D` (`SPEC-0001` + `PROTO-0001` + `DOM-0002`):**
   - Paso a alcance activo de `DeviceCategory.SENSOR_HEART_RATE_STRAP` conectándose en paralelo con máquinas FTMS/ProForm, aplicando la prioridad #1 de `DOM-0002` §2.1 sobre el sensor óptico de muñeca Wear OS durante sesiones de remo de alta tensión en antebrazo.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01:**
  - **Given** un `GhostPacerConfig(mode = TARGET_PACE_500M, targetPaceSecPer500m = 120.0)` y el atleta cubriendo `600 m` en `120 s` frente a `500 m` de la liebre (`4.166 m/s`),
  - **When** `GhostPacerEngine` evalúa la instantánea en `t = 120 s`,
  - **Then** informa `isAhead = true` y `deltaMeters = +100.0 m`.
- **CA-CHG-02:**
  - **Given** una ProForm Sport RL, un Pixel Watch y una banda pectoral BLE `0x180D` conectados simultáneamente con muestras `FRESH`,
  - **When** `SensorFusionEngine` resuelve `HEART_RATE`,
  - **Then** selecciona la banda pectoral (`SENSOR_HEART_RATE_STRAP`) conforme a `DOM-0002` y conmuta automáticamente al Pixel Watch si la banda entra en `STALE`.
