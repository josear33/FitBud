package com.fitbud.wear

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text

class WearMainActivity : ComponentActivity() {
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWearPermissions()
        val engine = WearTelemetryEngine.getInstance(applicationContext)

        setContent {
            val uiState by engine.uiState.collectAsState()
            MaterialTheme {
                Column(
                    modifier = Modifier.fillMaxSize().padding(PADDING_DP.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val hrLabel = uiState.heartRateBpm?.let { "$it bpm" } ?: "-- bpm"
                    Text(text = hrLabel, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (uiState.isTracking) "Transmitiendo al teléfono" else "Listo para sesión",
                    )
                    if (uiState.bufferedCount > 0) {
                        Text(text = "Buffer: ${uiState.bufferedCount}")
                    }
                    Chip(
                        onClick = {
                            if (uiState.isTracking) {
                                engine.stopTracking()
                            } else {
                                engine.startTracking("local-watch-session")
                            }
                        },
                        label = {
                            Text(text = if (uiState.isTracking) "Detener" else "Iniciar sesión")
                        },
                    )
                }
            }
        }
    }

    private fun requestWearPermissions() {
        val perms =
            buildList {
                add(Manifest.permission.BODY_SENSORS)
                add(Manifest.permission.ACTIVITY_RECOGNITION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        permissionLauncher.launch(perms.toTypedArray())
    }

    companion object {
        private const val PADDING_DP = 12
    }
}
