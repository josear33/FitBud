# [CHG-0019] Dirección de Arte Painterly Low-Poly Moderna y Assets Híbridos CC0 `.glb` (Sin Proa)

- **ID:** `CHG-0019`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Specs afectadas:** `UI-0005` (`v4.0.0`), `SPEC-0002`
- **Contexto:** El análisis cuadro a cuadro de la grabación real en dispositivo (`2992×1344`, 39 s recorriendo `CAÑÓN`, `ALPINO` y `URBANO`) evidenció el efecto «valle inquietante técnico»: mezclar texturas fotográficas borrosas y reflejos HDRI reales (que tiñen el agua alpina de gris lechoso y generan manchas oleosas en `URBANO`) con geometría primitiva básica produce incoherencia visual. Adicionalmente se detectaron 7 defectos concretos: (1) banda de niebla gris baja (`height = 3.5 m`) ensuciando las orillas, (2) nubes FBM saturando el 95% de la bóveda celeste en `ALPINO`, (3) ausencia de sombras proyectadas por el terreno (`castShadows = false`), (4) `wetBand` con reflejo blanco quemado en orillas áridas, (5) `MeshDataBuilder.addBox()` omitiendo la cara inferior `-Y` (puentes huecos al pasar por debajo), (6) props flotando o incrustados en acantilados al validar solo un punto central, y (7) proa de canoa y triángulos de salpicadura distrayendo sobre el HUD inferior.

---

## Decisiones de diseño aprobadas

1. **Estilo artístico unificado — *Painterly Low-Poly* moderno** (referencias: *Firewatch*, *Lonely Mountains: Downhill*, *Dredge*, *Zelda: Wind Waker / BotW*):
   - Shaders estilizados limpios (`terrain_pbr.mat` con facetas nítidas `dFdx/dFdy` en acantilados y praderas limpias, `water_pbr.mat` con predominio del cuerpo cromático turquesa/esmeralda/azul noche + espuma estilizada de doble banda + reflejos urbanos verticales limpios, `sky_clouds.mat` con 65–75% de cielo saturado y cúmulos pictóricos bien recortados).
   - IBL y skybox `.ktx` procedurales limpios sintetizados con `cmgen` (`128 px`) a partir de panoramas HDR estilizados puros (sin ruido fotográfico ni manchas en reflejos rasantes).
2. **Eliminación definitiva de la proa (`skiff_bow`) y salpicaduras triangulares**:
   - Vista completamente despejada del río sin geometría de proa distrayendo sobre la barra inferior de telemetría, y supresión de las partículas triangulares blancas de salpicadura en la base de la cámara.
3. **Arquitectura híbrida Opción B (`Kenney CC0 1.0 .glb` + Hitos Procedurales Sólidos)**:
   - Integración de modelos `.glb` curados de dominio público (**Kenney Nature Kit**, **City Commercial**, **City Suburban**, **Watercraft** y **City Roads**, licencia `CC0 1.0 Universal`) en `android/app/src/main/assets/models/`, instanciados mediante `ModelLoader.createInstancedModel(...)` con normalización automática de escala/pivote por `boundingBox` y jerarquía por chunk.
   - Puentes navegables «Hero» (viaducto alpino con bóveda curva de piedra, celosía Warren roja en cañón, puente atirantado moderno con cables diagonales en urbano), muelles y barandillas construidos proceduralmente con geometría cerrada de **6 caras** (`addBox` completo con cara `-Y`).

---

## Cambios técnicos por módulo

1. **Activos y pipeline de entornos (`android/app/src/main/assets/`)**:
   - `models/*.glb` + `ATTRIBUTION_CC0.txt`: catálogo curado de pinos detallados, robles, árboles otoñales/meseta, arbustos, hierba alta, nenúfares, troncos, rocas angulosas, cactus, cabañas nórdicas, tiendas de campaña, veleros, botes de remos, rascacielos y edificios comerciales, y farolas curvas urbanas.
   - `environments/{alpine,canyon,urban}_{ibl,skybox}.ktx`: cubemaps estilizados regenerados sin artefactos urbanos/oleosos.
2. **Shaders Filament (`android/shaders/*.mat` → `materials/*.filamat`)**:
   - `sky_clouds.mat`: cielo despejado luminoso + disco solar nítido + nubes estilizadas recortadas.
   - `water_pbr.mat`: micro-rizado direccional estilizado (`roughness = 0.22`), cáusticas de avance, espuma de orilla nítida en doble banda, estela en V limpia y columnas verticales de luz urbana sin manchas marrones.
   - `terrain_pbr.mat`: relieve facetado por derivada de pantalla en laderas rocosas, estratos horizontales limpios en cañón (sin manchas «piel de vaca»), malecón urbano definido y `wetBand` mate sin fogonazos blancos.
   - `prop_pbr.mat`: soporte intacto para Contact AO y canal emisivo HDR en boyas, puentes LED y faroles de muelle.
3. **Motor 3D (`android/feature/rowing-workout/.../engine3d/`)**:
   - `Rowing3DMath.kt`: paletas *Painterly Low-Poly* curadas, perspectiva aérea limpia (`fogHeightFalloff` suave sin banda gris en orilla), mesetas escalonadas en cañón y ribera habitable en alpino.
   - `BiomeEnvironmentManager.kt`: `View.FogOptions` calibrado para profundidad atmosférica en capas (`height = 24f`), sombras en cascada (`shadowFar = 180f`) y gradación ACES estilizada.
   - `HorizonAndSkyController.kt`: silueta lejana a `820 m` integrada cromáticamente con el color de horizonte/niebla de cada bioma.
   - `FilamentWorldController.kt`: eliminación completa de `skiff_bow`, activación de `castShadows(true)` en terreno e inyección de `ModelLoader` hacia `InstancedPropPool`.
   - `GlbPropCatalog.kt` & `InstancedPropPool.kt`: instanciado `.glb` por chunk con normalización por `boundingBox`, **validación multipunto de pendiente** (`centro + 4 muestras de radio`) para garantizar cero props flotantes en acantilados, y colocación orgánica por racimos (*groves*) + cabañas/veleros alpinos.
   - `ProceduralPlaceholderMeshes.kt`: corrección de `addBox()` a 6 caras cerradas y rediseño arquitectónico sólido de `BRIDGE_ALPINE`, `BRIDGE_CANYON` y `BRIDGE_URBAN`.
   - `DynamicParticlesAndAerialController.kt`: eliminación de salpicaduras triangulares, vuelo amplio en arco diagonal de la bandada de aves (sin quedar congelada bajo el HUD) y motas atmosféricas a media altura (`y = 1.4..5.5 m`).

---

## Criterios de verificación

1. Tests unitarios deterministas en `Rowing3DEngineTest.kt`:
   - Ausencia de referencias `skiff` en `FilamentWorldController`.
   - Existencia, tamaño (`> 2 KB`) y cabecera `glTF` válida de todos los `.glb` declarados en `GlbPropCatalog`.
   - Presencia de caras inferiores (`normal.y < -0.5`) en los puentes procedurales tras la corrección a 6 caras de `addBox()`.
   - Estabilidad multipunto de pendiente para árboles, rocas y cabañas, cero pinos en cañón, hitos `100 m` / `500 m` y `2` puentes por ciclo `1000 m`.
   - Compilación correcta de los 4 `.filamat` y existencia de los 6 `.ktx`.
2. Quality Gates sin errores en `android/`:
   `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
