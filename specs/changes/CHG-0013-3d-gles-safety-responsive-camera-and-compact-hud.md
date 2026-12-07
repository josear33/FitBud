# [CHG-0013] Seguridad GLSL/EGL, Cámara 3D Responsiva y HUD Compacto Translúcido

- **ID:** `CHG-0013`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0014`](./CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`CHG-0016`](./CHG-0016-3d-winding-water-sky-props-and-no-keel.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `UI-0003` (`v1.2.1`), `UI-0004` (`v1.1.0`)

---

## Resumen del cambio

Corrige la pérdida de renderizado y desajuste de encuadre en dispositivos reales dentro del motor 3D de remo (`OpenGL ES 2.0`), y compacta notablemente el HUD reduciendo la ocupación vertical/horizontal e incrementando la transparencia del cristal Obsidian.

### 1. Correcciones del motor 3D (`UI-0003` v1.2.1)
- **Seguridad `fp16` y eliminación de `NaN` en shaders GLSL ES 1.00:**
  - Cabecera `#ifdef GL_FRAGMENT_PRECISION_HIGH` (`highp` cuando está soportado, `mediump` en caso contrario) en `SKY_FRAGMENT_SHADER`, `WORLD_FRAGMENT_SHADER`, `CLOUD_FRAGMENT_SHADER` y `POST_FRAGMENT_SHADER`.
  - Sustitución de llamadas `pow(0.0, y)` indefinidas en móviles (p. ej. `halo`, `scatter`, `fresnel` y especulares) por multiplicaciones directas o bases acotadas (`max(x, 0.0001)`).
  - En `POST_FRAGMENT_SHADER`, *dithering* con coordenadas moduladas `mod(coord, 64.0)` y multiplicador seguro `4375.5453` para evitar desbordamientos en `fp16`.
- **Cámara responsiva y encuadre según pantalla (`computeResponsiveCameraParams`):**
  - En orientación vertical (`aspect < 1.0f`), amplía dinámicamente el FOV vertical (`58°..82°`), retrocede la cámara (`camDist = 8.4f`) y eleva el punto de vista (`camBaseY = 3.05f`) para mostrar ambas orillas, árboles, rocas, agua y el bote completos sin recortes. En horizontal (`aspect >= 1.0f`) mantiene `fovY = 56°`, `camDist = 6.4f`, `camBaseY = 2.35f`.
  - Plano cercano/lejano ajustado a `1.0f..650f` para preservar precisión del *depth buffer* de 16 bits, arranque en `travelZ = -100f` y uniform `uCloudOffsetZ` para mantener las nubes centradas respecto al avance.
- **Ciclo de vida EGL y fallback FBO seguro:**
  - `Rowing3DViewport` recuerda explícitamente `RowingGlSurfaceView`, sincroniza `onResume()`/`onPause()` con `DisposableEffect` y `LifecycleOwner`, solicita configuración `RGBA8888 + Depth16` y `preserveEGLContextOnPause = true`.
  - `Rowing3DRenderer` invalida identificadores EGL/VBO previos en `onSurfaceCreated`, valida el estado de compilación/enlace GLSL (`linkProgram`) y cae limpiamente al framebuffer `0` si el FBO o post-proceso fallasen.

### 2. Compactación y mayor transparencia del HUD (`UI-0004` v1.1.0)
- Transparencia de fondo Obsidian ajustada a **`52%`** (`58%` en `< API 31`) con borde sutil al `55%` y márgenes exteriores compactos (`8.dp` en vertical, `12.dp` en horizontal).
- **Barra de telemetría inferior (`RowingHudBottomBar`):** ancho máximo `520.dp`, barra de intensidad de `14.dp`, ritmo `/500m` a `22sp` (vertical) / `26sp` (horizontal), `SPM` a `15–18sp`, potencia/distancia a `14–16sp` sin saltos de línea, y franja de controles microcápsula de `28.dp` de altura (`[-] Niv X [+] · Parcial · Pausa · Fin`).
- **Cápsulas superiores y laterales:** cápsulas superiores compactas (`11sp`), botones laterales de `34.dp` e Inspector con ancho máx. `250.dp` y altura adaptativa (`<= 48%` de la altura disponible).
