# [PLAN-XXXX] Título del plan técnico

- **ID:** `PLAN-XXXX`
- **Spec origen:** `<SPEC-XXXX / CHG-XXXX>`
- **Estado:** `Draft | Approved | In Progress | Completed`

---

## 1. Resumen de la solución técnica

Descripción concisa de cómo se traduce la especificación origen a componentes y flujos técnicos dentro de `android/` respetando `specs/constitution.md` y los ADRs vigentes.

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `<ruta>` | `<tipo>` | `<descripción>` |
| `android/feature/<x>` | `<ruta>` | `<tipo>` | `<descripción>` |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: `<lista>`
- Protocolos en `specs/protocols/` implicados: `<lista>`

---

## 4. Secuencia de implementación

1. `<Paso 1 — ej. Modelos y casos de uso en core/domain>`
2. `<Paso 2 — ej. Parser y tests contra fixtures>`
3. `<Paso 3 — ej. UI y conexión en feature/<nombre>>`

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** `<Descripción>` — **Mitigación:** `<Acción>`

---

## 6. Estrategia de verificación

- Tests unitarios y de dominio (`core/domain`): `<detalle>`
- Validación de protocolos contra `verification/fixtures/`: `<detalle>`
- Validación de contratos y escenarios (`verification/contracts/`, `verification/scenarios/`): `<detalle>`
- Criterios de salida antes de dar por completado el plan: `<detalle>`
