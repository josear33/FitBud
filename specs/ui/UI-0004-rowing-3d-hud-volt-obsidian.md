# [UI-0004] HUD de Remo en Producción — Volt & Obsidian (v2.1.0)

- **ID:** `UI-0004`
- **Versión:** `2.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Referencias:** [`UI-0001`](./navigation-and-design-system.md), [`UI-0002`](./UI-0002-volt-obsidian-design-system.md) (`v1.3.0`), [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md) (`v4.0.0`), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md) (`v2.1.0`), [`CHG-0014`](../changes/CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`CHG-0021`](../changes/CHG-0021-wave2-ghost-pacer-ftp-course-builder-and-hrm.md)
- **Alcance:** `android/core/ui/.../FitBudTheme.kt` y `android/feature/rowing-workout/` (`Rowing3DHud.kt`, `Rowing3DViewport.kt`, `RowingWorkoutScreen.kt`)

> **Nota de evolución visual (histórico):** El HUD activo de Remo 3D es la cabina *FitBud Meridian* especificada en [`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md) (que sucede a [`UI-0006`](./UI-0006-kinetic-ribbon-design-system.md)). Este documento permanece `Approved` como referencia histórica de trazabilidad de olas 1–7.

---

## 1. Presupuesto de Pantalla y Exclusiones Obligatorias

- **Presupuesto estricto de ocupación:** `<= 22%` de altura útil en *portrait*, `<= 26%` en *landscape*, dejando `>= 75%` del viewport central libre para el río 3D.
- **No bloqueo de gestos:** `Modifier.safeDrawingPadding()` en la raíz sin consumir eventos táctiles fuera de las tarjetas para preservar el *drag-to-look* 3D.
- **Exclusiones obligatorias:** Sin pastilla/logo `fitbud`, sin `FPS`/`Draw Calls`, sin botón de `Vista limpia` ni panel lateral `Inspector` flotante.

---

## 2. Tokens Visuales HUD (`Volt & Obsidian`)

| Token | Valor | Uso |
| :--- | :--- | :--- |
| `hud_surface_glass` | `rgba(14, 16, 18, 0.78)` (`blur(12.dp)` API >= 31; fallback `0.86f` alpha API < 31) | Fondo translúcido de cápsula superior y panel inferior (`RoundedCornerShape(12.dp)`, borde `1dp #2D333B`) |
| `hud_primary_volt` | `#D4FF00` | `RITMO / 500M`, etiqueta `ATAQUE`, barra de fase en ataque |
| `hud_secondary_cyan` | `#00E5FF` | `DISTANCIA`, icono `timer`, etiqueta `RECUPERACIÓN`, barra en recuperación |
| `hud_surface_high` | `#22272D` | Track de barra de fase (`5dp` de alto) |
| `hud_on_surface` | `#F3F5F7` | Cifras principales `CADENCIA` y `POTENCIA` |
| `hud_on_surface_variant` | `#94A0AD` | Micro-etiquetas (`10sp` / `9sp` uppercase tabular) |

---

## 3. Disposición y Breakpoints (`BoxWithConstraints`)

1. **Cápsula Superior Única (`Alignment.TopCenter`):** Icono `timer` (`16dp`, `#00E5FF`) + `MM:SS` en `Barlow Condensed 800` (`tnum`) y, cuando `GhostPacerConfig.mode != OFF` (`CHG-0021`), píldora compacta adjunta con delta en metros (`+12 m` en `#D4FF00` o `-6 m` en `#FF5A36`) más zona de potencia activa (`P1–P5`) sin superar el presupuesto del `22 % / 26 %`. Al pulsar la cápsula se abre el diálogo/hoja de controles de sesión (resistencia, bioma, Ghost Pacer, parcial, pausa, finalizar) sin ocupar área fija sobre el río.
2. **Panel Inferior de Telemetría (`Alignment.BottomCenter`):** 4 métricas en 3 zonas separadas por divisores `1dp #2D333B`: `RITMO / 500M` | `CADENCIA` + barra de fase (`5dp`) | `POTENCIA` + `DISTANCIA`.

| Breakpoint | Regla de tamaño | Padding | Timer | Panel Inferior y Tipografía (`tnum`, `maxLines = 1`, `softWrap = false`) |
| :--- | :--- | :--- | :--- | :--- |
| **Compact Portrait** | `maxWidth < 600dp && maxHeight >= 500dp` | `12dp` | `40dp` alto / `22sp` | `fillMaxWidth()`, 2 filas compactas (Ritmo `36sp`, SPM `30sp`, W/m `24sp`, micro `10sp`) |
| **Compact Landscape** | `maxHeight < 480dp` | `10dp H / 8dp V` | `34dp` alto / `20sp` | 1 sola fila de 4 columnas `widthIn(max = 560dp)`, altura máx. `68dp` (Ritmo `32sp`, SPM `26sp`, W/m `22sp`, micro `9sp`) |
| **Tablet** | `maxWidth >= 600dp && maxHeight >= 480dp` | `20dp` | `44dp` alto / `26sp` | 1 sola fila `widthIn(max = 640dp)` (Ritmo `44sp`, SPM `34sp`, W/m `28sp`, micro `10sp`) |

- Limitar `fontScale <= 1.15f`, `maxLines = 1`, `softWrap = false`, `fontFeatureSettings = "tnum"`.
- Incluir `@Preview` en `360×640dp`, `800×360dp` y `1024×768dp`.

---

## 4. Casos borde y Criterios de Aceptación (Given / When / Then)

- **Escalado de fuente del sistema:** Aunque el usuario configure accesibilidad extrema (`fontScale > 1.15f`), el HUD fija el máximo efectivo en `1.15f` para garantizar `maxLines = 1` sin truncar el ritmo o el cronómetro.
- **Compatibilidad Blur API < 31:** En Android `< 12` (API `< 31`), `hud_surface_glass` sustituye el desenfoque en tiempo real por fondo translúcido `#0E1012` al `86 %` de opacidad preservando legibilidad sobre agua brillante o diurna.
- `CA-HUD-01`: **Dado** un dispositivo en orientación *portrait* o *landscape*, **cuando** se renderiza `Rowing3DHud`, **entonces** la suma de alturas de cápsula superior y panel inferior no supera el `22 %` (*portrait*) o `26 %` (*landscape*), dejando libre `>= 75 %` del viewport 3D.
- `CA-HUD-02`: **Dado** un arrastre táctil (*drag-to-look*) iniciado en el área libre del río entre cápsula y panel inferior, **cuando** el usuario mueve el dedo horizontal o verticalmente, **entonces** el HUD no intercepta el gesto y `BoatPhysicsController` rota la cámara suavemente.
- `CA-HUD-03`: **Dado** el HUD en modo producción, **cuando** se inspecciona el árbol de composición, **entonces** no contiene ninguna pastilla `fitbud`, contador `FPS`/`Draw Calls`, botón de `Vista limpia` ni panel `Inspector`.
