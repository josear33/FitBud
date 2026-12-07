package com.fitbud.core.data.google

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class FitBudAiWorkoutExportV1(
    val schemaVersion: String = "fitbud.ai.workout.v1",
    val exportedAtUtcMillis: Long,
    val accountDisplayName: String,
    val totalSessions: Int,
    val historyExportJson: String,
    val aiCoachPromptHint: String,
)

@Singleton
@Suppress("TooManyFunctions")
class GoogleDriveSyncManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val json =
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
            }

        @Volatile
        private var cachedAccessToken: String? = null

        fun setOAuthAccessToken(token: String?) {
            cachedAccessToken = token?.takeIf { it.isNotBlank() }
        }

        fun hasActiveToken(): Boolean = !cachedAccessToken.isNullOrBlank()

        suspend fun syncWorkoutHistory(
            account: GoogleAccountProfile,
            historyExportJson: String,
            sessionCount: Int,
            oauthAccessToken: String? = null,
            selectedTreeUri: String? = account.driveFolderUri,
            selectedFolderName: String? = account.driveFolderName,
        ): DriveSyncResult =
            withContext(Dispatchers.IO) {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "fitbud_session_$timestamp.json"
                val displayName = account.displayName.ifBlank { "Atleta FitBud" }
                val payload = buildExportPayload(displayName, sessionCount, historyExportJson)

                if (!selectedTreeUri.isNullOrBlank()) {
                    val safResult =
                        writeToSelectedDocumentTree(
                            treeUriString = selectedTreeUri,
                            folderDisplayName = selectedFolderName ?: "Google Drive",
                            fileName = fileName,
                            jsonPayload = payload,
                            sessionCount = sessionCount,
                        )
                    if (safResult.success) {
                        return@withContext safResult
                    }
                    val token = oauthAccessToken?.takeIf { it.isNotBlank() } ?: cachedAccessToken
                    if (token.isNullOrBlank()) {
                        return@withContext safResult
                    }
                }

                val effectiveToken = oauthAccessToken?.takeIf { it.isNotBlank() } ?: cachedAccessToken
                if (effectiveToken.isNullOrBlank()) {
                    return@withContext DriveSyncResult(
                        success = false,
                        message = "Selecciona una carpeta de Google Drive para subir tus entrenamientos.",
                    )
                }

                val targetFolderName = selectedFolderName?.takeIf { it.isNotBlank() } ?: WORKOUTS_FOLDER_NAME
                val folderId = resolveCustomFolderId(effectiveToken, targetFolderName)
                uploadMultipartToDrive(
                    accessToken = effectiveToken,
                    spec =
                        MultipartUploadSpec(
                            fileName = fileName,
                            folderLabel = targetFolderName,
                            jsonPayload = payload,
                            sessionCount = sessionCount,
                            parentFolderId = folderId,
                        ),
                )
            }

        private fun buildExportPayload(
            displayName: String,
            sessionCount: Int,
            historyExportJson: String,
        ): String =
            json.encodeToString(
                FitBudAiWorkoutExportV1(
                    exportedAtUtcMillis = System.currentTimeMillis(),
                    accountDisplayName = displayName,
                    totalSessions = sessionCount,
                    historyExportJson = historyExportJson,
                    aiCoachPromptHint =
                        "Analiza carga semanal, zonas de pulso, progresión de fuerza y " +
                            "eficiencia de palada en remo para generar recomendaciones personalizadas.",
                ),
            )

        private fun writeToSelectedDocumentTree(
            treeUriString: String,
            folderDisplayName: String,
            fileName: String,
            jsonPayload: String,
            sessionCount: Int,
        ): DriveSyncResult =
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val createdDocUri =
                    DocumentsContract.createDocument(
                        context.contentResolver,
                        parentDocUri,
                        "application/json",
                        fileName,
                    ) ?: return@runCatching DriveSyncResult(
                        success = false,
                        message = "No se pudo crear el archivo en la carpeta '$folderDisplayName'.",
                    )
                val written =
                    context.contentResolver.openOutputStream(createdDocUri)?.use { stream ->
                        stream.write(jsonPayload.toByteArray(Charsets.UTF_8))
                        true
                    } ?: false
                if (written) {
                    DriveSyncResult(
                        success = true,
                        uploadedCount = sessionCount,
                        fileName = fileName,
                        message = "Entrenamientos subidos a '$folderDisplayName/$fileName'.",
                    )
                } else {
                    DriveSyncResult(
                        success = false,
                        message = "Error al escribir en la carpeta '$folderDisplayName'.",
                    )
                }
            }.getOrElse { err ->
                DriveSyncResult(
                    success = false,
                    message =
                        "Permiso de carpeta expirado (${err.message ?: "error"}). " +
                            "Vuelve a seleccionarla.",
                )
            }

        private fun resolveCustomFolderId(
            accessToken: String,
            folderName: String,
        ): String? =
            runCatching {
                if (folderName == WORKOUTS_FOLDER_NAME || folderName == ROOT_FOLDER_NAME) {
                    val rootId =
                        findFolderId(accessToken, ROOT_FOLDER_NAME, null)
                            ?: createFolder(accessToken, ROOT_FOLDER_NAME, null)
                            ?: return@runCatching null
                    findFolderId(accessToken, WORKOUTS_FOLDER_NAME, rootId)
                        ?: createFolder(accessToken, WORKOUTS_FOLDER_NAME, rootId)
                } else {
                    findFolderId(accessToken, folderName, null)
                        ?: createFolder(accessToken, folderName, null)
                }
            }.getOrNull()

        private fun findFolderId(
            accessToken: String,
            name: String,
            parentId: String?,
        ): String? {
            val parentClause = if (parentId != null) " and '$parentId' in parents" else ""
            val query =
                "name='$name' and mimeType='$FOLDER_MIME' and trashed=false$parentClause"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("$DRIVE_FILES_ENDPOINT?q=$encoded&fields=files(id,name)&pageSize=1")
            val conn =
                (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
            var folderId: String? = null
            if (conn.responseCode in HTTP_OK_START..HTTP_OK_END) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val files = json.parseToJsonElement(body).jsonObject["files"]?.jsonArray
                folderId = files?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content
            }
            return folderId
        }

        private fun createFolder(
            accessToken: String,
            name: String,
            parentId: String?,
        ): String? {
            val parentsPart = if (parentId != null) ""","parents":["$parentId"]""" else ""
            val payload = """{"name":"$name","mimeType":"$FOLDER_MIME"$parentsPart}"""
            val conn =
                (URL(DRIVE_FILES_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in HTTP_OK_START..HTTP_OK_END) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content
        }

        private class MultipartUploadSpec(
            val fileName: String,
            val folderLabel: String,
            val jsonPayload: String,
            val sessionCount: Int,
            val parentFolderId: String?,
        )

        private fun uploadMultipartToDrive(
            accessToken: String,
            spec: MultipartUploadSpec,
        ): DriveSyncResult {
            val boundary = "fitbud_${System.currentTimeMillis()}"
            val parentsPart =
                if (spec.parentFolderId != null) ""","parents":["${spec.parentFolderId}"]""" else ""
            val metadata = """{"name":"${spec.fileName}","mimeType":"application/json"$parentsPart}"""
            val body =
                buildString {
                    append("--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata)
                    append("\r\n--$boundary\r\n")
                    append("Content-Type: application/json\r\n\r\n")
                    append(spec.jsonPayload)
                    append("\r\n--$boundary--\r\n")
                }

            return try {
                val url = URL(DRIVE_UPLOAD_ENDPOINT)
                val conn =
                    (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = TIMEOUT_MS
                        readTimeout = TIMEOUT_MS
                        setRequestProperty("Authorization", "Bearer $accessToken")
                        setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                    }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code in HTTP_OK_START..HTTP_OK_END) {
                    DriveSyncResult(
                        success = true,
                        uploadedCount = spec.sessionCount,
                        fileName = spec.fileName,
                        message = "Sincronizado en Google Drive (${spec.folderLabel}/${spec.fileName})",
                    )
                } else {
                    DriveSyncResult(
                        success = false,
                        fileName = spec.fileName,
                        message = "Error de Drive HTTP $code al subir ${spec.fileName}",
                    )
                }
            } catch (ex: IOException) {
                DriveSyncResult(
                    success = false,
                    fileName = spec.fileName,
                    message = "Sin conexión a Google Drive (${ex.message ?: "red"}).",
                )
            }
        }

        companion object {
            private const val DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
            private const val DRIVE_UPLOAD_ENDPOINT =
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
            private const val ROOT_FOLDER_NAME = "FitBud"
            private const val WORKOUTS_FOLDER_NAME = "workouts"
            private const val FOLDER_MIME = "application/vnd.google-apps.folder"
            private const val TIMEOUT_MS = 10_000
            private const val HTTP_OK_START = 200
            private const val HTTP_OK_END = 299
        }
    }
