# [UI-0006] Sistema de Diseño Kinetic Ribbon × Split Horizon

- **ID:** `UI-0006`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Cambio origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`CHG-0031`](../changes/CHG-0031-wave9-ux-ergonomics-floating-dock-strength-flow-and-localization.md)
- **Referencias:** [`CONST-0001`](../constitution.md), [`UI-0001`](./navigation-and-design-system.md), [`UI-0002`](./UI-0002-volt-obsidian-design-system.md), [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md)

---

> **Nota de evolución visual (histórico):** El sistema de diseño activo es [`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md) (*FitBud Meridian — Alpine Field OS*). Este documento permanece `Approved` como referencia histórica de trazabilidad de olas 8–9.

## 1. Propósito y decisiones confirmadas

Evolución visual integral de FitBud hacia **Kinetic Ribbon × Split Horizon**, manteniendo cero cambios en lógica de dominio (`core/domain`), persistencia de sesiones (`core/data`, salvo la preferencia `thumbRailSide`), protocolos BLE/FTMS (`core/ble`), Wear OS (`core/wearable`) y motor 3D Filament (`engine3d/`).

Decisiones cerradas:
1. **Idioma de UI:** Español coherente con FitBud (`Inicio`, `Entrenamiento`, `Salud`, `Configuración`, `Empezar`, `Pausar`, `Finalizar`) preservando siglas técnicas (`Readiness`, `HRV`, `RHR`, `PR`, `LIVE`, `SYNC`).
2. **Tipografías:** `androidx.compose.ui:ui-text-google-fonts` para `Space Grotesk`, `Inter` y `JetBrains Mono` con fallback automático offline a familias de sistema y `fontFeatureSettings = "tnum"`.
3. **4 Nodos Fijos de Navegación (Opción A — Dock Flotante Inferior en Pantallas Estándar):**
   - `Inicio` (`Home`)
   - `Entrenar` (`Train` — unifica Planes, Remo y Ejercicios mediante pestañas segmentadas)
   - `Salud` (`Health` — Resumen, Tendencias, Sesiones, Mapa Muscular Dual y Desafíos)
   - `Ajustes` (`Settings` — `Perfil` + `Dispositivos`, accesibles también desde el avatar y la píldora de sensores de Inicio)
   - El rail lateral compacto (`KineticThumbRail`) se reserva **exclusivamente** para el HUD 3D de Remo (`Rowing3DHud`).

---

## 2. Tokens de color (`FitBudTheme.kt`)

### 2.1 Paleta oscura (`KineticDarkExtendedColors`)
- `canvasTop`: `#0D131F` · `canvasBottom`: `#080C14`
- `surfaceGlass`: `rgba(20, 29, 44, 0.78)`
- `surfaceGlassRail`: `rgba(18, 28, 44, 0.88)`
- `surfaceWing`: `rgba(11, 18, 30, 0.64)`
- `surfaceStage`: `#070B14` (radial `#131F36`)
- `borderSubtle`: `rgba(148, 174, 214, 0.14)` · `borderHighlight`: `rgba(148, 174, 214, 0.24)`
- `mintPrimary`: `#38E2C8` · `onMintPrimary`: `#08121B`
- `violetSecondary`: `#8364FF`
- `coralEffort`: `#FF6B42` · `coralDeep`: `#E54D2E` · `coralSoftText`: `#FF997A`
- `inkPrimary`: `#F3F6FB` · `inkSecondary`: `#8A9BB5` · `inkDim`: `#5A6B85`
- `danger`: `#FF4D5E`

### 2.2 Paleta clara (`KineticDayExtendedColors`)
- Fondo `#EEF3F9`, tarjetas `#FFFFFF`, borde `#CFDCEB`, texto `#0D1524`, `mintPrimary` `#0FA692`, `violetSecondary` `#6646E8`, `coralEffort` `#E6502A`, cumpliendo contraste WCAG AA (`>= 4.5:1`).

---

## 3. Navegación (`KineticFloatingBottomDock` y `KineticThumbRail` Contextual)

- En pantallas estándar, **`KineticFloatingBottomDock`** (cápsula translúcida inferior `RoundedCornerShape(28.dp)`) sustituye a la cinta lateral para eliminar colisiones con botones, listas con scroll, pestañas y el teclado compacto.
- Etiquetas completas sin truncar (`Inicio`, `Entrenar`, `Salud`, `Ajustes`), área táctil `>= 56.dp`, indicador activo menta suave, háptica ligera (`FitBudHapticEvent.NUMERIC_TICK`) y espacio inferior reservado en `KineticRibbonScaffold` (`86.dp`, elevando `ActiveSessionMiniBanner` por encima).
- **`KineticThumbRail`** se mantiene intacto únicamente para **`Rowing3DHud`**, respetando la preferencia `thumbRailSide` (`Derecha`/`Izquierda`).
- **`StrengthWorkoutScreen`** elimina la cinta lateral flotante y mueve `Finalizar` y `Cancelar` a la barra superior, dejando el teclado compacto y la pastilla de descanso 100 % despejados.

---

## 4. Pantallas e Icono Adaptativo

- **Inicio:** cabecera compacta (avatar + saludo + píldora honesta de sensores / Health Connect), `ReadinessCrescentOrb` desplazado sin solapar el texto ni la carga 7d, carrusel *Lanzamiento rápido* con palas hidrodinámicas, `HomeDailyCoachCard` glass violeta (dejando `EMPEZAR` de Remo como único CTA coral héroe), tira de bienestar, desafíos y calendario mensual.
- **Entrenar (`ExploreScreen`):** pantalla raíz sin flecha `←` con selector segmentado de 3 pestañas (`Planes | Remo | Ejercicios`), acciones compactas en Remo y botones secundarios ligeros en el catálogo.
- **Remo 3D (`Wings HUD`):** cabecera minimalista, alas laterales translúcidas dejando el centro del río despejado, arco `Impulso // Recobro`, botones pill `Pausar`/`Finalizar` y `KineticThumbRail` compacto.
- **Fuerza Híbrida (`Split-Horizon` v2):** hilo superior auto-sincronizado con nombres legibles en hasta 2 líneas, `SplitHorizonStageCard` **colapsable** con el ecorché dual esculpido, tarjetas limpias sin cabecera de columnas obsoleta, menú `⋯ Opciones`, soporte real de peso corporal sin falsos PR, `CompactWorkoutKeypad` v2 con entrada numérica directa y etiquetas completas (`Calent.`, `Normal`, `Drop`, `Fallo`).
- **Salud y Ajustes:** `Salud` con menú explícito `Datos ▾`, 2 filas compactas de controles, fechas reales en ejes X, duraciones humanas (`115h 02m`), filtrado de sesiones prueba `< 30 s` y sin tabla duplicada; `Ajustes` con cabecera única, `Guardar datos corporales` solo en `Cuerpo`, selector segmentado `Métrico | Imperial`, un único botón de escaneo BLE y localización 100 % al español.
- **Iconografía (`FitBudIcons.kt`):** trazos geométricos `24.dp`, `strokeWidth = 1.85.dp`, `StrokeCap.Round`/`StrokeJoin.Round`.
- **Icono Adaptativo:** doble cinta cinética (`Mint → Violet` + `Coral` + spark node) en `ic_launcher_background.xml`, `ic_launcher_foreground.xml` e `ic_launcher_monochrome.xml`.
