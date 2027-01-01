# [TASK-0033] Ola 10 (Fase 5) — Cabina 05 Remo 3D Meridian (HUD 2D sin Rail Lateral) y Hojas de Remo

- **ID:** `TASK-0033`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Rediseñar exclusivamente la capa de interfaz Compose 2D de Remo (`Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `CourseBuilderScreen.kt`, `AiRowingCourseDialog.kt`) al formato **Cabina Meridian** (`RF-MER-10`, `CA-MER-06`), despejando por completo el centro del viewport 3D ([`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)), eliminando el rail lateral flotante y soportando dinámicamente todos los biomas de `Rowing3DBiome.entries`.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingWorkoutScreen.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/RowingLaunchSheet.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/CourseBuilderScreen.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/AiRowingCourseDialog.kt`

### Fuera de alcance estricto (reservado al flujo paralelo del simulador 3D)
- **PROHIBIDO modificar:** `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `RowingSceneryCanvas.kt`, `Rowing3DEngineTest.kt`, `DynamicSkyMoodControllerTest.kt`, `android/shaders/**` y `android/app/src/main/assets/**`.

---

## 3. Criterios de terminado (Definition of Done)

- [x] `Rowing3DHud.kt` reemplaza las alas laterales y `KineticThumbRail` por:
  1. **3 cápsulas superiores** (`Bioma activo / selector dinámico sobre Rowing3DBiome.entries`, cápsula central con `Tiempo + Barra rayada de progreso + Distancia`, y cápsula `pineInk` de `PPM + Zona FC`).
  2. **Consola inferior arquitectónica** (`#F8F5EC` al `94 %` con marco `2.dp #11241E` y bisel `4.dp`) dividida en 6 celdas regladas: celda `pineInk` (`Ritmo /500M` en `electricLichen` + indicador `ATAQUE / RECOBRO`), `SPM`, `VATIOS`, **mini-curva en vivo de potencia de palada** (`Path` cacheado sin allocs por frame), control FTMS `− / NIV X / +` y acciones `⏸` + `FIN` (`signalPersimmon`).
- [x] Layout responsivo: 1 fila horizontal en formato panorámico (`20:9` / `maxWidth >= 600.dp`) y plegado limpio de 2 filas en modo retrato, respetando `safeDrawingPadding()`, *Sweat Lock*, *Ghost Pacer* badge y *ERG Zone Lock* existentes.
- [x] `RowingLaunchSheet.kt`, `CourseBuilderScreen.kt` y `AiRowingCourseDialog.kt` adoptan tarjetas y teclas *Meridian* iterando dinámicamente sobre `Rowing3DBiome.entries`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/ghost-pacer-and-ftp-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat :feature:rowing-workout:testDebugUnitTest ktlintCheck detekt --no-daemon`
