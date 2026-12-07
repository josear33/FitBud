# [SPEC-0003] Entrenamiento de Fuerza Personalizado

- **ID:** `SPEC-0003`
- **Título:** Catálogo de Ejercicios, Rutinas y Registro en Vivo de Fuerza
- **Estado:** `Approved`
- **Versión:** `1.0.0`
- **Módulo Android asociado:** `android/feature/strength-workout`
- **ADRs / Protocolos relacionados:** `ADR-0002`, `ADR-0003`, `PROTO-0003`, `DOM-0001`, `DOM-0002`, `DOM-0003`, `UI-0001`

---

## 1. Contexto y objetivo

Esta funcionalidad cubre la segunda gran sección de FitBud: la creación, planificación, ejecución en vivo y seguimiento de **entrenamientos de fuerza personalizados**, integrados nativamente dentro de la arquitectura Local-First de FitBud y con soporte opcional en tiempo real de constantes vitales desde el **Google Pixel Watch** durante las series y descansos.

---

## 2. Alcance

### In-Scope (Incluido)
- **Catálogo offline de ejercicios (~80–120 ejercicios precargados)** cubriendo barra, mancuerna, máquina, polea, peso corporal, kettlebell, banda y máquina Smith, clasificados por `MuscleGroup` primario/secundario y `EquipmentType`.
- **Creación de ejercicios personalizados** (`isCustom = true`) seleccionando nombre, músculo primario/secundarios, equipamiento y `ExerciseTrackingType`.
- **Carpetas y Rutinas (`RoutineFolder`, `StrengthRoutine`)**: crear, editar, duplicar, reordenar y eliminar rutinas y carpetas.
- **Inicio de sesión de fuerza**: desde cualquier rutina guardada o mediante **entrenamiento vacío ad-hoc**.
- **Registro en vivo completo de fuerza**:
  - Cabecera en vivo con duración activa, volumen total acumulado (`kg`/`lb`), total de series completadas y **píldora opcional de FC / Zona HR** si hay Pixel Watch conectado.
  - Todos los `ExerciseTrackingType`: `WEIGHT_REPS`, `BODYWEIGHT_REPS`, `WEIGHTED_BODYWEIGHT`, `ASSISTED_BODYWEIGHT`, `DURATION`, `WEIGHT_DURATION`.
  - Tipos de serie (`WARMUP`, `NORMAL`, `DROP_SET`, `FAILURE`) con selector rápido al tocar el número/badge de serie.
  - Agrupación visual de **Superseries** (`supersetGroupId`) con barra lateral de color compartida.
  - Columna **"Anterior" (*Previous*)** mostrando la última marca válida de ese ejercicio y autocompletado rápido con un toque.
  - Campo opcional de **RPE / RIR** por serie, notas por ejercicio y notas de sesión.
  - **Temporizador de descanso automático** configurable por ejercicio (`-15s`, `+15s`, `Saltar`, notificación/vibración/sonido al terminar).
  - **Detección e insignia de PRs en vivo** (`MAX_WEIGHT`, `MAX_ESTIMATED_1RM` Epley, `MAX_SET_VOLUME`) excluyendo `WARMUP`.
- **Cierre inteligente de sesión**: resumen final + aviso automático para actualizar la rutina origen si `RoutineDiffDetector` detecta cambios en ejercicios, series o pesos.

### Out-of-Scope (Excluido explícitamente)
- Red social, feed de amigos o seguimiento público de perfiles (FitBud es privado y Local-First en v1).
- Vídeos/GIFs pesados de demostración descargados desde internet (en v1 se incluyen instrucciones textuales concisas e iconografía vectorial de grupo muscular).

---

## 3. Historias de usuario

- **HU-01:** Como usuario que entrena en gimnasio o en casa, quiero buscar ejercicios por músculo y equipamiento (mancuernas, barra, máquinas, poleas) o crear mis propios ejercicios para montar mis rutinas en carpetas.
- **HU-02:** Como usuario de fuerza, quiero ver mi último peso y repeticiones en la columna *Anterior*, marcar series como completadas con un toque, usar superseries/drop sets/RPE y tener un temporizador de descanso automático entre series.
- **HU-03:** Como usuario con Pixel Watch, quiero ver mi frecuencia cardíaca y zona en la barra superior mientras descanso entre series pesadas sin que el reloj sea obligatorio para registrar fuerza.
- **HU-04:** Como usuario que progresa cada semana, quiero ver insignias de PR al instante y poder actualizar mi plantilla de rutina al finalizar si añadí series o subí cargas.

