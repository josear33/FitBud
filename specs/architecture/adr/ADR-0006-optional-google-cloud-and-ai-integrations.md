# [ADR-0006] Integraciones Opcionales Google (Credential Manager, Drive REST/SAF y Gemini sin PII)

- **ID:** `ADR-0006`
- **Fecha:** `2026-12-07`
- **Estado:** `Accepted`
- **Specs afectadas:** [`CONST-0001`](../../constitution.md), [`ARCH-0001`](../system-architecture.md), [`PROTO-0004`](../../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`CONT-AI-EXPORT-001`](../../contracts/ai-workout-export-v1.schema.json), [`CONT-GEMINI-001`](../../contracts/gemini-rowing-course-v1.schema.json)

---

## 1. Contexto

FitBud sigue el principio **Local-First y privacidad por defecto** (`CONST-0001`): el usuario debe poder entrenar, registrar sesiones y consultar analíticas 100 % offline sin crear cuentas ni enviar constantes vitales a servidores externos. Al mismo tiempo, se requiere soporte opcional para autenticación con Google (`CredentialManager`), respaldo JSON hacia Google Drive o carpetas SAF (`OpenDocumentTree`), sincronización local con Android Health Connect y sugerencias de cursos de remo mediante Gemini REST API.

---

## 2. Decisión

Todas las integraciones cloud y de IA se definen como capacidades estrictamente **opt-in**, desacopladas de la ruta crítica de entrenamiento:
1. **Autenticación real o ausente:** `CredentialManager` con `GOOGLE_OAUTH_CLIENT_ID`; queda prohibido simular cuentas sintéticas de desarrollo (`local-google-dev`) en código funcional (`CHG-0015`).
2. **Doble vía de respaldo JSON (`FitBudAiWorkoutExportV1`):** Soporte de Google Drive REST API v3 (scope mínimo `drive.file`) **y** selector local/nube mediante Storage Access Framework (`OpenDocumentTree`), respaldado por cola offline `SyncOutboxEntity`.
3. **Generación IA sin PII y con fallback local:** Las peticiones a Gemini (`gemini-2.5-flash`) nunca transmiten PII ni biometría identificable (`CONST-0001` §5); ante ausencia de `GEMINI_API_KEY`, falta de red o JSON inválido, `AiRowingCourseGenerator` responde con plantillas deterministas locales conformes al mismo contrato [`CONT-GEMINI-001`](../../contracts/gemini-rowing-course-v1.schema.json).

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Opción A (elegida): Opt-In desacoplado + SAF + Fallback local IA** | Respeta 100 % la operatividad offline, elimina bloqueos por falta de OAuth/Play Services y evita fuga de PII hacia LLMs. | Dos flujos de destino de copia de seguridad (Drive v3 y SAF `OpenDocumentTree`). | Máxima resiliencia en campo y cumplimiento estricto de privacidad sanitaria. |
| **Opción B: Cuenta Google obligatoria y backend remoto propietario** | Sincronización centralizada automática entre dispositivos. | Rompe el principio Local-First, añade costes de servidor y expone PII/biometría innecesaria. | Descartada por violar `CONST-0001` §1 y §5. |

---

## 4. Consecuencias

### Positivas
- La app es plenamente funcional en gimnasios sin cobertura o en builds sin claves OAuth/Gemini configuradas.
- El usuario controla exactamente qué carpeta recibe sus exportaciones JSON mediante SAF o `drive.file`.

### Negativas / Costes
- Requiere mantener validadores JSON tolerantes frente a respuestas LLM y pruebas de contrato para los esquemas de exportación/curso.

### Riesgos y mitigaciones
- Fallo de red, `401`/`403`/`429` o JSON malformado en Gemini/Drive → Reintento diferido en `SyncOutboxEntity` para Drive y fallback determinista inmediato para Gemini.
