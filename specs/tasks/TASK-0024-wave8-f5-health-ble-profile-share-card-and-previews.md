# [TASK-0024] Ola 8 (Fase 5) — Salud, Escaneo BLE Lineal, Perfil, `ShareCard` y Previews

- **ID:** `TASK-0024`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0009`](../plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Unificar Salud, Dispositivos BLE (barra de escaneo lineal cinética y píldoras `LIVE`/`SYNC`), Perfil (selector de lado de cinta `Derecha`/`Izquierda`), `ShareCardBitmapRenderer` (`#080D15` + ecorché dual), pantallas secundarias y `@Preview` en `360×640`, `412×915` y `800×360`.

---

## 2. Criterios de terminado

- [x] `DeviceDiscoveryScreen` incluye barra lineal animada de escaneo y píldoras `LIVE`/`SYNC`.
- [x] `UserProfileScreen` expone el toggle de lado de cinta vertical persistido en `QolPreferencesStore`.
- [x] `WorkoutHistoryScreen`, `SeasonChallengesScreen`, `HevyImportAhaModal` y `ShareCardBitmapRenderer` unificados en estética Kinetic Ribbon.
- [x] Previews compilando para `360×640`, `412×915` y `800×360`.
- [x] Build final `:app:assembleDebug` y `:wear:assembleDebug`, tests, `ktlintCheck`, `detekt` y `validate-specs.ps1` en verde.
