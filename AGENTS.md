# AGENTS.md — Guía de operación para agentes en FitBud

## 1. Resumen del proyecto

**FitBud** es una aplicación Android diseñada bajo el enfoque **SDD (Spec-Driven Development)** con principio **Spec-as-Source**. Su propósito es conectarse simultáneamente vía Bluetooth Low Energy (BLE) y plataformas de wearables a:
- **Máquinas de fitness** (máquinas de remo, cintas de correr, bicicletas estáticas, elípticas, etc., vía FTMS y perfiles GATT estándar o propietarios).
- **Smartwatches** (por ejemplo, Pixel Watch con Wear OS).
- **Smart bands** (por ejemplo, Xiaomi Mi Band).

El objetivo es recolectar, sincronizar y normalizar métricas de ejercicio (potencia, cadencia, ritmo, distancia, calorías, inclinación, resistencia) y constantes vitales (frecuencia cardíaca, zonas de pulso, SpO₂, variabilidad cuando esté disponible) durante las sesiones de entrenamiento.

---

## 2. Jerarquía de la verdad (Spec-as-Source)

En FitBud, el código no define el comportamiento del sistema; las especificaciones son la fuente de verdad canónica. Ante cualquier discrepancia, prevalece estrictamente el nivel superior:

1. `specs/constitution.md` — Invariantes arquitectónicos, privacidad, seguridad y principios del proyecto.
2. `specs/contracts/` y `specs/protocols/` — Contratos formales (esquemas, APIs internas) y protocolos de comunicación con hardware (BLE FTMS, GATT, Wear OS, smart bands, Health Connect).
3. `specs/domain/`, `specs/architecture/` y `specs/features/` — Modelo de dominio canónico, decisiones arquitectónicas (ADRs) y especificaciones funcionales de producto.
4. `verification/` — Fixtures deterministas, pruebas de contrato y escenarios de verificación que validan el cumplimiento de las specs.
5. `android/` — Implementación Kotlin/Android derivada de las especificaciones. **Nunca es fuente de verdad.**
6. `docs/` — Documentación informativa de apoyo (no normativa).

---

## 3. Reglas de oro para agentes

1. **Cero comportamiento sin respaldo en `specs/`**: Está prohibido introducir funcionalidades, reglas de negocio, parsing de tramas BLE o cambios de UI en `android/` que no estén especificados previamente en `specs/`.
2. **Spec-first en todo cambio**: Cualquier cambio funcional, corrección de comportamiento o soporte de un nuevo dispositivo empieza como una propuesta en `specs/changes/` o una actualización explícita de la spec afectada, antes de modificar código en `android/`.
3. **Verificación determinista sin hardware físico**: Todo parser BLE o adaptador de wearable debe verificarse contra vectores de prueba y payloads deterministas alojados en `verification/fixtures/`. No asumas disponibilidad de hardware real para validar código.
4. **Privacidad por defecto (datos sensibles de salud)**: Las constantes vitales y métricas biométricas son datos sensibles. Está prohibido loguear PII, identificadores de dispositivo persistentes sin consentimiento o lecturas biométricas crudas en logs de producción.
5. **Uso obligatorio de plantillas**: Al crear nuevas especificaciones, protocolos, ADRs, planes o tareas, utiliza siempre las plantillas de `specs/templates/`.
6. **Correspondencia 1:1 de features**: Cada carpeta de funcionalidad en `specs/features/<feature>/` debe corresponderse con un módulo en `android/feature/<feature>/`.
7. **Clarificar antes de asumir**: Si una especificación presenta ambigüedades, falta un offset de byte o un estado de error no está definido, actualiza o solicita aclaración en la spec antes de inventar comportamiento en el código.
8. **Protección de constitución y ADRs**: Requiere **aprobación humana explícita** antes de modificar `specs/constitution.md` o cualquier ADR con estado `Accepted`.
9. **Convención de idioma**: Código Kotlin, identificadores, comentarios en código, tests y commits en **inglés**; especificaciones (`specs/`) y documentación (`docs/`) en **español**.
10. **Quality Gates estrictos**: No dar por terminada ninguna tarea de código en `android/` sin pasar los tests unitarios (incluyendo fixtures de `verification/fixtures/`), los tests de contrato aplicables y el análisis estático (`ktlint` y `detekt`).

---

## 4. Flujo de trabajo SDD esperado

Todo desarrollo en FitBud sigue este ciclo estricto:

```text
Specify → Clarify → Contract/Protocol → Plan → Tasks → Implement → Verify
```

1. **Specify**: Redactar o actualizar la especificación en `specs/features/`, `specs/domain/` o `specs/changes/` usando las plantillas.
2. **Clarify**: Resolver ambigüedades, casos borde y supuestos antes de diseñar la implementación.
3. **Contract/Protocol**: Definir o actualizar los esquemas en `specs/contracts/`, los formatos de trama en `specs/protocols/` y los vectores en `verification/fixtures/`.
4. **Plan**: Documentar el plan técnico derivado de la spec usando `specs/templates/plan-template.md`.
5. **Tasks**: Dividir el plan en tareas atómicas y acotadas usando `specs/templates/task-template.md`.
6. **Implement**: Escribir el código derivado en `android/` respetando los módulos y límites definidos.
7. **Verify**: Ejecutar pruebas unitarias, tests de contrato y validación contra `verification/` (y `tools/spec-validator/` cuando esté disponible).

---

## 5. Orden recomendado de lectura al iniciar una sesión

Al comenzar cualquier tarea en este repositorio, lee en este orden:

1. `AGENTS.md` (este archivo — reglas de operación).
2. `specs/constitution.md` (invariantes y restricciones del proyecto).
3. `README.md` (mapa completo de carpetas y recursos).
4. `.agents/rules/kotlin-compose-quality-and-style.md` (guía de estilo `ktlint`, límites `detekt` y buenas prácticas del stack Android/Compose/BLE).
5. La especificación concreta de la tarea en `specs/features/`, `specs/protocols/` o `specs/changes/`, junto con los fixtures relevantes en `verification/fixtures/`.

---

## 6. Reglas rápidas de calidad de código (`ktlint` / `detekt` / Android)

Para evitar ciclos de compilación y fallo en Quality Gates, cumple siempre [`.agents/rules/kotlin-compose-quality-and-style.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/.agents/rules/kotlin-compose-quality-and-style.md):

- **Líneas <= 120 caracteres** (ktlint no las parte automáticamente: vigila `@file:Suppress(...)`, cadenas/shaders y llamadas largas) y **parámetros en líneas nuevas** al dividir firmas o llamadas (cada parámetro en su propia línea, nunca varios agrupados).
- **Imports y templates:** orden alfabético sin líneas en blanco entre grupos y sin `${var}` redundantes.
- **Funciones/Composables <= 60 líneas**, máx. **6 parámetros** (usa `data class` o defaults), máx. **11 funciones** por clase, máx. **2 `return`**, complejidad ciclomática **< 15** (usa `Map` en vez de `when` largos), condiciones **< 4 cláusulas**, sin `MagicNumber` en `main` ni parámetros/miembros sin uso.
- **Tokens y entidades reales:** verifica `FitBudColors`, `FitBudDimens`, `FitBudIcons` y `FitBudEntities` antes de escribir código; convierte `Double` a `Float` para Compose/OpenGL; aplica `WindowInsets.safeDrawing` / `statusBarsPadding()` en pantallas y overlays.
- **Comando de verificación:** `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon` en `android/`.
