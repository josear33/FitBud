# [TASK-0047] Especificaciones `CHG-0036` / `UI-0005 v5.2.0` y CLI de Verificación Visual

- **ID:** `TASK-0047`
- **Plan:** [`PLAN-0015`](../plans/PLAN-0015-visual-tdd-and-4biome-fidelity.md)
- **Estado:** `Done`

## Objetivo

Registrar la especificación `CHG-0036` y actualizar `UI-0005` a `v5.2.0`, además de instalar la herramienta CLI multiplataforma de verificación visual (`tools/verify_3d_scene.py`, `tools/visual_verifier/Verify3DScene.java`, `tools/verify-3d-scene.ps1`) y el golden recortado `tools/visual_verifier/golden_alpine.png`.

## Definición de Hecho (DoD)

- [x] `CHG-0036`, `PLAN-0015`, `TASK-0047..0050`, `UI-0005 v5.2.0` e `INDEX.md` actualizados.
- [x] `tools/verify_3d_scene.py`, `tools/visual_verifier/Verify3DScene.java` y `tools/verify-3d-scene.ps1` creados con soporte `--crop-left`.
- [x] `tools/visual_verifier/golden_alpine.png` generado a `1280×640` sin marco del teléfono; `tools/reference.jpeg` y `tools/actual.png` intactos.
- [x] `validate-specs.ps1` devuelve `0` warnings y `0` errores.
