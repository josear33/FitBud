# [CHG-0030] Adopción del Sistema Visual Kinetic Ribbon × Split Horizon (Ola 8)

- **ID:** `CHG-0030`
- **Estado:** `Approved`
- **Fecha:** `2026-12-26`
- **Specs afectadas:** [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)

---

## 1. Motivación y alcance

Adopción integral del lenguaje visual **Kinetic Ribbon × Split Horizon** en toda la interfaz Android de FitBud, unificando navegación con `KineticThumbRail`, tipografía Google Fonts con fallback offline, iconografía geométrica, icono adaptativo de launcher, HUD de Remo *Wings* y escenario muscular dual anterior/posterior en Fuerza e Historial.

---

## 2. Cambios autorizados y restricciones

- **Permitido:** `android/core/ui/`, `android/app/src/main/res/`, `android/app/src/main/kotlin/`, `android/feature/*/` (solo capa UI/presentación), y preferencia `thumbRailSide` en `QolPreferencesStore.kt` + `FitBudLiveRuntime.kt`.
- **Prohibido:** cambios en lógica de negocio (`core/domain`), protocolos BLE/FTMS (`core/ble`), Wear OS (`core/wearable`), motor 3D Filament (`engine3d/`) o `Rowing3DViewport.kt`.

---

## 3. Criterios de aceptación

- `CA-KR-01`: `KineticThumbRail` sustituye por completo cualquier `NavigationBar` inferior con 4 nodos fijos (`Inicio`, `Entrenamiento`, `Salud`, `Configuración`) y soporte `Derecha`/`Izquierda` persistido.
- `CA-KR-02`: Tipografías `Space Grotesk`, `Inter` y `JetBrains Mono` cargadas vía `ui-text-google-fonts` con fallback offline y `tnum`.
- `CA-KR-03`: Remo 3D muestra alas laterales translúcidas con centro despejado y arco `Impulso // Recobro`.
- `CA-KR-04`: `MuscleHeatmapCanvas` renderiza silueta dual Anterior + Posterior en acero azulado + Fresnel cian + calor térmico coral animado.
- `CA-KR-05`: Build Gradle (`ktlintFormat`, `test`, `ktlintCheck`, `detekt`, `:app:assembleDebug`, `:wear:assembleDebug`) y `validate-specs.ps1` en verde.
