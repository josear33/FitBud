# [TASK-0022] Ola 8 (Fase 3) — Home *Readiness Crescent Orb* y Remo 3D *Wings HUD*

- **ID:** `TASK-0022`
- **Spec origen:** [`CHG-0030`](../changes/CHG-0030-wave8-kinetic-ribbon-split-horizon-design-system.md), [`UI-0006`](../ui/UI-0006-kinetic-ribbon-design-system.md)
- **Plan origen:** [`PLAN-0009`](../plans/PLAN-0009-wave8-kinetic-ribbon-adoption.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Rediseñar Inicio (`ReadinessCrescentOrb`, carrusel *Lanzamiento rápido*, `HomeDailyCoachCard`, tira de bienestar y calendario) y `Rowing3DHud.kt` con alas laterales translúcidas y arco `Impulso // Recobro` sin tocar `Rowing3DViewport.kt` ni `engine3d/`.

---

## 2. Criterios de terminado

- [x] `ReadinessCrescentOrb` dibuja 3 arcos concéntricos con partículas orbitales y puntaje tabular.
- [x] `HomeKineticSections.kt` y `HomeDailyCoachCard.kt` adoptan la paleta glass/violeta/coral.
- [x] `Rowing3DHud.kt` renderiza alas izquierda/derecha (`108.dp` / `96.dp`), arco `Impulso // Recobro` y cinta compacta.
- [x] `Rowing3DViewport.kt` y `engine3d/` intactos.
- [x] Gates Gradle y `validate-specs.ps1` en verde.
