# [UI-0001] Arquitectura de Navegación y Sistema de Diseño (v3.0.0)

- **ID:** `UI-0001`
- **Versión:** `3.0.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-27`
- **Módulos derivados:** `android/core/ui`, `android/app`, `android/wear`, `android/feature/*`
- **Referencias:** [`CONST-0001`](../constitution.md), [`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md), [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md), [`UI-0002`](./UI-0002-volt-obsidian-design-system.md) *(histórico)*, [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md) *(histórico)*, [`UI-0006`](./UI-0006-kinetic-ribbon-design-system.md) *(histórico)*, [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`CHG-0033`](../changes/CHG-0033-lowpoly-3d-rowing-4biomes-and-planar-water.md), [`CHG-0034`](../changes/CHG-0034-ux-polish-dual-anatomy-animations-3d-lighting-and-icon.md), [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md)

---

## 1. Arquitectura de navegación principal (4 destinos + tecla `+`)

La aplicación móvil (`android/app`) utiliza **`MeridianFieldDock`** (cápsula flotante inferior *Pino Profundo* `#11241E` con pestaña activa en *Liquen Eléctrico* `#C9F23A` y tecla independiente `+` en *Naranja Señal* `#FF521B`), sin rail lateral en ninguna pantalla:

| Orden | Destino | Módulos principales | Propósito |
| --- | --- | --- | --- |
| `1` | **Inicio** | `app` (`FitBudHomeTab.kt`, `HomeDailyCoachCard.kt`, `HomeKineticSections.kt`, `HomeMonthlyCalendar.kt`) | Altímetro de biodisponibilidad (`Sueño | VFC | FC Reposo`), pase troquelado de recomendación diaria, bloque Bento de Remo 3D + calendario mensual interactivo, desafío mensual y accesos frecuentes. |
| `2` | **Entrenar** | `app` (`FitBudExploreTab.kt`, `MeridianExploreSections.kt`), `rowing-workout`, `strength-workout`, `device-discovery` | Conmutador mecánico `Rutinas | Remo 3D | Equipos`, panel de dispositivos BLE conectados, cartuchos numerados de rutina con contador real de ejecuciones y nombres legibles del catálogo, tarjeta panorámica de Remo 3D y catálogo desplegable de ejercicios. |
| `3` | **Progreso** | `workout-history` (`WorkoutHistoryScreen.kt`, `SeasonChallengesScreen.kt`, `ShareCardBitmapRenderer.kt`) | Conmutador `Resumen | Tendencias | Sesiones`, balance mensual, mapa muscular dual anterior/posterior (`CARGA MUSCULAR · 7 DÍAS`), curva semanal de volumen, tendencias corporales, récords, exportación JSON/TCX/FIT e importación Hevy CSV. |
| `4` | **Perfil** | `device-discovery` (`UserProfileScreen.kt`, `DeviceDiscoveryScreen.kt`) | Sub-pestañas `Perfil | Equipos`, datos fisiológicos, unidades (`Métrico | Imperial`), preferencias de Audio Coach/discos, tema diurno/nocturno, Google/Health Connect/Drive y descubrimiento BLE. |
| `+` | **Acción rápida** | `app` (`MeridianQuickLaunchDialog`) | Lanzamiento inmediato de Fuerza libre, Remo 3D libre, HIIT/Tabata, sesión híbrida o creación de plan. |

### 1.1 Navegación global, animaciones y avisos
- Las transiciones entre pestañas raíz, sub-pestañas y overlays (`Remo 3D`, `Fuerza`, `HIIT`, `Desafíos`, `CourseBuilder`, editor de planes) utilizan `AnimatedContent` direccional con `AnimatedVisibility` para banners y controles contextuales (`UI-0007 v1.2.0`).
- Cuando hay una `WorkoutSession` en curso minimizada, aparece un banner compacto sobre `MeridianFieldDock` para reanudarla en 1 toque; cancelar exige confirmación para guardar o descartar.
- **`AutoDismissNotificationModal`:** confirmación breve centrada (~`2.2 s`) para acciones clave (importación Hevy, guardado de perfil, lectura Health Connect, respaldo Drive/SAF).

---

## 2. Orientación adaptativa, insets e icono adaptativo

- **Persistencia ante rotación:** todas las pantallas y sesiones activas conservan su estado ante cambios de orientación.
- **Sesión de Remo 3D (`rowing-workout`):** motor 3D *low-poly* en **4 biomas** (`ALPINO`, `FIORDO`, `CAÑÓN`, `URBANO`) con Google Filament + SceneView, sol frontal-oblicuo, sombras PCF, reflejo planar `768×384`, cúpula `sky_clouds.mat` con cúmulos/cirros y pórticos `KM` legibles al derecho (`UI-0005 v5.1.0`), más fallback 2D `RowingSceneryCanvas` y cabina instrumental `Rowing3DHud` sin rail lateral.
- **Sesión de Fuerza e HIIT (`strength-workout`):** tarjeta anatómica dual compacta (`FRONT` + `ESPALDA`, `126.dp` expandida / `50.dp` colapsada), filas de serie con código visual de 3 estados (completada esmeralda, en curso naranja señal, pendiente caliza neutra), tambor rotativo `MeridianRotaryWeightDrum` con entrada directa de carga y temporizador HIIT a pantalla completa.
- **Safe Insets:** todas las pantallas y overlays aplican `WindowInsets.safeDrawing` / `safeDrawingPadding()` / `statusBarsPadding()` / `navigationBarsPadding()`.
- **Icono adaptativo retro-tarjeta Meridian (`CHG-0034`):** fondo Piedra Caliza (`#E4DFD1`) con curvas topográficas sutiles y tarjeta Pergamino (`#F8F5EC`) biselada en Pino Profundo (`#11241E`), LED Liquen (`#C9F23A`), paisaje Fiordo (`#158086` / `#28A5AC`) y acento Naranja Señal (`#FF521B`), más variante monocroma para Android 13+.

---

## 3. Sistema visual y accesibilidad (`UI-0007`)

La identidad activa es **FitBud Meridian — Alpine Field OS** ([`UI-0007`](./UI-0007-meridian-alpine-field-os-design-system.md)):
- **Tema diurno principal:** Piedra Caliza `#E4DFD1`, Papel Pergamino `#F8F5EC`, Pino Profundo `#11241E`, Liquen Eléctrico `#C9F23A`, Naranja Señal `#FF521B` y Azul Fiordo `#158086`.
- **Variante nocturna opcional (*Pino Nocturno*):** lienzo `#0E1A16`, módulos `#152620`, borde `#3A5E52`, manteniendo los acentos con contraste WCAG AA (`>= 4.5:1`).
- **Tipografía:** `Space Grotesk` (títulos/display), `Inter` (cuerpo) y `JetBrains Mono` con `tnum` en telemetría y contadores.
- **Objetivos táctiles:** mínimo `48.dp` (`56.dp` en acciones críticas durante esfuerzo) y microcopy limpio en español sin meta-textos `//` ni IDs internos.

---

## 4. Criterios de aceptación (Given / When / Then)

- `CA-UI-01`: **Dado** un usuario en **Inicio**, **cuando** pulsa un día entrenado en `CurrentMonthCalendarCard`, **entonces** se muestra el detalle de las sesiones de ese día sin abandonar la pestaña raíz.
- `CA-UI-02`: **Dado** una sesión activa minimizada desde remo o fuerza, **cuando** el usuario navega entre pestañas (`Inicio`, `Entrenar`, `Progreso`, `Perfil`), **entonces** el banner de sesión activa permanece visible sobre `MeridianFieldDock` con animación de entrada/salida y permite reanudar en 1 toque.
- `CA-UI-03`: **Dado** cualquier control interactivo compacto, **cuando** se renderiza en Compose, **entonces** su área táctil efectiva cumple al menos `48.dp` y respeta `WindowInsets.safeDrawing`.
