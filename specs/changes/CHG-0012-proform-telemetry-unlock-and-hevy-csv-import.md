# [CHG-0012] Desbloqueo de telemetría ProForm Sport RL e Importación CSV de Hevy

- **ID:** `CHG-0012`
- **Estado:** `Approved`
- **Fecha:** `2026-12-06`
- **Specs afectadas:** `PROTO-0002` (v1.2.0), `SPEC-BLE-IFIT-RES-001` *(histórico, sustituido por `PROTO-0002` v1.3.0)*, `SPEC-0004` (v1.1.0), `UI-0001`

---

## Resumen del cambio

### Parte A — Desbloqueo de telemetría simultánea con control de resistencia en ProForm (`I_RW`, `FW 0.1.061`)

1. **Causa raíz identificada en logs BLE reales:**
   - Tras aceptarse la secuencia `0x90` (`DEFAULT_ENABLE`), las tramas post-enable `02 0C ... 00 80 01 00` (bit de pausa/retención en `1`) y `02 0E ... 10 01 00` (bloqueo de sesión gestionada por app en `1`) bloqueaban la consola local impidiendo el registro de ritmo de palada (`spm`), potencia (`W`), ritmo `/500m`, distancia y tiempo.
   - Adicionalmente, la respuesta multipaquete de `0x90` quedaba clasificada como `IFIT_PROTOCOL_FRAGMENT` sin visibilidad hex en el log BLE y provocando caída a `matchedProfile = null` durante `negotiateEnableProfile()`.
2. **Solución (`PROTO-0002` v1.2.0 / histórico `SPEC-BLE-IFIT-RES-001` sustituido):**
   - Sustituir `STANDARD_POST_ENABLE_HEX` por la secuencia no bloqueante verificada en QDomyos-Zwift (`proformbike.cpp`, `proformtreadmill.cpp`, `proformrower.cpp` `R750` `devId = 0x14`):
     1. Limpiar retención/pausa (`02 0C ... 00 80 00 00`, chk `0xB5`).
     2. Activar/liberar sesión en consola (`02 05 ... 10 00 00`, chk `0x37`).
     3. Primer poll de lectura (`02 00 0F ...`, chk `0x6A`).
   - Mantener `SPORT_RL_LEVEL_CODES` en todo el rango `1..24` también cuando se activa el perfil `DEFAULT` en `I_RW`.
   - Registrar en el log BLE los paquetes RX hex brutos recibidos durante `IfitControllerState.Initializing` y aceptar respuestas no rechazadas de `0x90` con el perfil correspondiente.

### Parte B — Importación de datos de Hevy (`workout_data.csv` y `measurement_data.csv`)

1. **Esquemas soportados (detección automática por cabecera con tolerancia UTF-8 BOM):**
   - **Entrenamientos (`workout_data.csv`, 14 columnas):** `title`, `start_time`, `end_time`, `description`, `exercise_title`, `superset_id`, `exercise_notes`, `set_index`, `set_type`, `weight_kg`, `reps`, `distance_km`, `duration_seconds`, `rpe`.
   - **Medidas corporales (`measurement_data.csv`, 17 columnas):** `date`, `weight_kg`, `fat_percent`, `neck_cm`, `shoulder_cm`, `chest_cm`, `left_bicep_cm`, `right_bicep_cm`, `left_forearm_cm`, `right_forearm_cm`, `abdomen_cm`, `waist_cm`, `hips_cm`, `left_thigh_cm`, `right_thigh_cm`, `left_calf_cm`, `right_calf_cm`.
2. **Parseo y normalización:**
   - Parser CSV RFC-4180 tolerante a comillas escapadas (`""`), comas internas, saltos de línea entrecomillados, emojis y decimales con `.` o `,`.
   - Parser de fechas compatible con meses abreviados en español (`ene, feb, mar, abr, may, jun, jul, ago, sep, sept, oct, nov, dic`) e inglés (`jan..dec`) bajo patrón `d MMM yyyy, HH:mm`.
   - Mapeo de `set_type`: `normal` → `NORMAL`, `warmup` → `WARMUP`, `failure` → `FAILURE`, `dropset`/`drop_set` → `DROP_SET`.
   - Resolución de ejercicios: búsqueda normalizada contra el catálogo existente (con alias español/inglés) y creación determinista de `ExerciseDefinitionEntity(exerciseId = "hevy-ex-<slug>", isCustom = true)` cuando no exista coincidencia, infiriendo equipo (incluyendo normalización de variantes como `Macuerna`), grupo muscular y tipo de seguimiento (`DURATION_ONLY` vs `BODYWEIGHT_REPS` vs `WEIGHT_AND_REPS`).
3. **Persistencia, idempotencia y migración Room (`v3 → v4`):**
   - IDs deterministas `hevy-w-<hash>` (sesión), `hevy-s-<sessionHash>-<exKey>-<idx>` (series) y `hevy-m-<timestamp>` (medidas) para omitir duplicados de forma idempotente al reimportar.
   - Nueva entidad Room `body_measurement_entries` (`BodyMeasurementEntryEntity` + `BodyMeasurementDao`) y ampliación compatible de `BodyMeasurements` / `BodyProfileDto`.
   - **Migración explícita `MIGRATION_3_4`** en `FitBudDatabaseFactory` para conservar íntegramente sesiones, rutinas, dispositivos y perfil existentes en dispositivo al actualizar a la versión `4`.
   - Al importar `measurement_data.csv`, además de guardar todo el histórico cronológico, se mezclan los valores **más recientes no nulos** de cada medida en `UserPhysiologyProfileEntity`.
4. **Flujo de interfaz (SAF `ActivityResultContracts.OpenDocument`):**
   - Accesible desde **Panel de Progreso (Historial)** (botón de importación en barra superior + banner de resumen) y desde **Perfil** (tarjeta dedicada *"Importar datos de Hevy"* con selector CSV y vista rápida de las últimas mediciones importadas).
