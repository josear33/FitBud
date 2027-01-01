# [UI-0002] Sistema de Diseño Volt & Obsidian (M3)

- **ID:** `UI-0002`
- **Versión:** `1.3.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-08`
- **Módulos derivados:** `android/core/ui`, `android/app`, `android/feature/*`
- **Referencias:** [`CONST-0001`](../constitution.md), [`UI-0001`](./navigation-and-design-system.md), [`CHG-0007`](../changes/CHG-0007-volt-obsidian-design-system-adoption.md), [`CHG-0015`](../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md), [`CHG-0020`](../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`CHG-0022`](../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md)

| Campo | Valor |
| :--- | :--- |
| **Proyecto** | `fitbud` |
| **Base Estructural** | Material Design 3 (M3) personalizado — Dirección *Volt & Obsidian* |
| **Temas Soportados** | Oscuro por defecto (`data-theme="obsidian"`) y Claro de alto contraste (`data-theme="day"`) |
| **Alcance** | Exclusivamente tokens visuales, tipografía, geometría y mapeo a Jetpack Compose (`FitBudColors` / `FitBudDimens`) |

> **Nota de evolución visual (histórico):** El sistema de diseño activo es [`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md) (*FitBud Meridian — Alpine Field OS*, que sucede a [`UI-0006`](./UI-0006-kinetic-ribbon-design-system.md)). Este documento se conserva en estado `Approved` como referencia histórica de trazabilidad de olas 1–7.

---

## 1. Principios Visuales (Look & Feel)

La identidad visual de **fitbud** parte de la arquitectura y accesibilidad de **Material Design 3**, redefinida bajo una estética de **instrumentación deportiva y telemetría de precisión**:

1. **Dark-First y Jerarquía por Superficie:** El tema principal es oscuro (`#0E1012`). La profundidad no se expresa mediante sombras difusas, sino combinando niveles tonales de superficie (`surface` → `surface-container` → `surface-container-high`) y bordes técnicos de `1px`.
2. **Disciplina Semántica del Color:**
   - **Volt (`--md-sys-color-primary`):** Reservado exclusivamente para acciones principales (CTAs), estados activos/completados, indicadores de énfasis máximo y valores destacados.
   - **Telemetría (`--md-sys-color-secondary`):** Reservado para metadatos técnicos, indicadores de referencia, etiquetas informativas y acentos secundarios.
   - **Alerta (`--md-sys-color-alert`):** Reservado para avisos, indicadores de notificación y estados de atención.
3. **Contraste Tipográfico:** Los valores numéricos, cifras grandes y titulares de impacto emplean una tipografía condensada de alta presencia (`Barlow Condensed`) con dígitos tabulares, mientras que los controles y textos de lectura usan una sans-serif limpia (`Inter`).
4. **Geometría Técnica:** Radios contenidos (`6px`–`12px`) en contenedores, inputs y chips para transmitir precisión, combinados con píldoras completas (`9999px`) únicamente en botones primarios de acción y barras flotantes.

---

## 2. Design Tokens (Fuente Única de Verdad)

### 2.1 Paleta Semántica (CSS Custom Properties)

Todos los componentes deben consumir exclusivamente estas variables. Queda prohibido el uso de valores hexadecimales directos en estilos de componentes.

```css
/* Tema por defecto: Volt & Obsidian */
:root, [data-theme="obsidian"] {
  --md-sys-color-primary: #D4FF00;
  --md-sys-color-on-primary: #0E1012;
  --md-sys-color-primary-container: rgba(212, 255, 0, 0.14);
  --md-sys-color-on-primary-container: #D4FF00;

  --md-sys-color-secondary: #00E5FF;
  --md-sys-color-on-secondary: #0E1012;
  --md-sys-color-secondary-container: rgba(0, 229, 255, 0.12);
  --md-sys-color-on-secondary-container: #00E5FF;

  --md-sys-color-surface: #0E1012;
  --md-sys-color-surface-container: #181C20;
  --md-sys-color-surface-container-high: #22272D;
  --md-sys-color-surface-container-highest: #2B3139;

  --md-sys-color-on-surface: #F3F5F7;
  --md-sys-color-on-surface-variant: #94A0AD;
  --md-sys-color-outline: #3C444F;
  --md-sys-color-outline-variant: #2D333B;

  --md-sys-color-alert: #FF5A36;
  --md-sys-color-danger: #FF4D4D;
}

/* Tema alternativo: Modo Día (Alto contraste exterior) */
[data-theme="day"] {
  --md-sys-color-primary: #B8E000;
  --md-sys-color-on-primary: #0E1012;
  --md-sys-color-primary-container: #E9F7A8;
  --md-sys-color-on-primary-container: #111418;

  --md-sys-color-secondary: #007791;
  --md-sys-color-on-secondary: #FFFFFF;
  --md-sys-color-secondary-container: #D8F3F8;
  --md-sys-color-on-secondary-container: #004E60;

  --md-sys-color-surface: #F4F6F8;
  --md-sys-color-surface-container: #FFFFFF;
  --md-sys-color-surface-container-high: #E8ECEF;
  --md-sys-color-surface-container-highest: #DCE2E7;

  --md-sys-color-on-surface: #111418;
  --md-sys-color-on-surface-variant: #4B5563;
  --md-sys-color-outline: #9CA3AF;
  --md-sys-color-outline-variant: #D8DFE6;

  --md-sys-color-alert: #E04320;
  --md-sys-color-danger: #DC2626;
}
```

### 2.2 Tipografía

| Estilo | Familia | Peso | Tamaño / Interlineado | Reglas Obligatorias |
| :--- | :--- | :--- | :--- | :--- |
| **Display Hero / Timer** | `Barlow Condensed` | `800` | `48px`–`72px` / `1.0` | `font-variant-numeric: tabular-nums; letter-spacing: -0.02em;` |
| **Display Title** | `Barlow Condensed` | `800` | `24px`–`30px` / `1.0` | `text-transform: uppercase; letter-spacing: 0.02em;` |
| **Metric Value** | `Barlow Condensed` | `700`–`800` | `20px`–`32px` / `1.0` | `font-variant-numeric: tabular-nums;` |
| **Body / UI Base** | `Inter` | `400`–`500` | `12px`–`14px` / `1.4` | Texto general, descripciones y elementos de lista |
| **UI Label / Button** | `Inter` | `700` | `12px` / `1.0` | `text-transform: uppercase; letter-spacing: 0.08em;` |
| **Micro-Label** | `Inter` | `700` | `10px` / `1.1` | `text-transform: uppercase; letter-spacing: 0.12em;` |

### 2.3 Iconografía
- **Set:** `Material Symbols Rounded` (`opsz: 24`, `GRAD: 0`).
- **Estado Inactivo / Secundario:** `FILL: 0`, `wght: 400`.
- **Estado Activo / CTA Primario / Contenedor Destacado:** `FILL: 1`, `wght: 500`.
- **Tamaños estándar:** `14px`–`16px` (inline con badges/micro-labels), `18px`–`20px` (botones y cabeceras), `22px`–`24px` (navegación e iconos principales de tarjeta).

### 2.4 Formas, Bordes y Texturas

| Token de Forma | Radio | Aplicación |
| :--- | :--- | :--- |
| `--shape-xs` | `4px`–`6px` | Badges compactos, barras de gráficos (solo esquinas superiores) |
| `--shape-sm` | `7px`–`8px` | Chips de filtro, inputs numéricos, botones icono, indicador de navegación |
| `--shape-md` | `10px`–`12px` | Tarjetas estándar, bloques de métricas, contenedores de tablas, avatares técnicos |
| `--shape-lg` | `16px` | Floating Action Button (FAB) |
| `--shape-sheet` | `20px 20px 0 0` | Bottom Sheets |
| `--shape-full` | `9999px` | Botones primarios/secundarios principales, switches, píldoras flotantes |

- **Bordes:** `1px solid var(--md-sys-color-outline-variant)` para contenedores estándar; `1px solid var(--md-sys-color-outline)` para tarjetas destacadas, inputs y botones con contorno.
- **Textura `.tech-grid`:** Rejilla de `20px × 20px` superpuesta en contenedores destacados o displays principales:
  - En `obsidian`: líneas `1px` en `rgba(255, 255, 255, 0.03)`.
  - En `day`: líneas `1px` en `rgba(14, 16, 18, 0.04)`.

### 2.5 Espaciado y Movimiento
- **Escala base:** Múltiplos de `4px` (`8px`, `12px`, `16px`, `20px`). Padding horizontal estándar de vista: `16px`. Separación vertical entre bloques: `16px`.
- **Feedback táctil (`.tech-press`):** `active { transform: scale(0.97); opacity: 0.88; }` con transición `120ms cubic-bezier(0.2, 0, 0, 1)`.
- **Transiciones de entrada:**
  - Contenedores/vistas: `200ms cubic-bezier(0.2, 0, 0, 1)` (`opacity: 0 -> 1`, `translateY(6px -> 0)`).
  - Overlays inferiores (Bottom Sheet): `260ms cubic-bezier(0.2, 0, 0, 1)` (`translateY(100% -> 0)`).

### 2.6 Mapeo a Jetpack Compose (`android/core/ui`) y Regla de Hitbox Táctil

La implementación Android en `FitBudTheme.kt`, `FitBudColors` y `FitBudDimens` traduce los tokens anteriores de forma 1:1 usando `dp` y `sp`:

| Token Web / CSS (`UI-0002`) | Token Compose (`android/core/ui`) | Regla de implementación |
| :--- | :--- | :--- |
| `--md-sys-color-primary`, `--md-sys-color-secondary`, `--md-sys-color-surface*`, `--md-sys-color-alert`, `--md-sys-color-danger` | `FitBudColors` + `MaterialTheme.colorScheme` | Prohibido usar colores hexadecimales literales en composables de `feature/*`. |
| Escala espacial `4px..20px` y radios `--shape-*` | `FitBudDimens` (`4.dp..20.dp`, `RoundedCornerShape`) | `8.dp`/`12.dp` en tarjetas e inputs; `CircleShape` (`9999.dp`) solo en CTAs pill/FABs. |
| `Barlow Condensed` (`tabular-nums`) / `Inter` | `FitBudTypography` (`tnum`, `sans-serif-condensed` / `SansSerif`) | Todos los cronómetros y telemetrías llevan `fontFeatureSettings = "tnum"`. |
| `.tech-grid` | `TechGridBackground` | Solo en héroes/tarjetas destacadas sin interferir con el contraste de lectura. |

- **Resolución de tamaño visual vs área táctil mínima (`UI-0001`):** Cuando un chip (`32.dp` de alto) o un botón cuadrado técnico/check (`36.dp × 36.dp`) tenga dimensiones visuales inferiores a `48.dp`, su superficie interactiva **debe** garantizar un hitbox mínimo de **`48.dp × 48.dp`** (y **`56.dp`** en controles críticos durante entrenamiento activo) expandiendo el relleno táctil o mediante `Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)` alrededor del contenedor visual.

### 2.7 Componentes y Tokens de Olas 1–3 (`CHG-0020`, `CHG-0022`)
- **Teclado deportivo compacto (`CompactWorkoutKeypad`):** Panel inferior anclado sobre la barra de navegación (`surfaceContainerHigh`, borde `1.dp outline`) con teclas numéricas `Barlow Condensed 700` y accesos rápidos `-2.5 / +2.5`, `-1 / +1`, `W / N / D / F` y `RPE` (altura mínima por tecla `48.dp`).
- **Calculadora de Discos y Mapa Muscular (`PlateCalculatorSheet` / `MuscleHeatmapCanvas`):** Discos diferenciados por código de color técnico sobre barra obsidian; silueta anatómica de mapa muscular utilizando 4 niveles discretos desde `surfaceContainerHighest` (sin trabajo) hasta `primary` `#D4FF00` (volumen alto) y acento `#FF5A36` únicamente para indicador de fatiga `< 48 h`.
- **Temporizador HIIT Pantalla Completa y Tarjeta Compartible PNG:** Fondo alto contraste `#0E1012` con halo de fase (`#D4FF00` Trabajo, `#00E5FF` Descanso, `#FF5A36` Últimos `3 s`) y dígitos `Display Hero` legibles a `2–3 m`. La tarjeta compartible PNG reutiliza `.tech-grid`, escudo *Volt & Obsidian* y resumen tabular sin fondo ni colores externos.

---

## 3. Especificación Visual de Componentes UI

### 3.1 Botones
- **Botón Primario (Filled Pill):**
  - Altura `48px`, `border-radius: 9999px`.
  - Fondo `--md-sys-color-primary`, texto e icono `--md-sys-color-on-primary`.
  - Tipografía `Inter 700`, `12px`, uppercase, `letter-spacing: 0.1em`.
- **Botón Secundario (Outlined / Surface Pill):**
  - Altura `44px`–`48px`, `border-radius: 9999px` (o `10px` dentro de sheets).
  - Fondo `--md-sys-color-surface-container-high`, borde `1px solid var(--md-sys-color-outline)`, texto `--md-sys-color-on-surface`.
- **Botón Tonal de Acento:**
  - Altura `44px`, `border-radius: 8px`.
  - Fondo `--md-sys-color-secondary-container`, texto `--md-sys-color-secondary`, borde `1px solid var(--md-sys-color-secondary)`.
- **Botón Icono (Cuadrado Técnico):**
  - `36px × 36px`, `border-radius: 8px`.
  - Fondo `--md-sys-color-surface-container`, borde `1px solid var(--md-sys-color-outline-variant)`, icono `--md-sys-color-on-surface`.
- **Floating Action Button (FAB):**
  - Altura `52px`, padding horizontal `16px`, `border-radius: 16px`.
  - Fondo `--md-sys-color-primary`, contenido `--md-sys-color-on-primary`, sombra sutil de separación y borde `1px solid rgba(0,0,0,0.2)`.

### 3.2 Tarjetas y Contenedores
- **Tarjeta Estándar:**
  - `border-radius: 10px`–`12px`, padding `14px`–`16px`.
  - Fondo `--md-sys-color-surface-container`, borde `1px solid var(--md-sys-color-outline-variant)`.
- **Tarjeta Destacada (Hero / Display):**
  - `border-radius: 12px`, padding `16px`–`20px`.
  - Fondo `--md-sys-color-surface-container` con textura `.tech-grid`, borde `1px solid var(--md-sys-color-outline)`.
- **Tarjeta de Métrica (Tile):**
  - `border-radius: 10px`, padding `12px`–`14px`.
  - Cabecera en `.micro-label` (`--md-sys-color-on-surface-variant`) + icono `18px` en color semántico.
  - Valor principal en `Barlow Condensed 800` (`24px`–`30px`) con unidad en `16px` al `60%` de opacidad.
- **Avatar Técnico:**
  - Cuadrado `56px × 56px` (no circular), `border-radius: 10px`, fondo `--md-sys-color-primary`, iniciales en `Barlow Condensed 800` (`24px`) color `--md-sys-color-on-primary`.

### 3.3 Badges, Chips y Controles Segmentados
- **Badge Semántico:**
  - Padding `2px 8px`, `border-radius: 4px`–`6px`, tipografía `.micro-label`.
  - Variante Primaria: fondo `--md-sys-color-primary-container`, texto `--md-sys-color-on-primary-container`.
  - Variante Telemetría: fondo `--md-sys-color-secondary-container`, texto `--md-sys-color-secondary`.
- **Chips de Selección / Filtro:**
  - Altura `32px`, padding horizontal `14px`, `border-radius: 7px` (o `9999px` en selectores de carrusel).
  - *Inactivo:* Fondo `--md-sys-color-surface-container`, texto `--md-sys-color-on-surface-variant`, borde `--md-sys-color-outline-variant`.
  - *Activo:* Fondo `--md-sys-color-primary`, texto `--md-sys-color-on-primary`, borde `--md-sys-color-primary`.
- **Control Segmentado:**
  - Contenedor `padding: 4px`, `border-radius: 10px`, fondo `--md-sys-color-surface-container`, borde `--md-sys-color-outline-variant`.
  - Opción activa: altura `36px`, `border-radius: 7px`, fondo `--md-sys-color-primary`, texto `--md-sys-color-on-primary`.

### 3.4 Controles de Entrada y Selección
- **Input Numérico / Compacto:**
  - Altura `36px`, `border-radius: 8px`, texto centrado en `Barlow Condensed 700` (`20px`) con `tabular-nums`.
  - Fondo `--md-sys-color-surface`, borde `1px solid var(--md-sys-color-outline)`, texto `--md-sys-color-on-surface`.
- **Botón Check (Estado Binario en Filas):**
  - `36px × 36px`, `border-radius: 8px`.
  - *Pendiente:* Fondo `--md-sys-color-surface-container-high`, borde `--md-sys-color-outline`, icono `--md-sys-color-on-surface-variant`.
  - *Completado:* Fondo `--md-sys-color-primary`, borde `--md-sys-color-primary`, icono `--md-sys-color-on-primary`.
- **Switch (Interruptor):**
  - Track `48px × 28px`, `border-radius: 9999px`, padding `4px`, borde `1px solid var(--md-sys-color-outline)`.
  - *Off:* Track `--md-sys-color-surface-container-highest`, thumb `16px` en `--md-sys-color-on-surface-variant`.
  - *On:* Track `--md-sys-color-primary`, thumb `16px` desplazado `20px` en `--md-sys-color-on-primary`.

### 3.5 Barras de Navegación
- **Top App Bar:**
  - Fondo `--md-sys-color-surface`, borde inferior `1px solid var(--md-sys-color-outline-variant)`, padding `12px 16px`.
  - Título de sección centrado dentro de un badge `.micro-label` con borde `--md-sys-color-outline-variant` y fondo `--md-sys-color-surface-container`.
- **Bottom Navigation Bar:**
  - Altura `80px`, fondo `--md-sys-color-surface-container`, borde superior `1px solid var(--md-sys-color-outline-variant)`.
  - Indicador activo: píldora técnica `56px × 28px`, `border-radius: 8px`, fondo `--md-sys-color-primary-container`, icono `FILL 1` en `--md-sys-color-on-primary-container`, etiqueta `11px` en `--md-sys-color-on-surface`.
  - Estado inactivo: sin fondo de indicador, icono `FILL 0` y etiqueta en `--md-sys-color-on-surface-variant`.

### 3.6 Tablas y Listas de Datos
- **Cabecera de Tabla:** Fondo `--md-sys-color-surface-container-high`, tipografía `.micro-label` en `--md-sys-color-on-surface-variant`, borde inferior `1px solid var(--md-sys-color-outline-variant)`.
- **Divisores:** Líneas de `1px` en `--md-sys-color-outline-variant`.
- **Fila en Estado Completado / Activo:** Fondo `--md-sys-color-primary-container` con indicador lateral izquierdo `box-shadow: inset 3px 0 0 var(--md-sys-color-primary)`.

### 3.7 Visualización de Datos
- **Gráfico de Barras:**
  - Barras con ancho máximo `30px`, `border-radius: 4px 4px 0 0`.
  - *Por encima de referencia:* Relleno y borde `1px` en `--md-sys-color-primary`.
  - *Por debajo de referencia:* Relleno `--md-sys-color-surface-container-highest`, borde `1px solid var(--md-sys-color-outline)`.
  - *Línea de referencia / objetivo:* Línea horizontal `1px dashed var(--md-sys-color-secondary)` al `75%` de opacidad.
- **Barra de Nivel Segmentada:**
  - 5 segmentos horizontales (`height: 6px`, `gap: 4px`, `border-radius: 9999px`).
  - Segmentos activos en `--md-sys-color-primary`; inactivos en `--md-sys-color-surface-container-highest`.

### 3.8 Overlays y Feedback
- **Bottom Sheet:**
  - Backdrop `rgba(0, 0, 0, 0.70)` con `backdrop-filter: blur(2px)`.
  - Contenedor con `border-radius: 20px 20px 0 0`, fondo `--md-sys-color-surface-container`, borde superior `1px solid var(--md-sys-color-outline)`.
  - Tirador superior (handle): `40px × 4px`, `border-radius: 9999px`, color `--md-sys-color-outline`.
- **Píldora Flotante de Estado:**
  - `border-radius: 9999px`, fondo `--md-sys-color-surface-container-highest`, borde `1px solid var(--md-sys-color-secondary)`, sombra elevada.
- **Toast / Snackbar:**
  - `border-radius: 10px`, padding `12px 16px`, fondo `--md-sys-color-surface-container-highest`, borde `1px solid var(--md-sys-color-primary)`, texto `12px` semibold en `--md-sys-color-on-surface` e icono en `--md-sys-color-primary`.

---

## 4. Guardrails y Criterios de Cumplimiento Visual

### Checklist de Revisión (Do)
- [ ] Todo color está enlazado a variables `--md-sys-color-*` y responde automáticamente al atributo `data-theme="obsidian"` / `data-theme="day"`.
- [ ] Todos los valores numéricos dinámicos y titulares de impacto usan `Barlow Condensed` con `font-variant-numeric: tabular-nums`.
- [ ] Las tarjetas y contenedores usan bordes `1px` en `--md-sys-color-outline-variant` o `--md-sys-color-outline` como recurso principal de separación.
- [ ] El contraste sobre `--md-sys-color-primary` (Volt) utiliza siempre `--md-sys-color-on-primary` (`#0E1012`), nunca blanco.

### Restricciones Estrictas (Don't)
- **NO** aplicar la paleta por defecto de Material Design 3 (morados/azules pastel) ni sombras difusas de elevación tradicional sobre tarjetas.
- **NO** usar `--md-sys-color-primary` como fondo de pantalla completa ni como color de texto para párrafos largos.
- **NO** mezclar radios excesivamente redondeados (`24px+`) en tarjetas estándar o inputs numéricos; mantener la geometría técnica definida en la sección 2.4.