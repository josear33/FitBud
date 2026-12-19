# [CHG-0025] Google Auth, Health Connect Real, Constantes Vitales en Vivo y Audio Coach Jovial con 4 Voces

- **ID:** `CHG-0025`
- **Estado:** `Approved`
- **Fecha:** `2026-12-19`
- **Specs afectadas:** [`DOM-0003`](../domain/training-programs-and-strength-model.md) (`v1.3.0`), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md) (`v2.1.0`), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md) (`v1.4.0`), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md) (`v2.2.0`), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md) (`v2.2.0`), [`SPEC-0004`](../features/workout-history/SPEC-0004-unified-history-and-analytics.md) (`v2.2.0`), [`UI-0001`](../ui/navigation-and-design-system.md) (`v2.2.0`), [`PLAN-0003`](../plans/PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md)

---

## 1. Contexto y objetivo

Resolver cuatro problemas y mejoras detectadas por el usuario en paralelo a la entrega de la Ola 3 (`CHG-0022`):
1. El inicio de sesión con Google y la recuperación de datos de perfil/Health Connect fallaban silenciosamente al combinar opciones incompatibles en `CredentialManager`, ejecutar el diálogo fuera de `Dispatchers.Main` y limitar Health Connect a registros del día actual sin leer peso, altura ni % grasa.
2. Al abrir la app y entrar en `Perfil` con un reloj Wear OS conectado (p. ej. Pixel Watch 4) y Health Connect vinculado, las constantes vitales no se actualizaban automáticamente en vivo.
3. El Audio Coach no guiaba el final de descanso en sesiones de fuerza ni entre series ni entre ejercicios con cuenta atrás `3, 2, 1` y frase motivacional corta.
4. El tono del Audio Coach resultaba apagado/triste y no permitía elegir personalidad vocal (`Hombre`, `Mujer`, `Robot humanoide`, `Asexuado / Neutro`).

---

## 2. Resumen del cambio

1. **Google Sign-In y recuperación real de datos (`PROTO-0004` `v1.4.0`, `SPEC-0001` `v2.2.0`):**
   - `CredentialManager` ejecuta intentos secuenciales separados (`GetGoogleIdOption` autorizados → `GetGoogleIdOption` todos → `GetSignInWithGoogleOption`) en `Dispatchers.Main`, nunca mezclándolos en una misma petición.
   - Si `BuildConfig.GOOGLE_OAUTH_CLIENT_ID` está vacío o no existen credenciales OAuth en `CredentialManager`, ofrece el selector real de cuentas Google del sistema (`AccountManager.newChooseAccountIntent`) — prohibiendo cuentas sintéticas `local-google-dev`.
   - Extracción robusta de `displayName` vía `GoogleProfileNameResolver`: `displayName` → `givenName + familyName` → claim JWT `name`/`given_name`+`family_name` → prefijo del correo.
   - Feedback explícito (`AutoDismissNotificationModal`) tanto en éxito como en error.
   - Health Connect añade `READ_HEIGHT` y `READ_BODY_FAT`, acepta permisos parciales sin bloquear el resto (`any`), amplía ventanas (`24 h` FC, `7 d` FC reposo/HRV, `36 h` sueño, `365 d` peso/altura/% grasa) ordenando por timestamp, e hidrata `UserPhysiologyProfile` vía `HealthProfileHydrator`.
2. **Constantes vitales en vivo con reloj Wear OS + Health Connect (`PROTO-0003` `v2.1.0`, `SPEC-0001` `v2.2.0`):**
   - `WearDiscoverySnapshot` expone `pairedWatchName` incluso si la app compañera no está abierta en el reloj.
   - En `WearTelemetryEngine`, un `PING` reenvía el último pulso disponible o realiza una lectura pasiva puntual de `MeasureClient` (`HEART_RATE_BPM`, timeout `8 s`).
   - El runtime propaga siempre la FC en vivo del reloj a `Perfil` aunque no haya entrenamiento activo, refresca vitales al iniciar, en `onResume`, al abrir `Perfil` y cada `20 s` mientras `Perfil` permanece visible, etiquetando la fuente (`"En vivo · Reloj"` vs `"Health Connect"`).
