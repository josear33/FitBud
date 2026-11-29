# [ADR-0003] Arquitectura de App Compañera Wear OS (`android/wear`, Pixel Watch)

- **ID:** `ADR-0003`
- **Fecha:** `2026-11-28`
- **Estado:** `Accepted`
- **Specs afectadas:** [`PROTO-0003`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`DOM-0001`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/canonical-domain-model.md), [`DOM-0002`](file:///d:/Proyectos/Antigravity%20workspace/FitBud/specs/domain/sensor-fusion-and-accumulators.md)

---

## 1. Contexto

Uno de los dos dispositivos de referencia obligatorios en v1 es el **Google Pixel Watch** (`Wear OS`), encargado de capturar la frecuencia cardíaca (y calorías cuando el reloj lo soporte) durante el entrenamiento y enviarla en tiempo real al teléfono para fusionarla con máquinas de fitness como la **ProForm Sport RL**.

El ecosistema Wear OS impone restricciones específicas para la comunicación confiable entre reloj y teléfono:
- **Wear OS Data Layer API** (`MessageClient`, `CapabilityClient`) exige que ambas apps compartan el mismo `applicationId` y certificado de firma.
- La captura continua de pulso con pantalla apagada o en modo ambiente requiere **Jetpack Health Services (`ExerciseClient`)** dentro de un **Foreground Service** en el reloj.
- Los microcortes Bluetooth entre reloj y teléfono son frecuentes en entrenamientos reales y no deben provocar huecos definitivos en la sesión ni saturar la batería.

---

## 2. Decisión

1. **Módulo dedicado `android/wear`**:
   - **`minSdk = 30`** (Wear OS 3+, cubriendo toda la familia Google Pixel Watch y relojes Wear OS 3/4/5+) y **`targetSdk = 35`**.
   - Mismo **`applicationId = "com.fitbud.app"`** y misma configuración de firma que `android/app`.
2. **Pila tecnológica del reloj**:
   - **UI**: **Jetpack Compose for Wear OS** (Material Wear) con pantalla mínima de estado de sesión, pulso actual, estado del sensor y buffer pendiente.
   - **Sensores**: **Jetpack Health Services (`ExerciseClient`)** alojado en un `Foreground Service` (`android:foregroundServiceType="health"`), mapeando cada `WorkoutModality` al `ExerciseType` correspondiente (`PROTO-0003`).
   - **Transporte híbrido**: Streaming en tiempo real a máximo `1 Hz` vía `MessageClient` (`/fitbud/v1/telemetry/live`) respaldado por un **buffer circular local en reloj** (capacidad máxima `600` muestras, política *drop-oldest*) que vacía lotes deduplicados de hasta `50` muestras (`/fitbud/v1/telemetry/batch`) al restablecerse la conexión con el teléfono.
3. **Reutilización de dominio**: `android/wear` depende directamente de `android/core/domain` (Kotlin puro JVM) para compartir `WorkoutModality`, `SessionId` y reglas de validación sin arrastrar dependencias de teléfono (`core/ble`, `core/data` o `core/ui`).

---

## 3. Alternativas evaluadas

| Opción | Ventajas | Desventajas | Motivo de descarte / elección |
| --- | --- | --- | --- |
| **Wear OS `minSdk 30` + Compose Wear + Health Services + Data Layer híbrido (elegida)** | Compatibilidad con toda la serie Pixel Watch, uso oficial eficiente en batería de `ExerciseClient`, recuperación de microcortes mediante buffer local y contrato único en `core/domain`. | Requiere distribuir e instalar la app compañera tanto en teléfono como en reloj. | **Elegida:** Única vía oficial y estable en Pixel Watch para streaming continuo en segundo plano y control bidireccional de sesión. |
| **Wear OS `minSdk 33` (solo Wear OS 4+)** | Permite asumir APIs más recientes desde base. | Excluye relojes en Wear OS 3.5 sin aportar beneficios funcionales críticos frente a `minSdk 30` + Health Services. | Descartada por reducir compatibilidad sin necesidad real. |
| **Emular BLE Heart Rate Service (`0x180D`) desde el reloj** | Evitaría usar Data Layer API. | Pixel Watch no permite exponer un servidor GATT HRS fiable en segundo plano sin apps de terceros y pierde control bidireccional de sesión (`START`/`PAUSE`/`STOP`). | Descartada por inviabilidad práctica y menor control de ciclo de vida. |

---

## 4. Consecuencias

### Positivas
- Streaming continuo de pulso confiable incluso con la pantalla del Pixel Watch en reposo o modo ambiente.
- Tolerancia a desconexiones temporales reloj-teléfono sin perder muestras históricas gracias al buffer circular de `600` muestras y deduplicación por `sequenceNumber`.
- Reutilización exacta de tipos de dominio entre teléfono y reloj.

### Negativas / Costes
- Mantenimiento de un segundo manifiesto Android, permisos específicos de Wear (`BODY_SENSORS` / `READ_HEART_RATE`, `ACTIVITY_RECOGNITION`) y artefacto de distribución para reloj.

### Riesgos y mitigaciones
- **Riesgo:** Diferencia de versionCode o firma en builds locales que impida el emparejamiento Data Layer entre teléfono y reloj. → **Mitigación:** Fijar `applicationId = "com.fitbud.app"` en los convention plugins (`ADR-0004`) y documentar la instalación conjunta en `docs/`.
- **Riesgo:** Drenaje de batería en sesiones largas. → **Mitigación:** Throttling estricto a `<= 1 Hz` en `/telemetry/live` y envío en lotes tras reconexión.
