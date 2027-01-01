# [CHG-0034] Pulido UX/UI Meridian, Anatomía Dual Compacta, Animaciones, Iluminación/Skybox 3D e Icono Retro-Tarjeta

- **ID:** `CHG-0034`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Specs afectadas:** [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan técnico asociado:** [`PLAN-0013`](../plans/PLAN-0013-ux-polish-animations-3d-sunlight-and-icon.md)

---

## 1. Contexto y objetivo

Incorporar 8 mejoras detectadas en pruebas reales sobre dispositivo físico (capturas de `Entrenar`, `Fuerza` y `Remo 3D`), priorizando claridad visual durante el entrenamiento, aprovechamiento del espacio, limpieza de microcopy, vitalidad interactiva, realismo de iluminación/cielo en el motor 3D y coherencia del icono de lanzamiento con la identidad *FitBud Meridian*.

---

## 2. Resumen de cambios

1. **Código visual de 3 estados en series de fuerza y contraste de `+2.5 kg`:**
   - **Completada:** fondo esmeralda suave, barra lateral y borde esmeralda sólido, casilla de verificación rellena en esmeralda con `✓` blanco.
   - **En curso:** fondo crema-melocotón, barra lateral y borde `2 dp` en Naranja Señal (`#FF521B`), sello compacto `"EN CURSO"`, botón de check con borde `#FF521B`.
   - **Pendiente:** fondo Piedra Caliza apagado, borde sutil y texto secundario.
   - Chip `+2.5 kg` de alto contraste (`#11241E` sobre `#C9F23A`) y chip `= Igualar` en `#158086` sobre `#DCEEEF`.
2. **Limpieza de `ENTRENAR` y contador real de historial en rutinas:**
   - Se retira el botón `"HEVY ✓"` de la cabecera de `ENTRENAR` (la importación permanece disponible en `Progreso → Datos` y `Perfil`).
   - La tercera celda de cada tarjeta de rutina sustituye `"Directo / FORMATO"` por el número real de veces que la rutina se ha completado según `WorkoutSessionEntity` (`"Nueva"` / `"1 vez"` / `"N veces"`).
   - Los subtítulos resuelven nombres legibles del catálogo en vez de IDs internos (`ex_...`, `hevy-ex-...`), y la etiqueta `"CATÁLOGO / HEVY"` pasa a `"FUERZA"` / `"REMO"` / `"MIXTO"`.
3. **Auditoría de microcopy sin meta-textos ni títulos en inglés:**
   - Se eliminan los kickers con `//` (`FITBUD // 01..04`, `CONSOLA BLE // ...`, `EXPEDICIÓN REMO 3D // RUTA 01`, `AI COACH // ...`, `BALANCE // ...`), frases decorativas sin información útil (`BRUMA MATINAL`, `BOSQUE MULTICAPA · AGUA ESPEJO`) y códigos técnicos (`FTMS · 01`, `WEAR · 02`).
   - Se localizan al español los títulos de los 4 recorridos por defecto en `OfflineCourseCatalog`.
4. **Animaciones y micro-interacciones:**
   - Transiciones direccionales `AnimatedContent` entre pestañas raíz, sub-pestañas (`Entrenar`, `Perfil`, `Progreso`) y overlays de entrenamiento/editor.
   - `AnimatedVisibility` para banners de undo, píldora de descanso, mini-banner de sesión minimizada y sugerencias one-tap.
   - Pulsaciones táctiles con `spring` en keycaps, pestañas del dock y conmutador mecánico; transiciones suaves de color en filas de serie y relleno animado en barras/altímetro.
5. **Anatomía dual (Anterior + Posterior) durante Fuerza:**
   - `DualMuscleEcorcheCanvas` incorpora modo `compactDual` que muestra simultáneamente ambas vistas (`FRONT` y `ESPALDA`) resaltando los músculos primarios/secundarios del ejercicio activo (incluyendo tríceps, dorsales, glúteos, espalda alta e isquios) sobre la fatiga acumulada atenuada de la sesión.
6. **Tarjeta anatómica compacta sin espacio vacío:**
   - `SplitHorizonStageCard` adopta altura fija compacta (`126 dp` expandida / `~50 dp` colapsada) con la columna oscura `pineInk` ocupando `100 %` del alto a la izquierda y el visor blanco dual (`148 dp`) a la derecha, eliminando el área blanca vacía inferior.
7. **Motor 3D de Remo — Luz solar, sombras PCF, skybox realista y texto `KM` al derecho:**
   - Corrección de mapeo vertical UV (`v0 = 1f, v1 = 0f`) en `ArchSignTextureFactory.buildSignboardMesh()` para eliminar la inversión vertical del texto (`KW` → `KM`).
   - Orientación solar frontal-oblicua (`sunDirection.z < 0`), mayor contraste sol/IBL (`sunIntensity = 122..138k`, `iblIntensity = 17.5..18.5k`), sombras PCF activadas explícitamente en `View` (`mapSize = 2048`, `shadowFar = 115 m`).
   - Niebla aérea más ligera (`fogDistance = 115..140 m`, `maximumOpacity = 0.56f`, `height = 18 m`) sincronizada con `PlanarReflectionController`, y praderas soleadas más amplias en `terrain_pbr.mat` (`shoreGravelMask` `< 0.24 m`, `mtnFactor` `5.2..12.0 m`).
   - Eliminación de la malla flotante `cloudsEntity`, cúpula `sky_clouds.mat` mejorada con cúmulos distantes sombreados y cirros altos, y skyboxes `.ktx` `128 px` (generados desde HDR `1024×512`) alineados con nubes realistas para los 4 biomas.
8. **Rediseño del icono adaptativo retro-tarjeta Meridian:**
   - Fondo Piedra Caliza (`#E4DFD1`) con ondas topográficas sutiles y tarjeta Pergamino (`#F8F5EC`) con marco/bisel Pino Profundo (`#11241E`), cabecera con LED Liquen (`#C9F23A`), silueta alpina/agua Fiordo (`#158086` / `#28A5AC`) y acento Naranja Señal (`#FF521B`), además de versión monocroma para Android 13+.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG34-01 (Estados de serie y anatomía dual compacta):**
  - **Given** una sesión de fuerza con series completadas, una activa y pendientes, y un ejercicio posterior (`TRICEPS` o `LATS`),
  - **When** se calcula el mapa muscular de cabecera y se renderizan las filas,
  - **Then** los 3 estados tienen códigos de color distintos, el chip `+2.5 kg` tiene contraste oscuro sobre Liquen, y `computeStageMuscleHighlights` prioriza el músculo primario (`1.0f`) sobre la fatiga atenuada (`<= 0.38f`) en un visor dual compacto sin huecos vacíos.
- **CA-CHG34-02 (Entrenar limpio y contador de historial):**
  - **Given** rutinas guardadas y sesiones previas en historial,
  - **When** se renderiza `ENTRENAR`,
  - **Then** no existe botón `"HEVY ✓"`, cada tarjeta muestra el conteo real (`"Nueva"`, `"1 vez"`, `"N veces"`), nombres legibles del catálogo y `0` meta-textos con `//` en toda la app.
- **CA-CHG34-03 (Animaciones e icono adaptativo):**
  - **Given** la app navegando entre pestañas, sub-pestañas y overlays,
  - **When** el usuario interactúa con controles,
  - **Then** las transiciones, barras de progreso, banners y keycaps se animan con fluidez y los recursos `ic_launcher_{background,foreground,monochrome}.xml` siguen la identidad retro-tarjeta Meridian.
- **CA-CHG34-04 (Motor 3D soleado, sombras PCF, skybox y cartel KM al derecho):**
  - **Given** los 4 biomas 3D, `ArchSignTextureFactory.buildSignboardMesh()`, `terrain_pbr.filamat`, `sky_clouds.filamat` y `.ktx` de entorno,
  - **When** se ejecuta `Rowing3DEngineTest`,
  - **Then** los vértices superiores del cartel mapean a `v = 1f` y los inferiores a `v = 0f`, los 4 biomas tienen luz solar frontal (`sunDirection.z < 0f`), alto contraste sol/IBL y niebla ligera, no existe malla `cloudsEntity` flotante, y todos los assets compilados existen y no están vacíos.
