# [PLAN-0002] Plan Técnico Ola 2 — Ghost Pacer 3D, FTP de Remo, Editor de Intervalos y Banda HRM 0x180D

- **ID:** `PLAN-0002`
- **Spec origen:** [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Completar el stack deportivo avanzado de FitBud integrando el soporte BLE activo de bandas pectorales `0x180D` (`core/ble` + `device-discovery`), el motor puro de liebre virtual (`GhostPacerEngine`), calibración de potencia (`RowingFtpProfile`, zonas `P1–P5`) y constructor visual de intervalos (`CourseBuilder` + `CustomCourseBuilderValidator`) junto al renderizado sin GC de bote fantasma en `FilamentWorldController`.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `rowing/GhostPacerEngine.kt`, `rowing/RowingFtpEngine.kt`, `rowing/CustomCourseBuilderValidator.kt` | `Nuevo` | Cálculo de delta frente a liebre, FTP `2000m`/Ramp y validación de bloques. |
| `android/core/ble` | `FitnessMachineBleClient.kt`, `HeartRateStrapClient.kt` | `Modificar` / `Nuevo` | Descubrimiento y suscripción concurrente a perfil estándar `0x180D` (`PROTO-0001`). |
| `android/feature/device-discovery` | `DeviceDiscoveryScreen.kt`, `DeviceDiscoveryModels.kt` | `Modificar` | Categoría activa `SENSOR_HEART_RATE_STRAP` y conexión simultánea en 1 toque. |
| `android/feature/rowing-workout` | `CourseBuilderScreen.kt`, `engine3d/FilamentWorldController.kt`, `Rowing3DHud.kt` | `Nuevo` / `Modificar` | Editor visual de intervalos, píldora delta HUD y bote fantasma 3D en carril paralelo. |

---

## 3. Cambios en contratos y esquemas

- Protocolos en `specs/protocols/` implicados: [`PROTO-0001`](../protocols/ble-ftms/PROTO-0001-ble-ftms.md) (`0x180D`), [`DOM-0002`](../domain/sensor-fusion-and-accumulators.md) (prioridad #1 banda pectoral).

---

## 4. Secuencia de implementación

1. Implementar `GhostPacerEngine`, `RowingFtpEngine`, `CustomCourseBuilderValidator` y cliente BLE `0x180D` (`TASK-0003`).
2. Añadir `CourseBuilderScreen`, tests FTP 2000m/Ramp, píldora delta en `Rowing3DHud` y entidad fantasma sin GC en `FilamentWorldController` (`TASK-0004`).

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Asignaciones por frame en SceneView al mover el bote fantasma — **Mitigación:** Preasignar matriz `FloatArray(16)` y transformación directa sobre instancia existente en `FilamentWorldController`.
- **Riesgo:** Contención GATT al conectar ProForm Sport RL y banda `0x180D` a la vez — **Mitigación:** Serializar conexiones GATT deteniendo el escaneo BLE antes del primer `connectGatt`.

---

## 6. Estrategia de verificación

- Tests JVM contra `verification/fixtures/domain-waves/ghost-pacer-and-ftp-vectors.json` y `verification/fixtures/ble-ftms/ftms-vectors.json`.
- Verificación de presupuesto HUD `<= 22 % / <= 26 %` en `Rowing3DHud` y cero fugas GC en `Rowing3DEngineTest.kt`.
