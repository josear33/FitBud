# [CHG-0016] Corrección de Winding 3D, Agua PBR, Cielo Procedural, Props Orgánicos y Retirada de Quilla

- **ID:** `CHG-0016`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Specs afectadas:** `UI-0005` (`v3.2.1`), `SPEC-0002`
- **Contexto:** Corrección de defectos visuales críticos detectados en dispositivo Android tras la migración a Google Filament + SceneView (`CHG-0014`) y petición explícita del usuario de eliminar la vista de la quilla/proa de la canoa.

---

## Resumen del cambio

1. **Corrección de *Back-Face Culling* (Winding CCW `+Y`):**
   - `ProceduralTerrainMeshBuilder.buildGridIndices()` emitía triángulos horarios (`-Y` hacia abajo), provocando que el GPUs descartase el 100 % de la lámina de agua y el fondo/riberas ascendentes del terreno. Se corrige el orden de índices a antihorario (`i00, i10, i01` / `i10, i11, i01`) con normal geométrica `+Y`.
   - `ProceduralPlaceholderMeshes.MeshDataBuilder.addCylinder()` corrige su orden a `(a1, a0)` hacia el exterior e incluye tapa superior cuando `rTop > 0.05f`.
2. **Transición suave de orillas, agua PBR y sombreado de ribera:**
   - `Rowing3DMath.sampleTerrainHeight()` suaviza el salto vertical en la línea de ribera (`halfWidth - 2.6f .. halfWidth + 2.2f`) conservando periodicidad estricta en `WORLD_PERIOD_Z` y asimetría izquierda/derecha.
   - `ProceduralTerrainMeshBuilder.buildWaterSurfaceMesh()` amplía la lámina a `148 m`, añade normales ondulatorias periódicas para reflejos solares y contraste cromático profundo-somero (`metallic = 0.02f`, `roughness = 0.24f`).
   - `computeTerrainVertexColor()` añade franja húmeda de arena/grava en orillas bajas antes de la hierba y roca estratificada.
3. **Cielo Cubemap Procedural, Nubes 3D y Niebla Atmosférica Ajustada:**
   - `BiomeEnvironmentManager` sustituye el `Skybox` monocromo plano por un *cubemap* procedural de 6 caras (`SRGB8_A8`) con gradiente cenit-horizonte, disco solar, halo *Mie* y nubosidad atmosférica alta, sin pasar texturas sin PMREM a `IndirectLight.reflections`.
   - `DynamicParticlesAndAerialController` añade 6 cúmulos volumétricos 3D de nubes en altura (`68..102 m`) con desplazamiento lento y cero asignaciones por frame.
   - Ajuste de `View.FogOptions` (`distance` `115..135 m`, `maximumOpacity = 0.62f`, `cutOffDistance = 535f > farPlane 520f`) y orientación solar adelantada a derecha para evitar lavado grisáceo.
4. **Siluetas Orgánicas y Muelles Proporcionados (`ProceduralPlaceholderMeshes` / `InstancedPropPool`):**
   - Sustitución de cajas cúbicas por esferas suaves sombreadas (`addSmoothSphere`) en copas de árboles, arbustos, rocas y nubes.
   - Muelles con pilotes rasantes bajo el tablero (`y <= 0.42f`), tablones diferenciados, bolardos bajos y farolillo en esquina, además de mayor anclaje vertical en laderas (`-0.65f` en árboles, `-0.28f` en flora/rocas de ribera, `-1.2f` en edificios).
5. **Eliminación Completa de la Quilla/Proa (`skiff_bow`):**
   - Retirada total de la malla/entidad `skiff_bow` de `FilamentWorldController` y `ProceduralPlaceholderMeshes` por petición explícita del usuario para ofrecer visión limpia de primera persona al nivel del agua, manteniendo la física de palada y cámara de `BoatPhysicsController`.
