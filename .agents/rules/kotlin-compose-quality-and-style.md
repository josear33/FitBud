# Reglas de Estilo, Calidad de Código y Buenas Prácticas (`android/`)

Esta guía recoge las reglas reales aplicadas por **ktlint**, **detekt** (`maxIssues: 0`, `warningsAsErrors: true`) y la arquitectura de **FitBud**. Respetarlas desde la primera generación evita ciclos repetidos de compilación, linting y refactorización.

---

## 1. Formato y estilo (`ktlint` + `.editorconfig`)

- **Longitud máxima de línea: `120` caracteres** (`ktlint` **no** envuelve líneas largas automáticamente). Vigila especialmente:
  - Cadenas largas y literales multilínea (p. ej. mensajes o *shaders* GLSL): divídelas con `+` o variables intermedias antes de guardar.
  - Anotaciones largas (`@file:Suppress(...)` con múltiples reglas): colócalas en formato multilínea, una regla por línea.
  - Llamadas con muchos argumentos posicionales (p. ej. `addTriangle(...)`, `addMountainPyramid(...)`): no las dejes en una sola línea.
- **Definición de parámetros en líneas nuevas (`ParameterListWrapping` / `FunctionSignature`):**
  - Si una declaración o llamada de función/constructor se divide en varias líneas, **cada parámetro debe empezar en una línea nueva** (nunca agrupar 2+ parámetros en la misma línea ni dejar el primer parámetro pegado al `(` de apertura), con *trailing comma* y `)` en su propia línea.
- **Orden de `import`:** orden lexicográfico estricto **sin líneas en blanco** entre grupos, con `java.*`, `javax.*`, `kotlin.*` y alias al final. Sin *wildcard imports* (`*`) ni imports sin uso.
- **Indentación y formato:** 4 espacios, fin de línea `LF`, salto de línea final y sin espacios al final de línea.
- **Templates de String:** no usar llaves redundantes en variables simples (`"$now"` en lugar de `"${now}"`).
- **Comandos:** ejecutar `.\gradlew.bat ktlintFormat` antes de `ktlintCheck` para corregir formato automáticamente.

---

## 2. Reglas de complejidad y limpieza (`detekt`)

Configuración en `android/config/detekt/detekt.yml` (`warningsAsErrors: true`, `maxIssues: 0`):

- **`LongMethod` (máx. 60 líneas):** mantén cada función y `@Composable` por debajo de **50–60 líneas** extrayendo subcomponentes (`*Card`, `*Row`, `*Section`, `*ModalBody`).
- **`LongParameterList` (estricto `< 6` en funciones y `< 7` en constructores de `class` no-`data`, sin defecto):** `ignoreDataClasses: true` solo exime a `data class` (no a `class` normales). Si un contenedor interno tiene 7+ propiedades mutables/inmutables (p. ej. `FlyingActor`), decláralo como `data class` o agrupa campos en un objeto anidado. Agrupa estado, specs de geometría y callbacks en `data class` (`*Data`, `*Callbacks`, `*Payload`, `*Spec`, `*Context`) desde el inicio en lugar de pasar 6+ argumentos.
- **`LoopWithTooManyJumpStatements` (máx. 1 `break`/`continue` por bucle):** evita múltiples `continue`/`break` dentro de un `for`/`while`; usa `if (p.active) { if (...) ... else ... }`.
- **`TooManyFunctions` (estricto `< 11`, i.e. máx. 10 funciones por archivo, clase, `companion object` u `object`):** detekt aplica el límite de 10 tanto a métodos dentro de cada clase/`object`/`companion object` como a funciones de nivel superior dentro de un mismo archivo `.kt`. Extrae grupos coherentes a archivos dedicados (p. ej. `*GlHelpers.kt`, `*Inspector.kt`).
- **`CyclomaticComplexMethod` (umbral < 15):** evita `when` extensos sobre `enum` de 15+ valores; usa `Map<Enum, String>` / tablas de mapeo.
- **`NestedBlockDepth` (máx. 4 niveles):** usa *early returns* y extrae helpers por elemento dentro de bucles anidados (p. ej. `sampleProceduralPixel(...)` en bucles `x`/`y` o `handleFtmsControlIndication(...)`).
- **`ReturnCount` (máx. 2 `return` por función):** prefiere `when` / `if-else` como expresión única en lugar de múltiples `return` tempranos.
- **`MagicNumber`:** activo en `src/main` (excluido en `src/test`; `ignoreCompanionObjectPropertyDeclaration: true`). Declara constantes `private const val` o tablas/mapas de configuración (`private val GOAL_BLUEPRINTS = mapOf(...)`) dentro de `companion object` para evitar decenas de literales numéricos dentro de funciones `when`/builders. Ten en cuenta que en un `object` (no `companion object`) `byteArrayOf(0x01, ...)` o índices de array `u8(frame, 2)` fuera de `const val` siguen activando `MagicNumber` — extráelos siempre a `private const val`.
- **`UnusedPrivateMember` y `UnusedParameter`:** al reemplazar un componente o propagar un callback por varias capas de `@Composable` (`FitBudApp` → `RootMainScaffoldHost` → `FitBudMainScaffold`), verifica que todos los parámetros declarados se reenvían hasta su destino y elimina funciones privadas sin uso.
- **`ComplexCondition` (máx. 3 operadores booleanos):** extrae condiciones con 4+ cláusulas (p. ej. comprobaciones de límites `x > max || x < min || z > max || z < min`) a una función `private fun isOutOfBounds(...)`.
- **`MatchingDeclarationName`:** si un archivo `.kt` tiene una única declaración de nivel superior, el nombre del archivo debe coincidir con ella.

