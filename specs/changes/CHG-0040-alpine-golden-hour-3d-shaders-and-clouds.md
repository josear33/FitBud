# [CHG-0040] Alpino Golden-Hour 3D: Sol Frontal, Nubes 3D Low-Poly, Shaders PBR y Micro-Vegetación de Ribera

- **ID:** `CHG-0040`
- **Estado:** `Approved`
- **Fecha:** `2027-01-01`
- **Specs afectadas:** [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan técnico asociado:** [`PLAN-0017`](../plans/PLAN-0017-alpine-golden-hour-3d-shaders-and-clouds.md)

---

## 1. Contexto y alcance

Mejora integral del entorno 3D `ALPINE_LAKE` sobre Google Filament + SceneView para converger visualmente con la referencia *golden-hour*, manteniendo 60 FPS, `0` GC en `onFrame`, compatibilidad completa con los 4 biomas (`ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER`, `URBAN_WATERFRONT`) y sin alterar `Rowing3DHud.kt`, `RowingSessionCoordinator.kt` ni los módulos `core/*`:

1. **Sol *golden-hour* frontal, cielo y niebla cálida (`sky_clouds.mat`):** reorientación de `sunDir` hacia el valle frontal (`[0.18, -0.24, 0.95]`), degradado atmosférico de 3 paradas, halo Mie frontal, disco solar suave, `bloomStrength = 0.12f` y sincronización exacta de `FogOptions` entre cámara principal y reflejo planar.
2. **Nubes 3D *low-poly* facetadas (0 GC):** malla procedural `buildLowPolyCloudClusterMesh(seed)` con poliedros aplastados en crema cálido / sombra melocotón-malva, anillo preasignado de 6 nubes con deriva lenta (`0.35 m/s`, congelada en snapshot determinista).
3. **Montañas coherentes y orilla mate (`terrain_pbr.mat`):** `distantMassifColors` y `distantTreelineColors` alpinos derivados de `RowingSceneRecipe.currentAlpine()`, corte nítido roca/nieve *low-poly*, ribera de tierra húmeda mate (`metallic = 0.0`) y *Vertex AO* contrastado.
4. **Agua con corredor solar dorado y rizo anisotrópico (`water_pbr.mat`):** uniform `sunDir` en agua, rizo horizontal suave sobre `reflectionMap`, oclusión de ribera y corredor especular solar de doble lóbulo.
5. **Micro-vegetación de ribera y *rim light* solar (`prop_pbr.mat`):** `REEDS_CATTAIL` con espadañas marrones reales (`#52321D`), `MEADOW_GRASS_TUFT` bicolor con botones florales, densidad ampliada a 64 grupos por *chunk*, variación tonal por pino en el mismo batch estático, *Contact AO* y *rim light* dorado hacia el sol.
6. **Compilación `matc`, verificación visual en bucle cerrado y puertas Gradle:** recompilación de los 4 `.filamat`, iteración con `Rowing3DSnapshotActivity` y `tools/verify-3d-scene.ps1` frente a la referencia *golden-hour*, y ejecución de `ktlintFormat`, `test`, `ktlintCheck`, `detekt` y `:app:assembleDebug`.

> **Nota de numeración:** `CHG-0039` / `PLAN-0016` / `TASK-0051..0056` ya están asignados y completados; este cambio se registra limpiamente como `CHG-0040` / `PLAN-0017` / `TASK-0057..0060`.
