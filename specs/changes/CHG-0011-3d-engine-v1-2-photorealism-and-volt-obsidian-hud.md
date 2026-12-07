# [CHG-0011] Motor 3D v1.2.0 (Fotorrealismo y Entorno Vivo) y HUD Volt & Obsidian

- **ID:** `CHG-0011`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0014`](./CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Fecha:** `2026-12-06`
- **Specs afectadas:** `UI-0003`, `UI-0004`, `UI-0002`, `SPEC-0002`

---

## Resumen del cambio

Se actualizan conjuntamente el motor procedural `GLES20` y la capa de interfaz de entrenamiento de remo:

1. **Actualización de [`UI-0003`](../ui/UI-0003-3d-procedural-rowing-engine-gles20.md) a `v1.2.0`:**
   - Amplía el mundo periódico a `5` *chunks* (`WORLD_PERIOD_Z = 1000f`) con atributo de vértice `aAO` (`FLOATS_PER_VERTEX = 14`, `STRIDE_BYTES = 56`), AO de terreno en `[0.38..1.0]` y marca emisiva `aAO > 1.5` para farolas y linternas.
   - Añade mapas normales Sobel 3×3 (`terrain_normal`, `water_normal`), textura `cloud_puff` `256×128`, 3 arquetipos de árboles con *tilt* `±4°` / escala `0.72..1.65` / variación cromática `±14%`, rocas húmedas con `aAO = 0.35`, grupos de 8–10 juncos/eneas y embarcaderos de madera esporádicos (máx. 1 por cada 3 *chunks*).
   - Incorpora cielo vivo con 15–20 nubes *billboard*, bandada de 6–7 aves en formación V con aleteo en vertex shader (`11.5 rad/s`), avión lejano con buffer circular preasignado de 48 vértices (`GL_LINE_STRIP`), *Detail Normal Mapping*, niebla de dispersión solar y post-procesado ACES Narkowicz con *dithering* triangular.
2. **Creación de [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md):**
   - Incorpora los iconos `Timer`, `Visibility`, `VisibilityOff` y `Tune` en `FitBudIcons.kt`.
   - Añade soporte de órbita táctil, `Rowing3DLayerConfig` y `Rowing3DPerfStats` en `Rowing3DViewport.kt`.
   - Implementa `Rowing3DHud.kt` e integra el HUD Volt & Obsidian en `RowingWorkoutScreen.kt` sobre el viewport full-bleed con modo *Vista limpia* (`250ms`), panel Inspector `300.dp`, barra superior de 3 cápsulas y barra de telemetría inferior (`maxWidth = 672.dp`), conservando estado ante cambios de orientación y controles de entrenamiento/catálogo.
