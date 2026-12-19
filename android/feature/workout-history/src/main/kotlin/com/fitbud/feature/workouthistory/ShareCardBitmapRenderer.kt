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
 * Generates a local-first Volt & Obsidian PNG workout summary card (`1080×1350`) with zero PII,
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
        drawFooter(canvas)
        return bitmap
    }

    private fun drawBackgroundAndFrame(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#0E1012"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#181C20") }
        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2D333B")
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        val frame = RectF(56f, 56f, CARD_WIDTH - 56f, CARD_HEIGHT - 56f)
        canvas.drawRoundRect(frame, 36f, 36f, cardPaint)
        canvas.drawRoundRect(frame, 36f, 36f, borderPaint)

        val voltBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4FF00") }
        canvas.drawRoundRect(RectF(108f, 118f, 320f, 132f), 8f, 8f, voltBar)
    }

    private fun drawHeader(
        canvas: Canvas,
        session: WorkoutSessionEntity,
    ) {
        val brandPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4FF00")
                textSize = 44f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText("FITBUD", 108f, 200f, brandPaint)

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F5F7")
                textSize = 68f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
        canvas.drawText(session.title.take(22), 108f, 310f, titlePaint)

        val dateLabel =
            DATE_FORMAT.format(
                Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(ZoneId.systemDefault()),
            )
        val modalityLabel = if (session.modality == WorkoutModality.STRENGTH.name) "FUERZA" else "REMO"
        val subPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00E5FF")
                textSize = 34f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText("$modalityLabel · $dateLabel", 108f, 370f, subPaint)
    }

    private fun drawMetricsGrid(
        canvas: Canvas,
        session: WorkoutSessionEntity,
        unitSystem: MeasurementUnitSystem,
    ) {
        val isStrength = session.modality == WorkoutModality.STRENGTH.name
        val duration = formatDurationSeconds(session.activeDurationMillis / 1000L)
        val wUnit = UnitConverters.weightUnitLabel(unitSystem)
        val primaryVal =
            if (isStrength) {
                "${UnitConverters.kgToDisplay(session.totalVolumeKg, unitSystem).roundToInt()} $wUnit"
            } else {
                "${session.totalDistanceMeters.roundToInt()} m"
            }
        val primaryLabel = if (isStrength) "VOLUMEN TOTAL" else "DISTANCIA TOTAL"
        val secondaryVal =
            if (isStrength) {
                "${session.totalSets} series · ${session.totalReps} reps"
            } else {
                "${session.averageHeartRateBpm ?: "--"} bpm media"
            }

        drawMetricTile(canvas, 108f, 460f, "DURACIÓN", duration)
        drawMetricTile(canvas, 560f, 460f, "CALORÍAS", "${session.totalEnergyKcal.roundToInt()} kcal")
        drawMetricTile(canvas, 108f, 700f, primaryLabel, primaryVal)
        drawMetricTile(canvas, 560f, 700f, "RESUMEN", secondaryVal)
    }

    private fun drawMetricTile(
        canvas: Canvas,
        left: Float,
        top: Float,
        label: String,
        value: String,
    ) {
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22272D") }
        canvas.drawRoundRect(RectF(left, top, left + 412f, top + 200f), 24f, 24f, tilePaint)
        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A0AD")
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        val valPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F5F7")
                textSize = 46f
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
        canvas.drawText(label, left + 28f, top + 62f, labelPaint)
        canvas.drawText(value.take(16), left + 28f, top + 138f, valPaint)
    }

    private fun drawFooter(canvas: Canvas) {
        val footerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A0AD")
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
        canvas.drawText("Generado localmente · Sin datos personales", 108f, CARD_HEIGHT - 120f, footerPaint)
    }
}
