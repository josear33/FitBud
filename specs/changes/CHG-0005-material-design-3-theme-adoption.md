# [CHG-0005] Adopción del Tema Material Design 3 (`fitbud_m3_template`)

- **ID:** `CHG-0005`
- **Estado:** `Superseded`
- **Sustituido por:** [`CHG-0007`](./CHG-0007-volt-obsidian-design-system-adoption.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md)
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `UI-0001`, `CHG-0003` (reemplazada en estética visual por Material Design 3)

---

## 1. Análisis visual de `fitbud_m3_template`

La plantilla de referencia define una interfaz **Material Design 3** limpia, sofisticada y nativa de Android con soporte dual **Modo Claro / Modo Oscuro**:
- **Paleta Emerald-Sage M3:**
  - Claro: `primary = #006C4C`, `primaryContainer = #89F8C7`, `secondaryContainer = #CFE9D9`, `surface = #F5FBF6`, `surfaceContainer = #E9EFEA`, `surfaceContainerHigh = #E3E9E4`, `outlineVariant = #BFC9C2`.
  - Oscuro: `primary = #6CDBAE`, `primaryContainer = #005138`, `secondaryContainer = #354B40`, `surface = #0F1512`, `surfaceContainer = #1B211E`, `surfaceContainerHigh = #252B28`, `outlineVariant = #404943`.
- **Formas:** `medium = 12.dp`, `large = 16.dp`, `extraLarge = 28.dp`, cápsulas completas (`9999` / `CircleShape`) en botones y badges.
- **Jerarquía de tarjetas M3:**
  - *Filled* (`surfaceContainerHigh`) para tarjetas Hero y sesiones destacadas.
  - *Outlined* (`surface` + `outlineVariant` `1.dp`) para KPIs, gráficos y ajustes.
  - *Elevated* (`surfaceContainer`) para listados de entrenamientos y dispositivos.
- **Navegación y acciones:** Top App Bar limpio con badge `fitbud`, `NavigationBar` estándar M3 con indicador cápsula `secondaryContainer`, `FloatingActionButton` para `+ Entreno rápido` en `Entrenar`, y selector **Modo oscuro** en `Perfil`.
