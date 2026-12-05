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
import androidx.credentials.exceptions.GetCredentialException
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

@Singleton
class GoogleAuthManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val credentialManager = CredentialManager.create(context)

        suspend fun signIn(
            activityContext: Context,
            serverClientId: String,
        ): Result<GoogleAccountProfile> =
            withContext(Dispatchers.IO) {
                if (serverClientId.isNotBlank()) {
                    val credentialResult =
                        tryCredentialManager(activityContext, serverClientId)
                    if (credentialResult != null) {
                        return@withContext Result.success(credentialResult)
                    }
                }
                val fallbackReason =
                    if (serverClientId.isBlank()) {
                        "Falta GOOGLE_OAUTH_CLIENT_ID en local.properties (usando perfil local)"
                    } else {
                        "OAuth no disponible en este dispositivo (usando perfil local)"
                    }
                val deviceAccount = discoverDeviceGoogleAccount(fallbackReason)
                if (deviceAccount != null) {
                    Result.success(deviceAccount)
                } else {
                    Result.success(
                        GoogleAccountProfile(
                            accountId = "local-google-dev",
                            displayName = "Atleta FitBud",
                            email = "atleta.local@fitbud.app",
                            photoUrl = null,
                            isSignedIn = true,
                            isLocalFallback = true,
                            driveSyncEnabled = true,
                            driveSyncStatusMessage = fallbackReason,
                        ),
                    )
                }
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

        private suspend fun tryCredentialManager(
            activityContext: Context,
            serverClientId: String,
        ): GoogleAccountProfile? =
            try {
                val googleIdOption =
                    GetGoogleIdOption
                        .Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(serverClientId)
                        .build()
                val signInButtonOption =
                    GetSignInWithGoogleOption
                        .Builder(serverClientId)
                        .build()
                val request =
                    GetCredentialRequest
                        .Builder()
                        .addCredentialOption(googleIdOption)
                        .addCredentialOption(signInButtonOption)
                        .build()
                val response = credentialManager.getCredential(activityContext, request)
                val credential = response.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                    GoogleAccountProfile(
                        accountId = googleId.id,
                        displayName = googleId.displayName ?: googleId.id.substringBefore('@'),
                        email = googleId.id,
                        photoUrl = googleId.profilePictureUri?.toString(),
                        isSignedIn = true,
                        isLocalFallback = false,
                        driveSyncEnabled = true,
                        driveSyncStatusMessage = "Cuenta Google autenticada",
                    )
                } else {
                    null
                }
            } catch (_: GetCredentialException) {
                null
            }

        private fun discoverDeviceGoogleAccount(statusMessage: String): GoogleAccountProfile? =
            runCatching {
                val manager = AccountManager.get(context)
                val accounts = manager.getAccountsByType(GOOGLE_ACCOUNT_TYPE)
                val primary = accounts.firstOrNull() ?: return@runCatching null
                val nameGuess =
                    primary.name
                        .substringBefore('@')
                        .replace('.', ' ')
                        .split(' ')
                        .filter { it.isNotBlank() }
                        .joinToString(" ") { part ->
                            part.replaceFirstChar { ch -> ch.uppercase() }
                        }
                GoogleAccountProfile(
                    accountId = primary.name.hashCode().toUInt().toString(),
                    displayName = nameGuess.ifBlank { primary.name },
                    email = primary.name,
                    photoUrl = null,
                    isSignedIn = true,
                    isLocalFallback = true,
                    driveSyncEnabled = true,
                    driveSyncStatusMessage = statusMessage,
                )
            }.getOrNull()

        companion object {
            private const val GOOGLE_ACCOUNT_TYPE = "com.google"
            const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        }
    }
