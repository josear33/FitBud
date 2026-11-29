# FitBud

**FitBud** es una aplicación Android diseñada para conectarse simultáneamente vía **Bluetooth Low Energy (BLE)** y plataformas de wearables a **máquinas de fitness** (máquinas de remo, cintas de correr, bicicletas estáticas, elípticas, etc.), **smartwatches** (como Google Pixel Watch con Wear OS) y **smart bands** (como Xiaomi Mi Band), con el objetivo de recolectar, sincronizar y normalizar métricas de entrenamiento y constantes vitales en tiempo real.

Este repositorio está estructurado siguiendo las buenas prácticas de **SDD (Spec-Driven Development)** con un enfoque **Spec-as-Source**, optimizado para el desarrollo asistido y ejecutado por agentes de IA.

---

## Principio Spec-as-Source (SDD)

En FitBud, **las especificaciones son el código fuente conceptual del sistema** y la aplicación Android es un artefacto derivado y verificable frente a ellas:

- **Normativo (`specs/`)**: Define qué hace el sistema, cómo se modelan los datos de entrenamiento y salud, qué bytes/protocolos hablan los dispositivos y qué invariantes arquitectónicos deben cumplirse.
- **Verificación (`verification/`)**: Contiene payloads deterministas de hardware, pruebas de contrato y escenarios de aceptación que permiten validar parsers y lógica sin depender de máquinas físicas ni wearables conectados durante el desarrollo.
- **Derivado (`android/`)**: Implementación modular en Kotlin/Android generada y mantenida estrictamente a partir de `specs/`. Nunca introduce comportamiento no especificado.
- **Orquestación de agentes (`AGENTS.md`, `.agents/`)**: Reglas, habilidades, prompts y contexto operativo para que cualquier agente trabaje de forma predecible, trazable y segura.
- **Informativo (`docs/`)**: Guías humanas, notas de onboarding o referencias externas sin carácter normativo.

### Flujo de trabajo SDD

```mermaid
flowchart LR
    C["1. Constitution<br/>(specs/constitution.md)"] --> S["2. Specify & Clarify<br/>(specs/features, domain)"]
    S --> P["3. Contracts & Protocols<br/>(specs/contracts, protocols)"]
    P --> PL["4. Plan & Tasks<br/>(specs/changes, templates)"]
    PL --> I["5. Implement<br/>(android/)"]
    I --> V["6. Verify<br/>(verification/)"]
```

---

## Estructura completa del proyecto

```text
FitBud/
├── .gitignore
├── AGENTS.md
├── README.md
├── .agents/
│   ├── context/                 # Resúmenes de arquitectura y contexto curado para sesiones de agentes
│   ├── prompts/                 # Prompts reutilizables del ciclo SDD (specify, clarify, plan, verify)
│   ├── rules/                   # Reglas operativas granulares (BLE, privacidad, Kotlin/Compose, etc.)
│   └── skills/                  # Habilidades especializadas y procedimientos repetibles para agentes
├── specs/
│   ├── constitution.md          # Principios rectores, invariantes y gobernanza del proyecto
│   ├── templates/               # Plantillas obligatorias para specs, protocolos, ADRs, planes y tareas
│   │   ├── adr-template.md
│   │   ├── plan-template.md
│   │   ├── protocol-spec-template.md
│   │   ├── spec-template.md
│   │   └── task-template.md
│   ├── product/                 # Visión de producto, personas, glosario ubicuo y métricas objetivo
│   ├── architecture/
│   │   └── adr/                 # Architecture Decision Records (ADRs)
│   ├── domain/                  # Modelo de dominio canónico (sesión, muestras, unidades, fusión)
│   ├── protocols/
│   │   ├── ble-ftms/            # Especificaciones BLE GATT / FTMS (remo, cinta, bici, etc.)
│   │   ├── wearables/           # Especificaciones de smartwatches (Wear OS / Pixel Watch) y smart bands (Mi Band)
│   │   └── health-platforms/    # Integración con Health Connect / APIs de salud de plataforma
│   ├── features/                # Especificaciones funcionales verticales (1:1 con android/feature/)
│   ├── contracts/               # Contratos formales entre módulos, esquemas JSON/Protobuf y eventos
│   ├── ui/                      # Flujos de navegación, estados de pantalla y tokens de diseño
│   └── changes/                 # Propuestas de cambio atómicas (specs delta, planes y tareas)
├── android/                     # Raíz del proyecto Gradle (para abrir en Android Studio)
│   ├── app/                     # Módulo principal de la app Android (DI, navegación, ensamblado)
│   ├── wear/                    # Módulo compañero para relojes Wear OS (ej. Pixel Watch)
│   ├── core/
│   │   ├── domain/              # Dominio puro Kotlin (sin dependencias Android ni BLE)
│   │   ├── ble/                 # Escáner BLE, gestión GATT, reconexión y decoders FTMS/GATT
│   │   ├── wearable/            # Adaptadores Wear OS Data Layer y protocolos de smart bands
│   │   ├── data/                # Repositorios, persistencia local e integración Health Connect
│   │   └── ui/                  # Design system Compose, componentes compartidos y formateadores
│   ├── feature/                 # Módulos verticales de funcionalidad (1:1 con specs/features/)
│   └── gradle/                  # Version catalog (libs.versions.toml) y configuración de Gradle
├── verification/
│   ├── fixtures/                # Capturas hexadecimales, paquetes BLE simulados y JSON de wearables
│   ├── contracts/               # Tests/validaciones de contratos definidos en specs/contracts/
│   └── scenarios/               # Escenarios de aceptación ejecutables (Given/When/Then)
├── tools/
│   ├── spec-validator/          # Scripts/herramientas de linting, enlaces y trazabilidad de specs
│   └── ble-simulator/           # Utilidades para reproducir o emitir tramas BLE de prueba
└── docs/                        # Documentación informativa no normativa (onboarding, guías de laboratorio)
```

