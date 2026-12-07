# [UI-0003] Motor Gráfico 3D Procedural de Remo en OpenGL ES 2.0 (v1.2.0 — Fotorrealismo y Entorno Vivo)

- **ID:** `UI-0003`
- **Estado:** `Superseded`
- **Sustituido por:** [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md) (`CHG-0014`, `CHG-0016`)
- **Fecha:** `2026-12-06`
- **Versión:** `1.2.0`
- **Feature relacionada:** `SPEC-0002` (Entrenamiento de Remo y Entorno 3D), `UI-0004` (HUD Volt & Obsidian)
- **Alcance:** `android/feature/rowing-workout/.../engine3d/` y `Rowing3DViewport.kt`

---

## 1. Principios de Renderizado y Rendimiento

1. **Pure OpenGL ES 2.0 (`GLES20`) y GLSL ES 1.00:** Sin librerías 3D de terceros; todo el renderizado corre sobre `GLSurfaceView` (EGL client version 2) con shaders compatibles con GLSL ES 1.00 (`texture2D`, sin `#version 300`, sin `gl_InstanceID`, `<= 8` unidades de textura por fragment shader).
2. **Cero asignaciones por fotograma (0 GC en `onDrawFrame`):** Todos los buffers NIO, matrices, texturas y pools de *chunks* se preasignan en inicialización/reconstrucción de bioma.
3. **Presupuesto de *draw calls*:** Máximo `<= 25` *draw calls* por fotograma a 60 FPS en el paso de mundo + cielo/nubes + estela/fauna + post-proceso (`Rowing3DPerfStats`).

---

## 2. Arquitectura del Mundo y Geometría de Terreno

- **Pool de chunks periódico:**
  - `CHUNK_COUNT = 5`
  - `CHUNK_LENGTH = 200f`
  - `WORLD_PERIOD_Z = 1000f` (`CHUNK_COUNT * CHUNK_LENGTH`)
  - Reciclado infinito en Z sin reserva dinámica en bucle de render.
- **Malla de terreno no uniforme:** Compresión en el eje X mediante curva de potencia `pow(|normX|, 1.38f)` para concentrar densidad geométrica cerca de las riberas y suavizar la transición hacia las montañas/edificios lejanos.
- **Formato de vértice (`FLOATS_PER_VERTEX = 14`, `STRIDE_BYTES = 56`):**
  - `aPosition` (3 floats: `x, y, z`)
  - `aNormal` (3 floats: `nx, ny, nz`)
  - `aColor` (4 floats: `r, g, b, swayWeight`)
  - `aTexCoord` (2 floats: `u, v`)
  - `aMatId` (1 float: material)
  - `aAO` (1 float: *Ambient Occlusion* en `[0.35..1.0]`, y `> 1.5` como marca de superficie emisiva en farolas y linternas de embarcadero)
- **Vertex Ambient Occlusion (AO):** Calculada procedimentalmente comparando la altura del terreno respecto a vecinos en radio `4.5f` y ajustada al rango `[0.38..1.0]` en terreno, además de `0.35` en la base húmeda de rocas costeras.

---

## 3. Texturas Procedurales y Mapas de Normales

En `ProceduralTextureAtlas.kt`:
- **Texturas PBR/estilizadas `256×256` RGBA con mipmaps trilineales (`GL_LINEAR_MIPMAP_LINEAR`) y envoltura `GL_REPEAT`:**
  - `grass`, `rock`, `water`, `urbanFacade`, `bark`.
- **Mapas de normales por filtro Sobel 3×3 (`buildSobelNormalPixels`):**
  - `terrain_normal` (`256×256`) y `water_normal` (`256×256`), generados de forma determinista y pura en Kotlin para pruebas unitarias sin dependencia de EGL.
- **Textura `cloud_puff` (`256×128` RGBA, `GL_CLAMP_TO_EDGE`):** Generada con decaimiento multi-gaussiano suave hasta alfa 0 en todos los bordes.

---

## 4. Vegetación, Props Orgánicos y Embarcaderos

