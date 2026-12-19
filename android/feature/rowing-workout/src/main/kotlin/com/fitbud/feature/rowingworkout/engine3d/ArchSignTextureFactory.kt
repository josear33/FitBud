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
 * Synthesizes crisp wooden milestone plaque textures (`500 m`, `KM 1.0`, `KM 1.5`, ...)
 * via Android [Canvas] and uploads them as mipmapped `SRGB8_A8` textures for `arch_sign.filamat`.
 */
object ArchSignTextureFactory {
    private const val WIDTH = 512
    private const val HEIGHT = 160

    fun createSignTexture(
        engine: Engine,
        labelText: String,
    ): Texture {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(112, 71, 41)
                style = Paint.Style.FILL
            }
        val trimPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(74, 43, 22)
                style = Paint.Style.STROKE
                strokeWidth = 14f
            }
        val innerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(142, 92, 54)
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        val rect = RectF(6f, 6f, (WIDTH - 6).toFloat(), (HEIGHT - 6).toFloat())
        canvas.drawRoundRect(rect, 18f, 18f, bgPaint)
        canvas.drawRoundRect(rect, 18f, 18f, trimPaint)
        canvas.drawRoundRect(RectF(18f, 18f, (WIDTH - 18).toFloat(), (HEIGHT - 18).toFloat()), 10f, 10f, innerPaint)

        val textPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(252, 250, 245)
                textSize = 78f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(4f, 0f, 3f, Color.argb(140, 30, 15, 5))
            }
        val fm = textPaint.fontMetrics
        val baseline = HEIGHT * 0.5f - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(labelText, WIDTH * 0.5f, baseline, textPaint)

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

    fun buildSignboardMesh(): IndexedMeshData {
        val b = FlatLowPolyMeshBuilder()
        val w = 2.65f
        val h = 0.72f
        val yC = 6.95f
        val zF = 0.34f
        val wood = Rgb(0.44f, 0.28f, 0.16f)
        b.addFlatBox(Vec3(0f, yC, 0f), Vec3(w * 2f + 0.18f, h * 2f + 0.18f, 0.52f), wood)
        // Front face (+Z) and back face (-Z) mapped with clean signboard UVs
        b.addFlatQuad(
            Vec3(-w, yC - h, zF),
            Vec3(w, yC - h, zF),
            Vec3(w, yC + h, zF),
            Vec3(-w, yC + h, zF),
            Rgb(1f, 1f, 1f),
        )
        b.addFlatQuad(
            Vec3(w, yC - h, -zF),
            Vec3(-w, yC - h, -zF),
            Vec3(-w, yC + h, -zF),
            Vec3(w, yC + h, -zF),
            Rgb(1f, 1f, 1f),
        )
        return b.build()
    }
}
