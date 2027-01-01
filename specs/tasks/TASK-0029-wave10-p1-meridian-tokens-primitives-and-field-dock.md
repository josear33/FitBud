# [TASK-0029] Ola 10 (Fase 1) — Tokens Meridian, Primitivos Arquitectónicos, Field Dock e Icono Adaptativo

- **ID:** `TASK-0029`
- **Spec origen:** [`CHG-0032`](../changes/CHG-0032-wave10-meridian-alpine-field-os-and-3d-atmosphere.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0011`](../plans/PLAN-0011-wave10-meridian-alpine-field-os-and-3d-depth.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar en `android/core/ui` y recursos de `android/app` la base del sistema de diseño **FitBud Meridian (*Alpine Field OS*)** (`RF-MER-01..05`, `CA-MER-01`): paleta diurna por defecto (*Piedra Caliza*, *Pergamino*, *Pino Profundo*, *Liquen Eléctrico*, *Naranja Señal*, *Azul Fiordo*) más variante *Pino Nocturno*, primitivos con borde `1.5.dp` y bisel físico `3.dp`, cabeceras topográficas, interruptores mecánicos empotrados, tramas a `-45°`, retículas de visor, navegación inferior `MeridianFieldDock` + tecla `+` e icono adaptativo del launcher.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/theme/FitBudTheme.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianPrimitives.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/MeridianFieldDock.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/FitBudComponents.kt`
- `android/core/ui/src/main/kotlin/com/fitbud/core/ui/components/KineticThumbRail.kt`
- `android/app/src/main/res/drawable/ic_launcher_background.xml`
- `android/app/src/main/res/drawable/ic_launcher_foreground.xml`
- `android/app/src/main/res/drawable/ic_launcher_monochrome.xml`

### Fuera de alcance (no tocar)
- `android/core/domain/**`, `android/core/ble/**`, `android/core/wearable/**`, `android/core/data/**`
- `android/feature/rowing-workout/**/engine3d/**`, `Rowing3DBiome.kt`, `Rowing3DViewport.kt`, `android/shaders/**`, `android/app/src/main/assets/**`

---

## 3. Criterios de terminado (Definition of Done)

- [x] `FitBudTheme.kt` expone los tokens `Meridian` con modo diurno *Piedra Caliza & Pino* activo por defecto (y soporte limpio de *Pino Nocturno* opcional), manteniendo compatibilidad binaria con `FitBudColors` y `FitBudDimens`.
- [x] `MeridianPrimitives.kt` provee `MeridianTopoMasthead`, `MeridianFieldModule`, `MeridianCellGrid3`, `MeridianKeycapButton` (con animación física de presión + háptica), `MeridianMechanicalSwitch`, `MeridianPerforatedTicket`, `MeridianHatchedGauge` y `MeridianViewfinderBox` cumpliendo `<= 60` líneas por composable y `< 11` funciones por archivo/clase.
- [x] `MeridianFieldDock.kt` renderiza la cápsula `pineInk` (`INICIO · ENTRENAR · PROGRESO · PERFIL`) con pastilla activa `electricLichen` + tecla `+` `signalPersimmon`, reservando `WindowInsets.safeDrawing` y eliminando cualquier rail vertical lateral.
- [x] Icono adaptativo *Meridian* actualizado en `ic_launcher_{background,foreground,monochrome}.xml`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** N/A (capa de sistema de diseño Compose).
- **Comandos de verificación:**
  - `.\gradlew.bat :core:ui:testDebugUnitTest ktlintCheck detekt --no-daemon`
