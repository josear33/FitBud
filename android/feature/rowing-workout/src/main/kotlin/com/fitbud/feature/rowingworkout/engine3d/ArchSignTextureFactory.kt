@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.google.android.filament.Engine
import com.google.android.filament.Texture
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Synthesizes 3-plank rustic wooden milestone signboards (`KM 0.5`, `KM 1.0`, `KM 1.5`, ...)
 * suspended BELOW the portal crossbeam (`y = 3.60 m` under the `y = 4.82 m` beam) matching
 * the Alpine reference image (`CHG-0033` / `UI-0005 v5.0.0`).
 */
object ArchSignTextureFactory {
    private const val WIDTH = 512
    private const val HEIGHT = 176
    const val SIGN_CENTER_Y = 3.60f
    const val SIGN_HALF_WIDTH = 1.92f
    const val SIGN_HALF_HEIGHT = 0.54f

    fun createSignTexture(
        engine: Engine,
        labelText: String,
    ): Texture {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        drawThreePlankSignBitmap(Canvas(bitmap), labelText)
        return try {
            val buf = ByteBuffer.allocateDirect(bitmap.byteCount).order(ByteOrder.nativeOrder())
            bitmap.copyPixelsToBuffer(buf)
            buf.flip()
            val tex =
                Texture
                    .Builder()
                    .width(WIDTH)
                    .height(HEIGHT)
                    .levels(4)
                    .sampler(Texture.Sampler.SAMPLER_2D)
                    .format(Texture.InternalFormat.SRGB8_A8)
                    .build(engine)
            tex.setImage(engine, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
            tex.generateMipmaps(engine)
            tex
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawThreePlankSignBitmap(
        canvas: Canvas,
        labelText: String,
    ) {
        val plankColors =
            intArrayOf(
                Color.rgb(179, 136, 94),
                Color.rgb(168, 125, 84),
                Color.rgb(184, 141, 98),
            )
        val seamPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(86, 56, 33)
                style = Paint.Style.FILL
            }
        val grainPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 92, 58, 30)
                strokeWidth = 3f
            }
        val plankH = HEIGHT / 3f
        for (p in 0..2) {
            val top = p * plankH
            val plankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plankColors[p] }
            canvas.drawRect(RectF(0f, top, WIDTH.toFloat(), top + plankH), plankPaint)
            for (g in 1..3) {
                val gy = top + plankH * (g * 0.24f)
                canvas.drawLine(14f, gy, (WIDTH - 14).toFloat(), gy + (p - 1) * 2f, grainPaint)
            }
            if (p > 0) {
                canvas.drawRect(RectF(0f, top - 2.5f, WIDTH.toFloat(), top + 2.5f), seamPaint)
            }
        }
        drawCornerNotchesAndBolts(canvas, seamPaint)

        val bevelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 218, 178, 134)
                textSize = 82f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.04f
            }
        val textPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(58, 36, 22)
                textSize = 82f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.04f
            }
        val fm = textPaint.fontMetrics
        val baseline = HEIGHT * 0.5f - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(labelText, WIDTH * 0.5f, baseline + 2.5f, bevelPaint)
        canvas.drawText(labelText, WIDTH * 0.5f, baseline, textPaint)
    }

    private fun drawCornerNotchesAndBolts(
        canvas: Canvas,
        darkPaint: Paint,
    ) {
        val trimPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(112, 74, 45)
                style = Paint.Style.STROKE
                strokeWidth = 8f
            }
        canvas.drawRect(RectF(4f, 4f, (WIDTH - 4).toFloat(), (HEIGHT - 4).toFloat()), trimPaint)
        for (bx in floatArrayOf(112f, WIDTH - 112f)) {
            canvas.drawCircle(bx, 22f, 7f, darkPaint)
            canvas.drawCircle(bx, HEIGHT - 22f, 7f, darkPaint)
        }
    }

    fun buildSignboardMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder(32)
        val w = SIGN_HALF_WIDTH
        val h = SIGN_HALF_HEIGHT
        val yC = SIGN_CENTER_Y
        val zF = 0.11f
        val woodEdge = Rgb(0.46f, 0.31f, 0.19f)
        b.addFlatBox(Vec3(0f, yC, 0f), Vec3(w * 2f - 0.02f, h * 2f - 0.02f, 0.18f), woodEdge)
        // Front (+Z) and back (-Z) plank faces: Android Bitmap row 0 is TOP while GL V=0 is bottom,
        // so pass v0=1f (bottom vertices) and v1=0f (top vertices) to render text upright.
        b.addFlatQuad(
            p0 = Vec3(-w, yC - h, zF),
            p1 = Vec3(w, yC - h, zF),
            p2 = Vec3(w, yC + h, zF),
            p3 = Vec3(-w, yC + h, zF),
            rgb = Rgb(1f, 1f, 1f),
            v0 = 1f,
            v1 = 0f,
        )
        b.addFlatQuad(
            p0 = Vec3(w, yC - h, -zF),
            p1 = Vec3(-w, yC - h, -zF),
            p2 = Vec3(-w, yC + h, -zF),
            p3 = Vec3(w, yC + h, -zF),
            rgb = Rgb(1f, 1f, 1f),
            v0 = 1f,
            v1 = 0f,
        )
        return b.build()
    }
}
