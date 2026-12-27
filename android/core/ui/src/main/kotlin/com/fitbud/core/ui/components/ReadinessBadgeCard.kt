@file:Suppress("MagicNumber")

package com.fitbud.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.analytics.ReadinessLevel
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class OrbPalette(
    val mint: Color,
    val cyan: Color,
    val violet: Color,
    val coral: Color,
)

/**
 * Multi-layer neon sweeping Readiness Crescent Orb matching the Kinetic Ribbon reference (`UI-0006`).
 */
@Composable
fun ReadinessCrescentOrb(
    snapshot: ReadinessSnapshot,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val palette = OrbPalette(ext.mintPrimary, ext.cyanMid, ext.violetSecondary, ext.coralEffort)
    val transition = rememberInfiniteTransition(label = "readinessOrb")
    val breath by transition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "orbBreath",
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbOrbit",
    )
    Box(
        modifier = modifier.fillMaxWidth().height(216.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(216.dp)) {
            drawNeonCrescentOrb(snapshot.score.coerceIn(0, 100) / 100f, breath, orbit, palette)
        }
        OrbScoreOverlay(snapshot = snapshot)
    }
}

@Composable
private fun OrbScoreOverlay(snapshot: ReadinessSnapshot) {
    val ext = FitBudThemeTokens.extended
    val accent = readinessAccentColor(snapshot.recoveryLevel)
    val statusLabel =
        when (snapshot.recoveryLevel) {
            ReadinessLevel.OPTIMAL -> "LISTO"
            ReadinessLevel.MODERATE -> "MODERADO"
            ReadinessLevel.LOW -> "RECUPERAR"
        }
    val loadTag =
        when {
            snapshot.acuteLoad7d < 60.0 -> "Baja"
            snapshot.acuteLoad7d <= 140.0 -> "Óptima"
            else -> "Alta"
        }
    Column(
        modifier = Modifier.padding(start = 6.dp, end = 120.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = "${snapshot.score}%",
            fontFamily = DisplayFontFamily,
            fontSize = 54.sp,
            lineHeight = 52.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.1).sp,
            color = ext.inkPrimary,
            style = MaterialTheme.typography.displayLarge.tabular(),
        )
        Text(
            text = statusLabel,
            fontFamily = DisplayFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = accent,
        )
        Text(
            text = "Carga 7d: ${snapshot.acuteLoad7d.toInt()} ($loadTag) · Recup. ${snapshot.score}%",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = ext.inkSecondary,
        )
    }
}

