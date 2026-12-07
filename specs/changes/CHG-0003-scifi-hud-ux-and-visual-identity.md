# [CHG-0003] Identidad Visual Sci-Fi Biometric HUD y Mejoras de Experiencia de Usuario

- **ID:** `CHG-0003`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0007`](./CHG-0007-volt-obsidian-design-system-adoption.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md)
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `UI-0001`, `SPEC-0001`, `SPEC-0002`, `SPEC-0003`, `SPEC-0004`

---

## 1. Diagnóstico de UX e identidad visual previa

- Las superficies oscuras planas (`#0D1117` / `#161B22`) sin bordes ni jerarquía luminosa transmitían estética de formulario web genérico.
- Los botones de acción rápida (`+ Entreno rápido`) quedaban relegados debajo de la lista de planes guardados en `Entrenar`.
- Los modales, tarjetas de métricas y barra inferior carecían de identidad cohesiva con el entorno 3D de remo.

---

## 2. Nuevo sistema visual: **FitBud Aether HUD**

1. **Paleta y atmósfera (`FitBudColors`):**
   - Fondo espacial profundo (`#070B12`), paneles translúcidos (`#101826` / `#172233`), bordes luminosos (`HudBorderCyan`, `PrimaryEmerald`, `SupersetCyan`) y fondo atmosférico `SciFiHudBackground` con gradiente radial bio-cian y retícula sutil.
2. **Tipografía y lectura de telemetría:**
   - Etiquetas técnicas en mayúsculas con `letterSpacing` ampliado; valores numéricos con `tabular()` y alto contraste.
3. **Componentes HUD compartidos (`core/ui`):**
   - `HudPanel`: contenedor con gradiente sutil, borde luminoso `1.dp` y esquinas consistentes.
   - `VisualHeroBanner`: cabecera estilo *Command Deck* con badge de estado y gradiente bio-cian.
   - `MetricReadoutCard`: tarjeta de telemetría con acento cian y jerarquía clara valor/unidad.
   - `MetricBarChart`: barras con degradado vertical (`SupersetCyan` → `PrimaryEmerald`).
   - `ActiveSessionMiniBanner` y `FitBudTopBar`: controles táctiles amplios (`>= 48.dp`) con encapsulado HUD.
4. **Ergonomía de navegación y `Entrenar`:**
   - Barra de navegación inferior con borde luminoso superior e indicador activo resaltado.
   - En `Entrenar`, fila de acciones rápidas (`+ Entreno rápido` y `+ Crear plan`) ubicada en la parte superior para acceso inmediato en 1 toque.
   - Modales (`QuickAddActivityModal`, `SelectPlanDialog`, `CancelWorkoutDialog`, `MixedWorkoutContinueDialog`) unificados con superficie oscura HUD y contraste elevado.
