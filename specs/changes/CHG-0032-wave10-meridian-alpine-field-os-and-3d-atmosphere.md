# [CHG-0032] Rediseño Integral FitBud Meridian (Alpine Field OS) y Profundidad Atmosférica 3D (Ola 10)

- **ID:** `CHG-0032`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Specs afectadas:** [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)
- **Plan técnico asociado:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)

---

## 1. Motivación y alcance

Tras auditar en dispositivo real el flujo completo de FitBud (`02:34`) y evaluar iteraciones visuales previas, se adopta **FitBud Meridian (*Alpine Field OS*)** como lenguaje visual, ergonómico e interactivo propio de la aplicación, unificando por primera vez la interfaz 2D con el universo exterior del Remo 3D bajo una estética de **cartografía alpina de expedición × instrumentación física táctil**.

En paralelo y de forma coordinada con la evolución del simulador 3D en [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md) (que aborda en un flujo dedicado `engine3d/`, `Rowing3DBiome.kt` con soporte de nuevo bioma `FIORDO`, `android/shaders/*.mat`, nubes facetadas con sombreado, bruma en cumbres distantes, línea arbórea lejana difuminada y estratificación de coníferas multicapa), `CHG-0032` adapta `Rowing3DHud.kt` y las hojas 2D de remo para enmarcar limpiamente dicho viewport 3D sin invadir el cauce central y soportando dinámicamente todos los valores de `Rowing3DBiome.entries`.

---

## 2. Cambios autorizados y restricciones

- **Permitido:**
  - `specs/ui/UI-0007-meridian-alpine-field-os-design-system.md`, `specs/plans/PLAN-0011-*.md`, `specs/tasks/TASK-0029..0034-*.md` y `specs/INDEX.md`.
  - `android/core/ui/` (tokens Meridian en `FitBudTheme.kt`, primitivos arquitectónicos, `MeridianFieldDock`, `MeridianPorcelainEcorcheCanvas`, `MeridianRotaryWeightDrum` y gráficos rayados a 45°).
  - `android/app/src/main/kotlin/` y `android/app/src/main/res/drawable*/ic_launcher*` (navegación raíz de 4 pestañas `INICIO · ENTRENAR · PROGRESO · PERFIL` + tecla `+`, pantallas `Inicio` y `Entrenar`, e icono adaptativo *Meridian*).
  - `android/feature/strength-workout/`, `android/feature/workout-history/`, `android/feature/device-discovery/` (capa de presentación Compose y `ShareCardBitmapRenderer.kt`).
  - `android/feature/rowing-workout/` exclusivamente en su capa UI/HUD 2D (`Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `CourseBuilderScreen.kt`, `AiRowingCourseDialog.kt`).
- **Prohibido (Frontera estricta de aislamiento):**
  - Modificar [`CONST-0001`](../constitution.md) o cualquier ADR en estado `Accepted` (`ADR-0001` a `ADR-0007`) sin aprobación humana explícita.
  - Alterar reglas de negocio o modelos canónicos en `android/core/domain`, parsers/protocolos BLE en `android/core/ble`, protocolos Wear OS en `android/core/wearable` o el esquema cifrado SQLCipher en `android/core/data`.
  - Modificar archivos internos del simulador 3D reservados al flujo paralelo de [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md): `engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `RowingSceneryCanvas.kt`, `Rowing3DEngineTest.kt`, `DynamicSkyMoodControllerTest.kt`, `android/shaders/*.mat` ni `android/app/src/main/assets/{materials,environments,models,textures}/**`.

---

## 3. Criterios de aceptación globales

- **`CA-CHG32-01` (Cohesión sistémica Meridian):** Las 5 vistas clave (`Inicio`, `Entrenar`, `Fuerza`, `Progreso`, `Remo 3D`) más `Perfil` comparten el mismo lienzo Piedra Caliza (`#E4DFD1`), tarjetas Papel Pergamino (`#F8F5EC`) con borde `1.5dp #11241E` y bisel táctil `3dp`, cabezales Pino Profundo (`#11241E`) con indicadores Liquen (`#C9F23A`), acentos semánticos Naranja Señal (`#FF521B`) / Azul Fiordo (`#158086`), selectores mecánicos empotrados, tramas a 45° y crucetas de visor (`⌜ ⌝ ⌞ ⌟`).
- **`CA-CHG32-02` (Navegación sin colisiones):** `MeridianFieldDock` (cápsula Pino Profundo con pestaña activa en Liquen + tecla `+` en Naranja Señal) reemplaza cualquier rail lateral en toda la app, y `Rowing3DHud` adopta cápsulas superiores + consola arquitectónica inferior de 6 celdas dejando el horizonte central del río 100 % libre.
- **`CA-CHG32-03` (Ergonomía táctil en Fuerza):** `StrengthWorkoutScreen` incorpora cabezal partido Pino/Porcelana con visor biomecánico, libro reglado de series, módulo `Siguiente ejercicio + 1RM est.` y controlador inferior 100 % opaco con banda de descanso acoplada y tambor rotativo `MeridianRotaryWeightDrum` (con entrada numérica directa por toque como respaldo).
- **`CA-CHG32-04` (Integración limpia HUD 2D ↔ Viewport 3D):** `Rowing3DHud.kt` y `RowingLaunchSheet.kt` consumen dinámicamente `Rowing3DBiome.entries` (incluyendo futuros biomas como Fiordo Nórdico) sin tocar la firma pública de `Rowing3DViewport` ni colisionar con el cauce reflejado o las capas atmosféricas de [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md).
- **`CA-CHG32-05` (Quality Gates):** `validate-specs.ps1` y `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon` finalizan con `0` errores.
