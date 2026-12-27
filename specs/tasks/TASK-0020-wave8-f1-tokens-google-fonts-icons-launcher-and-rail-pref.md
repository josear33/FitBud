# [TASK-0020] Ola 8 (Fase 1) — Tokens Kinetic Ribbon, Google Fonts, Iconografía, Launcher e `thumbRailSide`

- **ID:** `TASK-0020`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0009`](../plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Configurar tokens `KineticExtendedColors`, fuentes Google (`Space Grotesk`, `Inter`, `JetBrains Mono`) con fallback offline, iconografía de trazo geométrico en `FitBudIcons.kt`, icono adaptativo Android (`ic_launcher_*`) y preferencia persistente `thumbRailSide` (`RIGHT`/`LEFT`).

---

## 2. Criterios de terminado

- [x] `androidx.compose.ui:ui-text-google-fonts` añadido en `libs.versions.toml` y `core/ui/build.gradle.kts` con `font_certs.xml`.
- [x] `FitBudTheme.kt` expone `KineticExtendedColors` (oscuro y claro) y tipografía con `tnum`.
- [x] `FitBudIcons.kt` incluye todos los iconos geométricos de cinta, ejercicios y bienestar.
- [x] `ic_launcher_background.xml`, `ic_launcher_foreground.xml` e `ic_launcher_monochrome.xml` actualizados.
- [x] `QolPreferencesStore` y `FitBudLiveRuntime` persisten `thumbRailSide`.
- [x] Gates Gradle y `validate-specs.ps1` en verde.
