# [UI-0001] Arquitectura de Navegación y Sistema de Diseño

- **ID:** `UI-0001`
- **Versión:** `2.0.0`
- **Estado:** `Approved`
- **Fecha:** `2026-12-07`
- **Módulos derivados:** `android/core/ui`, `android/app`, `android/wear`, `android/feature/*`
- **Referencias:** [`CONST-0001`](../constitution.md), [`UI-0002`](./UI-0002-volt-obsidian-design-system.md), [`UI-0004`](./UI-0004-rowing-3d-hud-volt-obsidian.md), [`UI-0005`](./UI-0005-filament-sceneview-3d-engine.md), [`DOM-0001`](../domain/canonical-domain-model.md), [`DOM-0003`](../domain/training-programs-and-strength-model.md), [`CHG-0001`](../changes/CHG-0001-profile-mixed-workouts-modals-and-analytics.md), [`CHG-0007`](../changes/CHG-0007-volt-obsidian-design-system-adoption.md), [`CHG-0014`](../changes/CHG-0014-filament-sceneview-3d-engine-v3-2-and-production-hud-v2.md), [`CHG-0015`](../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md), [`CHG-0016`](../changes/CHG-0016-3d-winding-water-sky-props-and-no-keel.md)

---

## 1. Arquitectura de navegación principal (5 pestañas)

La aplicación móvil (`android/app`) utiliza una barra de navegación inferior (**NavigationBar** Material 3) con **5 destinos raíz**, identificados mediante **iconos vectoriales propios** y etiqueta corta:

| Orden | Etiqueta | Destino / Feature principal | Propósito |
| --- | --- | --- | --- |
| `1` | **Inicio** | Hub de Entrenamiento (`rowing-workout`, `strength-workout`, `TrainHubScreen`) | Calendario interactivo del mes en curso (`CurrentMonthCalendarCard`: `L M X J V S D`, día actual y días entrenados), resumen mensual, entrenamientos frecuentes, tarjeta de sugerencia IA (Remo/Fuerza rotativa con respaldo local), acceso rápido a entreno libre y listado CRUD de `SavedWorkoutPlan` mixtos (fuerza + remo). |
| `2` | **Explorar** | Catálogo unificado (`rowing-workout`, `strength-workout`) | Biblioteca offline de recorridos de remo (incluidos los generados por IA), catálogo buscable de ejercicios con modales de detalle (`3 meses` + técnica + marcas reales), inicio rápido (`4×12`, `90 s`) y planes/rutinas importados desde Hevy. |
| `3` | **Historial** | Historial y Analíticas (`workout-history`) | Listado detallado por sesión (fecha/hora, duración, volumen, recorrido, series/reps, FC mín/med/máx, kcal), gráficas multiventana (`1S`, `1M`, `3M`, `1A`, `Todo`), importador CSV Hevy y exportación JSON + respaldo Google Drive / SAF. |
| `4` | **Dispositivos** | Conectividad BLE y Wear OS (`device-discovery`) | Escaneo/conexión simultánea de máquinas BLE (FTMS y ProForm Sport RL / 750R) y smartwatch Wear OS, favoritos y auto-pausa. *(Sin tarjetas ni botones de logs/diagnóstico BLE en producción, `CHG-0015`).* |
| `5` | **Perfil** | Perfil Corporal y Unidades (`device-discovery`) | Nombre, edad, sexo biológico, peso, altura, `18` medidas corporales en la unidad activa (`Métrico` / `Imperial`), `FC máx` y zonas `Z1–Z5`, cuenta Google opcional y Health Connect. |

### 1.1 Navegación global, mini-reproductor y modal de confirmación
- Toda pantalla secundaria, editor o sesión en curso ofrece retorno directo a **Inicio** sin detener ni perder la sesión activa en curso.
- Cuando hay una `WorkoutSession` en estado `Active` o `Paused` minimizada, se muestra sobre la barra inferior un **mini-reproductor persistente** para volver al seguimiento en vivo con un toque; cancelar voluntariamente exige confirmación para guardar o descartar métricas.
- **`AutoDismissNotificationModal` (`CHG-0015`):** Modal centrado con estética *Volt & Obsidian* que confirma acciones clave (importación Hevy, guardado de perfil, lectura Health Connect, copia de respaldo Drive/SAF) y se descarta automáticamente tras ~`2.2 s`.