---

## 3. Convenciones del stack técnico de FitBud

- **Verificar tokens y entidades antes de usar:**
  - Colores en `FitBudColors`: `BackgroundDark`, `SurfaceDark`, `SurfaceElevatedDark`, `PrimaryEmerald`, `SecondaryTeal`, `SupersetCyan`, `WarmupAmber`, `FailureRed`, etc. (no inventar nombres como `ConnectedGreen` o `ElectricCyan`).
  - Dimensiones en `FitBudDimens`: `SpaceXs..SpaceLg`, `CornerSm/CornerMd/CornerLg`, `TouchMin/TouchWorkout` (no `CornerPill`).
  - Iconos en `FitBudIcons`: verificar propiedades existentes (`Train`, `Explore`, `History`, `Devices`, `Profile`, `Home`, `Add`, `Edit`, `Delete`, `Export`, etc.).
  - Entidades Room (`WorkoutSessionEntity`): usar nombres exactos (`startedAtUtcMillis`, `endedAtUtcMillis`, `totalDistanceMeters`, `totalEnergyKcal`, `totalVolumeKg`).
  - Modelos de dominio (`PhysiologyModels.kt`): usar `UnitConverters.kgToDisplay(...)` / `kgToLb(...)` / `weightUnitLabel(...)` (no `kgToLbs`); en `UserPhysiologyProfile`, `restingHeartRateBpm` es `Int?` y la FC máx. efectiva se calcula con `HeartRateZoneCalculator.effectiveMaxHeartRate(profile, currentYear).bpm` (no existe `profile.maxHeartRateBpm`).
  - Control de resistencia (`CourseResistanceController`): la firma exacta es `evaluate(course: MachineCourse, progressValue: Double, currentSpeedMps: Double? = null)` (el 3.er parámetro se llama `currentSpeedMps`, no `currentRatePerSec`).
  - Health Connect (`connect-client:1.1.0-alpha11`): usar `Metadata()` en registros nuevos (no `Metadata.manualEntry()`).
- **Tipos numéricos (`Double` vs `Float`):** el modelo de dominio usa `Double` (SI), mientras que Compose Graphics y OpenGL ES usan `Float`. Convierte explícitamente con `.toFloat()`.
- **Edge-to-Edge y `WindowInsets`:** la app usa `enableEdgeToEdge()`. Todo `Scaffold` raíz debe declarar `contentWindowInsets = WindowInsets.safeDrawing`, y las pantallas/overlays a pantalla completa (`RowingWorkoutScreen`, `StrengthWorkoutScreen`, `WorkoutPlanEditorScreen`) deben aplicar `statusBarsPadding()` y `navigationBarsPadding()`.
- **Fronteras modulares (`specs/constitution.md`):**
  - `core/domain`: Kotlin puro (prohibido importar Android SDK, BLE o Room).
  - `feature/*`: prohibidas dependencias horizontales entre módulos `feature`.
  - Catálogo offline (`OfflineCatalogSeeds.kt`): `DataLayerTest` exige que existan ejercicios cubriendo todos los `ExerciseTrackingType` y todos los `EquipmentType` (incluido `OTHER`), ordenados alfabéticamente `A–Z`. En tests sobre el catálogo completo (`850+` ejercicios de `free-exercise-db`), busca el ID concreto (`any { it.exerciseId == ... }`) en lugar de asumir `matches.size == 1` para nombres comunes (p. ej. `"Single-Leg"`).
- **Identificadores de tests entre *backticks* (Android JVM/DEX):** nunca uses puntos `.` (p. ej. `1..24` o `0.5`) ni caracteres reservados DEX dentro de nombres de funciones de test `` `...` `` en módulos Android; el compilador Kotlin/DEX falla con `Name contains illegal characters: ..`. Escribe `range 1 to 24` en su lugar.
- **Puerta de verificación única:** ejecutar desde `android/`:
  ```powershell
  .\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon
  ```
- **Despliegue en emulador (para agentes):** arrancar `emulator.exe -avd fitbud_api35 -no-boot-anim` SIEMPRE con `IsDaemon: true` en `run_command` (si se lanza con `IsDaemon: false` o `Start-Process` dentro de un comando normal, Windows/el runner mata el proceso del emulador al terminar la tarea). Después esperar `sys.boot_completed == 1`, ejecutar `adb install -r` y `am start -W -S -n com.fitbud.app/.MainActivity`. Para el usuario final, existe `tools/run-emulator.ps1`.

---

## 4. Mejora continua tras fallos de build

- **Análisis obligatorio post-fallo:** siempre que falle una compilación, `ktlintCheck`, `detekt` o un test, analiza el informe completo de errores antes de re-ejecutar el build.
- **Retroalimentación a estándares:** si el fallo se debe a una API desconocida, un nombre de símbolo mal recordado o una regla de complejidad/estilo omitida, añade la regla concreta o firma exacta en este archivo (`.agents/rules/kotlin-compose-quality-and-style.md`) para reducir iteraciones futuras.
