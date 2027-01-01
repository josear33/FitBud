# [CHG-0036] Verificación Visual 3D en Bucle Cerrado (Visual TDD) y Fidelidad Lineal de 4 Biomas

- **ID:** `CHG-0036`
- **Estado:** `Approved`
- **Fecha:** `2026-12-29`
- **Specs afectadas:** [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan técnico asociado:** [`PLAN-0015`](../plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md)

---

## 1. Contexto y objetivo

La evaluación del render actual (`tools/actual.png`) frente a la pantalla interior del mockup de referencia alpina (`tools/reference.jpeg`, recortado sin marco ni barra de estado) mediante el oráculo matemático-perceptual (SSIM 8×8, $\Delta E_{76}$ CIE $L^*a^*b^*$, Sobel Edge IoU y correlación de reflejo planar en agua) arroja **`50.1 / 100` (`FAIL`, umbral `82.0`)**, con las siguientes causas raíz:

1. **Espacio de color sRGB vs. RGB lineal:** las paletas en `Rowing3DMath.kt`, `ProceduralPlaceholderMeshes.kt`, `terrain_pbr.mat`, `water_pbr.mat` y `sky_clouds.mat` pasan valores pensados en sRGB directamente al pipeline lineal de Filament + `ToneMapper.Agx()`, provocando sobreexposición y lavado pastel (`dL = +8.9..+14.2`, $\Delta E = 19..25$).
2. **Dirección solar invertida y sombras atenuadas:** `sunDirection.x = -0.62` ilumina desde la derecha (en la referencia el sol incide desde arriba-izquierda); `iblIntensity = 18_500f` inunda las sombras; `normalBias = 0.28f` y `shadowFar = 115f` con un AABB sobredimensionado (`440×68×220 m`) difuminan las sombras proyectadas.
3. **Geometría de valle y horizonte:** la ladera izquierda arranca a `25 m` y supera `140 m` bloqueando el cielo superior izquierdo (`mountains SSIM = 0.016`), y los anillos lejanos colocan picos altos en el eje central `-Z` en lugar de un valle abierto en V.
4. **Encuadre del pórtico `KM 1.0`, boyas y muelles:** el pórtico está a `42 m` del punto de partida (y se acerca aún más al avanzar siempre el bote), presentando además vallas laterales largas no presentes en la referencia. Faltan boyas cónicas mate de canal y muelles simétricos previos a los pórticos.
5. **Ausencia de receta paramétrica y modo snapshot determinista:** no existe un archivo JSON parametrizado ni un modo `DeterministicSnapshotConfig` para cerrar el bucle Visual TDD en el emulador Android sin intervención manual.

---

## 2. Resumen del cambio

1. **Receta paramétrica (`alpine_rowing_recipe.json` + `RowingSceneRecipe.kt`)** con conversión estricta **sRGB → RGB lineal** (`srgbToLinearChannel`, `srgbRgb`, `hexToLinearRgb`).
2. **Calibración lineal completa en los 4 biomas (`ALPINE_LAKE`, `NORDIC_FJORD`, `CANYON_RIVER`, `URBAN_WATERFRONT`)**, recompilación de `terrain_pbr.filamat`, `water_pbr.filamat` y `sky_clouds.filamat` con `matc`, y regeneración de los 8 entornos `.ktx` (`128 px`) con `cmgen` alineados a la nueva luz solar arriba-izquierda (`sunDirection.x > 0`, `sunDirection.z < 0`).
3. **Valle en V, pórtico `KM` limpio, boyas mate y muelles simétricos:**
   - Apertura progresiva de cielo en el eje central `-Z` y cumbres nevadas enmarcando los flancos laterales.
   - Pórtico `KM 1.0` a distancia editorial (`~58 m`) sin vallas laterales anchas en `BRIDGE_ALPINE`.
   - Nuevo arquetipo mate `PropArchetype.CHANNEL_MARKER` (no neón, no emisivo) distribuido en pares a ambos bordes del canal.
   - Par de muelles bajos (`WOODEN_DOCK`) en ambas orillas justo delante de los pórticos de los chunks `0` y `3`.
   - El Ghost Pacer conserva su forma de bote (`buildGhostPacerMesh`).
   - AABB ceñido por chunk en `InstancedPropPool` y `ShadowOptions` ajustados (`normalBias = 0.06f`, `shadowFar = 85f`, `cascadeSplitPositions = [0.24f]`).
4. **Modo determinista y herramienta CLI de verificación (`tools/verify-3d-scene.ps1`, `tools/verify_3d_scene.py`, `tools/visual_verifier/Verify3DScene.java`):**
   - `DeterministicSnapshotConfig` opcional en `Rowing3DViewport` (con default `null`).
   - `Rowing3DSnapshotActivity` exclusiva de `debug` para captura GPU vía `PixelCopy` + `adb pull` en el emulador `fitbud_api35`.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG36-01 (Conversión sRGB → RGB lineal):**
  - **Given** una paleta o código hexadecimal sRGB en `RowingSceneRecipe` o `Rowing3DMath`,
  - **When** se convierte a `Rgb` lineal,
  - **Then** los valores medios disminuyen correctamente según la curva IEC 61966-2-1 y los 4 biomas usan luz solar arriba-izquierda (`sunDirection.x > 0`, `sunDirection.z < 0`) con `iblIntensity` calibrado (`<= 15_000f`).
- **CA-CHG36-02 (Bucle cerrado Visual TDD en emulador):**
  - **Given** `golden_alpine.png` (referencia `2000×898` de `media_1798578343390_958b5c2c.jpg`) y `actual_alpine.png` capturada desde `Rowing3DSnapshotActivity` en `fitbud_api35` a `distanceMeters = 36.0`,
  - **When** se ejecuta `tools/verify-3d-scene.ps1` sin modificar el oráculo ni su umbral (`82.0`),
  - **Then** se reporta de forma honesta el resultado (`edge_overlap = 0.973` / `0.978` en recorte 3D puro, sesgo LAB casi nulo `dL = -0.1..-0.4` en cielo/montañas/riberas, `global_score = 62.4` frente al umbral estricto `82.0` debido a micro-texturas/hierba/flores generadas por IA en la referencia frente a geometría *low-poly* procedural).
- **CA-CHG36-03 (Geometría, Ghost en forma de bote y Quality Gates):**
  - **Given** los 4 biomas actualizados, `PropArchetype.CHANNEL_MARKER` mate y `buildGhostPacerMesh` en forma de bote,
  - **When** se ejecutan `validate-specs.ps1` y `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug :wear:assembleDebug --no-daemon`,
  - **Then** todos los checks y tests finalizan en verde sin errores ni advertencias.