---

## 2. Orientación adaptativa, insets e icono de aplicación

- **Persistencia ante rotación:** Al reorientar el dispositivo en cualquier pantalla (pestañas raíz, editor, entreno de fuerza o sesión de remo), la actividad conserva su estado sin abandonar la pantalla ni reiniciar la sesión en curso, adaptando la disposición al ancho/alto disponible. *(Consolida el cambio histórico `CHG-0008`, sustituido por `UI-0001` v2.0.0 y `UI-0005`).*
- **Sesión de remo en vivo (`rowing-workout`):** Adaptativa Portrait + Landscape con el motor PBR 3D **Google Filament + SceneView** (`UI-0005` `v3.3.0`, vista limpia sin quilla ni proa y *fallback* 2D automático `RowingSceneryCanvas`), HUD minimalista *Volt & Obsidian* (`UI-0004` `v2.0.0`), cuenta atrás de `5 s` y protección de pantalla encendida (`FLAG_KEEP_SCREEN_ON`) mientras la sesión esté activa.
- **Safe Insets:** Todas las pantallas y overlays aplican `WindowInsets.safeDrawing` / `statusBarsPadding()` / `safeDrawingPadding()` para evitar solapamientos con muescas, barras del sistema o gestos del SO.
- **Icono de lanzamiento adaptativo (`CHG-0015`):** Icono vectorial en tema **Volt & Obsidian** (`ic_launcher_background` `#0E1012` / `#181C20`, `ic_launcher_foreground` con trazo `#D4FF00` Volt y `#00E5FF` Hydro Cyan, más capa `ic_launcher_monochrome`) tanto en `:app` como en `:wear`.

---

## 3. Sistema visual, tokens semánticos y accesibilidad (`UI-0002`)

- **Tema oscuro prioritario (`obsidian`):** `#0E1012` fondo, `#181C20` / `#22272D` contenedores con borde `1 dp`, `#D4FF00` acento Volt primario (`#0E1012` onPrimary), `#00E5FF` telemetría secundaria y `#FF5A36` alerta.
- **Modo Día (`day`) de alto contraste exterior:** `#F4F6F8` fondo, `#FFFFFF` tarjetas con borde `#D8DFE6`, `#B8E000` acento Volt (`#0E1012` onPrimary) y `#007791` telemetría secundaria.
- Tipografía condensada tabular (`tnum`) en contadores numéricos y métricas, textura `.tech-grid` en displays Hero, y radios técnicos contenidos (`4 dp`–`12 dp` en tarjetas/inputs, píldora completa `9999 dp` en botones CTA).
- Paleta fija `Z1–Z5` (Azul, Verde, Ámbar, Naranja, Coral), badges de serie (`W` ámbar, `D` azul, `F` rojo, `PR` dorado) y barra de superserie cian.
- Área táctil mínima de **`48 dp`**, y **`>= 56 dp`** en controles críticos durante el esfuerzo (pausa, resistencia, completar serie).

---

## 4. Criterios de aceptación (Given / When / Then)

- `CA-UI-01`: **Dado** un usuario en **Inicio**, **cuando** pulsa un día marcado con entrenamiento en `CurrentMonthCalendarCard`, **entonces** se abre el detalle interactivo de las sesiones de ese día sin abandonar la pestaña raíz.
- `CA-UI-02`: **Dado** una sesión activa minimizada desde remo o fuerza, **cuando** el usuario navega entre pestañas (`Explorar`, `Historial`, `Perfil`), **entonces** el mini-reproductor permanece visible sobre la `NavigationBar` y permite reanudar la sesión en vivo en 1 toque.
- `CA-UI-03`: **Dado** cualquier control interactivo compacto (`32 dp`–`36 dp` visuales), **cuando** se renderiza en Compose, **entonces** su área táctil efectiva cumple al menos `48 dp` (`56 dp` durante ejercicio activo) y respeta `WindowInsets.safeDrawing`.
