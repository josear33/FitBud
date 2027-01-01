# [TASK-0049] Valle en V, Pórtico Limpio, Boyas Mate, Muelles y Sombras PCF

- **ID:** `TASK-0049`
- **Plan:** [`PLAN-0015`](../plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md)
- **Estado:** `Done`

## Objetivo

Ajustar la topografía del valle y anillos de horizonte para abrir un cielo luminoso en V, recolocar el pórtico `KM 1.0` a `~58 m` sin vallas laterales anchas en `BRIDGE_ALPINE`, añadir `PropArchetype.CHANNEL_MARKER` mate y muelles simétricos antes de los pórticos, ceñir los AABB de chunk y calibrar sombras PCF + niebla cálida.

## Definición de Hecho (DoD)

- [x] Valle en V aplicado en `sampleTerrainHeight`, `buildHorizonSilhouetteMesh` y `buildMidValleyAndDistantTreelineMesh` con casquetes nevados facetados en `ALPINE_LAKE` y `NORDIC_FJORD`.
- [x] Pórtico `KM 1.0` sin vallas laterales anchas en `BRIDGE_ALPINE` y posicionado a `58 m` delante de la cámara inicial.
- [x] `PropArchetype.CHANNEL_MARKER` (mate, no neón, no emisivo) colocado a ambos bordes del canal en los 4 biomas y dos `WOODEN_DOCK` delante de los pórticos en chunks `0` y `3`.
- [x] AABB exacto por chunk en `InstancedPropPool` y `ShadowOptions` ajustados (`normalBias = 0.06f`, `shadowFar = 85f`, `cascadeSplitPositions = [0.24f]`).
- [x] `buildGhostPacerMesh` mantiene su forma de bote.
