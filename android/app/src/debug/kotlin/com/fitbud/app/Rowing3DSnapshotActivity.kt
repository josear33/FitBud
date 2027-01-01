@file:Suppress("MagicNumber")

package com.fitbud.app

import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.fitbud.feature.rowingworkout.Rowing3DBiome
import com.fitbud.feature.rowingworkout.Rowing3DViewport
import com.fitbud.feature.rowingworkout.engine3d.DeterministicSnapshotConfig
import java.io.File
import java.io.FileOutputStream

/**
 * Debug-only full-screen activity for closed-loop Visual TDD captures on the Android emulator
 * (`CHG-0036` / `UI-0005 v5.2.0`). Never included in release builds.
 */
class Rowing3DSnapshotActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val biomeName = intent.getStringExtra("biome") ?: Rowing3DBiome.ALPINE_LAKE.name
        val biome = runCatching { Rowing3DBiome.valueOf(biomeName) }.getOrDefault(Rowing3DBiome.ALPINE_LAKE)
        val distanceMeters = intent.getFloatExtra("distanceMeters", 0f)
        val strokePhase = intent.getFloatExtra("strokePhase", 0.25f)
        val outName = intent.getStringExtra("outFile") ?: "actual_alpine.png"
        val recipeJson = readHotReloadRecipeJson()

        val snapshot =
            DeterministicSnapshotConfig(
                enabled = true,
                seed = 42L,
                distanceMeters = distanceMeters,
                strokePhase = strokePhase,
                hideHud = true,
                recipeOverrideJson = recipeJson,
            )
        setContent {
            Box(modifier = Modifier.fillMaxSize()) {
                Rowing3DViewport(
                    biome = biome,
                    speedFactor = 0f,
                    cadenceSpm = 24.0,
                    deterministicSnapshot = snapshot,
                )
            }
        }
        if (intent.getBooleanExtra("autoCapture", true)) {
            Handler(Looper.getMainLooper()).postDelayed({ captureAndFinish(outName) }, 2200L)
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun readHotReloadRecipeJson(): String? {
        val extDir = getExternalFilesDir(null) ?: return null
        val recipeFile = File(extDir, "alpine_rowing_recipe.json")
        return if (recipeFile.isFile) {
            runCatching { recipeFile.readText(Charsets.UTF_8) }.getOrNull()
        } else {
            null
        }
    }

    private fun captureAndFinish(outName: String) {
        val extDir = getExternalFilesDir(null) ?: return finish()
        val width = window.decorView.width.coerceAtLeast(1)
        val height = window.decorView.height.coerceAtLeast(1)
        val fullBmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            window,
            fullBmp,
            { result ->
                val target = Bitmap.createScaledBitmap(fullBmp, 1280, 640, true)
                val outFile = File(extDir, outName)
                FileOutputStream(outFile).use { target.compress(Bitmap.CompressFormat.PNG, 100, it) }
                File(extDir, "snapshot_done.txt").writeText("result=$result file=${outFile.name}")
                if (target !== fullBmp) target.recycle()
                fullBmp.recycle()
                if (intent.getBooleanExtra("finishAfter", false)) {
                    finish()
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }
}
