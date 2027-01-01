# [PLAN-0013] Plan Técnico: Pulido UX/UI Meridian, Anatomía Dual Compacta, Animaciones, Iluminación/Skybox 3D e Icono Retro-Tarjeta

- **ID:** `PLAN-0013`
- **Spec origen:** [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Aplicar las 8 mejoras solicitadas por el usuario tras revisión de capturas reales en dispositivo físico:
1. Diferenciar visualmente las series completadas (esmeralda), en curso (naranja señal + `"EN CURSO"`) y pendientes (piedra caliza neutra), mejorando el contraste de `+2.5 kg` y compactando `SplitHorizonStageCard` (`126 dp`) con visor anatómico dual (`FRONT` + `ESPALDA`) sin espacio vacío.
2. Retirar `"HEVY ✓"` de `ENTRENAR`, calcular veces realizadas de cada rutina desde `WorkoutSessionEntity` (`routineId` o título normalizado), resolver nombres de ejercicios desde el catálogo y auditar/limpiar todos los meta-textos con `//`, jerga técnica y títulos de recorrido en inglés.
3. Incorporar animaciones `AnimatedContent`, `AnimatedVisibility`, `animateColorAsState`, `animateFloatAsState` y `spring` en navegación, sub-pestañas, cajones, barras y keycaps, junto con el rediseño del icono adaptativo retro-tarjeta Meridian.
4. Corregir los UVs verticales del pórtico `KM`, reorientar el sol a frontal-oblicuo (`-Z`), habilitar sombras PCF en `View`, reducir la niebla aérea (sincronizada con el reflejo planar), ampliar praderas soleadas en `terrain_pbr.mat`, eliminar la malla flotante `cloudsEntity`, mejorar `sky_clouds.mat` y regenerar los `.ktx` `128 px` con nubes realistas (desde HDR `1024×512`).

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio | Propósito |
| --- | --- | --- | --- |
| `android/core/ui` | `MuscleHeatmapCanvas.kt`, `MeridianPrimitives.kt`, `MeridianFieldDock.kt`, `MeridianWidgets.kt`, `KineticThumbRail.kt` | `Modificar` | Modo `compactDual`, limpieza de cabecera y animaciones táctiles/progreso/banner. |
| `android/core/data` | `seed/OfflineCatalogSeeds.kt` | `Modificar` | Localizar títulos de los 4 recorridos por defecto al español. |
| `android/feature/strength-workout` | `StrengthWorkoutScreen.kt`, `StrengthSplitHorizonStage.kt`, tests | `Modificar / Nuevo` | 3 estados de serie, contraste `+2.5 kg`, tarjeta anatómica dual compacta, `computeStageMuscleHighlights` y animaciones. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt`, `ShareCardBitmapRenderer.kt` | `Modificar` | Animación entre sub-pestañas y limpieza de meta-textos. |
| `android/app` | `FitBudApp.kt`, `MeridianExploreSections.kt`, `HomeDailyCoachCard.kt`, `HomeKineticSections.kt`, `res/drawable/ic_launcher_*.xml`, `assets/{materials,environments}/*`, tests | `Modificar / Nuevo` | Limpieza `ENTRENAR`, historial por rutina, limpieza global de meta-textos, transiciones `AnimatedContent`, icono retro-tarjeta y assets 3D recompilados. |
| `android/feature/rowing-workout` | `engine3d/{ArchSignTextureFactory,Rowing3DMath,BiomeEnvironmentManager,PlanarReflectionController,HorizonAndSkyController}.kt`, `Rowing3DEngineTest.kt` | `Modificar` | UVs del cartel `KM`, sol frontal, sombras PCF, niebla ligera, eliminación de `cloudsEntity` y tests. |
| `android/shaders` | `terrain_pbr.mat`, `sky_clouds.mat` | `Modificar` | Praderas soleadas y cúpula realista con cúmulos y cirros sombreados. |

---

## 3. Secuencia de implementación

1. [`TASK-0039`](../tasks/TASK-0039-strength-set-states-and-compact-dual-anatomy.md) — Estados de serie, contraste de `+2.5 kg` y anatomía dual compacta sin espacio vacío.
2. [`TASK-0040`](../tasks/TASK-0040-entrenar-history-count-and-metatext-cleanup.md) — Limpieza de `ENTRENAR`, conteo real de historial por rutina y auditoría global de meta-textos.
3. [`TASK-0041`](../tasks/TASK-0041-app-animations-and-meridian-retro-card-icon.md) — Animaciones en toda la app y rediseño del icono adaptativo retro-tarjeta Meridian.
4. [`TASK-0042`](../tasks/TASK-0042-rowing-3d-sunlight-shadows-skybox-and-signboard-uv.md) — Luz solar frontal, sombras PCF, niebla ligera, skybox realista `256 px` y cartel `KM` al derecho.

---

## 4. Estrategia de verificación

- `powershell -ExecutionPolicy Bypass -File tools\spec-validator\validate-specs.ps1` (`0` errores, `0` advertencias).
- Auditoría `Select-String` sin meta-textos `" // "` en código Kotlin de UI.
- `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon` en `android/` (`BUILD SUCCESSFUL`).
