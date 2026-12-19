# [CHG-0018] Remediación Técnica y Dirección de Arte 3D v2.0 (Director's Cut · Fases 0–7)

- **ID:** `CHG-0018`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0019`](./CHG-0019-stylized-painterly-lowpoly-3d-and-cc0-glb-assets.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md) (`v4.0.0`)
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `UI-0005` (`v3.5.0`), `SPEC-0002`
- **Contexto:** Tras la auditoría cuadro a cuadro en dispositivo real (`ALPINO`, `CAÑÓN`, `URBANO`), se abordan los 7 fallos técnicos críticos (cargas sin traza, normales en sRGB, ausencia de tangentes explícitas y anillos en agua, UV *stretching* y `wetBand` metálico en terreno, cúpula celeste inactiva, ausencia de sombras y vegetación sin filtro de pendiente ni coherencia de bioma) junto con 5 mejoras de Game Design / Dirección de Arte (curvas en S, horizonte cerrado, proa de fibra de carbono, hitos espaciales cada `100 m`/`500 m` y kinestesia de palada), manteniendo `60 FPS` y `0` asignaciones de memoria (GC) en `onFrame`.

---

## Resumen por fases

1. **FASE 0 — Auditoría de pipeline, trazabilidad y formato lineal:**
   - Trazas explícitas `Log.i("Fitbud3D", ...)` / `Log.e("Fitbud3D", ...)` en arranque y carga de `.filamat`, `.ktx` y texturas (cero fallbacks silenciosos).
   - Carga estricta de mapas de normales (`grass_normal`, `rock_normal`, `water_normal`) en formato lineal `RGBA8` (nunca `SRGB8_A8`), con *mipmaps* y `WrapMode.REPEAT`; mapas *albedo* en `SRGB8_A8`.
2. **FASE 1 — Agua PBR (`water_pbr.mat` + tangentes + reflejos de orilla + estela):**
   - Malla de agua ensanchada a `228 m` con tangentes explícitas equivalentes a `SurfaceOrientation` (`N=(0,1,0)`, `T=(1,0,0)`).
   - Calibración de normales combinadas a amplitud `0.16`, `roughness = 0.065`, `reflectance = 0.50`, colores lineales profundos por bioma, espuma orgánica discreta (`<= 0.55`), sustitución de los anillos de `urbanShimmer` por columnas verticales suaves en márgenes y estela en V reactiva a `wakeStrength`.
3. **FASE 2 — Terreno Triplanar, Curvas en S y Horizonte Cerrado (`820 m`):**
   - `riverCenterX(z) = sin(2πz / 1000f) * 34f + sin(4πz / 1000f + 1.1f) * 14f` y orientación exponencial suave de cámara/proa hacia la tangente del río (`riverYawRad`).
   - *Triplanar Mapping* en `terrain_pbr.mat` para pendientes (`geomNormal.y < 0.78`), corrección de `wetBand` (`y < 0.38 m`, `roughness = 0.45`, `reflectance = 0.34`, malecón de hormigón mate en `URBAN_WATERFRONT`) y anillo de silueta de cordillera/skyline en `r = 820 m`.
4. **FASE 3 — Cúpula `sky_clouds.filamat`, Sombras, ACES y Bloom:**
   - Cúpula celeste activa de `1200 m` centrada en cámara con nubes volumétricas FBM, paletas reales incluyendo Hora Azul urbana (`#08132A → #293F63`, halo `#C77250`), sombras direccionales (`castShadows = true`, `mapSize = 1024`, `shadowCascades = 2`, `shadowFar = 140f`, `normalBias = 0.8f`), `ColorGrading` ACES (`contrast = 1.06`, `saturation = 1.07`), `BloomOptions(strength = 0.09f)` y `FogOptions` (`cutOffDistance = 950f`) con `heightFalloff`.
5. **FASE 4 — Vegetación filtrada por pendiente y Urbano en 2 profundidades:**
   - Filtro físico estricto (`normal.y >= 0.76` en árboles, `>= 0.68` en matorrales, sauces en orillas `y < 3.0 m`, base hundida `-0.55 m`), **cero pinos verdes en `CANYON_RIVER`** (matorrales secos, rocas y troncos blanqueados) y shader `prop_pbr.filamat` con *Contact AO* + canal emisivo HDR para ventanas cálidas/cian (`#FFD085` / `#6EEBFF`), 2 filas de edificios urbanos, barandilla de paseo y farolas cada `35 m`.
6. **FASE 5 — Restauración de Proa `skiff_bow` y Bandada de Aves Escalada:**
   - Recuperación explícita de `skiff_bow` en fibra de carbono PBR (`clearCoat` / baja rugosidad + línea central `#D4FF00` + bola blanca de proa) anclada justo sobre el HUD inferior sin solapar métricas, rotando solidaria con `riverYawRad`, cabeceo y balanceo.
   - Bandada de aves escalada (`~2.2×`) a `z = -50..-75 m`, `y = 14..22 m` con aleteo animado en buffer preasignado (0 GC).
7. **FASE 6 — Hitos Espaciales de Game Design:**
   - Boyas de regata flotantes cada `100 m` (`Volt` cada `100 m`, `Cian` cada `500 m`) con balanceo suave.
   - Puentes navegables adaptados al bioma cada `500 m` (2 por ciclo `1000 m`) cruzando a `y = 10.5..11.5 m` para remar por debajo con sombra real.
   - Bote de madera amarrado con balanceo suave en muelles y nenúfares en recodos tranquilos de `ALPINE_LAKE`.
8. **FASE 7 — Game Feel y Atmósfera Viva (0 GC en `onFrame`):**
   - Impulso de palada (*surge*), micro-respiración de FOV (`+0.7°` en `ATAQUE`), cabeceo (`+0.8°`) y balanceo suave en `BoatPhysicsController`.
   - Pools preasignados en `VertexBuffer` de `48` partículas de salpicaduras de proa y `80` motas ambientales sutiles por bioma, más sombras móviles de nubes (`cloudShadowMask`) en terreno y agua.
