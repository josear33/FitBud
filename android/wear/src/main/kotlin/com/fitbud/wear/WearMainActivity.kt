package com.fitbud.wear

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Button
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
                WearInteractiveContent(
                    uiState = uiState,
                    onToggleTracking = {
                        triggerHaptic(WearHapticPattern.SESSION_TOGGLE)
                        if (uiState.isTracking) {
                            engine.stopTracking()
                        } else {
                            engine.startTracking("local-watch-session")
                        }
                    },
                    onSetDone = { triggerHaptic(WearHapticPattern.SET_DONE) },
                    onRestPlus15 = { triggerHaptic(WearHapticPattern.REST_PLUS_15) },
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerHaptic(pattern: WearHapticPattern) {
        val vibrator =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                getSystemService(Vibrator::class.java)
            } ?: return
        runCatching {
            val effect =
                when (pattern) {
                    WearHapticPattern.SESSION_TOGGLE ->
                        VibrationEffect.createOneShot(HAPTIC_SHORT_MS, VibrationEffect.DEFAULT_AMPLITUDE)
                    WearHapticPattern.SET_DONE ->
                        VibrationEffect.createWaveform(SET_DONE_WAVEFORM, -1)
                    WearHapticPattern.REST_PLUS_15 ->
                        VibrationEffect.createOneShot(HAPTIC_CONFIRM_MS, VibrationEffect.DEFAULT_AMPLITUDE)
                }
            vibrator.vibrate(effect)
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
        private const val HAPTIC_SHORT_MS = 45L
        private const val HAPTIC_CONFIRM_MS = 110L
        private val SET_DONE_WAVEFORM = longArrayOf(0L, 45L, 55L, 70L)
    }
}

private enum class WearHapticPattern {
    SESSION_TOGGLE,
    SET_DONE,
    REST_PLUS_15,
}

@Composable
private fun WearInteractiveContent(
    uiState: WearUiState,
    onToggleTracking: () -> Unit,
    onSetDone: () -> Unit,
    onRestPlus15: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val hrLabel = uiState.heartRateBpm?.let { "$it bpm" } ?: "-- bpm"
        Text(text = hrLabel, fontWeight = FontWeight.Bold)
        Text(text = if (uiState.isTracking) "Transmitiendo al teléfono" else "Listo para sesión")
        if (uiState.bufferedCount > 0) {
            Text(text = "Buffer: ${uiState.bufferedCount}")
        }
        Chip(
            onClick = onToggleTracking,
            label = { Text(text = if (uiState.isTracking) "Detener" else "Iniciar sesión") },
        )
        if (uiState.isTracking) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onSetDone) { Text("✓") }
                Button(onClick = onRestPlus15) { Text("+15") }
            }
        }
    }
}
