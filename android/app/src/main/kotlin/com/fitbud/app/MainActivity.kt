package com.fitbud.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.core.content.FileProvider
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.core.ui.theme.FitBudTheme
import com.fitbud.feature.devicediscovery.AppThemePreference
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

    private val healthPermissionsLauncher =
        registerForActivityResult(
            PermissionController.createRequestPermissionResultContract(),
        ) { _ ->
            liveRuntime.refreshHealthConnect()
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
        liveRuntime.refreshHealthConnect()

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
                        onRequestGoogleSignIn = {
                            liveRuntime.signInWithGoogle(this@MainActivity) { sender ->
                                driveAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }
                        },
                        onRequestSyncDrive = {
                            liveRuntime.syncHistoryToDrive(this@MainActivity) { sender ->
                                driveAuthLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            }
                        },
                        onRequestHealthConnectPermissions = {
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
                        },
                        onSendBleLogsEmail = ::sendBleLogsByEmail,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        liveRuntime.refreshPermissionsAndAdapter()
        liveRuntime.refreshHealthConnect()
    }

    private fun sendBleLogsByEmail() {
        val logFile = liveRuntime.getBleLogFile()
        if (!logFile.exists() || logFile.length() == 0L) {
            Toast.makeText(this, "Aún no hay logs BLE registrados.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", logFile)
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_SUBJECT, "FitBud - Logs de comunicación BLE")
                putExtra(Intent.EXTRA_TEXT, "Adjunto fichero de logs BLE en tiempo real.")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        runCatching {
            startActivity(Intent.createChooser(intent, "Enviar logs BLE por correo"))
        }.onFailure {
            val fallback = Intent(intent).apply { type = "text/plain" }
            runCatching {
                startActivity(Intent.createChooser(fallback, "Enviar logs BLE"))
            }.onFailure {
                Toast.makeText(this, "No hay app de correo disponible.", Toast.LENGTH_SHORT).show()
            }
        }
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
