# [TASK-0003] Soporte BLE Banda Pectoral 0x180D y Dominio Ghost Pacer / FTP / CourseBuilder (Ola 2)

- **ID:** `TASK-0003`
- **Spec origen:** [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`DOM-0002`](../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md)
- **Plan origen:** [`PLAN-0002`](../plans/PLAN-0002-wave2-ghost-pacer-ftp-course-builder-and-hrm.md)
- **Estado:** `Todo`

---

## 1. Objetivo atómico

Activar el escaneo y conexión concurrente de bandas pectorales BLE `0x180D` (`PROTO-0001`) con prioridad #1 sobre el reloj en `SensorFusionEngine` (`SPEC-0001` `CA-04`), e implementar `GhostPacerEngine`, `RowingFtpEngine` (`P1–P5`) y `CustomCourseBuilderValidator` en `core/domain`.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/rowing/GhostPacerEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/rowing/RowingFtpEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/rowing/CustomCourseBuilderValidator.kt`
- `android/core/ble/src/main/kotlin/com/fitbud/core/ble/HeartRateStrapClient.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryScreen.kt`

### Fuera de alcance (no tocar)
- `android/feature/workout-history/**`
- `android/wear/**`

---

## 3. Criterios de terminado (Definition of Done)

- [ ] Parser binario `0x180D` independiente de `BluetoothGatt` con tests JVM (`ftms-vectors.json`).
- [ ] `GhostPacerEngine`, `RowingFtpEngine` y `CustomCourseBuilderValidator` 100 % puros en `core/domain`.
- [ ] Cero direcciones MAC en logs de producción (`CONST-0001`).
- [ ] Fixtures `ghost-pacer-and-ftp-vectors.json` verificados por tests unitarios.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/ghost-pacer-and-ftp-vectors.json`, `verification/fixtures/ble-ftms/ftms-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat :core:domain:test :core:ble:test :feature:device-discovery:test ktlintCheck detekt --no-daemon`
