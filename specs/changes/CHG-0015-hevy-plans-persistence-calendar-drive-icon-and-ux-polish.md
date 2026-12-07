# [CHG-0015] Rutinas Hevy en Catálogo, Persistencia Completa al Salir, Calendario Mensual, Respaldo Google Drive, Nuevo Icono, Sugerencias IA y Modal de Confirmación

- **ID:** `CHG-0015`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `SPEC-0001`, `SPEC-0002`, `SPEC-0004`, `UI-0001`, `UI-0002`, `PROTO-0004`, `CONT-HEVY-CSV-001`

---

## Resumen del cambio

1. **Detección e importación de rutinas/planes desde Hevy (`workout_data.csv`):**
   - Al importar entrenamientos de Hevy, `HevyCsvImporter` agrupa sesiones por nombre de rutina (`title`) preservando el orden original de ejercicios y las series de la sesión más reciente, generando planes deterministas (`hevy-plan-<hash>`) guardados en `saved_workout_plans` para que queden visibles en la pestaña **Explorar**.
2. **Persistencia completa en disco y al salir de la app:**
   - Nuevo almacén `AppPreferencesStore` en `core:data` que persiste preferencias (`themePreference`, `autoPauseEnabled`, `weightUnit`), carpeta de Google Drive elegida (`driveFolderUri`, `driveFolderName`, `driveFolderId`) y recorridos de remo personalizados/IA entre reinicios y tras salir de la app.
   - `WorkoutPersistenceRepository.saveUserProfile` conserva `googleAccountJson` al guardar datos o unidades, y `checkpointToDisk()` vacía el buffer de telemetría y ejecuta `PRAGMA wal_checkpoint(TRUNCATE)` desde `MainActivity.onStop()`.
3. **Limpieza de placeholders y textos de debug/desarrollo:**
   - Eliminación de mensajes de emulador/desarrollo (`local-google-dev`, `atleta.local@fitbud.app`, `GOOGLE_OAUTH_CLIENT_ID`), eliminación de la tarjeta `Diagnóstico Bluetooth / Enviar logs BLE` y sustitución de textos/placeholders de prueba.
   - Sustitución de marcas/récords de fuerza hardcodeados (`buildDefaultPrevious`/`buildDefaultBests`) por datos reales derivados del historial persistido.
4. **Nuevo icono adaptativo Volt & Obsidian:**
   - Rediseño de `ic_launcher_background`, `ic_launcher_foreground` e `ic_launcher_monochrome` usando la paleta Obsidian (`#0E1012`, `#181C20`) + Volt (`#D4FF00`) + Hydro Cyan (`#00E5FF`).
5. **Generador de sugerencias IA fiable y variado:**
   - Exclusión rotativa de títulos y recorridos recientes, parseo robusto frente a bloques Markdown de Gemini, estado de carga explícito en UI y rotación entre modalidades (Remo / Fuerza) y plantillas de fuerza en local para garantizar una sugerencia nueva en cada pulsación.
6. **Calendario del mes en curso en Pantalla Principal (`Inicio`):**
   - Nuevo componente `CurrentMonthCalendarCard` (`L M X J V S D`) integrado en `TrainHubScreen` señalando el día actual y los días con entrenamiento registrado, con detalle interactivo al pulsar un día activo.
7. **Respaldo de AI Coach en Google Drive con selección de carpeta:**
   - Diálogo explícito solicitando al usuario la carpeta de Google Drive mediante `OpenDocumentTree` (SAF persistente) y carga real del JSON estructurado `FitBudAiWorkoutExportV1` directamente en la carpeta seleccionada de Drive (además de soporte REST API v3 si hay sesión OAuth activa).
8. **Modal breve auto-descartable de confirmación:**
   - `AutoDismissNotificationModal` centrado con temática Volt & Obsidian que confirma brevemente (~2.2 s) y desaparece solo al importar datos de Hevy, guardar perfil, actualizar métricas de Health Connect o completar el respaldo en Drive.
