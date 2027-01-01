# [UI-0007] Sistema de Diseño FitBud Meridian — Alpine Field OS (v1.2.0)

- **ID:** `UI-0007`
- **Título:** `Sistema de Diseño FitBud Meridian (Cartografía Alpina × Instrumentación Física de Campo)`
- **Estado:** `Approved`
- **Versión:** `1.2.0`
- **Módulo Android asociado:** `android/core/ui`, `android/app`, `android/feature/*`
- **Cambio origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md)
- **ADRs / Specs relacionados:** [`CONST-0001`](../constitution.md), [`ADR-0005`](../architecture/adr/ADR-0005-filament-sceneview-3d-engine.md), [`UI-0001`](./navigation-and-design-system.md), [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md), [`UI-0006`](./UI-0006-kinetic-ribbon-design-system.md)

---

## 1. Contexto y objetivo

**FitBud Meridian (*Alpine Field OS*)** dota a FitBud de una identidad gráfica e interactiva propia que conecta la interfaz de entrenamiento y salud con el entorno natural exterior del Remo 3D. En lugar de recurrir a temas oscuros genéricos o tarjetas blancas neutras, *Meridian* combina la estética de un **cuaderno cartográfico alpino** (papel piedra caliza, curvas de nivel topográficas, tramas técnicas a 45°, pases troquelados) con la ergonomía de **instrumentos físicos anodizados de campo** (bordes arquitectónicos `1.5dp`, biseles táctiles tipo *keycap* de `3dp`, interruptores mecánicos empotrados y tambor rotativo de carga).

---

## 2. Alcance

### In-Scope (Incluido)
- Tokens cromáticos, tipográficos, de borde, bisel y tramas de **FitBud Meridian** (modo diurno principal *Piedra Caliza & Pino* + variante nocturna opcional *Pino Nocturno* respetando la preferencia de tema del usuario).
- Biblioteca de componentes reutilizables en `android/core/ui` (`MeridianFieldModule`, `MeridianKeycapButton`, `MeridianMechanicalSwitch`, `MeridianPerforatedTicket`, `MeridianHatchedGauge`, `MeridianViewfinderBox`, `MeridianPorcelainEcorcheCanvas`, `MeridianRotaryWeightDrum` y `MeridianFieldDock`).
- Rediseño cohesivo de las 5 vistas principales (`01 Inicio`, `02 Entrenar`, `03 Fuerza`, `04 Progreso`, `05 Remo 3D HUD`) más `Perfil/Equipos`, `ShareCardBitmapRenderer` e icono adaptativo del launcher.

### Out-of-Scope (Excluido explícitamente)
- Cambios en entidades o casos de uso de `android/core/domain`.
- Modificaciones en protocolos GATT/FTMS/ProForm (`PROTO-0001`, `PROTO-0002`) o mensajería Wear OS (`PROTO-0003`).
- Cambios en el esquema de base de datos cifrada Room/SQLCipher (`ADR-0002`, `ADR-0007`).

---

## 3. Historias de usuario

- **HU-01:** Como atleta que alterna fuerza y remo FTMS, quiero una interfaz diurna de alto contraste con botones tipo *keycap* físico y navegación inferior despejada, para operar la app con sudor o fatiga sin toques accidentales ni controles solapados.
- **HU-02:** Como usuario de entrenamiento de fuerza, quiero ajustar peso y repeticiones en un controlador inferior 100 % opaco con tambor graduado y barra de descanso integrada, mientras veo los músculos implicados en un visor biomecánico limpio, para registrar series en menos de 2 segundos.
- **HU-03:** Como usuario que revisa su evolución, quiero conservar la lectura inmediata del resumen mensual, el atlas muscular 3D dual Empuje/Tracción y la curva de volumen semanal bajo el mismo lenguaje visual del resto de la app.
- **HU-04:** Como remero en vista panorámica 20:9, quiero una cabina instrumental compacta con curva de potencia de palada en vivo y horizonte central despejado, para disfrutar de la profundidad atmosférica del lago alpino sin elementos flotantes invadiendo el río.

---

## 4. Requisitos funcionales y tokens del sistema

