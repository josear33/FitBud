# [CHG-0010] Reforma del Motor 3D Procedural de Remo (Ridged Multifractal, Slope/Height Blending y Static Chunk Batching)

- **ID:** `CHG-0010`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0014`](./CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Fecha:** `2026-12-06`
- **Specs afectadas:** `UI-0003`, `SPEC-0002`, `CHG-0008`

---

## Resumen del cambio

Se reforma la arquitectura interna del motor 3D en `android/feature/rowing-workout/.../engine3d/` siguiendo [`UI-0003`](../ui/UI-0003-3d-procedural-rowing-engine-gles20.md) sin añadir dependencias externas ni modificar `Rowing3DViewport.kt` ni `RowingSceneryCanvas.kt`:

1. **Terreno continuo periódico (`ProceduralWorldGenerator.kt`):** función `sampleBiomeHeight` con *Domain Warping* (`0.018f`, amplitud `14f`), *Ridged Multifractal Noise* de 4 octavas (`lacunarity = 2.1f`, `gain = 0.48f`), cauce sumergido (`-3.5f..-1.5f` para `|x| < 14f`), máscara de valle `smoothstep`, *terracing* en `CANYON_RIVER`, altas cumbres en `ALPINE_LAKE`, perfil costero `<= 8f` en `URBAN_WATERFRONT`, malla no uniforme en X (`|normX|^1.38`), periodicidad exacta `P = 4 * 200f = 800f` y normales por diferencias finitas (`eps = 0.5f`).
2. **Sombreado GLSL ES 1.00 (`Rowing3DShaders.kt`):** proyección planar UV, mezcla por pendiente (`1.0 - smoothstep(0.62, 0.84, N.y)`), nieve por altitud en `ALPINE_LAKE` (`y > 26.0`), estratos en `CANYON_RIVER` (`sin(y * 0.85)`), Fresnel `3.5` en agua, iluminación solar + hemisférica y niebla exponencial cuadrática `FogExp2` fundida con `skyHorizon`.
3. **Static Chunk Batching y texturas `256×256` (`ProceduralPropBuilders.kt`, `ProceduralTextureAtlas.kt`):** empaquetado de vegetación, rocas, edificios y farolas en 1 VBO estático por *chunk* con rotación Y, escala `0.75f..1.45f` y peso de balanceo en `aColor.a`, más atlas trilineal `256×256`.
4. **Reciclaje infinito sin GC (`Rowing3DRenderer.kt`):** pool fijo de 4 *chunks* reciclados con `chunkZ -= N * CHUNK_LENGTH` cuando `chunkZ > cameraZ + CHUNK_LENGTH`, eliminando cualquier reserva de buffers o `glBufferData` dentro de `onDrawFrame` y manteniendo `<= 19` *draw calls* por fotograma.
