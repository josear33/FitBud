# [CHG-0002] Autenticación Google, Health Connect, Drive, Catálogo 50, Entorno 3D de Remo, Cuadro de Mando y Control BLE

- **ID:** `CHG-0002`
- **Estado:** `Approved`
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `UI-0001`, `SPEC-0001`, `SPEC-0002`, `SPEC-0003`, `SPEC-0004`, `PROTO-0001`, `PROTO-0002`, `PROTO-0004`, `DOM-0001`, `DOM-0003`

---

## 1. Requisitos incorporados (trazabilidad 1–17)

1. **Login con perfil de Google (`#1`):**
   - Flujo de inicio de sesión con la cuenta de Google del teléfono mediante **Credential Manager / Google ID** (`PROTO-0004`), con respaldo de cuenta local/demo cuando el entorno (p. ej. emulador sin OAuth Client ID configurado) no disponga de Play Services/OAuth.
   - Al iniciar sesión se crea o actualiza el perfil local del usuario (`UserProfile`) recuperando nombre, correo, avatar e identificador opaco, gestionando permisos de cuenta y dispositivo.
2. **Pantalla principal (`Entrenar`) con catálogo y recomendación aleatoria (`#2`):**
   - Muestra el catálogo de entrenamientos guardados junto con una tarjeta destacada de **recomendación aleatoria**:
     - Un recorrido de remo pre-generado existente, **o**
     - Una rutina de fuerza generada al vuelo en función de la última sesión registrada (priorizando grupos musculares complementarios y progresión de carga, o una rutina equilibrada si no hay historial).
3. **Ajuste de márgenes y barras del sistema en vertical (`#3`):**
   - Todas las pantallas raíz, pantallas de entrenamiento activo, editor de planes y modales aplican correctamente `WindowInsets` (`statusBarsPadding`, `navigationBarsPadding` / `contentWindowInsets` en `Scaffold`) en orientación vertical y horizontal para evitar cualquier solapamiento con la barra de estado, batería o barra de navegación.
4. **Entreno rápido vacío y selector combinado (`#4`):**
   - Al pulsar `+ Entreno rápido` en `Entrenar`, el entrenamiento comienza **completamente vacío** (cero actividades precargadas).
   - Al pulsar `Añadir ejercicio`, el selector permite elegir tanto del **catálogo de ejercicios de fuerza** como de los **recorridos de remo existentes**.
5. **Tiempos de descanso configurables por ejercicio (`#5`):**
   - Al añadir o editar un ejercicio en un entreno rápido o plan guardado, se configuran independientemente:
     - **Descanso entre series** (`restBetweenSetsSeconds`).
     - **Descanso al finalizar el ejercicio** (`restAfterExerciseSeconds`, transición antes de la siguiente actividad).
6. **Catálogo exhaustivo de fuerza de hasta 50 ejercicios (`#6`):**
   - Ampliación del catálogo offline en `core/data` hasta **50 ejercicios** cubriendo todos los grupos musculares principales (4–5 ejercicios por grupo), combinando máquina, polea, mancuernas, barra, banda elástica, peso corporal, kettlebell, discos y banco.
7. **Filtros de búsqueda actualizados (`#7`):**
   - Búsqueda por texto, filtro por grupo muscular, filtro por equipamiento (incluyendo máquina, polea, mancuernas, barra, banda elástica, peso corporal, kettlebell, discos/banco) y filtro por modalidad (`Todos`, `Fuerza`, `Remo`) en el selector combinado.
8. **Pestaña `Dispositivos` sin perfil fisiológico (`#8`):**
   - Se elimina la tarjeta/sección de perfil fisiológico de `Dispositivos`.
9. **Configuración de unidades fuera de `Dispositivos` (`#9`):**
   - Se elimina la selección de unidades (`kg/cm` vs `lb/in`) de `Dispositivos` y se ubica en la pestaña `Perfil`.
