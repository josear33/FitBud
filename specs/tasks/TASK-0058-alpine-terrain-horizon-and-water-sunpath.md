# [TASK-0058] Montañas Coherentes, Orilla Mate y Agua con Corredor Solar

- **ID:** `TASK-0058`
- **Plan:** [`PLAN-0017`](../plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md)
- **Estado:** `Done`

## Definición de Hecho (DoD)
- [x] `distantMassifColors` y `distantTreelineColors` alpinos consumen `RowingSceneRecipe.currentAlpine()`.
- [x] `terrain_pbr.mat` con corte nítido roca/nieve, franja de orilla mate (`metallic = 0.0`) y *Vertex AO* contrastado.
- [x] `water_pbr.mat` recibe `sunDir` desde `FilamentWorldController.kt` / `DynamicSkyMoodController.kt` con rizo anisotrópico, oclusión de ribera y corredor solar de doble lóbulo.
