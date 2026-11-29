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
                skyTop = Color(0xFF112031),
                skyBottom = Color(0xFF28527A),
                mountainFar = Color(0xFF1C354D),
                shoreSilhouette = Color(0xFF0E212E),
                waterDeep = Color(0xFF0C2A3B),
                waterHighlight = Color(0xFF2C6B82),
            )

        SceneryTheme.NORDIC_FJORD ->
            SceneryPalette(
                skyTop = Color(0xFF0F172A),
                skyBottom = Color(0xFF164E63),
                mountainFar = Color(0xFF1E293B),
                shoreSilhouette = Color(0xFF0A141D),
                waterDeep = Color(0xFF082F49),
                waterHighlight = Color(0xFF14B8A6),
            )

        SceneryTheme.CITY_RIVER ->
            SceneryPalette(
                skyTop = Color(0xFF090D16),
                skyBottom = Color(0xFF1F2937),
                mountainFar = Color(0xFF111827),
                shoreSilhouette = Color(0xFF06080F),
                waterDeep = Color(0xFF0F172A),
                waterHighlight = Color(0xFF38BDF8),
                isCitySkyline = true,
            )

        SceneryTheme.SUNSET_BAY ->
            SceneryPalette(
                skyTop = Color(0xFF2E1035),
                skyBottom = Color(0xFF9A3412),
                mountainFar = Color(0xFF431426),
                shoreSilhouette = Color(0xFF1F0D18),
                waterDeep = Color(0xFF1E1B4B),
                waterHighlight = Color(0xFFF59E0B),
            )
    }
