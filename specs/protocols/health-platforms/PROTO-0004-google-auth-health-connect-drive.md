# [PROTO-0004] Google Auth, Health Connect, Drive/SAF Backup y Gemini AI

- **ID:** `PROTO-0004`
- **Protocolo / Plataforma:** Google Identity (Credential Manager), Android Health Connect, Google Drive REST API v3, Storage Access Framework (`OpenDocumentTree`), `WorkManager` y Gemini REST API
- **Versión:** `1.5.0`
- **Estado:** `Approved`
- **Fecha:** `2027-01-01`
- **Módulos derivados:** `android/core/data`, `android/feature/workout-history`, `android/app`
- **Referencias:** [`CONST-0001`](../../constitution.md), [`ADR-0006`](../../architecture/adr/ADR-0006-optional-google-cloud-and-ai-integrations.md), [`CONT-AI-EXPORT-001`](../../contracts/ai-workout-export-v1.schema.json), [`CONT-GEMINI-001`](../../contracts/gemini-rowing-course-v1.schema.json), [`CHG-0002`](../../changes/CHG-0002-google-auth-3d-rowing-catalog-dashboard-and-ble-control.md), [`CHG-0006`](../../changes/CHG-0006-welcome-home-real-google-ai-and-3d-textures.md), [`CHG-0015`](../../changes/CHG-0015-hevy-plans-persistence-calendar-drive-icon-and-ux-polish.md), [`CHG-0022`](../../changes/CHG-0022-wave3-muscle-heatmap-readiness-body-trends-and-share-card.md), [`CHG-0023`](../../changes/CHG-0023-wave4-interactive-wearos-v2-autobackup-and-fit-export.md), [`CHG-0025`](../../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md), [`CHG-0039`](../../changes/CHG-0039-strength-ux-neural-voice-coach-analytics-health-and-gear.md)

---

## 1. Autenticación con cuenta de Google (Opcional / Opt-In)

- **Mecanismo secuencial (`CHG-0025`):** `CredentialManager` en `Dispatchers.Main` con `BuildConfig.GOOGLE_OAUTH_CLIENT_ID`, realizando intentos separados (nunca mezclados en un mismo `GetCredentialRequest`): (1) `GetGoogleIdOption(filterByAuthorizedAccounts = true)`, (2) `GetGoogleIdOption(filterByAuthorizedAccounts = false)`, (3) `GetSignInWithGoogleOption`.
- **Selector real del sistema y sin perfil falso:** Si `BuildConfig.GOOGLE_OAUTH_CLIENT_ID` está vacío o no existen credenciales OAuth en `CredentialManager`, la app abre el selector real de cuentas Google del sistema (`AccountManager.newChooseAccountIntent`) para vincular únicamente una cuenta real existente en el teléfono. FitBud **no** crea ni autentica cuentas ficticias (`local-google-dev` eliminado en `CHG-0015`) y muestra el motivo explícito en UI si falla o el usuario cancela.
- **Datos recuperados:** `accountId` (opaco en memoria/DB, nunca logueado en claro), `displayName` (resuelto vía `GoogleProfileNameResolver`: `displayName` → `givenName + familyName` → claim JWT `name` → prefijo email), `email`, `photoUrl`.
- **Persistencia local:** Se almacena en `UserPhysiologyProfileEntity` dentro de Room + SQLCipher (`FitBudDatabase`). Toda la funcionalidad offline de entrenamiento funciona sin iniciar sesión en Google.

---

## 2. Integración con Health Connect (Opt-In)

- **SDK:** `androidx.health.connect:connect-client`.
- **Permisos solicitados *just-in-time* (tolerancia parcial `CHG-0025`, bidireccional `CHG-0039`):**
  - Lectura: `READ_HEART_RATE`, `READ_RESTING_HEART_RATE`, `READ_HEART_RATE_VARIABILITY`, `READ_OXYGEN_SATURATION`, `READ_VO2_MAX`, `READ_ACTIVE_CALORIES_BURNED`, `READ_SLEEP`, `READ_WEIGHT`, `READ_HEIGHT`, `READ_BODY_FAT`. Cada tipo se consulta individualmente según los permisos efectivamente concedidos (`any`), sin bloquear el resto ante permisos parciales.
  - Escritura: `WRITE_EXERCISE`, `WRITE_DISTANCE`, `WRITE_TOTAL_CALORIES_BURNED`, `WRITE_ACTIVE_CALORIES_BURNED`, `WRITE_HEART_RATE`, `WRITE_POWER`, `WRITE_SPEED`, `WRITE_WEIGHT`, `WRITE_HEIGHT`, `WRITE_BODY_FAT`, `WRITE_RESTING_HEART_RATE`.
