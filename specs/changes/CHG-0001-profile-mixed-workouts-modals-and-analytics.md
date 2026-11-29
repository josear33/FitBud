# [CHG-0001] Perfil Corporal, Entrenamientos Mixtos, Modales de Exploración y Analítica Avanzada

- **ID:** `CHG-0001`
- **Estado:** `Approved`
- **Fecha:** `2026-11-29`
- **Specs afectadas:** `UI-0001`, `SPEC-0001`, `SPEC-0002`, `SPEC-0003`, `SPEC-0004`, `DOM-0001`, `DOM-0003`

## 1. Requisitos incorporados

- **Navegación e identidad propia (`0`, `0.2`, `0.3`, `0.4`):**
  - Eliminación total de referencias a marcas de software externas (`Hevy`, `iFIT`) en UI, documentación y código fuente.
  - Barra inferior Material 3 de **5 pestañas con iconos vectoriales**: `Entrenar`, `Explorar`, `Historial`, `Dispositivos` y `Perfil`.
  - Icono adaptativo reconocible para el cajón de aplicaciones (`android/app` y `android/wear`) alineado con el tema oscuro atlético (`#0D1117` / `#10B981`).
  - Composiciones visuales e iconografía semántica coherente.
- **Pestaña de Perfil Corporal (`0.1`):**
  - Nombre de usuario, edad, sexo biológico, peso, altura, cintura, % grasa corporal, bíceps izquierdo/derecho, pecho, antebrazo, hombro, cuello, muslos y pantorrillas.
  - Entrada/visualización automática en el sistema de unidades elegido (`kg`/`cm` o `lb`/`in`) con almacenamiento canónico métrico en Room+SQLCipher.
- **Entrenamientos guardados mixtos y editor (`1`, `1.1`, `1.2`, `1.3`, `1.4`, `1.5`, `1.6`):**
  - En `Entrenar`, listado de planes guardados con creación, edición y eliminación.
  - Cada `SavedWorkoutPlan` puede combinar ejercicios de fuerza del catálogo y recorridos de remo en la misma sesión.
  - Editor completo de plan y seguimiento en vivo: descanso entre series y descanso entre repeticiones configurables por actividad; tipo de serie (`NORMAL`, `WARMUP`, `DROP_SET`, `FAILURE`), peso y repeticiones editables en todo momento.
  - Botón/gesto de retorno a `Inicio` (`Entrenar`) accesible desde todas las pantallas y modales sin perder una sesión activa en curso.
  - Diálogo de cancelación de sesión activa permitiendo guardar las métricas recogidas en el historial o descartarlas.
- **Pestaña Explorar enriquecida (`2.1`, `2.2`, `2.3`):**
  - Inicio rápido de recorrido de remo o ejercicio de fuerza preconfigurado (`4 × 12`, `90 s` descanso, sin peso), o adición directa a un entrenamiento guardado.
  - Modal de detalle de ejercicio de fuerza con historial de los últimos 3 meses (volumen, repeticiones, series) y guía técnica de ejecución.
  - Modal de detalle de recorrido de remo con historial de los últimos 3 meses (sesiones completadas, esfuerzo, ritmo medio) y características del recorrido.
- **Historial detallado, gráficas multiventana y exportación JSON (`3`, `3.1`, `3.2`):**
  - Registro completo de fecha/hora, duración, volumen total, nombre del recorrido (si aplica), total de series y repeticiones, FC mínima/media/máxima y calorías estimadas.
  - Analítica visual seleccionable por ventanas (`1S`, `1M`, `3M`, `1A`, `Todo`) con gráficas de barras de volumen y duración.
  - Exportación completa del historial a archivo JSON estructurado (`FitBudHistoryExportV1`).
