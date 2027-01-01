@file:Suppress("MagicNumber")

package com.fitbud.feature.rowingworkout

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import com.fitbud.core.domain.courses.SceneryTheme
import kotlin.math.PI
import kotlin.math.sin

private data class SceneryPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val mountainFar: Color,
    val shoreSilhouette: Color,
    val waterDeep: Color,
    val waterHighlight: Color,
    val isCitySkyline: Boolean = false,
)

@Composable
fun RowingSceneryCanvas(
    theme: SceneryTheme,
    scenerySpeedFactor: Double,
    modifier: Modifier = Modifier,
) {
    var scrollPhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(scenerySpeedFactor > 0.01) {
        if (scenerySpeedFactor <= 0.01) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSeconds = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = now
            scrollPhase = (scrollPhase + dtSeconds * scenerySpeedFactor.toFloat() * 0.65f) % 1000f
        }
    }

    val palette = remember(theme) { paletteForTheme(theme) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.56f

        drawRect(
            brush = Brush.verticalGradient(listOf(palette.skyTop, palette.skyBottom)),
            size = Size(w, horizonY),
        )
        drawHorizonSilhouette(w, horizonY, scrollPhase, palette)
        drawRect(
            brush = Brush.verticalGradient(listOf(palette.waterDeep, palette.waterHighlight)),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )
        drawWaterRipples(w, h, horizonY, scrollPhase, palette.waterHighlight)
        drawScullingBoatAndWake(w, h, horizonY, scrollPhase, scenerySpeedFactor > 0.01)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHorizonSilhouette(
    w: Float,
    horizonY: Float,
    scrollPhase: Float,
    palette: SceneryPalette,
) {
    val tileWidth = w * 0.5f
    val shift = -((scrollPhase * 90f) % tileWidth)
    if (palette.isCitySkyline) {
        val barWidth = tileWidth / 6f
        for (i in -1..14) {
            val x = shift + i * barWidth
            val bHeight = ((i * 37 % 5) + 2) * (horizonY * 0.09f)
            drawRect(
                color = palette.mountainFar,
                topLeft = Offset(x, horizonY - bHeight),
                size = Size(barWidth * 0.78f, bHeight),
            )
        }
    } else {
        val path =
            Path().apply {
                moveTo(0f, horizonY)
                for (i in -1..5) {
                    val baseX = shift + i * tileWidth
                    lineTo(baseX + tileWidth * 0.28f, horizonY * 0.42f)
                    lineTo(baseX + tileWidth * 0.62f, horizonY * 0.74f)
                    lineTo(baseX + tileWidth * 0.85f, horizonY * 0.50f)
                    lineTo(baseX + tileWidth, horizonY)
                }
                close()
            }
        drawPath(path = path, color = palette.mountainFar)
    }
    drawRect(
        color = palette.shoreSilhouette,
        topLeft = Offset(0f, horizonY - 6f),
        size = Size(w, 8f),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWaterRipples(
    w: Float,
    h: Float,
    horizonY: Float,
    scrollPhase: Float,
    highlight: Color,
) {
    val waterHeight = h - horizonY
    for (row in 0..7) {
        val y = horizonY + waterHeight * (0.12f + row * 0.11f)
        val spacing = w * 0.24f
        val offset = -((scrollPhase * (140f + row * 28f)) % spacing)
        for (col in -1..5) {
            val startX = offset + col * spacing
            drawLine(
                color = highlight.copy(alpha = 0.25f),
                start = Offset(startX, y),
                end = Offset(startX + spacing * 0.48f, y),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScullingBoatAndWake(
    w: Float,
    h: Float,
    horizonY: Float,
    scrollPhase: Float,
    isMoving: Boolean,
) {
    val boatY = horizonY + (h - horizonY) * 0.58f
    val bowX = w * 0.64f
    val sternX = w * 0.36f
    val wakeShift = if (isMoving) sin(scrollPhase * 2f * PI).toFloat() * 4f else 0f

    drawLine(
        color = Color.White.copy(alpha = 0.38f),
        start = Offset(sternX - w * 0.18f, boatY + 4f + wakeShift * 0.3f),
        end = Offset(sternX, boatY),
        strokeWidth = 5f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFF10B981),
        start = Offset(sternX, boatY),
        end = Offset(bowX, boatY - 2f),
        strokeWidth = 8f,
        cap = StrokeCap.Round,
    )
    val sweep = if (isMoving) sin(scrollPhase * 3.5f * PI).toFloat() * 14f else 0f
    drawLine(
        color = Color(0xFFF0F6FC),
        start = Offset((sternX + bowX) * 0.5f, boatY - 2f),
        end = Offset((sternX + bowX) * 0.5f - 12f + sweep, boatY + 18f),
        strokeWidth = 3f,
        cap = StrokeCap.Round,
    )
}

private fun paletteForTheme(theme: SceneryTheme): SceneryPalette =
    when (theme) {
        SceneryTheme.ALPINE_LAKE ->
            SceneryPalette(
                skyTop = Color(0xFF9AC0D8),
                skyBottom = Color(0xFFF4ECDA),
                mountainFar = Color(0xFFA9BAC4),
                shoreSilhouette = Color(0xFF6B8654),
                waterDeep = Color(0xFF1F6E79),
                waterHighlight = Color(0xFF65B3BA),
            )

        SceneryTheme.NORDIC_FJORD ->
            SceneryPalette(
                skyTop = Color(0xFF7CA2C2),
                skyBottom = Color(0xFFDCE8EF),
                mountainFar = Color(0xFF7B90A2),
                shoreSilhouette = Color(0xFF4F6B4E),
                waterDeep = Color(0xFF144257),
                waterHighlight = Color(0xFF437E94),
            )

        SceneryTheme.CITY_RIVER ->
            SceneryPalette(
                skyTop = Color(0xFF7695BA),
                skyBottom = Color(0xFFF0CEB6),
                mountainFar = Color(0xFFA79C9A),
                shoreSilhouette = Color(0xFF7C8469),
                waterDeep = Color(0xFF1C4F67),
                waterHighlight = Color(0xFF4D889C),
                isCitySkyline = true,
            )

        SceneryTheme.SUNSET_BAY ->
            SceneryPalette(
                skyTop = Color(0xFF7EA2CB),
                skyBottom = Color(0xFFF8CCA2),
                mountainFar = Color(0xFFC5825E),
                shoreSilhouette = Color(0xFFA66640),
                waterDeep = Color(0xFF1D625D),
                waterHighlight = Color(0xFF539F90),
            )
    }
