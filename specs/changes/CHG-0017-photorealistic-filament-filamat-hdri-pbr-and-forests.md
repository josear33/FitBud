# [CHG-0017] Actualización Fotorrealista Filament: Shaders `.filamat`, Entornos HDRI `.ktx`, Texturas PBR CC0 y Bosques Orgánicos

- **ID:** `CHG-0017`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0019`](./CHG-0019-stylized-painterly-lowpoly-3d-and-cc0-glb-assets.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md) (`v4.0.0`)
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `UI-0005` (`v3.3.0`), `SPEC-0002`
- **Contexto:** Salto a la Opción B solicitada por el usuario tras validar el entorno base en dispositivo real: incorporar materiales compilados con `matc`, HDRIs CC0 compilados con `cmgen`, texturas PBR *tileables* en terreno y agua, siluetas orgánicas con normales suaves por vértice y meandro fluvial más sinuoso.

---

## Resumen del cambio

1. **Shaders compilados (`matc` Filament `v1.56.0`):**
   - Ajuste en [terrain_pbr.mat](../../android/shaders/terrain_pbr.mat) (`getWorldTangentFrame()[2]` previo a `prepareMaterial`, cota nival alpina ajustada a `23..42 m` y desaturación natural de praderas).
   - Ajuste en [water_pbr.mat](../../android/shaders/water_pbr.mat) para sincronizar `getRiverCenterX` con el meandro ampliado (`24.0 m / 8.5 m`) y afinar la claridad especular con IBL real (`reflectance = 0.62`, `roughness = 0.045..0.74`).
   - Compilación de `terrain_pbr.filamat` y `water_pbr.filamat` en `android/app/src/main/assets/materials/` para OpenGL ES y Vulkan móvil.
2. **Entornos HDRI reales (`cmgen` Filament `v1.56.0`):**
   - Compilación PMREM (`--format=ktx --size=256 --extract-blur=0.08`) de 3 HDRIs CC0 1K de Poly Haven (`qwantani_dawn_puresky`, `belfast_sunset_puresky`, `shanghai_riverside`) en `android/app/src/main/assets/environments/{alpine,canyon,urban}_{ibl,skybox}.ktx`, con respaldo procedural `128×128` mejorado con nubes FBM si algún `.ktx` no está presente.
3. **Texturas PBR CC0 y mapa normal de agua:**
   - Empaquetado a `512×512` en `android/app/src/main/assets/textures/` de `grass_albedo.jpg`, `grass_normal.jpg`, `rock_albedo.jpg`, `rock_normal.jpg`, `canyon_albedo.jpg` (CC0 Poly Haven) y mapa normal periódico sin costuras `water_normal.png`.
   - Carga segura en [ProceduralTerrainMeshBuilder.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ProceduralTerrainMeshBuilder.kt) con *mipmaps*, filtrado anisotrópico y respaldo automático a PBR por color de vértice si falta algún *sampler*.
   - Vinculación de *uniforms* y *samplers* animados (`time`, `boatPos`, `wakeStrength`, sombras de nubes, banda húmeda y espuma de orilla) en [FilamentWorldController.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FilamentWorldController.kt).
4. **Vegetación densa con normales suaves, meandro ampliado y cielo limpio:**
   - Aumento de curvatura de cauce en [Rowing3DMath.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/Rowing3DMath.kt) y ensanche de agua a `196 m` para ocultar el corte del horizonte tras recodos naturales.
   - Normales interpoladas suaves por vértice y geometría orgánica esculpida en [ProceduralPlaceholderMeshes.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ProceduralPlaceholderMeshes.kt), agrupaciones boscosas densas (`32` árboles por orilla/chunk + `34` elementos de ribera/chunk) en [InstancedPropPool.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/InstancedPropPool.kt), y retirada de las nubes 3D poligonales y motas flotantes en [DynamicParticlesAndAerialController.kt](../../android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/DynamicParticlesAndAerialController.kt).
