# [SPEC-0003] Entrenamiento de Fuerza Personalizado y Planes Mixtos

- **ID:** `SPEC-0003`
- **Título:** Catálogo Exhaustivo de Ejercicios, Planes Mixtos/HIIT, Audio Coach y Herramientas Pro de Fuerza
- **Estado:** `Approved`
- **Versión:** `2.2.0`
- **Fecha:** `2026-12-19`
- **Módulo Android asociado:** `android/feature/strength-workout`
- **ADRs / Protocolos / Specs relacionadas:** [`ADR-0002`](../../architecture/adr/ADR-0002-encrypted-local-persistence-and-serialization.md), [`ADR-0003`](../../architecture/adr/ADR-0003-wearos-companion-architecture.md), [`PROTO-0003`](../../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`DOM-0001`](../../domain/canonical-domain-model.md), [`DOM-0002`](../../domain/sensor-fusion-and-accumulators.md), [`DOM-0003`](../../domain/training-programs-and-strength-model.md), [`UI-0001`](../../ui/navigation-and-design-system.md), [`UI-0002`](../../ui/UI-0002-volt-obsidian-design-system.md), [`CHG-0020`](../../changes/CHG-0020-wave1-hiit-audio-coach-and-strength-pro.md), [`CHG-0025`](../../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md)

---

## 1. Contexto y objetivo

Esta funcionalidad cubre la planificación, ejecución en vivo y seguimiento de **entrenamientos de fuerza personalizados y planes mixtos** dentro de FitBud, 100 % Local-First y con soporte opcional en tiempo real de constantes vitales desde el **Google Pixel Watch** durante las series y descansos.

---

## 2. Alcance

### In-Scope (Incluido)
- **Catálogo offline exhaustivo (`> 850` ejercicios):** combina los ejercicios curados de FitBud con la base pública **`yuhonas/free-exercise-db`** (*The Unlicense*, `fitbud_exercises_catalog.json`), ordenados alfabéticamente (`A → Z`), con carga progresiva por scroll en `Explorar` (`pageSize = 30`), filtros combinables por músculo, equipamiento y modalidad (`Todos`, `Fuerza`, `Remo`).
- **Creación de ejercicios personalizados** (`isCustom = true`) seleccionando nombre, músculo primario/secundarios, equipamiento y `ExerciseTrackingType`.
- **Modal de detalle e inicio rápido en `Explorar` (`CHG-0001`):** al pulsar un ejercicio muestra técnica paso a paso, estadísticas reales de los **últimos 3 meses** (volumen, reps, series, sesiones, peso máx.), inicio rápido **`4 × 12` con `90 s` sin peso** (`QuickStrengthDefaults`) y adición directa a un `SavedWorkoutPlan`.
- **Entrenamientos guardados mixtos (`SavedWorkoutPlan`) y editor completo:**
  - CRUD completo desde `Entrenar` / `Inicio` y edición combinando actividades de fuerza (`StrengthActivity`) y recorridos de remo (`RowingCourseActivity`), con transición guiada (`MixedWorkoutContinueDialog`) al completar el bloque de fuerza.
  - Descubrimiento e incorporación de planes importados desde CSV de Hevy (`hevy-plan-<hash>`, `CHG-0015`) en `Explorar`.
  - Botón `+ Entreno rápido` que inicia una sesión completamente **vacía** permitiendo añadir ejercicios de fuerza o recorridos de remo al vuelo (`CHG-0002` `#4`).
  - Configuración independiente por ejercicio de descanso entre series (`restBetweenSetsSeconds`), descanso entre repeticiones (`restBetweenRepsSeconds`) y descanso tras finalizar ejercicio (`restAfterExerciseSeconds`).
