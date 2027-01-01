# [CHG-0033] Evolución Visual Diorama Low-Poly v5.0 en 4 Biomas (Incluido Fiordo), Agua Espejo Recortada y Limpieza de Activos

- **ID:** `CHG-0033`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Specs afectadas:** [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md)
- **Plan técnico asociado:** [`PLAN-0012`](../plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md)
- **Coordinación paralela:** Frontera estricta de motor 3D coordinada con [`CHG-0032`](./CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md) (rediseño UI/HUD 2D *FitBud Meridian*)

---

## 1. Contexto y objetivo

Elevar la fidelidad visual del simulador 3D de remo (excluyendo el HUD 2D, gestionado de forma coordinada en `CHG-0032`) para reproducir con precisión la estética editorial *low-poly* de la referencia alpina y extender ese mismo nivel artístico y técnico a **4 escenarios 3D diferenciados**, desbloqueando `NORDIC_FJORD` (`"FIORDO"`) junto a `ALPINE_LAKE` (`"ALPINO"`), `CANYON_RIVER` (`"CAÑÓN"`) y `URBAN_WATERFRONT` (`"URBANO"`).

Decisiones de diseño confirmadas por el usuario:
1. **4 escenarios 3D completos:** Mejorar `ALPINO`, `CAÑÓN` y `URBANO` al nivel de la referencia e incorporar `FIORDO` (`NORDIC_FJORD`) con mapeo directo 1:1 desde `SceneryTheme.NORDIC_FJORD`.
2. **Limpieza escénica integral:** Eliminar confeti flotante, arcos de banderines festivos, boyas neón `Volt/Cian` y el avión girando a baja altura con estela, conservando únicamente aves discretas a gran altura y pórticos `KM` integrados en cada bioma.
3. **Clima dinámico con variación sutil:** Rediseñar `DynamicSkyMoodController` (`CHG-0027`) para que module sutilmente la paleta canónica de cada bioma según `WorkoutSkyPhase` (`WARMUP`, `MAIN_WORK`, `PEAK_INTERVAL`, `COOLDOWN`) sin sobrescribir la identidad cromática del cielo ni del agua, sincronizando niebla y luz solar.
4. **Eliminación de activos huérfanos:** Retirar de `android/app/src/main/assets/` los 25 modelos `.glb` y las 5 texturas JPG de terreno que el motor *flat-shaded* ya no muestrea (junto con `GlbPropCatalog.kt`), ahorrando ~15 MB de VRAM y reduciendo peso de APK.

---

## 2. Resumen del cambio

1. **Cámara a ras de agua, gradación `AgX` y atmósfera multicapa (`BoatPhysicsController`, `BiomeEnvironmentManager`, `DynamicSkyMoodController`):**
   - Cámara baja (`camY ≈ 1.18 m`, `lookTargetY ≈ 1.28 m` a `-28 m`, FOV `46°` horizontal / `54..62°` vertical) ampliando el espejo de agua en primer plano y dando escala monumental a pórticos, bosques y cumbres.
   - Adopción de `ToneMapper.AgX()` con equilibrio `IBL / Sol` suave para sombras iluminadas por rebote celeste-pizarra sin verdes ni azules neón, y perspectiva aérea progresiva (`maximumOpacity = 0.90f`) que funde montañas y arboledas lejanas en bruma cálida.
   - `DynamicSkyMoodController` pasa a operar como modulador multiplicativo sutil (`±6..12 %` en calidez/elevación solar y brillo acuático) anclado al `FilamentBiomeConfig` del bioma activo (`MAIN_WORK` = `100 %` paleta canónica de referencia).
2. **Nubes 3D facetadas con sombreado, macizos en 3 capas y línea de árboles distante difuminada (`HorizonAndSkyController`, `ProceduralTerrainMeshBuilder`, `Rowing3DMath`):**
   - `sky_clouds.mat` renderiza un gradiente atmosférico limpio con resplandor solar suave, acompañado de **nubes volumétricas 3D *low-poly* facetadas** flotando entre las cumbres con iluminación cálida superior y sombra suave inferior.
   - Terreno con *jitter* determinista `(x, z)` y giro de diagonales por gradiente (eliminando el patrón de rejilla regular), riberas inclinadas desde la orilla, paredes de valle de `95–175 m` y **anillos multicapa de macizos entrelazados (`340 m` y `760 m`) + cortina continua de siluetas de árboles lejanos difuminada en la bruma** cerrando el punto de fuga del río.
