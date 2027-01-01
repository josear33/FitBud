# [TASK-0046] Sincronización de Specs UI, `INDEX.md`, `README.md` y `.agents/`

- **ID:** `TASK-0046`
- **Spec origen:** [`CHG-0035`](../changes/CHG-0035-codebase-and-specs-audit-cleanup-and-modularization.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan origen:** [`PLAN-0014`](../plans/PLAN-0014-codebase-and-specs-cleanup-and-modularization.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Actualizar `UI-0001` (`v3.0.0`), `UI-0007` (`v1.2.0`), las notas de evolución de `UI-0002`/`UI-0004`/`UI-0006` hacia `UI-0007`, `specs/INDEX.md` y `README.md` al estado real del repositorio, y retirar `.agents/prompts/wave5-import-and-execute.md` (`CA-CHG35-03`).

---

## 2. Criterios de terminado (Definition of Done)

- [x] `UI-0001 v3.0.0` y `UI-0007 v1.2.0` alineadas sin contradicciones.
- [x] `UI-0002`, `UI-0004` y `UI-0006` apuntan a `UI-0007` manteniendo `Approved`.
- [x] `README.md` refleja el estado real y se elimina `.agents/prompts/wave5-import-and-execute.md`.
- [x] `validate-specs.ps1` informa `0` errores y `0` advertencias.
