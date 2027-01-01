# [PLAN-0017] Plan Técnico Alpino Golden-Hour 3D (Shaders, Nubes 3D Low-Poly y Micro-Vegetación)

- **ID:** `PLAN-0017`
- **Estado:** `Completed`
- **Fecha:** `2027-01-01`
- **Cambio asociado:** [`CHG-0040`](../changes/CHG-0040-alpine-golden-hour-3d-shaders-and-clouds.md)

## Arquitectura por fases

1. **Fase 1 (`TASK-0057`):** Reorientación solar frontal (`sunDir = [0.18, -0.24, 0.95]`), calibración de receta `alpine_rowing_recipe.json`, campos opcionales en `RowingSceneRecipe.kt` (`bloomStrength`, `cloudClusterCount`, `skyCloudCover`), niebla/bloom sincronizados en `BiomeEnvironmentManager.kt` y `PlanarReflectionController.kt`, y degradado de 3 paradas + halo Mie en `sky_clouds.mat`.
2. **Fase 2 (`TASK-0057`):** Malla `buildLowPolyCloudClusterMesh(seed)` en `ProceduralPlaceholderMeshes.kt` y anillo preasignado de 6 nubes 3D facetadas en `HorizonAndSkyController.kt` con deriva lateral de `0` GC.
3. **Fase 3 (`TASK-0058`):** Paleta de horizonte y bosque lejano derivada de `RowingSceneRecipe.currentAlpine()`, corte nítido roca/nieve, orilla mate y *Vertex AO* contrastado en `terrain_pbr.mat`.
4. **Fase 4 (`TASK-0058`):** Inyección de `sunDir` al agua en `FilamentWorldController.kt` y `DynamicSkyMoodController.kt`, rizo anisotrópico, oclusión de ribera y corredor especular solar de doble lóbulo en `water_pbr.mat`.
5. **Fase 5 (`TASK-0059`):** Espadañas reales en `REEDS_CATTAIL`, hierba/flores bicolores en `MEADOW_GRASS_TUFT`, 64 grupos/chunk y variación tonal de pinos en `InstancedPropPool.kt`, *Contact AO* y *rim light* solar en `prop_pbr.mat`.
6. **Fase 6 (`TASK-0060`):** Compilación con `matc`, tests actualizados en `Rowing3DEngineTest.kt`, bucle de verificación visual contra la referencia en emulador y puertas Gradle (`ktlintFormat`, `test`, `ktlintCheck`, `detekt`, `:app:assembleDebug`).
