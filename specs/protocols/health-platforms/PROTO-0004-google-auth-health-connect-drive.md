# [PROTO-0004] Google Auth, Health Connect y Google Drive (AI Export)

- **ID:** `PROTO-0004`
- **Protocolo / Plataforma:** Google Identity (Credential Manager) + Android Health Connect + Google Drive REST API v3
- **Version:** `1.1.0`
- **Estado:** `Approved`
- **Módulos derivados:** `android/core/data`, `android/app`
- **Referencias:** `specs/constitution.md`, `CHG-0002`, `CHG-0006`

---

## 1. Autenticación con cuenta de Google (`#1`)

- **Mecanismo primario:** `CredentialManager` con `GetGoogleIdOption` / `GetSignInWithGoogleOption`.
- **Respaldo de desarrollo/emulador:** Cuando el dispositivo no disponga de OAuth Client ID configurado en `BuildConfig.GOOGLE_OAUTH_CLIENT_ID` o de Google Play Services, la app ofrece un modo de perfil local/emulado explícitamente etiquetado para no bloquear pruebas locales.
- **Datos recuperados:** `accountId` (opaco, sin loguear PII), `displayName`, `email`, `photoUrl`.
- **Persistencia local:** Se sincroniza con la tabla cifrada `UserProfileEntity` en Room + SQLCipher.

---

## 2. Integración con Health Connect (`#12`)

- **SDK:** `androidx.health.connect:connect-client`.
- **Permisos solicitados *just-in-time*:**
  - Lectura: `READ_HEART_RATE`, `READ_RESTING_HEART_RATE`, `READ_HEART_RATE_VARIABILITY`, `READ_SLEEP`, `READ_WEIGHT`
  - Escritura: `WRITE_EXERCISE`, `WRITE_DISTANCE`, `WRITE_TOTAL_CALORIES_BURNED`
- **Publicación de sesiones:** Al finalizar un entrenamiento de remo o fuerza, si los permisos de escritura están concedidos, FitBud publica `ExerciseSessionRecord`, `DistanceRecord` (en remo) y `TotalCaloriesBurnedRecord` en Health Connect.
- **Lecturas del día (`HealthConnectDailySnapshot`):**
  - `restingHeartRateBpm: Int?`
  - `latestHeartRateBpm: Int?`
  - `hrvRmssdMillis: Double?` (indicador de recuperación)
  - `sleepDurationMinutes: Int?`
  - `sleepQualityLabel: String?` (derivado de duración y etapas si existen: `Óptimo`, `Bueno`, `Regular`, `Bajo`)
- **Privacidad:** Ninguna constante vital se registra en `logcat` en builds de producción (`constitution.md` §7.3).

---

## 3. Exportación a Google Drive para Coach de IA (`#16`)

- **Scope:** `https://www.googleapis.com/auth/drive.file` (acceso limitado exclusivamente a archivos creados por FitBud), obtenido mediante `Identity.getAuthorizationClient`.
- **Carpeta destino:** `FitBud/workouts/` (resuelta/creada vía Drive API v3 `files.list` / `files.create`).
- **Formato de archivo (`FitBudAiWorkoutExportV1`):**
  - Nombre: `fitbud_session_<yyyyMMdd_HHmmss>_<modality>.json`
  - Contenido: metadatos de sesión, perfil resumido no-PII, series/ejercicios o bloques de remo, métricas agregadas (volumen, distancia, ritmo medio, potencia media, FC min/media/max, calorías) y bloque `aiInsightsContext` con contexto legible para herramientas de IA (p. ej. Google Health Coach).
- **Cola offline (Local-First):** Si no hay red o token activo, la exportación queda en estado `PENDING` y puede reintentarse manualmente desde `Perfil` o al recuperar conectividad.
