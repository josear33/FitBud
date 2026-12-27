@file:Suppress("MagicNumber")

package com.fitbud.feature.workouthistory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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
 * Generates a local-first Kinetic Ribbon PNG workout summary card (`1080×1350`) with zero PII,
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
        canvas.drawColor(Color.parseColor("#080D15"))
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#141D2C") }
        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3D94AED6")
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        val frame = RectF(56f, 56f, CARD_WIDTH - 56f, CARD_HEIGHT - 56f)
        canvas.drawRoundRect(frame, 36f, 36f, cardPaint)
        canvas.drawRoundRect(frame, 36f, 36f, borderPaint)

        val ribbonPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    LinearGradient(
                        108f,
                        118f,
                        420f,
                        118f,
                        intArrayOf(
                            Color.parseColor("#38E2C8"),
                            Color.parseColor("#8364FF"),
                            Color.parseColor("#FF6B42"),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRoundRect(RectF(108f, 118f, 420f, 132f), 8f, 8f, ribbonPaint)
    }

    private fun drawHeader(
        canvas: Canvas,
        session: WorkoutSessionEntity,
    ) {
        val brandPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38E2C8")
                textSize = 44f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText("FITBUD · KINETIC RIBBON", 108f, 200f, brandPaint)

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F6FB")
                textSize = 68f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText(session.title.take(22), 108f, 310f, titlePaint)

        val dateLabel =
            DATE_FORMAT.format(
                Instant.ofEpochMilli(session.startedAtUtcMillis).atZone(ZoneId.systemDefault()),
            )
        val modalityLabel = if (session.modality == WorkoutModality.STRENGTH.name) "FUERZA" else "REMO 3D"
        val subPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8364FF")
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

        drawMetricTile(canvas, MetricTileSpec(108f, 450f, "DURACIÓN", duration, "#38E2C8"))
        drawMetricTile(
            canvas,
            MetricTileSpec(560f, 450f, "CALORÍAS", "${session.totalEnergyKcal.roundToInt()} kcal", "#FF6B42"),
        )
        drawMetricTile(canvas, MetricTileSpec(108f, 680f, primaryLabel, primaryVal, "#8364FF"))
        drawMetricTile(canvas, MetricTileSpec(560f, 680f, "RESUMEN", secondaryVal, "#F3F6FB"))
    }

    private fun drawDualSilhouetteBadge(canvas: Canvas) {
        val box = RectF(108f, 920f, 972f, 1140f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B111E") }
        val borderPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3D38E2C8")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        canvas.drawRoundRect(box, 28f, 28f, bgPaint)
        canvas.drawRoundRect(box, 28f, 28f, borderPaint)

        drawMiniFigure(canvas, cx = 360f, baseTop = 955f, accentHex = "#FF6B42")
        drawMiniFigure(canvas, cx = 720f, baseTop = 955f, accentHex = "#8364FF")
        val captionPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8A9BB5")
                textSize = 22f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        canvas.drawText("ANTERIOR", 360f, 1118f, captionPaint)
        canvas.drawText("POSTERIOR", 720f, 1118f, captionPaint)
    }

    private fun drawMiniFigure(
        canvas: Canvas,
        cx: Float,
        baseTop: Float,
        accentHex: String,
    ) {
        val steelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B3E5B") }
        val hotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(accentHex) }
        val rimPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#578AC6F8")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        canvas.drawCircle(cx, baseTop + 18f, 16f, steelPaint)
        canvas.drawCircle(cx, baseTop + 18f, 16f, rimPaint)
        val torso = RectF(cx - 28f, baseTop + 42f, cx + 28f, baseTop + 104f)
        canvas.drawRoundRect(torso, 12f, 12f, steelPaint)
        canvas.drawRoundRect(RectF(cx - 22f, baseTop + 48f, cx + 22f, baseTop + 78f), 8f, 8f, hotPaint)
        canvas.drawRoundRect(RectF(cx - 22f, baseTop + 108f, cx - 4f, baseTop + 138f), 6f, 6f, steelPaint)
        canvas.drawRoundRect(RectF(cx + 4f, baseTop + 108f, cx + 22f, baseTop + 138f), 6f, 6f, steelPaint)
    }

    private data class MetricTileSpec(
        val left: Float,
        val top: Float,
        val label: String,
        val value: String,
        val accentHex: String,
    )

    private fun drawMetricTile(
        canvas: Canvas,
        spec: MetricTileSpec,
    ) {
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1B273B") }
        canvas.drawRoundRect(RectF(spec.left, spec.top, spec.left + 412f, spec.top + 196f), 24f, 24f, tilePaint)
        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8A9BB5")
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        val valPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(spec.accentHex)
                textSize = 46f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        canvas.drawText(spec.label, spec.left + 28f, spec.top + 60f, labelPaint)
        canvas.drawText(spec.value.take(16), spec.left + 28f, spec.top + 136f, valPaint)
    }

    private fun drawFooter(canvas: Canvas) {
        val footerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8A9BB5")
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
        canvas.drawText("Generado localmente · Sin datos personales", 108f, CARD_HEIGHT - 120f, footerPaint)
    }
}
