package com.fitbud.app

import android.Manifest
import android.accounts.AccountManager
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.feature.devicediscovery.AppThemePreference
import com.fitbud.feature.workouthistory.ShareCardBitmapRenderer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var liveRuntime: FitBudLiveRuntime

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val permanentlyDenied =
                results.entries.any { (perm, granted) ->
                    !granted && !shouldShowRequestPermissionRationale(perm)
                }
            liveRuntime.refreshPermissionsAndAdapter(permanentlyDenied = permanentlyDenied)
        }

    private val exportJsonLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri != null) {
                writeHistoryExportToUri(uri)
            }
        }

    private val importHevyCsvLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                readAndImportHevyCsv(uri)
            }
        }

    private val healthPermissionsLauncher =
        registerForActivityResult(
            PermissionController.createRequestPermissionResultContract(),
        ) { _ ->
            liveRuntime.refreshLiveVitals(userInitiated = true)
        }

    private val googleAccountPickerLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                if (!email.isNullOrBlank()) {
                    liveRuntime.handlePickedGoogleAccount(this@MainActivity, email) { sender ->
                        driveAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    }
                }
            }
        }

    private var pendingDriveSyncAfterFolderPick = false

    private val selectDriveFolderLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            val syncAfter = pendingDriveSyncAfterFolderPick
            pendingDriveSyncAfterFolderPick = false
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
                val folderName = resolveTreeDisplayName(contentResolver, uri)
                liveRuntime.setSelectedDriveFolder(uri, folderName, syncNow = syncAfter)
            }
        }

    private val driveAuthLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                liveRuntime.handleDriveAuthIntentResult(this@MainActivity, result.data)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        liveRuntime.refreshPermissionsAndAdapter()
        liveRuntime.refreshLiveVitals()

        setContent {
            val keepScreenOn by liveRuntime.hasActiveWorkout.collectAsState()
            val deviceState by liveRuntime.deviceDiscovery.uiState.collectAsState()
            val isDark =
                when (deviceState.themePreference) {
                    AppThemePreference.DARK -> true
                    AppThemePreference.LIGHT -> false
                    AppThemePreference.SYSTEM -> isSystemInDarkTheme()
                }
            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            FitBudTheme(darkTheme = isDark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FitBudApp(
                        runtime = liveRuntime,
                        onRequestPermissions = ::requestFitBudPermissions,
                        onRequestExportJson = {
                            exportJsonLauncher.launch("fitbud_historial_${System.currentTimeMillis()}.json")
                        },
                        onRequestImportHevyCsv = ::launchHevyCsvPicker,
                        onRequestGoogleSignIn = ::launchGoogleSignIn,
                        onRequestSyncDrive = {
                            liveRuntime.syncHistoryToDrive(
                                activity = this@MainActivity,
                                onDriveResolutionNeeded = { sender ->
                                    driveAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                },
                                onNeedDriveFolderPicker = {
                                    pendingDriveSyncAfterFolderPick = true
                                    selectDriveFolderLauncher.launch(null)
                                },
                            )
                        },
                        onRequestSelectDriveFolder = {
                            pendingDriveSyncAfterFolderPick = false
                            selectDriveFolderLauncher.launch(null)
                        },
                        onRequestHealthConnectPermissions = ::requestHealthConnectPermissions,
                        onShareSession = ::shareWorkoutSession,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        liveRuntime.refreshPermissionsAndAdapter()
        liveRuntime.refreshLiveVitals()
    }

    override fun onStop() {
        super.onStop()
        liveRuntime.persistStateOnExit()
    }

    private fun writeHistoryExportToUri(uri: Uri) {
        lifecycleScope.launch {
            val json = liveRuntime.exportHistoryJson()
            val saved =
                withContext(Dispatchers.IO) {
                    try {
                        contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                            true
                        } ?: false
                    } catch (_: IOException) {
                        false
                    }
                }
            val message = if (saved) "Historial exportado en JSON" else "Error al exportar el historial"
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun readAndImportHevyCsv(uri: Uri) {
        lifecycleScope.launch {
            val csvText =
                withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
            if (csvText.isNullOrBlank()) {
                liveRuntime.notifyHevyReadError("No se pudo leer el archivo CSV.")
            } else {
                liveRuntime.importHevyCsv(csvText)
            }
        }
    }

    private fun launchHevyCsvPicker() {
        importHevyCsvLauncher.launch(
            arrayOf(
                "text/*",
                "application/csv",
                "application/vnd.ms-excel",
                "application/octet-stream",
                "*/*",
            ),
        )
    }

    private fun launchGoogleSignIn() {
        liveRuntime.signInWithGoogle(
            activity = this@MainActivity,
            onDriveResolutionNeeded = { sender ->
                driveAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
            },
            onNeedSystemAccountPicker = { pickerIntent ->
                googleAccountPickerLauncher.launch(pickerIntent)
            },
        )
    }

    private fun shareWorkoutSession(session: WorkoutSessionEntity) {
        lifecycleScope.launch {
            val unitSystem = liveRuntime.deviceDiscovery.uiState.value.profile.unitSystem
            val shareUri =
                withContext(Dispatchers.IO) {
                    runCatching {
                        ShareCardBitmapRenderer.renderToShareUri(
                            context = this@MainActivity,
                            session = session,
                            unitSystem = unitSystem,
                        )
                    }.getOrNull()
                }
            if (shareUri == null) {
                Toast.makeText(this@MainActivity, "No se pudo generar la tarjeta", Toast.LENGTH_SHORT).show()
            } else {
                val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                startActivity(Intent.createChooser(shareIntent, "Compartir entreno"))
            }
        }
    }

    private fun requestHealthConnectPermissions() {
        if (liveRuntime.isHealthConnectAvailable()) {
            healthPermissionsLauncher.launch(liveRuntime.healthConnectRequiredPermissions())
        } else {
            Toast
                .makeText(
                    this@MainActivity,
                    "Health Connect no disponible en este dispositivo",
                    Toast.LENGTH_SHORT,
                ).show()
        }
    }

    private fun requestFitBudPermissions() {
        val permissions =
            buildList {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        permissionLauncher.launch(permissions.toTypedArray())
    }
}

private fun resolveTreeDisplayName(
    contentResolver: ContentResolver,
    treeUri: Uri,
): String {
    val docId = DocumentsContract.getTreeDocumentId(treeUri)
    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    val displayName =
        runCatching {
            contentResolver
                .query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    return displayName?.takeIf { it.isNotBlank() }
        ?: docId.substringAfterLast(':').ifBlank { "Google Drive" }
}
