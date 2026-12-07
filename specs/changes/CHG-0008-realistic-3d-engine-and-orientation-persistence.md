# [CHG-0008] Motor 3D Procedural Realista y Persistencia en Rotación

- **ID:** `CHG-0008`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0014`](./CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md) *(la persistencia ante rotación de §2 queda consolidada en `UI-0001` y `SPEC-0002`)*
- **Fecha:** `2026-12-06`
- **Specs afectadas:** `UI-0001`, `SPEC-0002`, `CHG-0004`, `CHG-0006`

---

## 1. Motor 3D procedural realista (`android/feature/rowing-workout/.../engine3d/`)

Se reemplaza el renderizador monolítico anterior por un motor modular basado en **OpenGL ES 2.0 + VBOs en GPU + Postprocesado FBO** diseñado para máximo realismo visual sin degradar la fluidez en tiempo real:

1. **Geometría de ribas con altura variable y terreno orgánico (`Rowing3DModels.kt` / `ProceduralWorldGenerator.kt`):**
   - Perfil continuo periódico `shoreXAt` / `bankHeightAt` con playas bajas de guijarros (`0.35 m`), taludes verdes (`2.2 m`) y escarpes/acantilados rocosos de distinta altura (`5.5 m–10.5 m`).
   - Malla de agua subdividida (`28 × 28`) con alturas de ola compartidas entre GPU y física de partículas (`gerstnerWaveHeight`).
2. **Hierba, rocas de riba y lecho del río, y especies arbóreas diversas (`ProceduralPropBuilders.kt` / `ProceduralWorldGenerator.kt`):**
   - Matas de hierba y juncos 3D en los márgenes con balanceo animado por viento en el *vertex shader*.
   - Rocas de múltiples tamaños (guijarros, bloques medios con musgo y peñascos angulosos) en ambas orillas y **rocas emergentes ocasionales en el lecho del río** (respetando el canal central de remo `|x| < 3.5 m`).
   - Al menos **3 especies distintas de árboles**: pino alpino cónico estratificado, árbol de fronda ancha asimétrico (roble/arce en tonos verdes y ocres) y ciprés/sauce estilizado junto al agua.
   - Edificios variados en `URBAN_WATERFRONT` con texturas de fachada y ventanales iluminados.
3. **Sistema de partículas de espuma y spray (`FoamParticleSystem.kt`):**
   - Pool preasignado de hasta `220` partículas sin reservas de memoria por fotograma: estela de proa y palada acoplada a `speedFactor` y `cadenceSpm`, más espuma blanca generada alrededor de orillas y rocas del lecho.
4. **Iluminación, sombras dinámicas, reflejos, olas Gerstner y postprocesado FBO (`Rowing3DShaders.kt` / `Rowing3DRenderer.kt` / `ProceduralTextureAtlas.kt`):**
   - Atlas de 6 texturas `128 × 128` con mipmaps (`agua`, `montaña`, `piedra`, `edificio`, `hierba`, `corteza`).
   - Olas Gerstner de 3 componentes con normales analíticas, reflexión Fresnel cielo-agua, reflejo oscuro de orillas, espuma en crestas y destello solar dinámico (`uSunDir`).
   - Iluminación direccional solar + luz hemisférica + modulación de sombras dinámicas (elevación de ribas y oclusión ambiental en base de terrenos) + niebla atmosférica exponencial.
   - Pase offscreen a **FBO** seguido de cuadrilátero fullscreen con **aberración cromática radial** modulada por la velocidad/palada y mapeo tonal fílmico.

---

## 2. Persistencia de pantalla y sesión al reorientar el dispositivo

1. `MainActivity` declara `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` en `AndroidManifest.xml` para evitar la destrucción de la actividad y del contexto OpenGL al rotar entre *Portrait* y *Landscape*.
2. `FitBudApp` persiste `currentTab` y `activeOverlay` con `rememberSaveable`, y `RowingWorkoutScreen` persiste `selectedBiome` y `showCancelDialog` con `rememberSaveable`.
3. Al rotar el teléfono durante un entreno de fuerza, una sesión de remo 3D, el editor de planes o cualquier pestaña, el usuario permanece en la misma pantalla sin perder progreso ni contexto de sesión, adaptándose automáticamente el diseño (`RowingPortraitLayout` ↔ `RowingLandscapeLayout`).
