# [CHG-0037] Barra de Progreso Bloqueante en Importación Externa y Descarte Único del Resumen

- **ID:** `CHG-0037`
- **Estado:** `Approved`
- **Fecha:** `2026-12-29`
- **Specs afectadas:** [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`CONT-HEVY-CSV-001`](../contracts/hevy-csv-import-v1.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)

---

## 1. Contexto y objetivo

Al importar datos externos (por ejemplo, archivos CSV exportados desde Hevy), existían dos problemas de experiencia de usuario:

1. **Sin bloqueo ni progreso durante la importación:** la lectura y el procesamiento en Room ocurrían en segundo plano mientras el usuario podía seguir tocando pestañas, iniciando entrenamientos o usando teclas físicas, pudiendo provocar interacciones conflictivas o lanzar una segunda importación simultánea.
2. **Reaparición de la tarjeta de carga (`HevyImportAhaModal`):** el estado `dismissedAhaKey` vivía en memoria local (`remember { mutableStateOf(...) }`) dentro de `MainTabScreen`. Al abrir una pantalla superpuesta (entrenamiento de fuerza/remo, editor de planes), cambiar de configuración o recrear la vista, el modal volvía a mostrarse porque `FitBudLiveRuntime.lastHevyImportSummary` nunca se limpiaba al descartarlo.

---

## 2. Resumen del cambio

1. **Modelo de progreso granular (`ExternalImportProgress` + `computeImportStageFraction`):**
   - `HevyCsvImporter` y `WorkoutPersistenceRepository.importHevyCsv` emiten actualizaciones reales mediante `onProgress: (ExternalImportProgress) -> Unit = {}` a lo largo de la lectura del archivo, análisis CSV, persistencia por sesión/medición y guardado de ejercicios/rutinas.
2. **Overlay bloqueante a pantalla completa (`ExternalImportBlockingOverlay`):**
   - Renderizado en la raíz de `FitBudApp` mediante `Dialog` no descartable (`dismissOnBackPress = false`, `dismissOnClickOutside = false`, `usePlatformDefaultWidth = false`) y `BackHandler` prioritario mientras haya importación activa.
   - Atenúa la app en segundo plano (`pineInk` al `72 %`), impide cualquier toque o atajo de volumen físico durante la importación y muestra una barra de progreso animada (`LinearProgressIndicator`), etapa actual y porcentaje tabular con estilo arquitectónico Meridian (`UI-0007`).
3. **Tarjeta de resumen de un solo uso y descarte definitivo:**
   - Al finalizar la importación, el overlay bloqueante se cierra antes de mostrar el resultado.
   - Si se importaron entrenamientos nuevos (`type == WORKOUTS && workoutsImported > 0`), `HevyImportAhaModal` se renderiza desde la raíz de `FitBudApp` sin superponer el aviso efímero de `2.2 s`.
   - Al pulsar «Ver mi progreso», tocar fuera o pulsar Atrás, se invoca `FitBudLiveRuntime.dismissHevyImportSummary()`, que limpia `lastHevyImportSummary = null` en el runtime `@Singleton`. Así la tarjeta no vuelve a mostrarse al cambiar de pestaña, abrir overlays, rotar la pantalla ni reiniciar la app.
   - Para mediciones, errores o CSVs con solo duplicados, no queda ningún resumen pendiente y se muestra un aviso inmediato (`ActionFeedbackNotice`).

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG37-01 (Bloqueo e interacción durante la importación):**
  - **Given** el usuario selecciona un archivo CSV externo para importar,
  - **When** comienza la lectura y persistencia en Room,
  - **Then** se muestra `ExternalImportBlockingOverlay` con barra de progreso, la app queda atenuada en segundo plano sin aceptar toques ni botón Atrás ni teclas de volumen, y no se puede lanzar una importación paralela hasta finalizar.
- **CA-CHG37-02 (Descarte definitivo del resumen post-importación):**
  - **Given** finalizó una importación con nuevos entrenamientos y se muestra `HevyImportAhaModal`,
  - **When** el usuario descarta la tarjeta (botón, toque exterior o Atrás),
  - **Then** `lastHevyImportSummary` pasa a `null` en `FitBudLiveRuntime` y la tarjeta no vuelve a mostrarse ni al cambiar de pestaña, abrir/cerrar overlays de entrenamiento, rotar el dispositivo ni reiniciar la app.
- **CA-CHG37-03 (Progreso acotado y Quality Gates):**
  - **Given** la función pura `computeImportStageFraction` y el contrato actualizado `CONT-HEVY-CSV-001`,
  - **When** se ejecutan los tests unitarios, `validate-specs.ps1` y los Quality Gates de Gradle,
  - **Then** todos los valores permanecen acotados de forma monótona y todas las validaciones pasan en verde.