### 4.1 Paleta semántica (`FitBudTheme.kt`)
- **RF-MER-01 (Superficies y trazos):**
  - `canvasLimestone`: `#E4DFD1` (con micro-retícula punteada cada `14.dp` al `10 %` de opacidad y ondas topográficas SVG/Canvas al `6–9 %` en cabecera).
  - `surfaceParchment`: `#F8F5EC` · `surfaceParchmentWarm`: `#EFEBE0` · `surfaceRecessedTrack`: `#D7D1C1`.
  - `pineInk`: `#11241E` (trazo estructural `1.5.dp`, bisel físico `3.dp`, tipografía principal y módulos de telemetría viva) · `pineContainerMid`: `#19322A`.
  - `inkMuted`: `#55635D` · `inkSubtle`: `#7E8A84`.
  - `electricLichen`: `#C9F23A` (puntuaciones vivas sobre `pineInk`, pestaña activa en `MeridianFieldDock`, sellos de récord/PR y LEDs BLE activos).
  - `signalPersimmon`: `#FF521B` · `persimmonTint`: `#FFE6DD` (carga de empuje, serie activa, CTAs primarios, tecla `+` y botón `FIN`).
  - `glacierFjord`: `#158086` · `fjordTint`: `#DCEEEF` (remo, carga de tracción, curvas de evolución y progreso acuático).
  - Variante nocturna opcional (*Pino Nocturno*, cuando el usuario fuerce tema oscuro en Ajustes): lienzo `#0E1A16`, módulos `#152620`, borde `#2D4A40`, texto `#F2EFE6`, conservando `electricLichen`, `signalPersimmon` y `glacierFjord` con contraste WCAG AA `>= 4.5:1`.

### 4.2 Tipografía y numeración
- **RF-MER-02 (Jerarquía tipográfica):**
  - **Masthead Display (`Space Grotesk`, Bold/ExtraBold `800–900`):** títulos de sección en mayúsculas (`26–28.sp`, tracking `-0.035em`) precedidos por un subtítulo corto monoespaciado en español (`JetBrains Mono`, `9.5–10.sp`, sin separadores `//` ni numeración interna).
  - **Cuerpo (`Inter`, `500–700`):** descripciones, nombres de ejercicios y subtítulos con legibilidad óptima en español.
  - **Telemetría y sellos (`JetBrains Mono` / `Space Grotesk` con `fontFeatureSettings = "tnum"`):** obligatorio en cronómetros, cargas (`kg`/`lb`), ritmos (`/500m`), cadencias (`SPM`), vatios y fechas.

### 4.3 Componentes estructurales (`android/core/ui`)
- **RF-MER-03 (`MeridianFieldModule` y `MeridianKeycapButton`):**
  - Toda tarjeta principal dibuja marco `1.5.dp` en `pineInk`, radio `18.dp` y sombra sólida desplazada `+3.dp` en Y (`0 3dp 0 #11241E`, sin difuminado gris genérico).
  - `MeridianKeycapButton` anima su desplazamiento vertical `+2.dp` al pulsar (`collectIsPressedAsState`), reduciendo su bisel inferior a `0.5.dp` y disparando `FitBudHapticEvent.NUMERIC_TICK`.
- **RF-MER-04 (`MeridianMechanicalSwitch`, `MeridianHatchedGauge` y `MeridianViewfinderBox`):**
  - `MeridianMechanicalSwitch` sustituye las pilas de chips/pestañas planas por un carril empotrado (`#D7D1C1`, borde `1.5.dp`) con tecla activa elevada (`#F8F5EC`).
  - `MeridianHatchedGauge` dibuja barras de progreso y balance Empuje/Tracción con relleno sólido más trama diagonal técnica a `-45°` en la capacidad restante.
  - `MeridianViewfinderBox` enmarca vistas anatómicas 3D y miniaturas de escenarios 3D sobre fondo `#FFFFFF` con cuatro crucetas de calibración (`⌜ ⌝ ⌞ ⌟`) en las esquinas.