10. **Bloqueo temporal del botón de escaneado (`#10`):**
    - Al pulsar `Escanear`, el botón queda desactivado durante la ventana de escaneo y enfriamiento (`10 s` + `3 s` de cooldown) mostrando cuenta atrás, para evitar ráfagas de solicitudes de emparejamiento BLE.
11. **Lista de dispositivos conectados habitualmente (`#11`):**
    - `Dispositivos` muestra la lista persistida de dispositivos conocidos/conectados habitualmente (máquinas de remo, relojes y bandas inteligentes), con icono y badge de estado actual (`Conectado` / `Desconectado`) y acción rápida de reconexión o eliminación.
12. **Pestaña `Perfil` integrada con Google y Health Connect (`#12`):**
    - Recupera datos de cuenta Google + métricas de **Google Health Connect** del día cuando están disponibles (frecuencia cardíaca media/reposo, recuperación/HRV, calidad y duración del sueño) y las complementa con los datos corporales guardados en la app (peso, medidas, perfil fisiológico y preferencia de unidades).
13. **Pantalla siempre encendida durante entrenamientos (`#13`):**
    - Mientras exista una sesión activa (remo, fuerza o mixta), la ventana mantiene `FLAG_KEEP_SCREEN_ON` (`keepScreenOn = true`), liberándolo al finalizar o descartar la sesión.
14. **Cuadro de mando en `Historial` (`#14`):**
    - Sustituye la lista plana por un panel de control visual con tarjetas KPI (sesiones, volumen, distancia, duración, racha, calorías, FC media), gráficos interactivos por ventana temporal (`1S`, `1M`, `3M`, `1A`, `Todo`: evolución de volumen/distancia, distribución por grupo muscular, zonas de FC, tendencia de potencia/ritmo) y tablas estructuradas (últimas sesiones y récords personales).
15. **Entorno 3D procedural de remo (`#15`):**
    - Sustituye el canvas 2D procedural por un renderizador 3D en tiempo real basado en **OpenGL ES (`GLSurfaceView`)** con estética *low-poly* estilizada: agua facetada con reflejo solar y estela de espuma, orillas con rocas/cañón/árboles/edificios, cielo con gradiente y neblina, y 3 biomas seleccionables (`Río de Cañón`, `Lago Alpino`, `Paseo Urbano`).
    - Movimiento de cámara e intensidad visual impulsados en tiempo real por velocidad (`m/s`) y cadencia (`SPM`), manteniendo el HUD semitransparente superior/lateral y la barra inferior de perfil de intensidad del recorrido.
16. **Sincronización de entrenamientos con Google Drive (`#16`):**
    - Exportación estructurada (JSON enriquecido con resumen para herramientas de IA / coach de salud) a una carpeta `FitBud/` en Google Drive del usuario autenticado (`drive.file`), con sincronización automática al finalizar sesión (si está habilitada) y botón manual + estado de sincronización.
17. **Ajuste automático de intensidad/resistencia BLE (`#17`):**
    - Corrección integral del cliente BLE (`FitnessMachineBleClient`):
      - **ProForm Sport RL (`PROTO-0002`):** ejecución obligatoria de la secuencia `btinit` (25 paquetes con pausa de `400 ms` y espera RX en el paso 22) antes de marcar `initDone = true`; bucle de polling estricto cada `200 ms` (`counterPoll = 0..5`) inyectando `unlockResistancePacket()` + `buildResistancePacket(level)` justo antes de `noOpData4` (`counterPoll == 3`) cada vez que exista un `targetResistance` pendiente o divergente.
      - **FTMS (`PROTO-0001`):** espera explícita de `Request Control (0x00)` confirmado (`0x80 0x00 0x01`), envío de `Start or Resume (0x07)` si procede, y fallback automático a codificación `sint16` (`useSint16Quirk = true`) si el periférico responde `Invalid Parameter (0x03)` al comando `Set Target Resistance Level (0x04)`.