- **Publicación bidireccional de sesiones y vitales (`CHG-0039`):**
  - Al finalizar una sesión válida (`WorkoutSession`), FitBud publica según permisos concedidos `ExerciseSessionRecord` (con `segments: List<ExerciseSegment>` mapeados por `HealthExerciseSegmentMapper` y notas estructuradas), `HeartRateRecord(samples)`, `ActiveCaloriesBurnedRecord`, `TotalCaloriesBurnedRecord`, y en remo `DistanceRecord`, `PowerRecord` y `SpeedRecord`.
  - Al actualizar perfil fisiológico o importar mediciones corporales (`Hevy`), FitBud escribe `WeightRecord`, `HeightRecord`, `BodyFatRecord` y `RestingHeartRateRecord` según permisos concedidos.
- **Lecturas recientes e histórico de biomarcadores (`HealthConnectDailySnapshot`, `HealthBiomarkerHistory`, `CHG-0025` / `CHG-0039`):**
  - `restingHeartRateBpm: Int?` (ventana `7 d`, registro más reciente por `time`)
  - `latestHeartRateBpm: Int?` y `latestHeartRateAtUtcMillis: Long?` (ventana `24 h`, muestra más reciente por `time`)
  - `hrvRmssdMillis: Double?` (ventana `7 d`, registro más reciente por `time`)
  - `spo2Percent: Double?` y `vo2Max: Double?` (últimos registros disponibles)
  - `sleepDurationMinutes: Int?` y `sleepQualityLabel: String?` (`Óptimo`, `Bueno`, `Regular`, `Bajo`, ventana `36 h`)
  - `weightKg: Double?`, `heightCm: Double?`, `bodyFatPercent: Double?` (ventana `365 d`, registro más reciente por `time`, usados para hidratar campos vacíos de `UserPhysiologyProfile` vía `HealthProfileHydrator`)
  - `readBiomarkerHistory(lookbackDays = 365)` devuelve series temporales de FCR, VFC/HRV, SpO₂, sueño, VO₂ Máx y calorías activas filtrables en `Progreso → Cuerpo`.
  - `grantedPermissionCount: Int`
  - **Refresco automático:** al abrir la app, en `onResume`, al acceder a `Perfil` y cada `20 s` mientras `Perfil` permanece visible.
  - **Alimentación a Readiness (`CHG-0022`):** `HealthConnectDailySnapshot` alimenta el cálculo de `ReadinessSnapshot` (`DOM-0001` §8.5) junto con la carga aguda/crónica local de sesiones completadas.
- **Privacidad:** Ninguna constante vital ni dato biométrico crudo se escribe en `logcat` en builds de producción (`CONST-0001` §7.3).

---

## 3. Exportación y Copia de Seguridad (Google Drive + SAF Local)

FitBud soporta dos destinos complementarios de exportación JSON (`FitBudHistoryExportV1` / `FitBudAiWorkoutExportV1`) persistidos en [`AppPreferencesStore`](../../architecture/adr/ADR-0007-room-migrations-and-preferences-persistence.md):

1. **Google Drive REST API v3 (Opt-In):**
   - **Scope mínimo:** `https://www.googleapis.com/auth/drive.file` (acceso exclusivo a archivos creados por FitBud) vía `Identity.getAuthorizationClient`.
   - **Carpeta destino:** `FitBud/workouts/` (resuelta/creada vía `files.list` / `files.create`), con `driveFolderId` persistido en `AppPreferencesStore`.
   - **Nombre de archivo:** `fitbud_session_<yyyyMMdd_HHmmss>_<modality>.json` conforme al contrato [`ai-workout-export-v1.schema.json`](../../contracts/ai-workout-export-v1.schema.json).
   - **Cola offline:** Si no hay red o token activo, la exportación queda en `SyncOutboxEntity` con estado `PENDING` para reintento posterior desde `Historial / Perfil`.
