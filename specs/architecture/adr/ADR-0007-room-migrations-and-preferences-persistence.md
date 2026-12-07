# [ADR-0007] Estrategia de Migraciones Room (`v4`), `AppPreferencesStore` y Checkpoint WAL Seguro

- **ID:** `ADR-0007`
- **Fecha:** `2026-12-07`
- **Estado:** `Accepted`
- **Specs afectadas:** [`CONST-0001`](../../constitution.md), [`ARCH-0001`](../system-architecture.md), [`ADR-0002`](./ADR-0002-encrypted-local-persistence-and-serialization.md), [`SPEC-0003`](../../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`CHG-0015`](../../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md)

---

## 1. Contexto

El crecimiento del modelo de datos de FitBud (`BodyMeasurementEntryEntity`, `SavedWorkoutPlanEntity` para rutinas mixtas y planes importados de Hevy, campos de perfil ampliados) elevó `FitBudDatabase` hasta `version = 4` (12 entidades cifradas con SQLCipher). Adicionalmente, al cerrar o enviar la app a segundo plano en Android, los datos escritos en modo WAL (*Write-Ahead Logging*) y las preferencias ligeras de usuario (unidad de peso, auto-pausa, tema, carpeta SAF/Drive y cursos IA personalizados) corrían riesgo de perderse si el proceso era terminado por el sistema operativo antes de consolidar disco.

---

## 2. Decisión

Estandarizar la persistencia incremental confiable combinando dos capas complementarias:
1. **Base relacional cifrada `FitBudDatabase` (`version = 4`) con migraciones explícitas:** Mantener Room + SQLCipher con `12` entidades persistentes (`WorkoutSessionEntity`, `MetricSampleEntity`, `WorkoutSegmentEntity`, `ExerciseDefinitionEntity`, `RoutineFolderEntity`, `StrengthRoutineEntity`, `SavedWorkoutPlanEntity`, `StrengthSetLogEntity`, `UserPhysiologyProfileEntity`, `SyncOutboxEntity`, `KnownDeviceEntity`, `BodyMeasurementEntryEntity`), preservando `googleAccountJson` al actualizar perfil y evitando `fallbackToDestructiveMigration()` en producción tras estabilizar esquema.
2. **Almacén de preferencias y estado ligero `AppPreferencesStore` en `core:data`:** Persistir en almacenamiento local dedicado preferencias (`weightUnit`, `autoPauseEnabled`, `themePreference`), destino de respaldo (`driveFolderUri`, `driveFolderName`, `driveFolderId`) y recorridos de remo personalizados/IA.
3. **Volcado y checkpoint explícito (`checkpointToDisk()`):** Al pasar `MainActivity` a `onStop()` (y al cerrar sesiones), vaciar el buffer pendiente de muestras y ejecutar `PRAGMA wal_checkpoint(TRUNCATE)` sobre la base SQLCipher para garantizar durabilidad inmediata en disco.

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Opción A (elegida): Room v4 + `AppPreferencesStore` + `wal_checkpoint(TRUNCATE)` en `onStop()`** | Cero pérdida de sesiones/preferencias al cerrar la app, separación clara entre datos relacionales sensibles y preferencias UX, y recuperación inmediata al reiniciar. | Exige mantener sincronizadas las migraciones de `FitBudDatabase` cuando cambian entidades. | Cumple durabilidad offline total observada en `CHG-0015`. |
| **Opción B: Solo caché en memoria con volcado exclusivo al finalizar sesión o confiar en autocheckpoint WAL** | Menor código de ciclo de vida en `MainActivity`. | Riesgo real de perder preferencias SAF, cursos IA o el último tramo de telemetría ante cierre abrupto del SO. | Descartada por fallos de persistencia al salir de la app corregidos en `CHG-0015`. |

---

## 4. Consecuencias

### Positivas
- Reinicios en frío conservan tema, unidades, carpeta Drive/SAF, recorridos IA, medidas corporales y planes importados desde Hevy.
- La reducción/truncado WAL evita crecimiento indefinido del fichero `-wal` tras sesiones largas.

### Negativas / Costes
- Todo nuevo cambio de esquema en `FitBudDatabase` requiere incrementar versión, documentar ADR/spec afectada y validar datos existentes sin pérdida.

### Riesgos y mitigaciones
- Corrupción por cierre a mitad de escritura o migración omitida → Uso transaccional en Room + `wal_checkpoint(TRUNCATE)` en `onStop()` + pruebas deterministas de persistencia y exportación JSON.