- **Registro en vivo de fuerza:**
  - Cabecera en vivo con duración, volumen total (`kg`/`lb`), series, repeticiones y píldora opcional de FC / Zona `Z1–Z5`.
  - Edición inline **siempre disponible** (tanto en edición de plan como durante la sesión en curso) para cambiar tipo de serie (`W`/`N`/`D`/`F`), peso en la unidad elegida y repeticiones.
  - Columna **"Anterior" (*Previous*)** y récords históricos calculados **exclusivamente desde el historial real persistido** del usuario (`CHG-0015`, sin marcas sintéticas de ejemplo), junto con **sugerencias de sobrecarga progresiva** (`ProgressiveOverloadAdvisor`).
  - Temporizador de descanso automático (`-15s`, `+15s`, `Saltar`), superseries (`supersetGroupId`), RPE, badges `PR` (`MAX_WEIGHT`, `MAX_ESTIMATED_1RM` Epley, `MAX_SET_VOLUME` excluyendo `WARMUP`), retorno a `Inicio` sin perder la sesión (`ActiveSessionMiniBanner`) y cancelación con diálogo *Guardar en historial / Descartar*.
- **Herramientas Pro de Fuerza e HIIT Manos-Libres (`CHG-0020`):**
  - **Calculadora de Discos (*Plate Calculator*):** accesible desde cada fila con barra (`BarbellProfile` + `PlateInventory`) mostrando los discos exactos por lado.
  - **Sustitución rápida (`Swap Exercise`):** cambiar un ejercicio ocupado en el gimnasio (solo hoy o permanente en el plan) priorizando equivalentes del mismo `primaryMuscle`.
  - **Generador de calentamiento en 1 toque (`WarmupSetGenerator`):** inserta series `WARMUP` al `50 % / 70 % / 85 %` del peso objetivo.
  - **Notas en 3 niveles (`ExerciseNoteScope`):** nota fija del ejercicio (`EXERCISE_PINNED`), nota de rutina (`ROUTINE_PINNED`) y nota de sesión (`SESSION_ONLY`).
  - **Teclado deportivo compacto (`CompactWorkoutKeypad`):** selector táctil rápido `-2.5/+2.5`, `-1/+1`, `W/N/D/F` y `RPE` sin abrir el teclado completo del sistema.
  - **Intervalos HIIT y Audio Coach (`HiitIntervalPlan` + `AudioCueEngine` + `StrengthRestCueEngine`, `CHG-0025`):** entrenamientos `TABATA`, `EMOM`, `AMRAP` y `CUSTOM_INTERVALS` (sueltos o dentro de `SavedWorkoutPlan`) con modo pantalla completa legible a `2–3 m` y avisos sonoros PCM alegres/TTS en **4 voces seleccionables** con *music ducking* (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`). En sesiones de **Fuerza**, avisa con cuenta atrás `3, 2, 1` y frase motivacional corta y jovial (sin `"Hit me!"`) tanto al terminar descansos **entre series** (`BETWEEN_SETS`) como **entre ejercicios** (`BETWEEN_EXERCISES`).

### Out-of-Scope (Excluido explícitamente)
- Red social, feed de amigos o seguimiento público de perfiles (FitBud es privado y Local-First).
- Vídeos/GIFs pesados descargados desde internet (en v2 se utilizan instrucciones textuales e iconografía vectorial).

---

## 3. Historias de usuario

- **HU-01:** Como usuario que entrena en gimnasio o en casa, quiero buscar entre más de 850 ejercicios ordenados de la A a la Z, consultar su historial de los últimos 3 meses o lanzar un `4×12` rápido con un toque.
- **HU-02:** Como usuario de fuerza y remo, quiero crear entrenamientos mixtos con descansos configurables, iniciar un entreno rápido vacío, editar series (`W`/`N`/`D`/`F`, peso, reps) en cualquier momento y ver mi última marca real en *Anterior*.
- **HU-03:** Como usuario con Pixel Watch, quiero ver mi frecuencia cardíaca y zona en vivo mientras entreno fuerza sin que el reloj sea obligatorio.
- **HU-04:** Como usuario que progresa cada semana, quiero ver insignias `PR` reales al instante y elegir si guardar o descartar métricas al cancelar una sesión.

---

## 4. Requisitos funcionales

- **RF-01 (Catálogo exhaustivo A–Z, modal 3 meses y ejercicio custom):** Proveer seed inicial determinista (`> 850` ejercicios desde `fitbud_exercises_catalog.json` + curados FitBud, actualizado automáticamente mediante `upsertAll`), ordenado `A → Z`, paginado en `Explorar` (`pageSize = 30`), con buscador instantáneo, filtros por músculo/equipamiento, modal de detalle de 3 meses (`computeExerciseThreeMonthStats`) e inicio rápido `4×12` (`90 s`).
- **RF-02 (Gestión de planes mixtos y rutinas):** Permitir CRUD de `SavedWorkoutPlan` (`WorkoutPlanEditorScreen`) mezclando `StrengthActivity` y `RowingCourseActivity`, más `StrengthRoutine`/`RoutineFolder`, configurando `restBetweenSetsSeconds`, `restBetweenRepsSeconds` y `restAfterExerciseSeconds`.
- **RF-03 (Ejecución en vivo, entreno rápido vacío y transición mixta):** Iniciar sesión vacía desde `+ Entreno rápido`, desde plan guardado mixto (transicionando al remo tras finalizar fuerza mediante `MixedWorkoutContinueDialog`), o desde ejercicio rápido; añadir ejercicios o recorridos en caliente; soportar Pausa, Cancelar (*Guardar / Descartar*) y retorno a `Inicio` (`ActiveSessionMiniBanner`).
- **RF-04 (Edición inline continua y columna "Anterior" real):** Renderizar filas adaptadas a `ExerciseTrackingType` con edición inline en todo momento de `StrengthSetType` (`WARMUP`, `NORMAL`, `DROP_SET`, `FAILURE`), peso (`kg`/`lb`) y repeticiones, mostrando en *Anterior* únicamente marcas reales del historial persistido (`CHG-0015`).
- **RF-05 (Temporizador de descanso y Audio Coach en fuerza):** Al marcar como completada (`✓`) una serie con descanso configurado, iniciar `RestTimerState.Running` con `RestTimerKind.BETWEEN_SETS` —o `RestTimerKind.BETWEEN_EXERCISES` si es la última serie del ejercicio y hay otro pendiente— mostrando barra flotante etiquetada (`-15s`, `+15s`, `Saltar`) y emitiendo avisos `3, 2, 1` + frase motivacional corta animada (`StrengthRestCueEngine`, `CHG-0025`).
- **RF-06 (Analíticas en vivo, PRs y unidades):** Calcular volumen total, totales de series/reps y detectar PRs (`StrengthAnalyticsEngine`, `DOM-0003`) excluyendo series `WARMUP` y pendientes, convirtiendo visualización entre `kg` y `lb` sobre almacenamiento canónico en `kg`.
- **RF-07 (Wearable opcional y pantalla activa):** Con `Pixel Watch` conectado (`PROTO-0003`), iniciar sesión en Health Services, registrar FC mín./media/máx. y calorías; mantener `FLAG_KEEP_SCREEN_ON` durante toda sesión activa.
- **RF-08 (Actualización de plantilla al finalizar):** Al pulsar *Finalizar* sobre una `StrengthRoutine`, ejecutar `RoutineDiffDetector` y ofrecer actualizar plantilla si hubo cambios.

---

## 5. Requisitos no funcionales

- **RNF-01 (Persistencia incremental inmediata):** Cada serie marcada o editada se persiste en Room+SQLCipher (`ADR-0002`) de forma incremental (`< 150 ms`) y se consolida con `checkpointToDisk()` al salir de la app (`CHG-0015`).
- **RNF-02 (Fluidez UI):** Desplazamiento fluido (`60 fps`) en catálogos de `> 850` ejercicios gracias a carga paginada (`30` elementos por página) y sesiones largas.
- **RNF-03 (Privacidad):** Cero registro en logs de pesos corporales, notas personales o constantes vitales.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Cierre inesperado de la app en mitad de sesión** | Sistema detiene la app o usuario sale tras marcar series | Las series persisten en Room+SQLCipher (`checkpointToDisk()` en `onStop`) para conservar todo el progreso. |
| **Desmarcar o corregir una serie con PR** | Usuario edita peso/reps o desmarca `✓` | Recalcular instantáneamente volumen, reps y `achievedPrTypes` reales de la sesión. |
| **Primer entrenamiento de un ejercicio sin historial** | Usuario nunca registró ese `exerciseId` | *Anterior* muestra `--` (cero marcas falsas pre-cargadas) y las series establecen la línea base. |
| **Cambio de unidad `kg ↔ lb` con sesión activa** | Usuario alterna unidad en `Perfil` | Todos los pesos almacenados en `kg` se convierten al vuelo sin pérdida de precisión. |

---

## 7. Contratos y modelos afectados

- Modelos de dominio: `WorkoutSession` (`STRENGTH`), `ExerciseDefinition`, `StrengthRoutine`, `SavedWorkoutPlan`, `WorkoutPlanActivity`, `QuickStrengthDefaults`, `StrengthExerciseEntry`, `StrengthSetLog`, `StrengthSetType`, `PersonalRecordType`, `StrengthAnalyticsEngine`, `RoutineDiffDetector`, `RestTimerState` (`DOM-0001`, `DOM-0003`).
- Persistencia y catálogo: `fitbud_exercises_catalog.json`, `SavedWorkoutPlanDao`, `HevyCsvImporter` (`CONT-HEVY-CSV-001`).
- Protocolos y UI: `PROTO-0003`, `UI-0001`, `UI-0002`.

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Catálogo paginado A–Z y ejercicio personalizado):**
  - **Given** el catálogo offline con `> 850` ejercicios cargados ordenados alfabéticamente,
  - **When** el usuario busca `"Extensión"` filtrando `QUADRICEPS` + `MACHINE` o pulsa un ejercicio para abrir su modal de 3 meses,
  - **Then** encuentra el ejercicio al instante, ve sus estadísticas reales de los últimos 3 meses (o estado vacío si no hay registros) y puede iniciar `4×12` (`90s`) o añadirlo a un `SavedWorkoutPlan`.
- **CA-02 (Serie completada, descanso automático y PR en vivo):**
  - **Given** un historial previo en *Press de banca* con mejor serie `90 kg × 5` (`1RM = 105.0 kg`, volumen `450 kg`),
  - **When** el usuario completa una serie `WARMUP` de `60 kg × 10` y luego una serie `NORMAL` de `95 kg × 5` con `restTimerSeconds = 90`,
  - **Then** la serie `WARMUP` no suma volumen ni dispara PR, la serie `NORMAL` suma `475 kg`, recibe badges `PR` reales y arranca el temporizador de `90 s`.
- **CA-03 (Entreno rápido vacío y plan mixto fuerza → remo):**
  - **Given** un `SavedWorkoutPlan` con 2 ejercicios de fuerza y `course_rowing_nordic_2k`,
  - **When** el usuario inicia el plan, edita peso/tipo inline en fuerza y pulsa *Finalizar*,
  - **Then** persiste la sesión de fuerza y muestra `MixedWorkoutContinueDialog` para transicionar directamente al remo 3D.
- **CA-04 (Calculadora de discos, Swap y calentamiento en 1 toque):**
  - **Given** un usuario en *Sentadilla con barra* (`20 kg`) configurando `100 kg` con `PlateInventory` estándar o buscando alternativa por máquina ocupada,
  - **When** abre la calculadora, pulsa `Generar calentamiento` o selecciona `Swap (solo hoy)`,
  - **Then** visualiza `[20, 20]` kg por lado, inserta series `W` (`50/70/85%`) y reemplaza el ejercicio únicamente en la sesión actual conservando el `SavedWorkoutPlan` original.
- **CA-05 (HIIT Tabata + Audio Coach con music ducking):**
  - **Given** un bloque `HiitIntervalActivity` (`TABATA 20s/10s × 8`) con música externa reproduciéndose,
  - **When** se ejecuta el temporizador a pantalla completa y entra en los últimos `3 s`,
  - **Then** `AudioCueEngine` solicita `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, reproduce pitidos `3-2-1`, vibra en transición y restaura el volumen de la música sin detenerla.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02` | `CA-01`, `CA-04` | `verification/fixtures/domain-strength-and-courses/`, `domain-waves/`, `hevy/` | `android/core/data`, `android/feature/strength-workout` |
| `RF-03`, `RF-04`, `RF-05`, `RF-06`, `RF-08` | `CA-02`, `CA-03`, `CA-05` | `verification/fixtures/domain-strength-and-courses/`, `domain-waves/` | `android/core/domain`, `android/feature/strength-workout`, `android/app` |
| `RF-07` | Integración opcional Wear OS | `verification/fixtures/wearos-pixel-watch/` | `android/core/wearable`, `android/feature/strength-workout` |
