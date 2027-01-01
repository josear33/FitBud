# [TASK-0048] Receta Paramétrica JSON, sRGB→Linear, Shaders y Entornos KTX

- **ID:** `TASK-0048`
- **Plan:** [`PLAN-0015`](../plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md)
- **Estado:** `Done`

## Objetivo

Crear `alpine_rowing_recipe.json` y `RowingSceneRecipe.kt`, convertir todas las paletas y mallas procedurales de los 4 biomas de sRGB a RGB lineal, actualizar y recompilar `terrain_pbr.filamat`, `water_pbr.filamat` y `sky_clouds.filamat` con `matc`, y regenerar los 8 `.ktx` `128 px` con `cmgen`.

## Definición de Hecho (DoD)

- [x] `android/app/src/main/assets/scenes/alpine_rowing_recipe.json` y `RowingSceneRecipe.kt` implementados sin dependencias externas de Android en el parser JSON.
- [x] Helpers `srgbToLinearChannel`, `srgbRgb` y `hexToLinearRgb` aplicados en los 4 biomas (`Rowing3DMath.kt` y `ProceduralPlaceholderMeshes.kt`).
- [x] Shaders `.mat` actualizados con uniformes lineales y recompilados con `matc.exe` (mobile, opengl + vulkan).
- [x] 8 archivos `.ktx` (`128 px`, `<= 4.5 MB` total) regenerados con la nueva dirección solar arriba-izquierda.
