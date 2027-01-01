# [TASK-0059] Espadañas de Ribera, Flora Densa y Rim Light en Props

- **ID:** `TASK-0059`
- **Plan:** [`PLAN-0017`](../plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md)
- **Estado:** `Done`

## Definición de Hecho (DoD)
- [x] `REEDS_CATTAIL` con espadañas marrones reales (`#52321D`, `< 80` triángulos) y `MEADOW_GRASS_TUFT` bicolor con botones florales.
- [x] `InstancedPropPool.kt` aumenta `addShorelineGrassAndFlora()` a 64 grupos/chunk, varía tonos de pinos por instancia (1 batch/chunk) y envía `sunDir` / `sunGlowColor`.
- [x] `prop_pbr.mat` aplica *Contact AO* y *rim light* dorado hacia el sol preservando emisivos previos.