---

## 4. Requisitos funcionales

- **RF-01 (Catálogo y creación de ejercicios):** Proveer seed inicial offline determinista (`80–120` ejercicios cubriendo todos los `MuscleGroup` principales y `EquipmentType`, incluyendo *Press de banca*, *Curl de bíceps*, *Extensión de cuádriceps en máquina*, *Jalón en polea*, etc.), buscador instantáneo, filtros combinables por músculo y equipamiento, y formulario de ejercicio personalizado.
- **RF-02 (Gestión de carpetas y rutinas):** Permitir CRUD completo de `RoutineFolder` y `StrengthRoutine`, configurar descanso por defecto por ejercicio, tipos de serie iniciales, superseries y reordenación drag-and-drop / botones arriba-abajo.
- **RF-03 (Ejecución en vivo de entrenamiento):** Permitir iniciar una `WorkoutSession(modality = STRENGTH)` desde rutina o vacía, añadir/sustituir/reordenar ejercicios en caliente, agrupar/desagrupar superseries, añadir/eliminar series, editar notas y descartar o finalizar la sesión.
- **RF-04 (Tabla interactiva de series y columna "Anterior"):** Para cada ejercicio, renderizar columnas adaptadas a su `ExerciseTrackingType` (ej. `Serie | Anterior | kg/lb | Reps | RPE (opc.) | ✓`), mostrando en *Anterior* el registro más reciente completado (ej. `80 kg × 8`) y permitiendo tocar *Anterior* o el campo sugerido para rellenar automáticamente.
- **RF-05 (Temporizador de descanso y notificaciones):** Al marcar como completada (`✓`) una serie en un ejercicio con `restTimerSeconds > 0`, iniciar automáticamente `RestTimerState.Running` con barra flotante inferior (`-15s`, `+15s`, `Saltar`). Al llegar a `0`, emitir vibración/aviso y notificación si la app está en segundo plano.
- **RF-06 (Analíticas en vivo, PRs y unidades):** Calcular volumen total y detectar PRs (`StrengthAnalyticsEngine`, `DOM-0003`) excluyendo series `WARMUP` y no completadas, mostrando badge dorado `PR` al completar la serie; convertir entrada/visualización entre `kg` y `lb` persistiendo siempre en `kg`.
- **RF-07 (Wearable opcional en fuerza):** Si hay un `Pixel Watch` conectado (`PROTO-0003`), iniciar sesión de Health Services (`WORKOUT`), mostrar píldora compacta de `HEART_RATE` y `HeartRateZone` en la cabecera, y guardar muestras de pulso y calorías en la misma `WorkoutSession`. Si no hay reloj conectado, ocultar/mostrar como opcional sin bloquear ninguna función.
- **RF-08 (Actualización de rutina al finalizar):** Al pulsar *Finalizar*, ejecutar `RoutineDiffDetector`. Si `shouldPromptUpdate == true`, mostrar diálogo `"¿Actualizar rutina '<nombre>'?"` con opciones *Actualizar rutina* y *Solo guardar entrenamiento*.

---

## 5. Requisitos no funcionales

- **RNF-01 (Persistencia incremental inmediata):** Cada serie marcada/editada debe persistirse en Room+SQLCipher (`ADR-0002`) de forma inmediata (`< 150 ms`) para que un cierre de app o reinicio del teléfono no pierda el entrenamiento en curso (recuperación de sesión activa al reabrir).
- **RNF-02 (Fluidez UI):** Desplazamiento fluido (`60 fps`) en listas de sesiones con `> 10` ejercicios y `> 40` series.
- **RNF-03 (Privacidad):** Cero registro en logs de pesos corporales, notas personales o constantes vitales.

---

## 6. Casos borde y manejo de errores