3. **Geometría *low-poly* de autor en 4 biomas y *Static Chunk Batching* (`FlatLowPolyMeshBuilder`, `ProceduralPlaceholderMeshes`, `InstancedPropPool`, `ArchSignTextureFactory`):**
   - Coníferas estilizadas de 5–7 faldas cónicas acampanadas (8–9 lados con faldón inferior biselado y **cero rayado artificial par/impar**), estratificadas en **3 capas de profundidad forestal** (primer plano ribereño, ladera media densa y trasfondo brumoso).
   - Rocas angulares talladas por planos (*planar-cut boulders*) + escollera continua de cantos ribereños que rompe la transición agua-tierra.
   - Pórticos `KM` proporcionados (`~10.4 m × 4.9 m`) cada `500 m` con pilares dobles en agua somera, **vallas rústicas de 2 travesaños hacia ambas orillas** y **cartel de 3 tablones horizontales suspendido *debajo* de la viga** mediante 2 tirantes oscuros (`"500 M"`, `"KM 1.0"`, `"KM 1.5"`, ...), adaptados arquitectónicamente a `ALPINO`, `CAÑÓN`, `URBANO` y `FIORDO`.
   - *Static Chunk Batching*: fusión por chunk (`200 m`) de toda la geometría estática `PropPBR` en un único buffer de vértices/índices por chunk (`5` *draw calls* para `1.500+` props totales, `0` asignaciones GC en `onFrame`).
4. **Agua espejo recortada con micro-rizado horizontal anisotrópico (`PlanarReflectionController`, `water_pbr.mat`):**
   - Resolución `768×384` en `PlanarReflectionController` y descarte/cota limpia de geometría bajo `y = 0` para impedir fugas de bases sumergidas en el espejo.
   - `water_pbr.mat` muestrea `textures/water_normal.png` en doble escala anisotrópica horizontal junto con ondas analíticas finas, elimina la franja blanca gruesa de orilla y corrige/suaviza la perturbación trasera sin pintar espuma por delante de la cámara.
5. **Limpieza de activos y entorno KTX para `NORDIC_FJORD`:**
   - Eliminación de `assets/models/*.glb`, `ATTRIBUTION_CC0.txt`, `GlbPropCatalog.kt` y las 5 texturas JPG de terreno sin uso (conservando `textures/water_normal.png`).
   - Empaquetado/respaldo de `environments/fjord_{ibl,skybox}.ktx` y recompilación de los 5 `.filamat` con `matc v1.56.0`.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG33-01 (4 Biomas 3D incluido Fiordo Nórdico):**
  - **Given** los 4 valores de `SceneryTheme` en dominio (`ALPINE_LAKE`, `NORDIC_FJORD`, `CITY_RIVER`, `SUNSET_BAY`),
  - **When** se invoca `toDefault3DBiome()` y se construyen chunks de terreno, agua y props,
  - **Then** cada tema mapea a su propio `Rowing3DBiome` (`ALPINO`, `FIORDO`, `URBANO`, `CAÑÓN`) con paleta, relieve, vegetación y pórticos `KM` exclusivos y periódicos en `WORLD_PERIOD_Z = 1000 m`.
- **CA-CHG33-02 (Pórtico `KM` colgante, limpieza escénica y estratificación forestal en 3 capas):**
  - **Given** las colocaciones y mallas generadas por `InstancedPropPool` y `ArchSignTextureFactory`,
  - **When** se inspeccionan los chunks de `1000 m` y `DynamicParticlesAndAerialController`,
  - **Then** existen pórticos `KM` cada `500 m` con cartel suspendido **por debajo** de la viga (`maxY` del cartel `< minY` superior de la viga) y vallas laterales, `0` instancias de confeti/banderines/avión/boyas neón, y `>= 140` árboles/elementos de bosque en 3 bandas de distancia en `ALPINE_LAKE` y `NORDIC_FJORD` pre-combinados por chunk.
- **CA-CHG33-03 (Variación climática sutil anclada al bioma):**
  - **Given** `DynamicSkyMoodController` configurado con `Rowing3DBiome.ALPINE_LAKE` vs `Rowing3DBiome.CANYON_RIVER`,
  - **When** transiciona entre `WARMUP`, `MAIN_WORK`, `PEAK_INTERVAL` y `COOLDOWN`,
  - **Then** en `MAIN_WORK` conserva exactamente la paleta canónica de cada bioma y en el resto de fases aplica una variación acotada (`<= 18 %` por canal) manteniendo diferenciados el agua turquesa alpina y el cielo/agua de cañón, urbano y fiordo sin asignaciones por frame.
- **CA-CHG33-04 (Limpieza de activos huérfanos y compilación `.filamat`):**
  - **Given** el directorio `android/app/src/main/assets/`,
  - **When** se ejecuta la suite `Rowing3DEngineTest` y los Quality Gates,
  - **Then** no existen archivos `.glb` ni texturas JPG de terreno huérfanas, están presentes los 5 `.filamat` compilados con `matc v1.56.0`, `textures/water_normal.png` y los `.ktx` de entorno, y pasan `validate-specs.ps1`, `ktlintCheck`, `detekt`, `test` y `:app:assembleDebug`.