- **RF-MER-05 (`MeridianFieldDock`):**
  - Navegación flotante inferior compuesta por cápsula `pineInk` (`58.dp` de alto, radio `18.dp`) con 4 destinos fijos: `INICIO`, `ENTRENAR`, `PROGRESO` y `PERFIL` (pestaña activa resaltada con pastilla sólida `electricLichen` y texto `pineInk`), acompañada a la derecha por la tecla independiente `+` (`56×56.dp`, `signalPersimmon`, bisel `3.5.dp`) que abre la hoja de lanzamiento rápido (sesión libre de fuerza, remo 3D o HIIT).
  - Queda eliminado cualquier rail vertical lateral en todas las pantallas, incluido `Rowing3DHud`.

### 4.4 Especificación pantalla por pantalla
- **RF-MER-06 (`01 · INICIO` — Cuaderno Diario):**
  1. Cabecera `FITBUD // 01 · CUADERNO DIARIO` + `INICIO` + tecla estado BLE (`● N BLE`) + acceso rápido a avisos/ajustes.
  2. **Módulo Héroe de Biodisponibilidad:** cubierta superior `pineInk` con puntuación en `electricLichen` (`84 /100`), estado verbal, barra altimétrica rayada y grilla inferior de 3 celdas regladas (`Sueño | VFC | FC Reposo`).
  3. **Pase Troquelado AI Coach (`MeridianPerforatedTicket`):** muescas semicirculares laterales, matriz izquierda perforada con duración/ejercicios, recomendación diaria contextual y tecla `INICIAR →` en `signalPersimmon`.
  4. **Bento Asimétrico de 2 Columnas:** tarjeta izquierda `REMO 3D` con visor alpino, etiqueta `KM` y tecla `ZARPAR ↗` en `glacierFjord`; tarjeta derecha con **calendario mensual tipo matriz perforada (`7 columnas`)** coloreando días de Fuerza (`signalPersimmon`), Remo (`glacierFjord`), sesiones dobles (diagonal bicolor) y día actual (`electricLichen`).
- **RF-MER-07 (`02 · ENTRENAR` — Estudio BLE y Cartuchos):**
  1. Interruptor mecánico de 3 posiciones: `RUTINAS | REMO 3D | EQUIPOS` (integrando el descubrimiento BLE limpio sin duplicar pantallas).
  2. **Consola *Patchbay* BLE (`pineInk`):** pods gemelos de estado en tiempo real para máquina FTMS/ProForm (`ProForm Sport RL`) y wearable (`Pixel Watch` / banda HRM).
  3. **Cartuchos de Rutina:** tarjetas con lomo vertical numerado (`01 EMPUJE`, `02 TRACCIÓN`), sellos de origen (`HEVY SYNC`, `CATÁLOGO`), barra rayada de predominancia muscular, grilla de 3 métricas y tecla `▶` de inicio directo.
  4. **Tarjeta de Expedición Remo 3D:** vista panorámica con retículas, distancia/nivel y tecla `ZARPAR →`.
- **RF-MER-08 (`03 · FUERZA` — Visor Biomecánico y Tambor Rotativo):**
  1. Cabecera de sesión activa con botón `<`, `EJERCICIO X DE N`, título de rutina, cronómetro vivo en `pineInk` + LED `electricLichen` y tecla `FIN` en `signalPersimmon`, seguida de barra segmentada por bloques de ejercicio.
  2. **Cabezal Partido del Ejercicio Activo:** izquierda en `pineInk` con grupo muscular, nombre del ejercicio, objetivo, RPE y pulso vivo; derecha con busto anatómico 3D en porcelana dentro de `MeridianViewfinderBox` (colapsable mediante toque).
  3. **Libro Reglado de Series:** columnas alineadas (`SER | ANTERIOR | KG | REPS | OK`), sellos inline de sobrecarga/PR en `electricLichen`, fila activa resaltada en `persimmonTint` sin duplicar altura, pie `+ AÑADIR SERIE` y módulo compacto `SIGUIENTE EJERCICIO + 1RM EST.`.
  4. **Controlador Inferior Acoplado 100 % Opaco:** tira superior `pineInk` de descanso activo (`DESCANSO MM:SS` + `-15S / +15S / SALTAR ⏭`) acoplada sin flotar sobre botones, seguida del **tambor rotativo `MeridianRotaryWeightDrum`** (arrastre horizontal con pasos de `0,5 kg` / `1 lb` + toque sobre la cifra para abrir entrada numérica exacta), control `- / +` de repeticiones y tecla `REGISTRAR SERIE ✓` en `signalPersimmon`.
