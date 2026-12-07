# [ADR-0005] Adopción de Google Filament + SceneView para Motor 3D de Remo

- **ID:** `ADR-0005`
- **Fecha:** `2026-12-07`
- **Estado:** `Accepted`
- **Specs afectadas:** [`ARCH-0001`](../system-architecture.md), [`SPEC-0002`](../../features/rowing-workout/SPEC-0002-rowing-workout.md), [`UI-0005`](../../ui/UI-0005-filament-sceneview-3d-engine.md), [`UI-0004`](../../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)

---

## 1. Contexto

Las primeras versiones del visor 3D de remo en vivo (`UI-0003`, sustituido) se implementaron directamente sobre `GLES20` con shaders GLSL escritos a mano y lotes estáticos. A medida que aumentaron los requisitos de fotorrealismo (iluminación IBL, sombras direccionales, niebla atmosférica, agua PBR con reflejos y *Hardware Instancing* de vegetación `.glb`), mantener un renderizador `GLES20` propio introducía riesgo de incompatibilidades de driver GPU, errores de precisión en profundidad y elevado coste de mantenimiento dentro de `android/feature/rowing-workout`.

---

## 2. Decisión

Adoptar **Google Filament** (`1.56.0`) a través de **SceneView** (`io.github.sceneview:sceneview:2.3.0`) como único motor gráfico 3D de `android/feature/rowing-workout` ([`UI-0005`](../../ui/UI-0005-filament-sceneview-3d-engine.md)), manteniendo:
1. Cero llamadas residuales a `GLES20` en código de producción.
2. Generadores procedurales Kotlin (`Rowing3DMath`, `ProceduralTerrainMeshBuilder`, `ProceduralPlaceholderMeshes`) desacoplados para pruebas deterministas en JVM (`Rowing3DEngineTest`).
3. Degradación elegante automática a `RowingSceneryCanvas` (2D) cuando Filament/EGL no pueda inicializarse en dispositivos antiguos, emuladores sin aceleración o *Compose Previews*, además de fallbacks nativos cuando aún no existan binarios `.filamat`/`.ktx`/`.glb` compilados en `assets/`.

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Opción A (elegida): Google Filament + SceneView** | Pipeline PBR móvil maduro, Vulkan/OpenGL unificado, ACES tone mapping, Dynamic Resolution y soporte nativo `.glb`/`.ktx`/`.filamat`. | Mayor tamaño binario nativo AAR y curva inicial de materiales `matc` /winding estricto. | Mejor equilibrio entre fidelidad visual móvil, estabilidad gráfica y tiempo de mantenimiento. |
| **Opción B: Motor propio en OpenGL ES 2.0 / 3.0** | Sin dependencias nativas externas ni tamaño extra de APK. | Alto riesgo de bugs de shaders por GPU, sin PBR/IBL estándar ni ecosistema `.glb` nativo. | Descartada por saturar el esfuerzo en infraestructura gráfica de bajo nivel (`UI-0003` marcada `Superseded`). |

---

## 4. Consecuencias

### Positivas
- Soporte uniforme de materiales `.mat`/`.filamat`, iluminación basada en imagen (IBL), *ColorGrading* ACES, *FogOptions* y *Dynamic Resolution*.
- Separación limpia entre matemática/mallas puras testables en JVM y ensamblaje de entidades en `FilamentWorldController`.

### Negativas / Costes
- Requiere empaquetado sin compresión (`noCompress += listOf("filamat", "ktx", "glb")`) y disciplina estricta de winding CCW (`+Y`) y recursos IBL/PMREM.

### Riesgos y mitigaciones
- Dispositivo o emulador sin soporte EGL/Filament → Fallback transparente hacia `RowingSceneryCanvas` y materiales PBR por defecto cuando faltan assets compilados.