En `ProceduralPropBuilders.kt` y `ProceduralWorldGenerator.kt`:
1. **Variación por instancia:** Cada instancia orgánica recibe inclinación en X/Z (`±4°`), escala (`0.72..1.65`) y variación cromática (`±14%`) determinista por semilla.
2. **Tres arquetipos de árboles:**
   - *Alpine Pine:* Tronco con corteza y 4 niveles estrellados de follaje cónico.
   - *Broadleaf:* Tronco bifurcado y 5 cúmulos irregulares de copa.
   - *Canyon Shrub:* Matorral de cañón compuesto por 3 volúmenes asimétricos inclinados.
3. **Riberas vivas:**
   - Rocas costeras húmedas cerca de la línea de agua con `aAO = 0.35` en su base sumergida/húmeda.
   - Grupos de 8–10 juncos/eneas arqueados con espigas y alto `swayWeight` en `aColor.a`.
4. **Embarcaderos esporádicos (`dockCount <= 1` cada 3 chunks):**
   - Muelle rústico de madera compuesto por 6 pilotes, vigas portantes, 14 tablones con variación sutil de altura/tono, 2 norays de amarre y 1 farol emisor con `aAO = 2.0f` (`> 1.5`).

---

## 5. Cielo, Fauna y Entorno Vivo

1. **Nubes volumétricas (`buildVolumetricCloudBillboards`):** De 15 a 20 (objetivo 18) quads *billboard* distribuidos en anillo `r = 320..660` y altitud `y = 78..160` texturizados con `cloud_puff` y mezcla alfa suave.
2. **Bandada de aves en formación en V (`buildBirdFlockMesh`):** 6–7 aves que cruzan periódicamente cada `14..26 s` a altitud `y = 24..38`; las alas baten en vertex shader usando `sin(uTime * 11.5 + phase)` (con fase almacenada en `aTexCoord.x`, peso de punta de ala en `aColor.a` y `aAO = 1.0f`).
3. **Avión lejano y estela de condensación:** Aparece cada `22..37 s` a altitud `y = 135..170`, dibujado junto con una estela `GL_LINE_STRIP` respaldada por un buffer circular preasignado de 48 vértices (0 GC).

---

## 6. Iluminación, Reflejos y Post-procesado Cinematográfico

En `Rowing3DShaders.kt` y `Rowing3DRenderer.kt`:
- **Detail Normal Mapping:** Muestreo multi-escala de `uTexTerrainNormal` (7 unidades activas en `WORLD_FRAGMENT_SHADER`: `uTexGrass`, `uTexRock`, `uTexWater`, `uTexUrbanFacade`, `uTexTerrainNormal`, `uTexWaterNormal`, `uTexBark`).
- **Agua y reflejos:** Normal dual animada en `uTexWaterNormal`, reflexión Fresnel tipo Schlick, especular solar, reflejos urbanos en `URBAN_WATERFRONT`, espuma de orilla y partículas `FoamParticleSystem`.
- **Materiales emisivos:** Cuando `vAO > 1.5`, el fragmento emite luz cálida sin oscurecimiento por sombra.
- **Dispersión atmosférica solar:** Niebla exponencial modulada por alineación con el sol (`pow(max(dot(viewDir, uSunDir), 0.0), 6.0)`).
- **Post-procesado (`POST_FRAGMENT_SHADER`):** ACES Filmic Tone Mapping (curva Narkowicz) y *dithering* triangular en espacio de pantalla (`gl_FragCoord.xy`) para eliminar *banding* en degradados.

---

## 7. Capas Configurables, Cámara Orbital y Telemetría

- `Rowing3DLayerConfig` permite activar/desactivar en vivo: terreno, vegetación/props, agua/partículas, nubes y fauna/avión desde el Inspector (`UI-0004`).
- `Rowing3DViewport` admite gestos táctiles de arrastre para orbitar la cámara (`adjustCameraOrbit`) sin consumir eventos cuando la UI necesita el gesto.
- `Rowing3DRenderer` expone métricas limitadas por frecuencia (`Rowing3DPerfStats`: `fps`, `drawCalls`) al HUD superior.
