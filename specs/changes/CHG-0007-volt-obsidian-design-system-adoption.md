# [CHG-0007] Adopción del Sistema de Diseño Volt & Obsidian (`UI-0002`)

- **ID:** `CHG-0007`
- **Estado:** `Approved`
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `UI-0001`, `UI-0002` (reemplaza la paleta Emerald-Sage de `CHG-0005`)

---

## 1. Alcance de la actualización visual

Se adopta íntegramente [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md) (*Volt & Obsidian · M3*) manteniendo intacta la lógica funcional y la arquitectura modular:

1. **Paleta Dark-First (`obsidian`) y Modo Día (`day`):**
   - `obsidian`: `primary = #D4FF00` (Volt), `onPrimary = #0E1012`, `primaryContainer = 14% Volt`, `secondary = #00E5FF`, `surface = #0E1012`, `surfaceContainer = #181C20`, `surfaceContainerHigh = #22272D`, `surfaceContainerHighest = #2B3139`, `onSurface = #F3F5F7`, `onSurfaceVariant = #94A0AD`, `outline = #3C444F`, `outlineVariant = #2D333B`, `alert = #FF5A36`, `danger = #FF4D4D`.
   - `day`: `primary = #B8E000`, `onPrimary = #0E1012`, `primaryContainer = #E9F7A8`, `onPrimaryContainer = #111418`, `secondary = #007791`, `secondaryContainer = #D8F3F8`, `surface = #F4F6F8`, `surfaceContainer = #FFFFFF`, `surfaceContainerHigh = #E8ECEF`, `surfaceContainerHighest = #DCE2E7`, `onSurface = #111418`, `onSurfaceVariant = #4B5563`, `outline = #9CA3AF`, `outlineVariant = #D8DFE6`, `alert = #E04320`, `danger = #DC2626`.
2. **Tipografía y contraste numérico:** Tipografía condensada en negrita (`sans-serif-condensed`) con dígitos tabulares (`tnum`) en contadores hero, métricas y titulares de impacto; sans-serif limpia en controles y lectura.
3. **Geometría técnica y textura `.tech-grid`:** Radios contenidos (`4dp`–`12dp`) con bordes `1dp` en tarjetas/tiles/inputs, FAB `16dp`, botones principales en píldora (`9999dp`), filas completadas con barra lateral Volt `3dp`, avatar técnico cuadrado (`56dp`, radio `10dp`), y rejilla sutil `20dp × 20dp` en tarjetas Hero y displays destacados.
4. **Uso estricto de tokens semánticos:** Todos los componentes de `:app`, `:core:ui` y `:feature:*` consumen `MaterialTheme.colorScheme.*` y `FitBudDimens` sin hardcodear hexadecimales oscuros en vistas compartidas.
