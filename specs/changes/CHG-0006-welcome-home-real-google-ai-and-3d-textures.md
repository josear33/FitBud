# [CHG-0006] Pantalla de bienvenida, Google/Health/Drive reales, IA y texturas 3D

- **ID:** `CHG-0006`
- **Estado:** `Approved`
- **Fecha:** `2026-12-05`
- **Specs afectadas:** `UI-0001`, `PROTO-0004`, `SPEC-0002`, `CHG-0002`, `CHG-0004` *(histórico, sustituido por `UI-0005`)*

---

## 1. Nueva pantalla principal de bienvenida (`Inicio`)

La primera pestaña de navegación (`Inicio`) se rediseña como un panel de bienvenida ligero y accionable:
1. **Saludo personalizado:** Muestra el saludo al usuario usando el nombre de su perfil local o cuenta de Google conectada, junto con el estado de conectividad BLE / Wear OS.
2. **Resumen ligero del mes en curso:** Calcula sobre las sesiones del mes calendario actual:
   - Número de sesiones completadas.
   - Minutos totales de entrenamiento.
   - Metros remados y volumen total de fuerza.
3. **Entrenamientos más frecuentes:** Lista hasta 4 rutinas o recorridos más repetidos en el historial del usuario (con contador de sesiones y botón rápido **Iniciar**). Si aún no hay historial suficiente, muestra accesos rápidos a planes guardados y un acceso directo a **Explorar** para ver el catálogo completo de planes, ejercicios y recorridos.
4. **Recomendación del día con IA en tiempo real:**
   - Genera una recomendación diaria personalizada teniendo en cuenta el perfil fisiológico del usuario (edad estimada, peso, FC reposo/máxima), las métricas de recuperación del día de Health Connect (sueño, HRV, FC en reposo) y el historial reciente.
   - **Motor Gemini REST:** Si `BuildConfig.GEMINI_API_KEY` está configurada y hay red, consulta la API de Gemini (`gemini-2.5-flash`) enviando exclusivamente contexto no-PII y los IDs del catálogo local para seleccionar o componer la sesión recomendada y su justificación.
   - **Respaldo local determinista:** Si no hay clave o conectividad, el motor local genera la recomendación y su motivo usando las mismas señales fisiológicas y de recuperación, indicando el origen (`IA Gemini` o `Motor perfil local`).

---

## 2. Login Google, Health Connect y Google Drive reales (`PROTO-0004`)

1. **Google Sign-In real:** `GoogleAuthManager` utiliza `CredentialManager` con `GetSignInWithGoogleOption` / `GetGoogleIdOption` alimentado por `BuildConfig.GOOGLE_OAUTH_CLIENT_ID` (leído desde `android/local.properties` o variables de entorno, sin secretos en el repositorio).
2. **OAuth 2.0 para Google Drive (`drive.file`):** `GoogleDriveOAuthManager` usa `Identity.getAuthorizationClient` (`play-services-auth`) para solicitar el scope `https://www.googleapis.com/auth/drive.file`, gestionando tanto la obtención silenciosa de `accessToken` como el flujo de consentimiento interactivo (`PendingIntent`) cuando sea necesario.
3. **Subida real a carpeta `FitBud/workouts/` en Drive:** `GoogleDriveSyncManager` localiza o crea las carpetas `FitBud` y `FitBud/workouts` mediante Drive API v3 (`files.list` / `files.create`) y sube el JSON `FitBudAiWorkoutExportV1` dentro de dicha carpeta. Mantiene cola local offline en `filesDir/drive_outbox` si no hay token o red.
4. **Health Connect bidireccional:** Además de leer FC, FC reposo, HRV, sueño y peso, `HealthConnectReader` (ahora cliente completo de lectura/escritura) publica las sesiones completadas (`ExerciseSessionRecord`, `DistanceRecord`, `TotalCaloriesBurnedRecord`) cuando los permisos de escritura están concedidos.

---

## 3. Texturas procedurales 3D y fondo irregular (`SPEC-0002` / histórico `CHG-0004` sustituido)

`Rowing3DViewport` evoluciona el renderizado OpenGL ES 2.0 añadiendo coordenadas UV (`aTexCoord`) y texturas `GL_TEXTURE_2D` generadas proceduralmente en memoria (`Bitmap` + `GLUtils.texImage2D`):
1. **Superficie del agua:** Textura tileable de ondas, espuma y cáusticas animadas con desplazamiento UV en el shader.
2. **Montañas:** Textura estratificada con vetas rocosas, vegetación alpina y gradiente de nieve.
3. **Piedra / roca:** Textura granular con grietas para acantilados, espigones y rocas de orilla.
4. **Edificios:** Textura de fachada arquitectónica con ventanales iluminados y bandas de hormigón/cristal para `URBAN_WATERFRONT`.
5. **Fondo irregular:** Cordilleras lejanas multi-octava asimétricas en el horizonte, crestas escalonadas y variación orgánica de alturas y profundidades en ambos márgenes del río o lago.
