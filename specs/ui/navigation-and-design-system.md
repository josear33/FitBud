# [UI-0001] Arquitectura de Navegación y Sistema de Diseño

- **ID:** `UI-0001`
- **Versión:** `1.1.0`
- **Estado:** `Approved`
- **Fecha:** `2026-11-29`
- **Módulos derivados:** `android/core/ui`, `android/app`, `android/wear`, `android/feature/*`
- **Referencias:** [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md), [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`DOM-0003`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/training-programs-and-strength-model.md), [`CHG-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/changes/CHG-0001-profile-mixed-workouts-modals-and-analytics.md)

---

## 1. Arquitectura de navegación principal (5 pestañas)

La aplicación móvil (`android/app`) utiliza una barra de navegación inferior (**NavigationBar** Material 3) con **5 destinos raíz**, identificados mediante **iconos vectoriales propios** y etiqueta corta:

| Orden | Etiqueta | Destino / Feature principal | Propósito |
| --- | --- | --- | --- |
| `1` | **Entrenar** | Hub de Entrenamiento (`rowing-workout`, `strength-workout`) | Listado CRUD de entrenamientos guardados mixtos (fuerza + remo), acceso rápido a iniciar/editar/eliminar sesiones y conectividad activa. |
| `2` | **Explorar** | Catálogo unificado (`rowing-workout`, `strength-workout`) | Biblioteca offline de recorridos de remo y catálogo buscable de ejercicios con modales de detalle (últimos 3 meses + técnica), inicio rápido (`4×12`, `90s`) y añadido a entrenamientos guardados. |
| `3` | **Historial** | Historial y Analíticas (`workout-history`) | Listado detallado por sesión (fecha/hora, duración, volumen, recorrido, series/reps, FC mín/med/máx, kcal), gráficas multiventana (`1S`, `1M`, `3M`, `1A`, `Todo`) y exportación completa a JSON. |
| `4` | **Dispositivos** | Conectividad BLE y Wear OS (`device-discovery`) | Escaneo/conexión simultánea de máquinas BLE y smartwatch Wear OS, favoritos y auto-pausa. |
| `5` | **Perfil** | Perfil Corporal y Unidades (`device-discovery`) | Nombre de usuario, edad, sexo, peso, altura, perímetros corporales completos y % de grasa en la unidad activa (`Métrico` / `Imperial`), más cálculo de `FC máx` y zonas `Z1–Z5`. |

### 1.1 Navegación global a Inicio y banner de sesión activa
- Toda pantalla secundaria, editor o sesión en curso ofrece retorno directo a **Inicio** (`Entrenar`) sin detener ni perder la sesión activa en curso.
- Cuando hay una `WorkoutSession` en estado `Active` o `Paused` minimizada, se muestra sobre la barra inferior un **mini-reproductor persistente** para volver al seguimiento en vivo con un toque, y la cancelación voluntaria solicita confirmación para guardar o descartar las métricas recogidas.

---

## 2. Orientación adaptativa e icono de aplicación

- **Toda la app excepto sesión en vivo de máquina:** Orientación **Portrait** optimizada para uso con una mano.
- **Sesión de remo en vivo (`rowing-workout`):** **Adaptativa Portrait + Landscape** con escenografía 2D reactiva, tarjetas HUD translúcidas, cuenta atrás de `5 s` y controles de resistencia amplios (`-` / `+`).
- **Icono de lanzamiento adaptativo:** Escudo/pulso vectorial estilizado en verde esmeralda `#10B981` sobre fondo oscuro `#0D1117` (`ic_launcher` / `ic_launcher_round`) tanto en `:app` como en `:wear`.

---

## 3. Sistema visual, tokens semánticos y accesibilidad

- **Tema oscuro prioritario (Default Dark)** (`#0D1117` fondo, `#161B22` tarjetas, `#10B981` acento principal, `#14B8A6` secundario) con soporte para tema claro en preferencias.
- Tipografía tabular (`fontFeatureSettings = "tnum"`) en todos los contadores numéricos y gráficas.
- Paleta fija `Z1–Z5` (Azul, Verde, Ámbar, Naranja, Coral), badges de serie (`W` ámbar, `D` azul, `F` rojo, `PR` dorado) y barra de superserie cian.
- Área táctil mínima de **`48 dp`**, y **`>= 56 dp`** en controles críticos durante el esfuerzo.
