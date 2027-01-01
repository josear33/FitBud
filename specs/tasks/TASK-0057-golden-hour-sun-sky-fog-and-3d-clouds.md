# [TASK-0057] Sol Golden-Hour, Cielo, Niebla y Nubes 3D Low-Poly

- **ID:** `TASK-0057`
- **Plan:** [`PLAN-0017`](../plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md)
- **Estado:** `Done`

## Definición de Hecho (DoD)
- [x] `alpine_rowing_recipe.json` reorientado (`sunDir = [0.54, -0.45, 0.71]`) y campos retrocompatibles en `RowingSceneRecipe.kt`.
- [x] `BiomeEnvironmentManager.kt` y `PlanarReflectionController.kt` sincronizados con `bloomStrength = 0.09f` y `FogOptions` golden-hour.
- [x] `sky_clouds.mat` con degradado de 3 paradas, halo Mie frontal y protección contra `NaN` en `pow(...)`; nubes 2D atenuadas cuando `cloudCover` es bajo.
- [x] `buildLowPolyCloudClusterMesh(seed)` y anillo preasignado de 6 nubes 3D facetadas luminosas en `HorizonAndSkyController.kt` (`0` GC).
