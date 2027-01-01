# [TASK-0037] Geometría Low-Poly de Autor en 4 Biomas, Pórtico `KM` Colgante y *Static Chunk Batching*

- **ID:** `TASK-0037`
- **Spec origen:** [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`UI-0005`](../ui/UI-0005-filament-sceneview-3d-engine.md)
- **Plan origen:** [`PLAN-0012`](../plans/PLAN-0012-lowpoly-3d-rowing-4biomes-and-planar-water.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Esculpir el terreno *low-poly* con *jitter* Delaunay y giro de diagonales por gradiente (`ProceduralTerrainMeshBuilder.kt`), coníferas multicapa sin rayado artificial par/impar distribuidas en 3 bandas de profundidad, rocas talladas por planos + escollera continua, pórticos `KM` proporcionados con vallas ribereñas de 2 travesaños y cartel de 3 tablones colgado debajo (`FlatLowPolyMeshBuilder.kt`, `ProceduralPlaceholderMeshes.kt`, `ArchSignTextureFactory.kt`), flora/arquitectura dedicada para `ALPINO`, `FIORDO`, `CAÑÓN` y `URBANO`, **Static Chunk Batching** en `InstancedPropPool.kt` (`CA-CHG33-02`) y eliminación de confeti, banderines, boyas neón y avión bajo en `DynamicParticlesAndAerialController.kt`.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/FlatLowPolyMeshBuilder.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ProceduralPlaceholderMeshes.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ProceduralTerrainMeshBuilder.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/ArchSignTextureFactory.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/InstancedPropPool.kt`
- `android/feature/rowing-workout/src/main/kotlin/com/fitbud/feature/rowingworkout/engine3d/DynamicParticlesAndAerialController.kt`

### Fuera de alcance (no tocar)
- `Rowing3DHud.kt`, `RowingWorkoutScreen.kt`, `RowingLaunchSheet.kt`, `android/core/**`, `android/app/src/main/kotlin/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] Coníferas de 8 lados y 5–7 faldas con faldón inferior biselado, sin rayado `i % 2 == 0`, estratificadas en 3 capas de profundidad.
- [x] Pórticos `KM` cada `500 m` con vallas laterales de madera y cartel de 3 tablones suspendido **debajo** de la viga con 2 tirantes.
- [x] *Static Chunk Batching* combina la geometría estática de cada chunk en un único renderable por chunk (`0` GC en `onFrame`).
- [x] Retirados por completo confeti, banderines, boyas neón y avión/estela a baja altura.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A (validación geométrica determinista en `Rowing3DEngineTest`).
- **Comandos de verificación:**
  - `.\gradlew.bat :feature:rowing-workout:testDebugUnitTest --no-daemon`
