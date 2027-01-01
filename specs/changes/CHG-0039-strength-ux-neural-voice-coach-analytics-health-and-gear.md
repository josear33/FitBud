# [CHG-0039] Ergonomía de Fuerza, Descanso Circular a Pantalla Completa, Voces Neuronales, Analítica Coach, Health Connect Bidireccional y Pestaña Equipo

- **ID:** `CHG-0039`
- **Estado:** `Approved`
- **Fecha:** `2027-01-01`
- **Specs afectadas:** [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`UI-0007`](../ui/UI-0007-meridian-alpine-field-os-design-system.md)
- **Plan técnico asociado:** [`PLAN-0016`](../plans/PLAN-0016-strength-ux-neural-voice-analytics-health-gear.md)

---

## 1. Contexto y alcance

Se abordan siete mejoras de producto solicitadas para elevar la usabilidad durante el entrenamiento de fuerza, la naturalidad del Audio Coach, la profundidad analítica de Progreso, la sincronización bidireccional con Google Health Connect y la organización del equipo en Perfil:

1. **Cronómetro de descanso circular a pantalla completa (`MeridianFullScreenRestOverlay`):** ocupa toda la pantalla atenuando/desenfocando el fondo, con dial circular de 60 marcas, arco animado (`electricLichen` → `signalPersimmon` en `<= 10 s`), pulso en `<= 3 s`, controles grandes (`−15 s`, `+15 s`, `SALTAR DESCANSO`) y opción `MINIMIZAR`.
2. **Controles de fuerza ergonómicos para manos sudadas/enguantadas:** rediseño del panel de registro (`MeridianRotaryWeightDrum`) con botones táctiles `>= 52 dp` para peso (`±2.5 kg` / micro-pasos `±0.5 kg`) y repeticiones (`±1`), botón de tipo de serie explícito, acceso directo a teclado numérico, botón `COMPLETAR SERIE ✓` de `56 dp`, filas de series `>= 56 dp` con mayor contraste y telemetría en vivo de FC y calorías del reloj en la tarjeta superior.
3. **Voces neuronales humanas externas para el Coach:** sustitución del TTS genérico por clips neuronales españoles empaquetados en `assets/audio_coach/{female,male,neutral,robot}/` (generados externamente con Edge/Azure Neural TTS para las 3 voces humanas y procesados con modulación metálica vocoder para `HUMANOID_ROBOT`), con soporte opcional de Gemini TTS (`gemini-2.5-flash-preview-tts`) para frases dinámicas y fallback a TTS HD en red con tono natural.
4. **Progreso / Resumen con analítica de entrenador personal:** KPIs de coach (frecuencia semanal, volumen y delta, duración media, consistencia), diagrama de araña de 6 ejes (`Empuje`, `Tracción`, `Pierna`, `Core`, `Cardio`, `Fuerza`), donut de distribución por modalidad, atlas biomecánico, curva de carga, gráficos de volumen y tiempo (movidos desde `Cuerpo`), histograma semanal (L–D), histograma de RPE y récords personales. Todo reactivo a `1S / 1M / 3M / 1A / Todo`.
5. **Progreso / Cuerpo centrado en medidas y marcadores biológicos:** eliminación de volumen/tiempo de entreno en esta pestaña para priorizar evolución precisa de medidas corporales y series temporales de marcadores biológicos de Health Connect (`FCR`, `VFC/HRV`, `SpO₂`, `Sueño`, `VO₂ Máx`, `Calorías activas`) reactivos a la ventana temporal.
6. **Integración bidireccional con Health Connect y telemetría en vivo desde Wear OS:** emisión en tiempo real de `HEART_RATE_BPM` y `CALORIES_TOTAL` desde `WearTelemetryEngine` (incluyendo tipo de ejercicio `ROWING_MACHINE`/`STRENGTH_TRAINING`), escritura enriquecida hacia Health Connect (`ExerciseSessionRecord` con `ExerciseSegment`, `HeartRateRecord`, `ActiveCaloriesBurnedRecord`, `TotalCaloriesBurnedRecord`, `DistanceRecord`, `PowerRecord`, `SpeedRecord`, y constantes vitales `WeightRecord`, `HeightRecord`, `BodyFatRecord`, `RestingHeartRateRecord`) y lectura histórica de biomarcadores (`365 d`).
7. **Pestaña `Equipo` (singular) en Perfil:** renombrado de `Equipos` a `Equipo`, traslado de barras/discos desde `Audio Coach` e incorporación del inventario completo (barras y discos, cintas elásticas y rangos de resistencia en kg, poleas y relación `1:1`/`2:1`, mancuernas/kettlebells y máquinas). Sin meta-texto innecesario.

---

## 2. Criterios de aceptación (`Given / When / Then`)

- **CA-CHG39-01:** Dado que finaliza una serie con descanso activo, cuando arranca `RestTimerState.Running`, entonces se muestra `MeridianFullScreenRestOverlay` con progreso circular animado, contador central, controles `−15 s`, `+15 s`, `SALTAR DESCANSO` y `MINIMIZAR`.
- **CA-CHG39-02:** Dado el panel de registro de serie en fuerza, cuando el usuario ajusta peso o repeticiones, entonces dispone de controles táctiles grandes (`>= 52 dp`) y botón `COMPLETAR SERIE ✓` (`>= 56 dp`) manteniendo identidad Meridian y contraste AA/AAA.
- **CA-CHG39-03:** Dada la reproducción de un aviso del Coach, cuando existe clip neuronal en `assets/audio_coach/<persona>/`, entonces se reproduce vía `MediaPlayer` manteniendo voz humana natural para `FEMALE`/`MALE`/`GENDER_NEUTRAL` y voz robótica para `HUMANOID_ROBOT`.
- **CA-CHG39-04:** Dado el cambio de ventana temporal (`1S`, `1M`, `3M`, `1A`, `Todo`) en Progreso, cuando se recomputa el estado, entonces se actualizan KPIs, radar de 6 ejes, donut, atlas, curva, volumen, tiempo, histogramas y biomarcadores.
- **CA-CHG39-05:** Dado que el usuario abre `Progreso → Cuerpo`, cuando renderiza la vista, entonces muestra medidas corporales y biomarcadores de Health Connect sin los gráficos de volumen ni tiempo de entreno.
- **CA-CHG39-06:** Dado que finaliza un entrenamiento o se actualizan medidas corporales con permisos concedidos, cuando se sincroniza con Health Connect, entonces se escriben los registros estándar (`ExerciseSessionRecord` con segmentos, `HeartRateRecord`, calorías, potencia/velocidad en remo y vitales).
- **CA-CHG39-07:** Dado que el usuario abre `Perfil`, cuando navega a la pestaña `Equipo` (singular), entonces puede gestionar barras, discos, cintas elásticas, poleas, mancuernas y máquinas, sin ajustes de barra duplicados en `Audio Coach`.