- **RF-MER-09 (`04 · PROGRESO` y `PERFIL`):**
  1. Interruptor mecánico `RESUMEN | CUERPO | SESIONES` + selector temporal `1 MES ▾` y botón de tarjeta compartible (`ShareCardBitmapRenderer` actualizado a estética *Meridian*).
  2. **Módulo Balance Mensual:** cabezal `pineInk` con titular en lenguaje natural (`+48% volumen total` + sello `↗ RÉCORD`) y grilla de 3 celdas (`Volumen | Sesiones | Remo 3D`).
  3. **Atlas Biomecánico Dual (`MeridianPorcelainEcorcheCanvas`):** figuras Anterior y Posterior en acabado porcelana marfil sobre escenario `#FFFFFF` con retículas, barra rayada `EMPUJE % / TRACCIÓN %` y sellos de series por músculo.
  4. **Curva Topográfica de Volumen:** spline suave en `glacierFjord` con área rayada a 45°, etiqueta de pico en `signalPersimmon` y estados vacíos limpios sin `MÁX 1 kg` ni `P1..P5`.
  5. **`PERFIL`:** módulos *Meridian* limpios para datos fisiológicos, unidades (`Métrico | Imperial`), importación Hevy CSV, Health Connect y respaldo Google Drive / SAF con notificaciones breves `ActionFeedbackNotice`.
- **RF-MER-10 (`05 · REMO 3D HUD` e Icono Adaptativo):**
  1. En `Rowing3DHud.kt`: 3 cápsulas superiores (`LAGO ALPINO / BIOMA`, barra central de ruta rayada `TIEMPO + PROGRESO + METROS`, y cápsula `pineInk` de pulso/zona) + **consola inferior arquitectónica de 6 celdas** (celda `pineInk` con ritmo `/500M` en `electricLichen` y fase `ATAQUE/RECOBRO`, celda `SPM`, celda `VATIOS`, mini-curva en vivo de potencia de palada, ajuste FTMS `− / NIV / +`, y controles `⏸` + `FIN`), adaptativa a orientación horizontal `20:9` y vertical.
  2. **Icono Adaptativo retro-tarjeta Meridian (`ic_launcher_*`, `CHG-0034`):** fondo **Piedra Caliza** (`#E4DFD1`) con ondas topográficas sutiles, tarjeta **Papel Pergamino** (`#F8F5EC`) con marco/bisel `#11241E`, banda superior `#11241E` con indicador **Liquen Eléctrico** (`#C9F23A`), emblema alpino/agua en **Azul Fiordo** (`#158086` / `#28A5AC`) y acento energético en **Naranja Señal** (`#FF521B`), además de versión monocroma para Android 13+.

### 4.5 Actualizaciones v1.1.0 (`CHG-0034`)
- **Microcopy limpio y útil:** Se prohíben meta-textos con separadores `//`, códigos internos (`FTMS · 01`, `WEAR · 02`), textos promocionales redundantes (`BRUMA MATINAL`, `BOSQUE MULTICAPA · AGUA ESPEJO`) e identificadores crudos (`ex_...`, `hevy-ex-...`). Todo recorrido por defecto y cabecera visible se muestra en español natural.
- **Entrenar y rutinas:** Se retira `"HEVY ✓"` de la cabecera de `ENTRENAR`. La 3ª celda de cada cartucho de rutina muestra las veces realizadas desde el historial (`"Nueva"`, `"1 vez"`, `"N veces"`).
- **Código visual de 3 estados en series de Fuerza:**
  - *Completada:* fondo esmeralda suave (`#D8F0E2` día / `#143528` noche), barra y borde esmeralda (`#15804E` / `#2EC27E`), casilla sólida esmeralda con `✓` blanco.
  - *En curso:* fondo crema-melocotón (`#FFEFE6` / `#3A1E15`), barra y borde `2.dp` Naranja Señal (`#FF521B`), sello `"EN CURSO"`, chip `+2.5 kg` en `#11241E` sobre `#C9F23A` y chip `= Igualar` en `#158086` sobre `#DCEEEF`.
  - *Pendiente:* fondo caliza apagado (`#F2EEE3` / `#162620`), borde sutil y texto secundario.
