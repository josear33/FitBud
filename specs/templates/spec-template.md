# [SPEC-XXXX] Título de la especificación

- **ID:** `SPEC-XXXX`
- **Título:** `<Nombre descriptivo de la funcionalidad>`
- **Estado:** `Draft | Review | Approved | Deprecated`
- **Versión:** `0.1.0`
- **Módulo Android asociado:** `android/feature/<nombre-feature>`
- **ADRs / Protocolos relacionados:** `ADR-XXXX`, `PROTO-XXXX`

---

## 1. Contexto y objetivo

Describe brevemente el problema que resuelve esta funcionalidad, por qué es necesaria dentro de FitBud y qué valor aporta al usuario durante el entrenamiento.

---

## 2. Alcance

### In-Scope (Incluido)
- Punto 1
- Punto 2

### Out-of-Scope (Excluido explícitamente)
- Punto 1
- Punto 2

---

## 3. Historias de usuario

- **HU-01:** Como `<rol>`, quiero `<capacidad>`, para `<beneficio>`.
- **HU-02:** Como `<rol>`, quiero `<capacidad>`, para `<beneficio>`.

---

## 4. Requisitos funcionales

- **RF-01:** `<Descripción verificable y sin ambigüedades del comportamiento esperado>`
- **RF-02:** `<Descripción verificable>`

---

## 5. Requisitos no funcionales

- **RNF-01 (Latencia / Frecuencia):** `<Ej. actualización de UI <= 250 ms tras recepción de notificación BLE>`
- **RNF-02 (Resiliencia):** `<Ej. tolerancia a desconexiones temporales sin pérdida de sesión>`
- **RNF-03 (Privacidad / Seguridad):** `<Ej. sin registro de constantes vitales en logs>`

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| `<Ej. Desconexión BLE en mitad de sesión>` | `<Evento>` | `<Estado UI, reintento, persistencia>` |

---

## 7. Contratos y modelos afectados

- Entidades de dominio (`specs/domain/`): `<referencias>`
- Contratos (`specs/contracts/`): `<referencias>`
- Protocolos (`specs/protocols/`): `<referencias>`
- Pantallas / flujos UI (`specs/ui/`): `<referencias>`

---

## 8. Criterios de aceptación (Given / When / Then)

- **CA-01:**
  - **Given** `<precondición>`
  - **When** `<acción o evento>`
  - **Then** `<resultado verificable>`

- **CA-02:**
  - **Given** `<precondición>`
  - **When** `<acción o evento>`
  - **Then** `<resultado verificable>`

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01` | `CA-01` | `verification/scenarios/...` | `android/feature/...` |
