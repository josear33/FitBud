# [CHG-0024] Recreación Exacta 1:1 del Entorno 3D de Muestra (*Flat-Shaded Low-Poly* + Reflejo Planar Real + Arcos `KM`)

- **ID:** `CHG-0024`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** `UI-0005` (`v5.0.0`), `SPEC-0002`
- **Contexto:** Tras analizar fotograma a fotograma el vídeo de muestra (`gemini_generated_video_4bc182fb.mp4`), se identificaron los 7 factores visuales que lo definen y que el motor anterior no reproducía: (1) reflejo en espejo **real** del entorno sobre agua turquesa cristalina con ondas horizontales, (2) canal íntimo de `~16 m` de ancho con curvas muy suaves, (3) geometría **100% *flat-shaded* facetada** esculpida a medida (árboles frondosos de 3–4 icosaedros grandes sobre troncos bifurcados en Y, pinos de pirámides hexagonales anchas, cordón continuo de rocas facetadas gris claro y praderas bajas de verde lima luminoso), (4) arcos rústicos de madera cada `100 m` alternando cartel pintado (`KM 1.0`, `500 m`) y guirnaldas de banderines coloridos con confeti festivo, (5) sombras solares diagonales nítidas (`2048 px`) sobre el césped, (6) cordillera de picos triangulares facetados en segundo plano bañados por bruma cálida crema-celeste, y (7) mantenimiento íntegro del HUD actual de FitBud sin proa de canoa.

---

## Arquitectura técnica de la solución

1. **Reflejo Planar en Tiempo Real (`PlanarReflectionController.kt` + `water_pbr.mat`)**:
   - `RenderTarget` offscreen (`512×256`, `R11F_G11F_B10F` + `DEPTH24`) renderizado mediante `Renderer.renderStandaloneView(reflectionView)` en `onFrame` (antes de `Renderer.beginFrame()` de `SceneView`), con cámara espejada en `-camY` y ocultación temporal de `waterEntity`.
   - `water_pbr.mat` muestrea `reflectionMap` mediante `getNormalizedViewportCoord().xy` (con Y invertida y ondas sinusoidales horizontales suaves) mezclándolo vía Fresnel con el cuerpo turquesa cristalino, espuma sutil junto a las rocas de orilla y estela suave.
2. **Mallas 100% *Flat-Shaded* Esculpidas a Medida (`FlatLowPolyMeshBuilder.kt` + `ProceduralPlaceholderMeshes.kt`)**:
   - Emisión por triángulo con vértices no compartidos y normal de cara exacta `(v1 - v0) × (v2 - v0)`:
     - `addFlatIcosahedron`: icosaedros facetados de 20 caras para copas frondosas (verde lima `#7AC038` / esmeralda `#4E982C` / sombra `#2B6224`) y arbustos.
     - `addFlatPyramidCone`: pirámides hexagonales anchas y solapadas para pinos alpinos.
     - `addFlatRockPolyhedron`: rocas poliedro gris claro/medio alineadas formando un borde continuo en ambas orillas.
     - `WOODEN_ARCH_SIGN` (`BRIDGE_*`) con cartel curvo texturizado vía `arch_sign.filamat` (`ArchSignTextureFactory.kt`: `"KM 1.0"` / `"500 m"`) y `WOODEN_ARCH_BUNTING` con banderines de colores.
3. **Terreno en 2 Planos, Sombras `2048 px` y Atmósfera Soleada (`Rowing3DMath.kt`, `terrain_pbr.mat`, `sky_clouds.mat`, `BiomeEnvironmentManager.kt`)**:
   - Río íntimo (`halfWidth ≈ 8.2 m`, curvatura suave `±8.5 m`), lecho plano `-0.06 m`, ribera herbosa llana (`y = 0.65..2.6 m` hasta `24 m`) para que las sombras diagonales (`mapSize = 2048`) destaquen con máxima nitidez, y ascenso rápido de cordillera picuda facetada detrás del bosque (`bankDist > 26 m`).
   - Adaptación coherente a `ALPINO` (clon 1:1 del vídeo), `CAÑÓN` (dorado cálido con mesetas y cactus facetados) y `URBANO` (atardecer cálido con edificios estilizados e iluminación ribereña).
4. **Composición de Riberas y Confeti (`InstancedPropPool.kt` + `DynamicParticlesAndAerialController.kt`)**:
   - Cordón continuo de rocas cada `4 m`, matojos de hierba cada `6.5 m`, doble fila arbolada con claros soleados, arcos rústicos cada `100 m` y ráfaga de `40` partículas de confeti low-poly (`0 GC` en `onFrame`) sobre los arcos festivos.

---

## Criterios de verificación

1. `water_pbr.mat` declara `reflectionMap` y `getNormalizedViewportCoord`; `arch_sign.mat` y todos los `.filamat` (5 en total) compilan sin errores con `matc`.
2. Los 6 `.ktx` de entorno están regenerados y presentes.
3. Tests unitarios en `Rowing3DEngineTest.kt`: anchura de canal íntimo (`6.5..10.5 m`), ausencia de referencias `skiff`, geometría cerrada y *flat-shaded* para árboles, pinos, rocas y arcos (`BRIDGE_ALPINE` + `WOODEN_ARCH_BUNTING`), cordón continuo de rocas, y Quality Gates completos:
   `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