> **Nota importante sobre las raíces de trabajo:**
> - **Raíz del repositorio (`FitBud/`)**: es la raíz de trabajo para agentes de IA, control de versiones, especificaciones (`specs/`) y verificación (`verification/`).
> - **Raíz Gradle (`FitBud/android/`)**: cuando se inicialice el proyecto Android, `android/` contendrá `settings.gradle.kts`, `build.gradle.kts` y `gradlew`, siendo la carpeta que se abrirá directamente en **Android Studio**.

---

## Guía detallada de carpetas y recursos

### Raíz y orquestación de agentes

| Ruta | Naturaleza | Contenido esperado y propósito | Cómo deben usarla los agentes |
| --- | --- | --- | --- |
| [`AGENTS.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/AGENTS.md) | Agentes | Punto de entrada único con la jerarquía de verdad, reglas de oro y flujo SDD. | Leer **siempre primero** al iniciar una sesión. No contradecir sus reglas. |
| [`README.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/README.md) | Informativo / Mapa | Mapa completo del repositorio y explicación de cada recurso. | Consultar para ubicar dónde leer o crear cada tipo de artefacto. |
| [`.gitignore`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/.gitignore) | Configuración | Exclusiones estándar de Android/Gradle, IDE, OS y herramientas auxiliares. | Mantener actualizado si se agregan herramientas en `tools/`. |
| `.agents/rules/` | Agentes | Reglas modulares por dominio (ej. manejo de BLE, privacidad biométrica, estilo Compose). | Leer las reglas aplicables al módulo antes de planificar o editar código. |
| `.agents/skills/` | Agentes | Procedimientos paso a paso reutilizables (ej. añadir un nuevo perfil GATT o feature). | Seguir sus instrucciones cuando la tarea coincida con la habilidad. |
| `.agents/prompts/` | Agentes | Plantillas de prompts para fases SDD (`specify`, `clarify`, `plan`, `verify`). | Usar como guía estructurada en flujos de generación y revisión. |
| `.agents/context/` | Agentes | Resúmenes vivos de arquitectura y mapas de módulos para reducir el consumo de contexto. | Consultar para orientación rápida; si discrepa de `specs/`, prevalece `specs/`. |

### Especificaciones (`specs/` — Fuente de verdad normativa)