2. **Storage Access Framework (`OpenDocumentTree`) y Backup Semanal (`WorkManager`, `CHG-0023`):**
   - El usuario puede seleccionar cualquier carpeta local o carpeta sincronizada por la app nativa de Google Drive / sistema en Android mediante `OpenDocumentTree`.
   - FitBud persiste el permiso URI (`takePersistableUriPermission`) y los metadatos `driveFolderUri` / `driveFolderName` en `AppPreferencesStore` para permitir backups locales en 1 toque y una **programación periódica semanal (`WorkManager`)** con restricciones `Constraints` (sin batería baja y almacenamiento suficiente).

---

## 4. Generación de cursos de remo con Gemini REST API (Opt-In sin PII)

- **Endpoint:** Gemini REST API (`gemini-2.5-flash`) autenticado con `BuildConfig.GEMINI_API_KEY` únicamente cuando el usuario solicita explícitamente generar un curso IA (`AiRowingCourseGenerator`).
- **Contrato de salida:** JSON estructurado conforme a [`gemini-rowing-course-v1.schema.json`](../../contracts/gemini-rowing-course-v1.schema.json) (`title`, `description`, `blocks[]` con `label`, `fraction`, `normalizedIntensity`, `minCadenceSpm`, `maxCadenceSpm`, `cueText`).
- **Política estricta anti-PII:** El *prompt* enviado a Gemini **nunca** incluye nombre real, correo electrónico, edad exacta, `accountId`, direcciones MAC ni métricas biométricas identificables; solo recibe objetivo de entrenamiento, duración/distancia y nivel subjetivo de esfuerzo.
- **Respaldo determinista local:** Si `GEMINI_API_KEY` no está configurada, el dispositivo está sin red o la respuesta JSON falla validación, `AiRowingCourseGenerator` devuelve un curso estructuralmente idéntico generado localmente mediante plantillas deterministas por objetivo.

---

## 5. Manejo de errores y degradación elegante

| Código / Condición | Origen | Comportamiento requerido |
| --- | --- | --- |
| `401 Unauthorized` | Drive API / OAuth | Invalidar token en caché, intentar refresco interactivo único o marcar trabajo en `SyncOutboxEntity` como `PENDING` sin pérdida de datos locales. |
| `403 Forbidden` | Drive API / Gemini API | Informar error tipado de cuota/permisos al usuario; si es Gemini, conmutar automáticamente a generador determinista local. |
| `429 Too Many Requests` | Drive API / Gemini API | Aplicar backoff exponencial; en Gemini activar fallback local inmediato si excede timeout de UI. |
| Sin red (`IOException` / Offline) | Drive / Gemini | Drive: encolar en `SyncOutboxEntity` (`PENDING`). Gemini: fallback determinista instantáneo. Health Connect: 100% on-device, sigue funcionando. |
| JSON malformado o suma de `fraction` inválida | Gemini API | Descartar payload remoto de forma segura y emitir plantilla local determinista válida. |

---

## 6. Criterios de aceptación (Given / When / Then)

- `CA-INT-01`: **Dado** un entorno sin `GOOGLE_OAUTH_CLIENT_ID`, **cuando** el usuario pulsa "Iniciar sesión con Google", **entonces** FitBud no crea ninguna cuenta sintética `local-google-dev` y mantiene todas las funciones offline operativas.
- `CA-INT-02`: **Dado** un directorio SAF seleccionado con `OpenDocumentTree` o Drive autenticado con `drive.file`, **cuando** el usuario exporta su historial, **entonces** se genera un JSON válido respecto a [`ai-workout-export-v1.schema.json`](../../contracts/ai-workout-export-v1.schema.json) (y el URI persiste en `AppPreferencesStore` tras reiniciar la app).
- `CA-INT-03`: **Dado** un dispositivo sin red o sin `GEMINI_API_KEY`, **cuando** el usuario solicita generar un curso de remo por objetivo, **entonces** obtiene en `< 500 ms` un curso válido con bloques normalizados desde el generador determinista local.
- `CA-INT-04`: **Dado** una petición activa a Gemini REST API, **cuando** se serializa el prompt saliente, **entonces** no contiene ningún campo PII (`email`, `displayName`, `accountId`, `birthYear`, MAC BLE).
