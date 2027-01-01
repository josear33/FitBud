# [PLAN-0011] Plan Técnico Ola 10 — Adopción Integral FitBud Meridian (Alpine Field OS)

- **ID:** `PLAN-0011`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Estado:** `Completed`

---

## 1. Resumen de la solución técnica

Este plan traduce la especificación [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md) (**FitBud Meridian — Alpine Field OS**) a una implementación modular en Jetpack Compose dentro de `android/`, respetando estrictamente [`CONST-0001`](../constitution.md), las fronteras modulares de [`ARCH-0001`](../architecture/system-architecture.md) y el aislamiento de archivos respecto al flujo paralelo del motor 3D Filament ([`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)).

La arquitectura de UI se articula en tres pilares:
1. **Núcleo de diseño `Meridian` en `android/core/ui`:** Tokens semánticos diurnos (*Piedra Caliza `#E4DFD1`*, *Papel Pergamino `#F8F5EC`*, *Pino Profundo `#11241E`*, *Liquen Eléctrico `#C9F23A`*, *Naranja Señal `#FF521B`*, *Azul Fiordo `#158086`*) + variante nocturna opcional (*Pino Nocturno*), primitivos arquitectónicos con borde `1.5.dp` y bisel táctil `3.dp`, tramas rayadas a `-45°`, retículas de visor (`⌜ ⌝ ⌞ ⌟`), navegación inferior `MeridianFieldDock` + tecla `+`, visor anatómico `MeridianPorcelainEcorcheCanvas` y controlador de carga `MeridianRotaryWeightDrum`.
2. **Cohesión de pantallas raíz y flujos de sesión (`app` + `feature/*`):** Reestructuración visual y ergonómica de `01 Inicio` (altímetro bio, pase troquelado y Bento asimétrico), `02 Entrenar` (interruptor mecánico de 3 posiciones, *Patchbay* BLE y cartuchos numerados), `03 Fuerza` (cabezal partido Pino/Porcelana, libro reglado de series y tambor rotativo 100 % opaco con descanso acoplado) y `04 Progreso` + `Perfil` (cabezal mensual Pino+Liquen, Bio-Atlas dual en porcelana y curva topográfica rayada).
3. **Cabina `05 Remo 3D` desacoplada del motor Filament (`feature/rowing-workout` UI 2D):** Sustitución de las alas laterales y del rail vertical en `Rowing3DHud.kt` por 3 cápsulas superiores y una consola arquitectónica inferior de 6 celdas (con mini-curva en vivo de potencia de palada), consumiendo dinámicamente `Rowing3DBiome.entries` sin modificar `Rowing3DViewport.kt` ni `engine3d/**`.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio | Propósito |
| --- | --- | --- | --- |
| `android/core/ui` | `theme/FitBudTheme.kt` | `Modificar` | Tokens `MeridianDayExtendedColors` (por defecto) y `MeridianNightExtendedColors`, tipografía `tnum` y radios/biseles. |
| `android/core/ui` | `components/MeridianPrimitives.kt` | `Nuevo` | `MeridianTopoMasthead`, `MeridianFieldModule`, `MeridianKeycapButton`, `MeridianMechanicalSwitch`, `MeridianPerforatedTicket`, `MeridianHatchedGauge`, `MeridianViewfinderBox`. |
| `android/core/ui` | `components/MeridianFieldDock.kt` | `Nuevo` | Cápsula `pineInk` (`INICIO · ENTRENAR · PROGRESO · PERFIL`) con pastilla activa `electricLichen` + tecla `+` `signalPersimmon` y scaffold raíz sin rail lateral. |
| `android/core/ui` | `components/MuscleHeatmapCanvas.kt` | `Modificar` | Modo porcelana marfil (`ColorFilter.colorMatrix` sobre base ecorché + escenario `#FFFFFF` + retículas `⌜ ⌝ ⌞ ⌟` + recorte busto superior para Fuerza). |
| `android/core/ui` | `components/MeridianRotaryWeightDrum.kt` | `Nuevo` | Controlador acoplado 100 % opaco con tira `DESCANSO` `pineInk` + tambor graduado `0,5 kg`/`1 lb` + tap para entrada numérica directa + `− / +` reps. |
| `android/core/ui` | `components/FitBudCharts.kt` | `Modificar` | Spline topográfico `glacierFjord` con área rayada a 45°, etiqueta de pico `signalPersimmon` y estados vacíos limpios. |
| `android/app` | `FitBudApp.kt`, `HomeKineticSections.kt`, `HomeDailyCoachCard.kt`, `HomeMonthlyCalendar.kt` | `Modificar` | Navegación `MeridianFieldDock`, hoja rápida `+`, `01 Inicio` (altímetro, pase troquelado, Bento Remo 3D + matriz mensual perforada) y `02 Entrenar` (*Patchbay* BLE + cartuchos). |
| `android/app` | `res/drawable*/ic_launcher_*.xml` | `Modificar` | Icono adaptativo *Meridian* (fondo `pineInk` topográfico + aguja pergamino/liquen/señal). |
| `android/feature/strength-workout` | `StrengthWorkoutScreen.kt`, `StrengthSplitHorizonStage.kt`, `StrengthProSheets.kt`, `HiitTimerScreen.kt` | `Modificar` | `03 Fuerza` con barra de 5 bloques, cabezal partido Pino/Porcelana, libro reglado de series, tira `Siguiente + 1RM est.` y `MeridianRotaryWeightDrum`. |
| `android/feature/workout-history` | `WorkoutHistoryScreen.kt`, `ShareCardBitmapRenderer.kt`, `HevyImportAhaModal.kt`, `SeasonChallengesScreen.kt` | `Modificar` | `04 Progreso` con interruptor mecánico, balance mensual `pineInk`, Bio-Atlas de porcelana, curva rayada y tarjeta PNG *Meridian*. |
| `android/feature/device-discovery` | `DeviceDiscoveryScreen.kt`, `UserProfileScreen.kt` | `Modificar` | Integración visual *Meridian* en `PERFIL` y pestaña `EQUIPOS` (pods *Patchbay*, unidades `Métrico | Imperial`, Hevy, Health Connect y Drive/SAF). |
| `android/feature/rowing-workout` | `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `CourseBuilderScreen.kt`, `AiRowingCourseDialog.kt` | `Modificar` | `05 Remo 3D` con 3 cápsulas superiores + consola arquitectónica inferior de 6 celdas, mini-curva de palada y selector dinámico `Rowing3DBiome.entries`. |

> **Frontera de aislamiento garantizada:** Ninguna tarea de `PLAN-0011` modifica `engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `RowingSceneryCanvas.kt`, `android/shaders/*.mat` ni `android/app/src/main/assets/**`.

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: **ninguno** (`CONT-WEAR-001`, `CONT-WEAR-002`, `CONT-HIST-001`, `CONT-AI-EXPORT-001`, `CONT-GEMINI-001`, `CONT-HEVY-CSV-001` permanecen intactos).
- Protocolos en `specs/protocols/` implicados: **ninguno** (`PROTO-0001` a `PROTO-0004` sin cambios).

---

## 4. Secuencia de implementación (6 tareas atómicas)

1. **[`TASK-0029`](../tasks/TASK-0029-wave10-p1-meridian-tokens-primitives-and-field-dock.md) — Fase 1 (Núcleo `core/ui` + Navegación + Launcher Icon):** Tokens *Meridian* en `FitBudTheme.kt`, primitivos `MeridianPrimitives.kt`, `MeridianFieldDock.kt` (eliminando colisiones laterales) e icono adaptativo *Meridian*.
2. **[`TASK-0030`](../tasks/TASK-0030-wave10-p2-home-cuaderno-diario-and-entrenar-cartridges.md) — Fase 2 (`01 Inicio` y `02 Entrenar`):** Altímetro de biodisponibilidad, pase troquelado AI Coach, Bento asimétrico (Remo 3D + matriz mensual perforada), hoja rápida del botón `+`, interruptor mecánico `RUTINAS | REMO 3D | EQUIPOS`, *Patchbay* BLE y cartuchos numerados.
3. **[`TASK-0031`](../tasks/TASK-0031-wave10-p3-porcelain-viewfinder-and-strength-rotary-drum.md) — Fase 3 (Anatomía en Porcelana y `03 Fuerza`):** `MeridianPorcelainEcorcheCanvas` (dual + recorte busto), `MeridianRotaryWeightDrum` (tambor `0,5 kg` + entrada numérica directa + tira `DESCANSO` acoplada) y `StrengthWorkoutScreen` reglado.
4. **[`TASK-0032`](../tasks/TASK-0032-wave10-p4-progreso-bio-atlas-perfil-and-share-card.md) — Fase 4 (`04 Progreso`, `Perfil` y `ShareCard`):** Cabezal mensual Pino+Liquen, Bio-Atlas dual con retículas y barra rayada Empuje/Tracción, curva semanal rayada a 45°, `UserProfileScreen` / `DeviceDiscoveryScreen` *Meridian* y `ShareCardBitmapRenderer`.
5. **[`TASK-0033`](../tasks/TASK-0033-wave10-p5-rowing-3d-meridian-cockpit-hud.md) — Fase 5 (`05 Remo 3D` Cabina HUD 2D):** `Rowing3DHud.kt` con 3 cápsulas superiores, consola arquitectónica inferior de 6 celdas, mini-curva de potencia de palada, adaptación 20:9/retrato y hojas 2D de Remo (`RowingLaunchSheet`, `CourseBuilderScreen`, `AiRowingCourseDialog`).
6. **[`TASK-0034`](../tasks/TASK-0034-wave10-p6-spanish-audit-unit-tests-and-quality-gates.md) — Fase 6 (Auditoría Español, Tests Unitarios y Quality Gates):** Verificación 100 % español sin enums crudos, tests unitarios JVM de cuantización del tambor rotativo y formateadores *Meridian*, promoción de specs `Draft → Approved` y ejecución completa de Quality Gates.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo 1 (Límites `detekt` / `ktlint`: `LongMethod <= 60`, `LongParameterList < 6`, `TooManyFunctions < 11`, líneas `<= 120`):**
  - **Mitigación:** Encapsular estado y acciones de cada componente nuevo en `data class` (`MeridianDrumState`, `MeridianDrumCallbacks`, `MeridianCockpitMetrics`) y dividir archivos por responsabilidad (`MeridianPrimitives.kt`, `MeridianFieldDock.kt`, `MeridianRotaryWeightDrum.kt`) manteniendo `<= 10` funciones por archivo/clase.
- **Riesgo 2 (Fricción en saltos grandes de peso dentro del tambor rotativo):**
  - **Mitigación:** `MeridianRotaryWeightDrum` soporta tanto arrastre continuo con ticks hápticos (`0,5 kg` / `1 lb`) como **toque directo sobre la cifra** para teclear inmediatamente cualquier carga exacta (`CompactWorkoutKeypad` inline).
- **Riesgo 3 (Colisión con evolución paralela del motor 3D Filament):**
  - **Mitigación:** Aislamiento total de ficheros: `PLAN-0011` solo toca la capa Compose 2D de `rowing-workout` e itera dinámicamente sobre `Rowing3DBiome.entries` sin asumir un número fijo de biomas ni cambiar `Rowing3DViewport`.
- **Riesgo 4 (Contraste del ecorché sobre fondo claro):**
  - **Mitigación:** Aplicar `ColorFilter.colorMatrix` calibrado para invertir/mapear las texturas `ecorche_*_base.jpg` a escultura marfil cálida de alto detalle sobre escenario `#FFFFFF` con superposición `BlendMode.SrcOver` / `Multiply` en `signalPersimmon` y `glacierFjord`.

---

## 6. Estrategia de verificación

- **Validación normativa SDD:** `powershell -ExecutionPolicy Bypass -File .\tools\spec-validator\validate-specs.ps1` (`0` errores y `0` enlaces rotos).
- **Tests unitarios JVM:** Tests de cuantización y conversión `kg`/`lb` del tambor Vernier, cálculo de puntos de la mini-curva de palada y regresión completa de `core`, `app` y `feature/*`.
- **Puerta de cierre obligatoria (coordinada sin solapar daemons Gradle):**
  ```powershell
  .\gradlew.bat ktlintFormat
  .\gradlew.bat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon
  ```
