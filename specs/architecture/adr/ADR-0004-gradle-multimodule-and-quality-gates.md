# [ADR-0004] Build Gradle Multi-Módulo (`build-logic/`), Version Catalog y Quality Gates

- **ID:** `ADR-0004`
- **Fecha:** `2026-11-28`
- **Estado:** `Accepted`
- **Specs afectadas:** [`specs/constitution.md`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/constitution.md) (`Secciones 3, 4, 8 y 9`)

---

## 1. Contexto

FitBud consta de múltiples módulos con reglas estrictas y diferenciadas (`android/core/domain` en Kotlin puro JVM, módulos Android `core/*` y `feature/*` con `minSdk = 31`, `android/app` y `android/wear` con `minSdk = 30`). Además, `specs/constitution.md` exige **Quality Gates bloqueantes** (`ktlint`, `detekt` y tests JVM deterministas contra `verification/fixtures/`).

Repetir bloques `android { ... }`, compilador de Compose, Hilt, KSP y reglas de `ktlint`/`detekt` en cada `build.gradle.kts` multiplica los errores humanos o de agentes de IA (por ejemplo, introducir accidentalmente dependencias Android en `core/domain`).

---

## 2. Decisión

1. **Raíz Gradle en `android/` con Kotlin DSL (`.kts`)** y gestión centralizada de versiones y librerías en **`android/gradle/libs.versions.toml`**.
2. **Convention Plugins en `android/build-logic/`** (incluido vía `includeBuild("build-logic")` en `settings.gradle.kts`):
   - `fitbud.quality.gates`: Aplicado obligatoriamente por todos los plugins anteriores; configura **ktlint** (formato Kotlin) y **detekt** (complejidad y reglas estáticas con archivo único en `android/config/detekt/detekt.yml`).
   - `fitbud.kotlin.library`: Para `android/core/domain`. Aplica `org.jetbrains.kotlin.jvm` + `fitbud.quality.gates` (Java 17). Garantiza en tiempo de compilación que **no** exista SDK de Android en el dominio.
   - `fitbud.android.library`: Configura `compileSdk = 35`, `minSdk = 31`, Java 17, `consumerProguardFiles` y `fitbud.quality.gates`.
   - `fitbud.android.compose`: Habilita Compose Compiler y dependencias base de Material 3.
   - `fitbud.android.hilt`: Configura Hilt + KSP.
   - `fitbud.android.feature`: Plugin compuesto para `android/feature/*` (`android.library` + `compose` + `hilt` + dependencias a `:core:domain` y `:core:ui` + stack estándar de testing).
   - `fitbud.android.application`: Para `android/app` (`applicationId = "com.fitbud.app"`, `minSdk = 31`, `targetSdk = 35`).
   - `fitbud.wear.application`: Para `android/wear` (`applicationId = "com.fitbud.app"`, `minSdk = 30`, `targetSdk = 35`, Compose Wear).
3. **Stack de testing JVM y acceso a `verification/fixtures/`**:
   - Estandarizar **JUnit 5 (`junit-jupiter`)**, **kotlinx-coroutines-test** y **Turbine** (para aserciones deterministas sobre `Flow`/`StateFlow`).
   - Exponer la carpeta raíz `../verification/fixtures` como recurso/ruta accesible en los `test` JVM de `:core:domain`, `:core:ble` y `:core:wearable` para validar directamente los mismos archivos JSON canónicos que gobiernan la especificación.
4. **Comando único de Quality Gate**: Todo cambio en `android/` debe superar `./gradlew test ktlintCheck detekt` antes de darse por terminado.

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Version Catalog + `build-logic/` Convention Plugins (elegida)** | Cero duplicación en `build.gradle.kts`, imposición automática de `minSdk`, Java 17, `ktlint`, `detekt` y frontera Kotlin puro en `core/domain`. | Pequeña inversión inicial al crear `build-logic/`. | **Elegida:** Ideal para desarrollo asistido por agentes; evita derivas de configuración cuando se añaden nuevos módulos `feature/*`. |
| **Version Catalog sin `build-logic/`** | Menos archivos iniciales. | Duplicación de configuración en cada módulo y alto riesgo de olvidar `ktlint`/`detekt` o `minSdk` al crear nuevas features. | Descartada por fragilidad ante crecimiento multi-módulo. |

---

## 4. Consecuencias

### Positivas
- Crear un nuevo módulo vertical `android/feature/<nombre>` requiere un `build.gradle.kts` mínimo (~10–15 líneas) aplicando `fitbud.android.feature`.
- Garantía estructural en Gradle de que `core/domain` nunca pueda importar clases de Android.
- Ejecución uniforme de `ktlint`, `detekt` y tests contra `verification/fixtures/` en local y CI.

### Negativas / Costes
- El tiempo de sincronización inicial de Gradle incluye la compilación de `build-logic/` (mitigado por la caché de configuración de Gradle).

### Riesgos y mitigaciones
- **Riesgo:** Incompatibilidad de versiones entre Kotlin, KSP, Compose Compiler y Hilt al actualizar dependencias. → **Mitigación:** Centralización estricta de versiones compatibles en `android/gradle/libs.versions.toml` verificada en conjunto al actualizar.