| Caso borde / Fallo | Condición de disparo | Comportamiento esperado |
| --- | --- | --- |
| **Cierre inesperado de la app en mitad de sesión** | Sistema mata el proceso mientras `WorkoutSession` está `Active` | Al reabrir FitBud, ofrecer banner/diálogo `"Reanudar entrenamiento en curso"` con todas las series ya marcadas intactas. |
| **Desmarcar una serie que había activado PR** | Usuario corrige un peso mal tecleado o desmarca `✓` | Recalcular instantáneamente el volumen total y los `achievedPrTypes` de la sesión sin dejar PRs falsos. |
| **Cambio de unidad `kg ↔ lb` con datos existentes** | Usuario cambia preferencia de unidad en Ajustes | Todos los pesos almacenados en `kg` se convierten al vuelo para visualización sin alterar ni redondear destructivamente los históricos. |
| **Pixel Watch desconectado en fuerza** | Reloj sin batería o fuera de alcance durante una sesión | El entrenamiento de fuerza sigue al 100%; el banner superior indica reloj desconectado de forma discreta sin interrumpir series ni descanso. |

---

## 7. Contratos y modelos afectados

- Modelos de dominio (`specs/domain/`): `WorkoutSession` (`STRENGTH`), `SessionSummary` (`DOM-0001`), `ExerciseDefinition`, `ExerciseTrackingType`, `RoutineFolder`, `StrengthRoutine`, `StrengthExerciseEntry`, `StrengthSetLog`, `StrengthSetType`, `PersonalRecordType`, `StrengthAnalyticsEngine`, `RoutineDiffDetector`, `RestTimerState` (`DOM-0003`).
- Protocolos (`specs/protocols/`): `PROTO-0003` (opcional para FC/calorías en reloj).
- UI (`specs/ui/`): `UI-0001` (pestañas `Entrenar`, `Explorar / Rutinas`, badges `W`/`D`/`F`/`PR` y barra de superserie).

---

## 8. Criterios de aceptación (`Given / When / Then`)

- **CA-01 (Búsqueda en catálogo y ejercicio personalizado):**
  - **Given** el usuario abre el selector de ejercicios y filtra por `primaryMuscle = QUADRICEPS` y `equipment = MACHINE`,
  - **When** busca `"Extensión"` y también crea un ejercicio personalizado `"Prensa unilateral"` (`WEIGHT_REPS`),
  - **Then** encuentra *Extensión de cuádriceps en máquina* en el catálogo offline y el nuevo ejercicio queda disponible inmediatamente para añadir a rutinas y sesiones.
- **CA-02 (Serie completada, descanso automático y PR en vivo):**
  - **Given** un historial previo en *Press de banca* con mejor serie `90 kg × 5` (`1RM = 105.0 kg`, volumen `450 kg`),
  - **When** el usuario completa una serie `WARMUP` de `60 kg × 10` y luego una serie `NORMAL` de `95 kg × 5` en un ejercicio con `restTimerSeconds = 90`,
  - **Then** la serie `WARMUP` no suma volumen ni dispara PR, la serie `NORMAL` suma `475 kg` al volumen total, recibe badges `MAX_WEIGHT`, `MAX_ESTIMATED_1RM` y `MAX_SET_VOLUME`, y arranca automáticamente el temporizador de `90 s`.
- **CA-03 (Actualización de plantilla al finalizar):**
  - **Given** una sesión iniciada desde la rutina `"Torso A"` donde el usuario añade una serie extra en *Curl de bíceps con mancuernas*,
  - **When** pulsa *Finalizar entrenamiento*,
  - **Then** `RoutineDiffDetector` detecta el cambio y muestra el diálogo para actualizar `"Torso A"` sin perder el historial de la sesión recién guardada.

---

## 9. Matriz de trazabilidad

| Requisito | Criterio de aceptación | Fixture / Escenario (`verification/`) | Módulo / Destino (`android/`) |
| --- | --- | --- | --- |
| `RF-01`, `RF-02` | `CA-01` | `verification/scenarios/` (seed catálogo + CRUD rutinas) | `android/core/data`, `android/feature/strength-workout` |
| `RF-03`, `RF-04`, `RF-05`, `RF-06`, `RF-08` | `CA-02`, `CA-03` | `verification/fixtures/domain-strength-and-courses/` | `android/core/domain`, `android/feature/strength-workout` |
| `RF-07` | Integración opcional Wear OS | `verification/fixtures/wearos-pixel-watch/` | `android/core/wearable`, `android/feature/strength-workout` |