3. **Audio Coach de fuerza entre series y entre ejercicios (`DOM-0003` `v1.3.0`, `SPEC-0003` `v2.2.0`):**
   - `RestTimerState.Running` y `RestTimerState.Finished` incorporan `restKind: RestTimerKind` (`BETWEEN_SETS` | `BETWEEN_EXERCISES`).
   - Al completar la última serie de un ejercicio habiendo otro pendiente, se dispara descanso `BETWEEN_EXERCISES`.
   - `StrengthRestCueEngine` emite `COUNTDOWN_3_2_1` (`"Tres"`, `"Dos"`, `"Uno"`) y al finalizar emite `REST_FINISHED` con frases motivacionales cortas y variadas en español (sin `"Hit me!"`), diferenciando entre siguiente serie y siguiente ejercicio.
4. **4 Personas de voz y tono animado/jovial (`DOM-0003` `v1.3.0`, `SPEC-0001` `v2.2.0`, `UI-0001` `v2.2.0`):**
   - Nuevo enum `AudioCoachVoicePersona` (`FEMALE`, `MALE`, `HUMANOID_ROBOT`, `GENDER_NEUTRAL`) y bandera `energeticTone: Boolean = true` en `AudioCoachPreferences`, persistidos en `AppPreferencesStore`.
   - Selector de 4 voces y botón `"Probar voz"` en `Perfil`.
   - `UpbeatChimeSynthesizer` reemplaza los pitidos planos `ToneGenerator` por arpegios y acordes ascendentes sintetizados en PCM `16-bit` (`AudioTrack`) con armónicos diferenciados para cada persona.

---

## 3. Criterios de verificación (`Given / When / Then`)

- **CA-CHG-01 (Google Name Resolver y ausencia de cuentas sintéticas):**
  - **Given** una credencial Google con `displayName = null` pero claim JWT `"name": "Ana López"`,
  - **When** `GoogleProfileNameResolver` resuelve el nombre visible,
  - **Then** devuelve `"Ana López"` sin registrar secretos ni crear cuentas falsas.
- **CA-CHG-02 (Hidratación Health Connect y fusión en vivo):**
  - **Given** una lectura de FC en vivo del reloj hace `< 120 s` (`72 bpm`) y una lectura de Health Connect (`64 bpm`) con `weightKg = 78.5`,
  - **When** `HealthProfileHydrator` fusiona vitales e hidrata un perfil con peso vacío,
  - **Then** selecciona `72 bpm` con `isLiveFromWatch = true` y rellena `weightKg = 78.5` sin sobrescribir campos manuales existentes cuando `overwriteExisting = false`.
- **CA-CHG-03 (Cuenta atrás y motivación en fuerza sin "Hit me!"):**
  - **Given** un descanso `BETWEEN_SETS` o `BETWEEN_EXERCISES` llegando a `3, 2, 1, 0`,
  - **When** `StrengthRestCueEngine` evalúa cada segundo,
  - **Then** emite `"Tres"`, `"Dos"`, `"Uno"` y una frase motivacional corta y animada en español que nunca contiene `"Hit me!"`.
- **CA-CHG-04 (4 Voces joviales persistidas):**
  - **Given** cada valor de `AudioCoachVoicePersona` (`FEMALE`, `MALE`, `HUMANOID_ROBOT`, `GENDER_NEUTRAL`),
  - **When** se consulta su `acousticProfile(energetic = true)` y se serializa en `PreferencesWave1Dtos`,
  - **Then** cada persona tiene `speechRate >= 1.04`, parámetros acústicos distintos y round-trip exacto.
