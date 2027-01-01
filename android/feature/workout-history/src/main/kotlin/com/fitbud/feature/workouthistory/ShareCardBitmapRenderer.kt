@file:Suppress("MagicNumber")

package com.fitbud.feature.workouthistory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.fitbud.core.data.db.WorkoutSessionEntity
import com.fitbud.core.domain.model.MeasurementUnitSystem
import com.fitbud.core.domain.model.UnitConverters
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.ui.components.formatDurationSeconds
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Generates a local-first FitBud Meridian PNG workout summary card (`1080×1350`) with zero PII,
 * persisted strictly under `cacheDir/share_cards/` and exposed through [FileProvider].
 */
object ShareCardBitmapRenderer {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350
    private const val PNG_QUALITY = 95
    private val DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())

    fun renderToShareUri(
        context: Context,
        session: WorkoutSessionEntity,
        unitSystem: MeasurementUnitSystem = MeasurementUnitSystem.METRIC,
    ): Uri {
        val bitmap = renderBitmap(session, unitSystem)
        val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val file = File(dir, "fitbud_share_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
        }
        bitmap.recycle()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun renderBitmap(
        session: WorkoutSessionEntity,
        unitSystem: MeasurementUnitSystem,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackgroundAndFrame(canvas)
        drawHeader(canvas, session)
        drawMetricsGrid(canvas, session, unitSystem)
        drawDualSilhouetteBadge(canvas)
        drawFooter(canvas)
        return bitmap
    }

    private fun drawBackgroundAndFrame(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#E4DFD1"))
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11241E") }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8F5EC") }
        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11241E")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
        val shadowFrame = RectF(56f, 70f, CARD_WIDTH - 56f, CARD_HEIGHT - 42f)
        val frame = RectF(56f, 56f, CARD_WIDTH - 56f, CARD_HEIGHT - 56f)
        canvas.drawRoundRect(shadowFrame, 36f, 36f, shadowPaint)
        canvas.drawRoundRect(frame, 36f, 36f, cardPaint)
        canvas.drawRoundRect(frame, 36f, 36f, borderPaint)

        // Deep-Pine hero header band
        val headerBand = RectF(56f, 56f, CARD_WIDTH - 56f, 430f)
        val pinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11241E") }
        canvas.drawRoundRect(headerBand, 36f, 36f, pinePaint)
        canvas.drawRect(56f, 390f, CARD_WIDTH - 56f, 430f, pinePaint)
    }

    private fun drawHeader(
        canvas: Canvas,
        session: WorkoutSessionEntity,
    ) {
        val brandPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C9F23A")
                textSize = 36f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        canvas.drawText("FITBUD · RESUMEN DE SESIÓN", 108f, 152f, brandPaint)

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8F5EC")
                textSize = 66f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText(session.title.take(22), 108f, 258f, titlePaint)

        val dateLabel =
            DATE_FORMAT.format(
                Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(ZoneId.systemDefault()),
            )
        val isStrength = session.modality == WorkoutModality.STRENGTH.name
        val modalityLabel = if (isStrength) "FUERZA" else "REMO 3D"
        val badgeBg =
            Paint(
                Paint.ANTI_ALIAS_FLAG,
            ).apply { color = Color.parseColor(if (isStrength) "#FF521B" else "#158086") }
        val badgeRect = RectF(108f, 304f, 336f, 364f)
        canvas.drawRoundRect(badgeRect, 14f, 14f, badgeBg)

        val badgeText =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 30f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        canvas.drawText(modalityLabel, 142f, 345f, badgeText)

        val datePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A5B8B0")
                textSize = 32f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        canvas.drawText(dateLabel, 366f, 345f, datePaint)
    }

    private fun drawMetricsGrid(
        canvas: Canvas,
        session: WorkoutSessionEntity,
        unitSystem: MeasurementUnitSystem,
    ) {
        val duration = formatDurationSeconds(session.activeDurationMillis / 1000L)
        val volDisplay = UnitConverters.kgToDisplay(session.totalVolumeKg, unitSystem).roundToInt()
        val unitLabel = UnitConverters.weightUnitLabel(unitSystem)
        val distanceLabel = "${session.totalDistanceMeters.roundToInt()} m"
        val energyLabel = "${session.totalEnergyKcal.roundToInt()} kcal"
        val cells =
            listOf(
                "TIEMPO" to duration,
                "VOLUMEN" to "$volDisplay $unitLabel",
                "DISTANCIA" to distanceLabel,
                "ENERGÍA" to energyLabel,
            )
        val cellW = (CARD_WIDTH - 244f) / 2f
        val cellH = 190f
        cells.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = 108f + col * (cellW + 28f)
            val top = 486f + row * (cellH + 28f)
            val rect = RectF(left, top, left + cellW, top + cellH)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val stroke =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#11241E")
                    style = Paint.Style.STROKE
                    strokeWidth = 4f
                }
            canvas.drawRoundRect(rect, 22f, 22f, fill)
            canvas.drawRoundRect(rect, 22f, 22f, stroke)

            val lPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#55635D")
                    textSize = 26f
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                }
            val vPaint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#11241E")
                    textSize = 54f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            canvas.drawText(label, left + 30f, top + 62f, lPaint)
            canvas.drawText(value, left + 30f, top + 138f, vPaint)
        }
    }

    private fun drawDualSilhouetteBadge(canvas: Canvas) {
        val barRect = RectF(108f, 956f, CARD_WIDTH - 108f, 982f)
        val pushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF521B") }
        val pullPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#158086") }
        val stroke =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11241E")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        canvas.drawRoundRect(barRect, 12f, 12f, pullPaint)
        val pushRect = RectF(108f, 956f, 108f + (CARD_WIDTH - 216f) * 0.62f, 982f)
        canvas.drawRoundRect(pushRect, 12f, 12f, pushPaint)
        canvas.drawRoundRect(barRect, 12f, 12f, stroke)

        val capPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#55635D")
                textSize = 28f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        canvas.drawText("REGISTRO VERIFICADO · SIN DATOS PERSONALES", 108f, 1046f, capPaint)
    }

    private fun drawFooter(canvas: Canvas) {
        val footPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11241E")
                textSize = 34f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText("FITBUD · LOCAL-FIRST PERFORMANCE", 108f, 1218f, footPaint)
    }
}