- **Anatomía dual compacta (`SplitHorizonStageCard`):** altura compacta `126.dp` expandida (`~50.dp` colapsada) con columna izquierda `pineInk` al `100 %` de altura (sin huecos vacíos) y visor blanco derecho (`148.dp`) renderizando simultáneamente `FRONT` y `ESPALDA` en `DualMuscleEcorcheCanvas(compactDual = true)`.
- **Animaciones y micro-interacciones:** transiciones direccionales `AnimatedContent` entre pestañas/sub-pestañas/overlays, `AnimatedVisibility` para banners/descanso/sugerencias one-tap, `animateColorAsState`/`animateFloatAsState` para estados de fila y barras de progreso, y respuesta táctil con `spring` en keycaps, dock e interruptores mecánicos.

### 4.6 Actualizaciones v1.2.0 (`CHG-0035`)
- **Purga de componentes heredados obsoletos:** eliminados `ReadinessBadgeCard.kt`, `KineticThumbRail`, `KineticFloatingBottomDock`, `LocalKineticRailSide`, `LocalHasTopCornerRail`, `kineticRailTopSafePadding`, `techGridBackground`, `SciFiHudBackground`, `HudPanel`, `HeartRateZonePill`, `bustOnly`, `ExerciseCatalogSection`, `computeDominantMuscleSets` y tokens sin uso en `FitBudTheme.kt`.
- **Limpieza de ajustes sin efecto:** retirado el interruptor `"Cinta rápida de Remo 3D a la izquierda"` en `Perfil` (ya no existe rail lateral) y los parámetros muertos `railSide` / `isRailOnLeft` / `onToggleRailSide`, manteniendo `QolPreferencesStore` retrocompatible con datos guardados previos.

---

## 5. Requisitos no funcionales

- **RNF-01 (Rendimiento UI y 60 FPS):** El redibujado de `MeridianRotaryWeightDrum`, las curvas topográficas y la mini-curva de potencia en `Rowing3DHud` deben usar `drawBehind` / `Path` cacheados con `remember`, garantizando `0` recomposiciones globales innecesarias por frame.
- **RNF-02 (Accesibilidad y Contraste):** Todos los pares texto/fondo cumplen WCAG AA (`>= 4.5:1`; `#11241E` sobre `#F8F5EC` supera `13.5:1`; `#C9F23A` sobre `#11241E` supera `10.8:1`) y áreas táctiles mínimas `>= 48.dp` (`>= 42.dp` compactas con padding táctil expandido).
- **RNF-03 (Privacidad):** Cero exposición de PII o lecturas biométricas crudas en logs (`CONST-0001` §7).

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| Ejercicio de peso corporal en Fuerza | `isBodyweight == true` | `MeridianRotaryWeightDrum` conmuta a modo lastre opcional (`+0,0 kg`) o prioriza repeticiones sin emitir falsos PR de carga. |
| Salto grande de carga (p. ej. `20 kg → 100 kg`) | Usuario toca la cifra del tambor | Se despliega entrada numérica directa en el propio panel acoplado para teclear el peso exacto sin arrastrar `80 kg`. |
| Sin sesiones previas / gráfica vacía | `sessions.isEmpty()` | Se muestra tarjeta *Meridian* de estado vacío accionable con escala limpia, nunca `MÁX 1 kg` ni etiquetas `P1..P5`. |
| Pantalla estrecha o retrato en Remo 3D | `maxWidth < 600.dp` | La consola inferior de 6 celdas se pliega limpiamente en 2 filas compactas dentro del mismo marco `2.dp #11241E` respetando `navigationBarsPadding()`. |

---

## 7. Contratos y modelos afectados

