# [TASK-0007] Google Auth, Health Connect Real, Constantes Vitales en Vivo y Audio Coach Jovial

- **ID:** `TASK-0007`
- **Spec origen:** [`CHG-0025`](../changes/CHG-0025-google-health-watch-vitals-and-upbeat-voice-coach.md), [`PROTO-0003`](../protocols/wearables/PROTO-0003-wearos-pixel-watch.md), [`PROTO-0004`](../protocols/health-platforms/PROTO-0004-google-auth-health-connect-drive.md), [`SPEC-0001`](../features/device-discovery/SPEC-0001-device-discovery.md), [`SPEC-0003`](../features/strength-workout/SPEC-0003-strength-workout.md)
- **Plan origen:** [`PLAN-0003`](../plans/PLAN-0003-wave3-muscle-heatmap-readiness-and-share-card.md)
- **Estado:** `Done`

---

## 1. Objetivo atómico

Implementar los 4 requisitos extra de `CHG-0025`: recuperación real de Google Sign-In y Health Connect (`READ_HEIGHT`/`READ_BODY_FAT` + ventanas ampliadas + hidratación de perfil), constantes vitales en vivo desde reloj Wear OS emparejado/conectado al abrir la app y `Perfil`, avisos `3-2-1` + frase motivacional corta en descansos de fuerza (entre series y entre ejercicios), y selector de 4 voces (`FEMALE`, `MALE`, `HUMANOID_ROBOT`, `GENDER_NEUTRAL`) con tono jovial/animado sintetizado vía PCM `AudioTrack`.

---

## 2. Archivos permitidos / alcance

### Archivos que se deben crear o modificar
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/audio/AudioCoachModels.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/audio/StrengthRestCueEngine.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/StrengthModels.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/strength/RestTimerReducer.kt`
- `android/core/domain/src/main/kotlin/com/fitbud/core/domain/analytics/HealthProfileHydrator.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/google/GoogleAuthManager.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/google/HealthConnectReader.kt`
- `android/core/data/src/main/kotlin/com/fitbud/core/data/preferences/PreferencesWave1Dtos.kt`
- `android/core/wearable/src/main/kotlin/com/fitbud/core/wearable/WearOsDataLayerBridge.kt`
- `android/wear/src/main/kotlin/com/fitbud/wear/WearTelemetryEngine.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryModels.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/DeviceDiscoveryStateHolder.kt`
- `android/feature/device-discovery/src/main/kotlin/com/fitbud/feature/devicediscovery/UserProfileScreen.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthSessionCoordinator.kt`
- `android/feature/strength-workout/src/main/kotlin/com/fitbud/feature/strengthworkout/StrengthWorkoutScreen.kt`
- `android/app/src/main/AndroidManifest.xml`
- `android/app/src/main/kotlin/com/fitbud/app/audio/UpbeatChimeSynthesizer.kt`
- `android/app/src/main/kotlin/com/fitbud/app/audio/AudioCueEngine.kt`
- `android/app/src/main/kotlin/com/fitbud/app/MainActivity.kt`
- `android/app/src/main/kotlin/com/fitbud/app/FitBudApp.kt`
- `android/app/src/main/kotlin/com/fitbud/app/runtime/FitBudLiveRuntime.kt`

### Fuera de alcance (no tocar)
- `android/feature/rowing-workout/engine3d/**`
- `specs/constitution.md` y ADRs con estado `Accepted`.

---

## 3. Criterios de terminado (Definition of Done)

- [x] `GoogleAuthManager` no mezcla opciones incompatibles en `CredentialManager` y nunca crea cuentas sintéticas.
- [x] `HealthConnectReader` lee `HeartRate`, `RestingHeartRate`, `HRV`, `Sleep`, `Weight`, `Height` y `BodyFat` tolerando permisos parciales y con ventanas ampliadas.
- [x] Constantes vitales del reloj Wear OS se propagan a `Perfil` aunque no haya sesión activa y se refrescan cada `20 s` mientras `Perfil` está visible.
- [x] `StrengthRestCueEngine` emite `3, 2, 1` y frases motivacionales cortas animadas (sin `"Hit me!"`) entre series y entre ejercicios.
- [x] 4 voces (`FEMALE`, `MALE`, `HUMANOID_ROBOT`, `GENDER_NEUTRAL`) con tono alegre/jovial y botón `"Probar voz"` en `Perfil`.
- [x] Tests unitarios pasando contra `verification/fixtures/domain-waves/voice-coach-and-vitals-vectors.json`.

---

## 4. Comandos y fixtures de verificación

- **Fixtures requeridos:** `verification/fixtures/domain-waves/voice-coach-and-vitals-vectors.json`
- **Comandos de verificación:**
  - `.\gradlew.bat ktlintFormat test ktlintCheck detekt :app:assembleDebug --no-daemon`