private fun DrawScope.drawNeonCrescentOrb(
    scoreFraction: Float,
    breath: Float,
    orbitRadians: Float,
    palette: OrbPalette,
) {
    val cx = size.width * 0.62f
    val cy = size.height * 0.50f
    val mainR = size.minDimension * 0.42f
    val startDeg = 148f
    val sweepDeg = -(178f * scoreFraction.coerceAtLeast(0.55f))
    val glowBrush =
        Brush.sweepGradient(
            0.0f to palette.mint,
            0.35f to palette.cyan,
            0.68f to palette.violet,
            1.0f to palette.mint,
            center = Offset(cx, cy),
        )
    val arcTopLeft = Offset(cx - mainR, cy - mainR)
    val arcSize = Size(mainR * 2f, mainR * 2f)

    // Wide ambient bloom + mid halo + crisp bright core
    drawArc(
        glowBrush,
        startDeg,
        sweepDeg,
        false,
        arcTopLeft,
        arcSize,
        0.20f * breath,
        Stroke(20.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        glowBrush,
        startDeg,
        sweepDeg,
        false,
        arcTopLeft,
        arcSize,
        0.44f * breath,
        Stroke(11.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        glowBrush,
        startDeg,
        sweepDeg,
        false,
        arcTopLeft,
        arcSize,
        1.0f,
        Stroke(5.5.dp.toPx(), cap = StrokeCap.Round),
    )

    // Concentric fine orbital threads and drifting neon sparks
    drawOrbitalThreads(cx, cy, mainR, orbitRadians, palette)
}

private fun DrawScope.drawOrbitalThreads(
    cx: Float,
    cy: Float,
    mainR: Float,
    orbitRadians: Float,
    palette: OrbPalette,
) {
    val innerR = mainR * 0.87f
    val outerR = mainR * 1.11f
    drawArc(
        color = palette.cyan.copy(alpha = 0.55f),
        startAngle = 140f,
        sweepAngle = -142f,
        useCenter = false,
        topLeft = Offset(cx - innerR, cy - innerR),
        size = Size(innerR * 2f, innerR * 2f),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = palette.coral.copy(alpha = 0.42f),
        startAngle = 132f,
        sweepAngle = -112f,
        useCenter = false,
        topLeft = Offset(cx - outerR, cy - outerR),
        size = Size(outerR * 2f, outerR * 2f),
        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
    )
    drawOrbitSparks(cx, cy, outerR, orbitRadians, palette)
}

private fun DrawScope.drawOrbitSparks(
    cx: Float,
    cy: Float,
    radius: Float,
    orbitRadians: Float,
    palette: OrbPalette,
) {
    val baseAngles = listOf(0.55f, 1.15f, 2.05f)
    val colors = listOf(palette.mint, palette.coral, palette.violet)
    baseAngles.forEachIndexed { idx, offsetAngle ->
        val angle = offsetAngle + sin(orbitRadians + idx) * 0.14f
        val px = cx + cos(angle) * radius
        val py = cy + sin(angle) * radius
        val pColor = colors[idx]
        drawCircle(
            brush =
                Brush.radialGradient(
                    listOf(pColor.copy(alpha = 0.65f), Color.Transparent),
                    Offset(px, py),
                    10.dp.toPx(),
                ),
            radius = 10.dp.toPx(),
            center = Offset(px, py),
        )
        drawCircle(color = pColor, radius = 3.dp.toPx(), center = Offset(px, py))
        drawCircle(color = Color.White, radius = 1.2.dp.toPx(), center = Offset(px, py))
    }
}

@Composable
fun ReadinessBadgeCard(
    snapshot: ReadinessSnapshot,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val accent = readinessAccentColor(snapshot.recoveryLevel)
    val levelLabel =
        when (snapshot.recoveryLevel) {
            ReadinessLevel.OPTIMAL -> "ÓPTIMO"
            ReadinessLevel.MODERATE -> "MODERADO"
            ReadinessLevel.LOW -> "RECUPERACIÓN"
        }

    KineticGlassCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.36f),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReadinessRing(score = snapshot.score, accent = accent)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceXxs),
            ) {
                ReadinessHeaderRow(levelLabel = levelLabel, acwr = snapshot.acwr, accent = accent)
                Text(
                    text = snapshot.summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun readinessAccentColor(level: ReadinessLevel): Color {
    val ext = FitBudThemeTokens.extended
    return when (level) {
        ReadinessLevel.OPTIMAL -> ext.mintPrimary
        ReadinessLevel.MODERATE -> ext.violetSecondary
        ReadinessLevel.LOW -> ext.coralEffort
    }
}

@Composable
private fun ReadinessHeaderRow(
    levelLabel: String,
    acwr: Double,
    accent: Color,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Readiness · $levelLabel",
            style = MaterialTheme.typography.titleMedium,
            color = accent,
        )
        Surface(
            shape = RoundedCornerShape(FitBudDimens.CornerXs),
            color = ext.surfaceGlassRail,
        ) {
            Text(
                text = "ACWR ${"%.2f".format(acwr)}",
                modifier = Modifier.padding(horizontal = FitBudDimens.SpaceSm, vertical = FitBudDimens.SpaceXxs),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = ext.inkSecondary,
            )
        }
    }
}

@Composable
private fun ReadinessRing(
    score: Int,
    accent: Color,
) {
    val ext = FitBudThemeTokens.extended
    val sweep = (score.coerceIn(0, 100) / 100f) * 360f
    Box(
        modifier = Modifier.size(60.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(60.dp)) {
            drawArc(
                color = ext.borderSubtle,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$score",
            style = MaterialTheme.typography.titleLarge.tabular(),
            color = accent,
        )
    }
}
