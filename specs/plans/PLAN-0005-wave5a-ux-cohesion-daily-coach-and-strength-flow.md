# [PLAN-0005] Plan Técnico Ola 5A — Coach Diario, Densidad HUD 3D, Sobrecarga 1-Tap y Hevy Aha! Moment

- **ID:** `PLAN-0005`
- **Spec origen:** [`CHG-0026`](../changes/CHG-0026-wave5a-daily-coach-hud-density-hevy-aha-and-plateau.md), [`SPEC-0002`](../features/rowing-workout/SPEC-0002-rowing-workout.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`UI-0001`](../ui/navigation-and-design-system.md), [`UI-0002`](../ui/UI-0002-volt-obsidian-design-system.md), [`UI-0004`](../ui/UI-0004-rowing-3d-hud-volt-obsidian.md)
- **Estado:** `Approved`

---

## 1. Resumen de la solución técnica

Se añaden motores deterministas puros en `android/core/domain` (`DailyCoachEngine`, `PlateauDeloadEngine` y helpers de sobrecarga 1-tap apoyados en `ProgressiveOverloadAdvisor`) sin dependencias Android. Se desacopla la nueva UI en archivos dedicados (`HomeDailyCoachCard.kt`, `HevyImportAhaModal.kt`) para evitar hacer crecer `FitBudApp.kt` y `StrengthWorkoutScreen.kt`, respetando `specs/constitution.md`, `ktlint` (máx. 120 chars) y `detekt` (`maxIssues: 0`).

---

## 2. Módulos y archivos afectados en `android/`

| Módulo | Archivo o paquete previsto | Tipo de cambio (`Nuevo | Modificar | Eliminar`) | Propósito |
| --- | --- | --- | --- |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/analytics/DailyCoachEngine.kt` | `Nuevo` | Motor puro que cruza `ReadinessSnapshot`, mapa muscular e historial para recomendar la sesión del día |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/strength/PlateauDeloadEngine.kt` | `Nuevo` | Detección de estancamiento (3 sesiones sin mejora) y recomendación de descarga |
| `android/core/domain` | `src/main/kotlin/com/fitbud/core/domain/strength/StrengthProTools.kt` | `Modificar` | Añadir helper puro `computeOneTapOverload(...)` reutilizando `ProgressiveOverloadAdvisor` |
| `android/core/data` | `src/main/kotlin/com/fitbud/core/data/preferences/AppPreferencesStore.kt` | `Modificar` | Persistir `hudDensityMode` (`IMMERSIVE`, `STANDARD`, `PRO`) |
| `android/feature/rowing-workout` | `src/main/kotlin/com/fitbud/feature/rowingworkout/Rowing3DHud.kt` | `Modificar` | Selector de densidad `IMMERSIVE / STANDARD / PRO` con toggle de 1 toque |
| `android/feature/strength-workout` | `src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt` | `Modificar` | Integrar fila *Ghost Previous Set* y botones `= Igualar / + Progresar` sin abrir teclado |
| `android/feature/workout-history` | `src/main/kotlin/com/fitbud/feature/workouthistory/HevyImportAhaModal.kt` | `Nuevo` | Modal resumen inmediato con tonelaje, top 3 PRs y `MuscleHeatmapCanvas` |
| `android/feature/workout-history` | `src/main/kotlin/com/fitbud/feature/workouthistory/WorkoutHistoryScreen.kt` | `Modificar` | Disparar `HevyImportAhaModal` tras importación CSV de entrenamientos |
| `android/app` | `src/main/kotlin/com/fitbud/app/HomeDailyCoachCard.kt` | `Nuevo` | Tarjeta protagonista de recomendación diaria extraída de `FitBudApp.kt` |
| `android/app` | `src/main/kotlin/com/fitbud/app/FitBudApp.kt` | `Modificar` | Conectar `HomeDailyCoachCard`, aviso de Plateau/Deload y modal Hevy |

---

## 3. Cambios en contratos y esquemas

- Contratos en `specs/contracts/` referenciados o actualizados: Sin cambios incompatibles; se reutiliza [`CONT-HEVY-CSV-001`](../contracts/hevy-csv-import-v1.md).
- Protocolos en `specs/protocols/` implicados: Ninguno.

---

## 4. Secuencia de implementación

1. Implementar `DailyCoachEngine`, `PlateauDeloadEngine` y `computeOneTapOverload` en `core/domain` y validarlos contra `verification/fixtures/domain-waves/wave5-daily-coach-and-hybrid-vectors.json`.
2. Añadir `HudDensityMode` a `AppPreferencesStore` en `core/data`.
3. Integrar toggle de densidad en `Rowing3DHud.kt` y controles 1-tap en `StrengthWorkoutScreen.kt`.
4. Crear `HomeDailyCoachCard.kt` y `HevyImportAhaModal.kt`, conectándolos desde `FitBudApp.kt` y `WorkoutHistoryScreen.kt`.

---

## 5. Riesgos técnicos y mitigaciones

- **Riesgo:** Regresiones o violaciones `LongMethod` / `LongParameterList` en `FitBudApp.kt` y `StrengthWorkoutScreen.kt`. — **Mitigación:** Extraer nuevos composables a archivos dedicados y agrupar parámetros en `data class`.
- **Riesgo:** Recomendaciones vacías o confusas en usuarios nuevos. — **Mitigación:** Incluir estado *cold-start* explícito en `DailyCoachEngine` proponiendo sesión base o importación desde Hevy.

---

## 6. Estrategia de verificación

- Tests unitarios y de dominio (`core/domain`): `./gradlew :core:domain:test` validando vectores de `wave5-daily-coach-and-hybrid-vectors.json`.
- Validación de calidad y compilación en `android/`: `./gradlew ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`.
- Validación SDD: `pwsh -File tools/spec-validator/validate-specs.ps1`.
- Criterios de salida: `CA-CHG-01` a `CA-CHG-05` de `CHG-0026` en verde y 0 errores de linting/detekt.