| Ruta | Naturaleza | Contenido esperado y propósito | Cómo deben usarla los agentes |
| --- | --- | --- | --- |
| [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md) | Normativo | Invariantes del proyecto, stack, resiliencia BLE, privacidad de salud y gobernanza. | Leer antes de cualquier diseño o código; nunca violar sus invariantes. |
| `specs/templates/` | Plantillas | Plantillas estándar: [`spec-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/spec-template.md), [`protocol-spec-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/protocol-spec-template.md), [`adr-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/adr-template.md), [`plan-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/plan-template.md), [`task-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/task-template.md). | Copiar y rellenar obligatoriamente al crear nuevos artefactos SDD. |
| `specs/product/` | Normativo | Visión, glosario ubicuo (qué es *sesión*, *constante vital*, *cadencia*), personas y objetivos. | Consultar para mantener terminología consistente en specs y código. |
| `specs/architecture/adr/` | Normativo | Decisiones arquitectónicas numeradas (`ADR-0001-...`) con contexto y alternativas. | Leer antes de cambiar dependencias, librerías o patrones; crear ADR ante decisiones estructurales. |
| `specs/domain/` | Normativo | Modelo de dominio canónico: entidades, tipos de métricas, unidades SI, reglas de prioridad entre sensores. | Usar como referencia exacta para diseñar `android/core/domain`. |
| `specs/protocols/ble-ftms/` | Normativo | Specs de máquinas de fitness BLE (FTMS `0x1826`, remo `0x2AD1`, cinta `0x2ACD`, bici `0x2AD2`, etc.). | Implementar decoders en `android/core/ble` siguiendo byte a byte estas specs. |
| `specs/protocols/wearables/` | Normativo | Specs de smartwatches (Wear OS / Pixel Watch) y smart bands (Mi Band auth/HR/SpO₂, BLE HRS `0x180D`). | Seguir exactamente su ciclo de vida, emparejamiento, quirks y tramas. |
| `specs/protocols/health-platforms/` | Normativo | Contratos de lectura/escritura con plataformas como Health Connect y permisos asociados. | Usar como base para `android/core/data`. |
| `specs/features/` | Normativo | Specs funcionales verticales por capacidad (ej. `device-discovery/`, `live-workout/`). | Fuente directa para crear módulos `android/feature/<nombre>/` (relación 1:1). |
| `specs/contracts/` | Normativo | Contratos formales entre capas/dispositivos (esquemas, DTOs de Wear OS, eventos de telemetría). | Validar que implementación y tests cumplan exactamente estos esquemas. |
| `specs/ui/` | Normativo | Flujos de usuario, estados de pantalla (`Loading`, `Scanning`, `Streaming`, `Reconnecting`), accesibilidad. | Consultar antes de construir pantallas en `android/core/ui` y `android/feature/`. |
| `specs/changes/` | Normativo (en curso) | Carpetas de cambio atómico (`CHG-XXXX-nombre/`) con delta de spec, plan y tareas antes de integrar. | Crear aquí toda propuesta nueva antes de modificar `android/`. |

### Implementación Android (`android/` — Código derivado)

| Ruta | Naturaleza | Contenido esperado y propósito | Cómo deben usarla los agentes |
| --- | --- | --- | --- |
| `android/app/` | Derivado | Aplicación principal Android: inyección de dependencias, navegación raíz y servicio en primer plano. | Ensamblar módulos; evitar colocar lógica de negocio o parsing aquí. |
| `android/wear/` | Derivado | App compañera para relojes Wear OS (captura de pulso/sensores y envío al teléfono). | Derivar exclusivamente de `specs/protocols/wearables/` y `specs/contracts/`. |
| `android/core/domain/` | Derivado | Entidades puras, unidades, fusión multi-sensor y casos de uso en Kotlin puro. | **Prohibido** añadir dependencias de Android SDK o BLE aquí. |
| `android/core/ble/` | Derivado | Escaneo BLE, máquina de estados GATT, reconexión y parsers binarios FTMS/GATT. | Verificar cada parser contra `verification/fixtures/` sin requerir hardware. |
| `android/core/wearable/` | Derivado | Integración con Wear OS Data Layer y adaptadores de smart bands (ej. Mi Band). | Aislar peculiaridades de fabricante detrás de interfaces definidas en dominio/contratos. |
| `android/core/data/` | Derivado | Persistencia local cifrada, repositorios y sincronización con Health Connect. | Respetar estrictamente las reglas de privacidad de `specs/constitution.md`. |
| `android/core/ui/` | Derivado | Componentes Compose reutilizables, tema Material 3 e indicadores de métricas/conexión. | Mantener componentes desacoplados de fuentes de datos concretas. |
| `android/feature/` | Derivado | Módulos verticales de pantalla y ViewModels (1:1 con `specs/features/<nombre>/`). | No crear acoplamientos directos entre módulos `feature/*`. |
| `android/gradle/` | Derivado / Config | `libs.versions.toml` y convenciones de build de Gradle. | Centralizar versiones de dependencias aprobadas por ADRs. |

### Verificación, herramientas y documentación (`verification/`, `tools/`, `docs/`)

| Ruta | Naturaleza | Contenido esperado y propósito | Cómo deben usarla los agentes |
| --- | --- | --- | --- |
| `verification/fixtures/` | Verificación | Tramas BLE hexadecimales, payloads de Mi Band, mensajes JSON/Protobuf de Wear OS y casos corruptos. | Usar como vectores deterministas obligatorios en pruebas unitarias de parsers. |
| `verification/contracts/` | Verificación | Suite de pruebas que valida esquemas en `specs/contracts/` y compatibilidad entre módulos. | Ejecutar tras cualquier cambio en contratos o modelos compartidos. |
| `verification/scenarios/` | Verificación | Escenarios end-to-end de aceptación mapeados a `Given/When/Then` de `specs/features/`. | Comprobar cobertura de criterios de aceptación antes de cerrar una tarea. |
| `tools/spec-validator/` | Herramientas | Scripts para validar frontmatter, enlaces rotos entre specs y matriz de trazabilidad. | Ejecutar para verificar integridad de `specs/` al añadir o editar especificaciones. |
| `tools/ble-simulator/` | Herramientas | Emuladores o generadores de flujos BLE/FTMS sintéticos para pruebas locales. | Usar para pruebas de estrés de streams y reconexión sin hardware real. |
| `docs/` | Informativo | Guías de entorno, notas sobre hardware físico de pruebas o manuales para colaboradores. | No tratar como especificación normativa; si algo es requisito, moverlo a `specs/`. |

---

## Guía rápida para desarrollo con agentes

1. **Orden de lectura al empezar**: [`AGENTS.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/AGENTS.md) → [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md) → `README.md` → spec y fixtures de la tarea actual.
2. **Convención de nombres**:
   - Especificaciones funcionales: `SPEC-0001-<slug>.md` dentro de `specs/features/<feature>/`.
   - Protocolos: `PROTO-0001-<slug>.md` dentro de `specs/protocols/<categoria>/`.
   - ADRs: `ADR-0001-<slug>.md` dentro de `specs/architecture/adr/`.
   - Cambios propuestos: `specs/changes/CHG-0001-<slug>/`.
3. **Regla de oro de edición**: si necesitas cambiar cómo funciona la app, actualiza primero la spec en `specs/` (o abre un cambio en `specs/changes/`), valida los fixtures en `verification/` y solo entonces implementa en `android/`.

---

## Próximos pasos recomendados

1. **Ratificar la constitución**: revisar y completar los puntos pendientes de [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md) (versiones Android, `minSdk`, stack de DI/persistencia y alcance de v1).
2. **Definir producto y dominio**: crear el glosario en `specs/product/` y el modelo canónico de métricas, sesiones y fusión de sensores en `specs/domain/`.
3. **Redactar las primeras specs de protocolos**: especificar `BLE FTMS` (máquinas de remo y cintas de correr) en `specs/protocols/ble-ftms/` y los perfiles de `Wear OS (Pixel Watch)` y `Mi Band` en `specs/protocols/wearables/`, junto con sus primeros payloads de prueba en `verification/fixtures/`.
4. **Especificar la primera feature vertical**: redactar en `specs/features/` el flujo de descubrimiento y conexión multi-dispositivo usando [`spec-template.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/templates/spec-template.md).
5. **Inicializar el proyecto Gradle**: generar `settings.gradle.kts`, `build.gradle.kts` y la estructura base de módulos dentro de `android/` una vez ratificada la arquitectura en `specs/architecture/adr/`.
