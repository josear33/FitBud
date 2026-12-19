package com.fitbud.core.data.google

import android.accounts.AccountManager
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult

    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthResult

    data class Failed(val reason: String) : DriveAuthResult
}

sealed interface GoogleSignInOutcome {
    data class Success(val account: GoogleAccountProfile) : GoogleSignInOutcome

    data class NeedsSystemAccountPicker(val pickerIntent: Intent) : GoogleSignInOutcome

    data class Cancelled(val message: String) : GoogleSignInOutcome

    data class Failed(val message: String) : GoogleSignInOutcome
}

@Singleton
class GoogleAuthManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val credentialManager = CredentialManager.create(context)

        suspend fun signInWithOutcome(
            activityContext: Context,
            serverClientId: String,
        ): GoogleSignInOutcome =
            if (serverClientId.isNotBlank()) {
                executeSequentialCredentialFlow(activityContext, serverClientId)
            } else {
                GoogleSignInOutcome.NeedsSystemAccountPicker(buildSystemAccountPickerIntent())
            }

        suspend fun signIn(
            activityContext: Context,
            serverClientId: String,
        ): Result<GoogleAccountProfile> =
            when (val outcome = signInWithOutcome(activityContext, serverClientId)) {
                is GoogleSignInOutcome.Success -> Result.success(outcome.account)
                is GoogleSignInOutcome.Cancelled -> Result.failure(IllegalStateException(outcome.message))
                is GoogleSignInOutcome.Failed -> Result.failure(IllegalStateException(outcome.message))
                is GoogleSignInOutcome.NeedsSystemAccountPicker ->
                    Result.failure(
                        IllegalStateException("Selecciona tu cuenta de Google en el selector del sistema."),
                    )
            }

        fun buildSystemAccountPickerIntent(): Intent =
            AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf(GOOGLE_ACCOUNT_TYPE),
                null,
                null,
                null,
                null,
            )

        fun profileFromPickedAccount(email: String): GoogleAccountProfile {
            val cleanEmail = email.trim()
            val guessedName =
                cleanEmail
                    .substringBefore('@')
                    .replace('.', ' ')
                    .replace('_', ' ')
                    .split(' ')
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    .ifBlank { cleanEmail }
            return GoogleAccountProfile(
                accountId = cleanEmail.hashCode().toUInt().toString(),
                displayName = guessedName,
                email = cleanEmail,
                photoUrl = null,
                isSignedIn = true,
                isLocalFallback = true,
                driveSyncEnabled = true,
                driveSyncStatusMessage = "Cuenta Google del teléfono vinculada",
            )
        }

        suspend fun requestDriveAuthorization(activity: Activity): DriveAuthResult =
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { continuation ->
                    val request =
                        AuthorizationRequest
                            .builder()
                            .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                            .build()
                    Identity
                        .getAuthorizationClient(activity)
                        .authorize(request)
                        .addOnSuccessListener { result ->
                            val token = result.accessToken
                            val pending = result.pendingIntent
                            when {
                                result.hasResolution() && pending != null ->
                                    continuation.resume(DriveAuthResult.NeedsResolution(pending))
                                !token.isNullOrBlank() ->
                                    continuation.resume(DriveAuthResult.Authorized(token))
                                else ->
                                    continuation.resume(
                                        DriveAuthResult.Failed("Google Play Services no devolvió token de Drive."),
                                    )
                            }
                        }.addOnFailureListener { ex ->
                            continuation.resume(
                                DriveAuthResult.Failed(ex.message ?: "Error al autorizar Google Drive."),
                            )
                        }
                }
            }

        fun extractDriveTokenFromIntent(
            activity: Activity,
            data: Intent?,
        ): String? =
            runCatching {
                if (data == null) return@runCatching null
                Identity
                    .getAuthorizationClient(activity)
                    .getAuthorizationResultFromIntent(data)
                    .accessToken
            }.getOrNull()

        suspend fun signOut() {
            withContext(Dispatchers.IO) {
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            }
        }

        private suspend fun executeSequentialCredentialFlow(
            activityContext: Context,
            serverClientId: String,
        ): GoogleSignInOutcome =
            withContext(Dispatchers.Main) {
                val requests = buildCredentialRequests(serverClientId)
                var lastError: String? = null
                var sawNoCredential = false

                for (request in requests) {
                    when (val step = attemptCredentialRequest(activityContext, request)) {
                        is StepResult.Found -> return@withContext GoogleSignInOutcome.Success(step.account)
                        StepResult.Cancelled ->
                            return@withContext GoogleSignInOutcome.Cancelled(
                                "Inicio de sesión con Google cancelado.",
                            )
                        StepResult.NoCredential -> sawNoCredential = true
                        is StepResult.Error -> lastError = step.message
                    }
                }

                if (sawNoCredential) {
                    GoogleSignInOutcome.NeedsSystemAccountPicker(buildSystemAccountPickerIntent())
                } else {
                    GoogleSignInOutcome.Failed(
                        lastError ?: "No se pudo completar el inicio de sesión con Google.",
                    )
                }
            }

        private fun buildCredentialRequests(serverClientId: String): List<GetCredentialRequest> {
            val authorizedOnly =
                GetCredentialRequest
                    .Builder()
                    .addCredentialOption(
                        GetGoogleIdOption
                            .Builder()
                            .setFilterByAuthorizedAccounts(true)
                            .setServerClientId(serverClientId)
                            .build(),
                    ).build()
            val allGoogleAccounts =
                GetCredentialRequest
                    .Builder()
                    .addCredentialOption(
                        GetGoogleIdOption
                            .Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(serverClientId)
                            .build(),
                    ).build()
            val explicitSignIn =
                GetCredentialRequest
                    .Builder()
                    .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
                    .build()
            return listOf(authorizedOnly, allGoogleAccounts, explicitSignIn)
        }

        private suspend fun attemptCredentialRequest(
            activityContext: Context,
            request: GetCredentialRequest,
        ): StepResult =
            try {
                val response = credentialManager.getCredential(activityContext, request)
                val credential = response.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                    val resolvedName =
                        GoogleProfileNameResolver.resolveDisplayName(
                            displayName = googleId.displayName,
                            givenName = googleId.givenName,
                            familyName = googleId.familyName,
                            idToken = googleId.idToken,
                            email = googleId.id,
                        )
                    StepResult.Found(
                        GoogleAccountProfile(
                            accountId = googleId.id,
                            displayName = resolvedName,
                            email = googleId.id,
                            photoUrl = googleId.profilePictureUri?.toString(),
                            isSignedIn = true,
                            isLocalFallback = false,
                            driveSyncEnabled = true,
                            driveSyncStatusMessage = "Cuenta Google autenticada",
                        ),
                    )
                } else {
                    StepResult.Error("Credencial recibida no es de tipo Google ID.")
                }
            } catch (_: GetCredentialCancellationException) {
                StepResult.Cancelled
            } catch (_: NoCredentialException) {
                StepResult.NoCredential
            } catch (ex: GetCredentialException) {
                StepResult.Error(ex.message ?: "Error al recuperar credencial de Google.")
            }

        private sealed interface StepResult {
            data class Found(val account: GoogleAccountProfile) : StepResult

            data object Cancelled : StepResult

            data object NoCredential : StepResult

            data class Error(val message: String) : StepResult
        }

        companion object {
            private const val GOOGLE_ACCOUNT_TYPE = "com.google"
            const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        }
    }
