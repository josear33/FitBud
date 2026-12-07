# [CHG-0014] Motor 3D Google Filament + SceneView (v3.2.0), Tema Volt & Obsidian M3 (v1.1.0) y HUD de Producción (v2.0.0)

- **ID:** `CHG-0014`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `UI-0002` (`v1.1.0`), `UI-0004` (`v2.0.0`), `UI-0005` (`v3.2.0`), `SPEC-0002` (sustituye a `UI-0003` manteniendo intacto el fallback 2D `RowingSceneryCanvas.kt`)

---

## Resumen del cambio

1. **Migración del motor 3D de remo a Google Filament + SceneView (`UI-0005` v3.2.0):**
   - Incorporación de `io.github.sceneview:sceneview:2.3.0` (Filament `1.56.0`) y reglas de empaquetado `noCompress += listOf("filamat", "ktx", "glb")`.
   - Adición de los 3 materiales PBR fuente en `android/shaders/` (`terrain_pbr.mat`, `water_pbr.mat`, `sky_clouds.mat`) más soporte de compilación `.filamat` con fallback PBR nativo en tiempo de ejecución cuando `matc`/`cmgen` no están disponibles en el host de compilación.
   - Arquitectura modular sin asignación en `onFrame`: `Rowing3DMath`, `ProceduralTerrainMeshBuilder` (`144×72` asimétrico), `BiomeEnvironmentManager` (IBL, luz solar con sombras `1024×1024`, niebla baja de valle `heightFalloff`, ACES + dithering temporal + resolución dinámica `0.70f`), `InstancedPropPool` (6 arquetipos de árboles + 6 de flora + muelles cada 3 *chunks* + edificios urbanos mediante Hardware Instancing con placeholders 3D), `BoatPhysicsController` y `FilamentWorldController` (motes ambientales, bandada de 7 aves en V y estela de avión en buffers preasignados).
   - Conservación de la firma pública `Rowing3DViewport(biome, speedFactor, cadenceSpm, modifier)` y liberación completa en `DisposableEffect`.
2. **Sistema de Diseño `Volt & Obsidian` M3 (`UI-0002` v1.1.0):**
   - Verificación y añadido de tokens explícitos de cristal HUD (`HudGlassObsidian`, `HudGlassFallback`) y tipografía tabular condensada en `FitBudTheme.kt`.
3. **HUD de Remo en Producción (`UI-0004` v2.0.0):**
   - Interfaz minimalista limitada al presupuesto `<= 22%` vertical / `<= 26%` horizontal con los 3 *breakpoints* responsivos, excluyendo badges de marca, FPS/DC, vista limpia e inspector flotante.
