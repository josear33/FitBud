package com.fitbud.app

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.fitbud.app.runtime.FitBudLiveRuntime
import com.fitbud.core.ui.theme.FitBudTheme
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        liveRuntime.refreshPermissionsAndAdapter()

        setContent {
            FitBudTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FitBudApp(
                        runtime = liveRuntime,
                        onRequestPermissions = ::requestFitBudPermissions,
                        onRequestExportJson = {
                            exportJsonLauncher.launch("fitbud_historial_${System.currentTimeMillis()}.json")
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        liveRuntime.refreshPermissionsAndAdapter()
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