- Entidades de dominio (`specs/domain/`): sin cambios (`DOM-0001`, `DOM-0002`, `DOM-0003` intactos).
- Contratos (`specs/contracts/`): sin cambios (`CONT-WEAR-001`, `CONT-WEAR-002`, `CONT-HIST-001`, `CONT-AI-EXPORT-001`, `CONT-GEMINI-001`, `CONT-HEVY-CSV-001` intactos).
- Pantallas / flujos UI (`specs/ui/`): evoluciona [`UI-0006`](./UI-0006-kinetic-ribbon-design-system.md), [`UI-0001`](./navigation-and-design-system.md) y [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md); se coordina con [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md) (`v5.1.0`).

---

## 8. Criterios de aceptación (Given / When / Then)

- **CA-MER-01 (Tokens y Primitivos):**
  - **Given** la aplicación iniciada en modo estándar
  - **When** se renderiza cualquiera de las pantallas raíz (`Inicio`, `Entrenar`, `Progreso`, `Perfil`)
  - **Then** se aplica el lienzo `#E4DFD1` con cabecera topográfica, tarjetas `#F8F5EC` con borde `1.5.dp #11241E` y bisel `3.dp`, y `MeridianFieldDock` inferior sin ningún rail lateral flotante.
- **CA-MER-02 (Inicio Bento y Pase Troquelado):**
  - **Given** datos de disponibilidad, recomendación diaria e historial del mes en curso
  - **When** el usuario abre `Inicio`
  - **Then** visualiza el altímetro `pineInk` + `electricLichen`, el pase troquelado de AI Coach y la fila Bento de 2 columnas con Remo 3D a la izquierda y la matriz mensual perforada de 7 columnas a la derecha sin solapes.
- **CA-MER-03 (Entrenar Patchbay y Cartuchos):**
  - **Given** rutinas guardadas/importadas de Hevy y estado BLE disponible
  - **When** el usuario abre `Entrenar`
  - **Then** puede alternar `RUTINAS | REMO 3D | EQUIPOS` en `MeridianMechanicalSwitch`, ver la consola *Patchbay* (`ProForm Sport RL` / wearable) y lanzar rutinas desde sus cartuchos numerados con un toque.
- **CA-MER-04 (Fuerza Visor + Tambor Rotativo):**
  - **Given** una sesión de fuerza activa
  - **When** el usuario selecciona una serie pendiente
  - **Then** el controlador inferior 100 % opaco muestra la tira `DESCANSO` acoplada (si está activa) y permite ajustar carga tanto arrastrando `MeridianRotaryWeightDrum` (`0,5 kg`) como tocando el valor para entrada directa, sin ocultar filas de series ni botones.
- **CA-MER-05 (Progreso Bio-Atlas de Porcelana):**
  - **Given** sesiones registradas en los últimos 30 días
  - **When** el usuario abre `Progreso`
  - **Then** visualiza el balance mensual en cabezal `pineInk`, el doble modelo anatómico en acabado porcelana sobre fondo blanco con retículas `⌜ ⌝ ⌞ ⌟` y barra rayada Empuje/Tracción, y la curva semanal con relleno rayado a 45°.
- **CA-MER-06 (Cabina Remo 3D 20:9):**
  - **Given** una sesión activa en `RowingWorkoutScreen`
  - **When** se muestra `Rowing3DHud` sobre `Rowing3DViewport`
  - **Then** aparecen las 3 cápsulas superiores y la consola arquitectónica inferior con curva de potencia de palada en vivo, cero rail lateral y horizonte central despejado.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Escenario / Test de verificación | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-MER-01..05` | `CA-MER-01` | Tests unitarios de tema/formateadores + inspección Compose | `android/core/ui/` |
| `RF-MER-06..07` | `CA-MER-02`, `CA-MER-03` | Tests de estado de calendario/catálogo + `:app:testDebugUnitTest` | `android/app/` |
| `RF-MER-08` | `CA-MER-04` | Tests unitarios de cuantización del tambor Vernier y sobrecarga | `android/feature/strength-workout/`, `android/core/ui/` |
| `RF-MER-09` | `CA-MER-05` | Tests de `WorkoutHistoryAnalytics` y `ShareCardBitmapRenderer` | `android/feature/workout-history/`, `android/feature/device-discovery/` |
| `RF-MER-10` | `CA-MER-06` | `Rowing3DEngineTest` y verificación de layout 20:9 / retrato | `android/feature/rowing-workout/` |
