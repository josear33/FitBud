@file:Suppress("MagicNumber", "MatchingDeclarationName", "TooManyFunctions")

package com.fitbud.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.ui.components.KineticGlassCard
import com.fitbud.core.ui.components.kineticRailTopSafePadding
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

/**
 * Compact top header clearing only the organic corner rail (`UI-0006`).
 */
@Composable
fun HomeKineticHeader(
    userName: String,
    bleStatusLabel: String,
    bleConnected: Boolean,
    onAvatarClick: () -> Unit,
    onBleClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val display = userName.ifBlank { "Atleta FitBud" }.uppercase()
    Row(
        modifier = Modifier.fillMaxWidth().kineticRailTopSafePadding(extraPadding = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderAvatarBadge(userName = userName, onClick = onAvatarClick)
        Column(modifier = Modifier.weight(1f).clickable(onClick = onBleClick)) {
            Text(
                text = display,
                fontFamily = DisplayFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bleConnected) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(ext.mintPrimary))
                }
                Text(
                    text = "READINESS DIARIO · $bleStatusLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bleConnected) ext.mintPrimary else ext.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeaderAvatarBadge(
    userName: String,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val initials =
        userName
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "FB" }
    Box(
        modifier =
            Modifier
                .size(42.dp)
                .drawBehind {
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                listOf(ext.mintPrimary.copy(alpha = 0.36f), Color.Transparent),
                            ),
                        radius = size.maxDimension * 0.72f,
                    )
                }.clip(CircleShape)
                .background(ext.surfaceGlassRail)
                .border(1.5.dp, ext.mintPrimary.copy(alpha = 0.65f), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = initials, style = MaterialTheme.typography.titleSmall, color = ext.inkPrimary)
    }
}

@Composable
fun HomeQuickLaunchCarousel(
    onStartRowing: () -> Unit,
    onStartStrength: () -> Unit,
    onStartHybrid: () -> Unit,
    onStartHiit: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Text(
            text = "Lanzamiento rápido",
            style = MaterialTheme.typography.titleMedium,
            color = ext.inkSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceMd),
        ) {
            RowingHeroLaunchCard(onClick = onStartRowing)
            StrengthBarbellLaunchCard(onClick = onStartStrength)
            CompactLaunchTile(
                spec = LaunchTileSpec("Híbrido", "Remo + Fuerza", FitBudIcons.ExRow, ext.mintPrimary, "35m"),
                onClick = onStartHybrid,
            )
            CompactLaunchTile(
                spec = LaunchTileSpec("HIIT", "Intervalos", FitBudIcons.FlameKcal, ext.coralEffort, "20m"),
                onClick = onStartHiit,
            )
        }
    }
}

@Composable
private fun RowingHeroLaunchCard(onClick: () -> Unit) {
    val ext = FitBudThemeTokens.extended
    val transition = rememberInfiniteTransition(label = "oarWake")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "wave",
    )
    KineticGlassCard(
        modifier = Modifier.width(204.dp).height(184.dp).clickable(onClick = onClick),
        cornerRadius = 18.dp,
        borderColor = ext.borderHighlight,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            "REMO 3D",
            fontFamily = DisplayFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkPrimary,
        )
        Text("Lago Alpino", style = MaterialTheme.typography.bodySmall, color = ext.inkSecondary)
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            drawGlowingCrossedOars(ext.mintPrimary, ext.coralEffort, wave)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DarkMetaPill(label = "5.000 m")
            Box(
                modifier =
                    Modifier
                        .drawBehind {
                            drawRoundRect(
                                brush =
                                    Brush.radialGradient(
                                        listOf(ext.coralEffort.copy(alpha = 0.50f), Color.Transparent),
                                    ),
                                cornerRadius = CornerRadius(40f, 40f),
                            )
                        }.clip(RoundedCornerShape(FitBudDimens.CornerFull))
                        .background(Brush.horizontalGradient(listOf(ext.coralEffort, ext.coralDeep)))
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("EMPEZAR", style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
    }
}

private fun DrawScope.drawGlowingCrossedOars(
    mint: Color,
    coral: Color,
    wave: Float,
) {
    val w = size.width
    val h = size.height
    val shift = wave * 4f
    val cyanTrail =
        Path().apply {
            moveTo(0f, h * 0.72f + shift)
            cubicTo(w * 0.35f, h * 0.25f, w * 0.65f, h * 0.85f, w, h * 0.38f - shift)
        }
    val coralTrail =
        Path().apply {
            moveTo(0f, h * 0.38f - shift)
            cubicTo(w * 0.30f, h * 0.78f, w * 0.68f, h * 0.18f, w, h * 0.68f + shift)
        }
    drawPath(cyanTrail, mint.copy(alpha = 0.28f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
    drawPath(cyanTrail, mint.copy(alpha = 0.72f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    drawPath(coralTrail, coral.copy(alpha = 0.26f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
    drawPath(coralTrail, coral.copy(alpha = 0.72f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))

    // Crossed oar shafts + sleek elongated hydrodynamic oar blades
    val leftBlade =
        Path().apply {
            moveTo(w * 0.34f, h * 0.72f)
            lineTo(w * 0.25f, h * 0.86f)
            quadraticTo(w * 0.19f, h * 0.90f, w * 0.18f, h * 0.84f)
            lineTo(w * 0.27f, h * 0.69f)
            close()
        }
    val rightBlade =
        Path().apply {
            moveTo(w * 0.66f, h * 0.72f)
            lineTo(w * 0.75f, h * 0.86f)
            quadraticTo(w * 0.81f, h * 0.90f, w * 0.82f, h * 0.84f)
            lineTo(w * 0.73f, h * 0.69f)
            close()
        }
    drawLine(
        Color(0xFFB7C8DE),
        Offset(w * 0.30f, h * 0.74f),
        Offset(w * 0.76f, h * 0.20f),
        3.2.dp.toPx(),
        StrokeCap.Round,
    )
    drawLine(
        Color(0xFFB7C8DE),
        Offset(w * 0.24f, h * 0.20f),
        Offset(w * 0.70f, h * 0.74f),
        3.2.dp.toPx(),
        StrokeCap.Round,
    )
    drawPath(leftBlade, mint.copy(alpha = 0.90f))
    drawPath(leftBlade, Color.White.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
    drawPath(rightBlade, coral.copy(alpha = 0.90f))
    drawPath(rightBlade, Color.White.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
}

@Composable
private fun StrengthBarbellLaunchCard(onClick: () -> Unit) {
    val ext = FitBudThemeTokens.extended
    KineticGlassCard(
        modifier = Modifier.width(164.dp).height(184.dp).clickable(onClick = onClick),
        cornerRadius = 18.dp,
        borderColor = ext.borderHighlight,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            "FUERZA",
            fontFamily = DisplayFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkPrimary,
        )
        Text("Rutina del día", style = MaterialTheme.typography.bodySmall, color = ext.inkSecondary)
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            drawMetallicDumbbell(ext.violetSecondary)
        }
        DarkMetaPill(label = "45m")
    }
}

private fun DrawScope.drawMetallicDumbbell(violetGlow: Color) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f
    drawCircle(
        brush =
            Brush.radialGradient(
                listOf(violetGlow.copy(alpha = 0.24f), Color.Transparent),
                Offset(cx, cy),
                size.minDimension * 0.8f,
            ),
        radius = size.minDimension * 0.8f,
        center = Offset(cx, cy),
    )
    val metal = Brush.verticalGradient(listOf(Color(0xFFD0DAE8), Color(0xFF53637A), Color(0xFF283447)))
    drawLine(
        Color(0xFFB5C4D9),
        Offset(cx - 28.dp.toPx(), cy),
        Offset(cx + 28.dp.toPx(), cy),
        6.dp.toPx(),
        StrokeCap.Round,
    )
    drawRoundRect(
        metal,
        Offset(cx - 38.dp.toPx(), cy - 18.dp.toPx()),
        Size(10.dp.toPx(), 36.dp.toPx()),
        CornerRadius(6f, 6f),
    )
    drawRoundRect(
        metal,
        Offset(cx - 26.dp.toPx(), cy - 24.dp.toPx()),
        Size(11.dp.toPx(), 48.dp.toPx()),
        CornerRadius(6f, 6f),
    )
    drawRoundRect(
        metal,
        Offset(cx + 15.dp.toPx(), cy - 24.dp.toPx()),
        Size(11.dp.toPx(), 48.dp.toPx()),
        CornerRadius(6f, 6f),
    )
    drawRoundRect(
        metal,
        Offset(cx + 28.dp.toPx(), cy - 18.dp.toPx()),
        Size(10.dp.toPx(), 36.dp.toPx()),
        CornerRadius(6f, 6f),
    )
}

private data class LaunchTileSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val metaLabel: String,
)

@Composable
private fun CompactLaunchTile(
    spec: LaunchTileSpec,
    onClick: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    KineticGlassCard(
        modifier = Modifier.width(148.dp).height(184.dp).clickable(onClick = onClick),
        cornerRadius = 18.dp,
        borderColor = spec.accent.copy(alpha = 0.28f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            spec.title.uppercase(),
            fontFamily = DisplayFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkPrimary,
        )
        Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = ext.inkSecondary, maxLines = 1)
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .drawBehind {
                        drawCircle(Brush.radialGradient(listOf(spec.accent.copy(alpha = 0.34f), Color.Transparent)))
                    },
            contentAlignment = Alignment.Center,
        ) {
            Icon(spec.icon, contentDescription = null, tint = spec.accent, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.weight(1f))
        DarkMetaPill(label = spec.metaLabel)
    }
}

@Composable
private fun DarkMetaPill(label: String) {
    val ext = FitBudThemeTokens.extended
    Surface(
        shape = RoundedCornerShape(FitBudDimens.CornerFull),
        color = ext.surfaceGlassRail,
        border = BorderStroke(1.dp, ext.borderSubtle),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = ext.inkPrimary,
            maxLines = 1,
        )
    }
}

@Composable
fun HomeWellnessStreamRow(
    sleepMinutes: Int?,
    hrvMillis: Double?,
    rhrBpm: Int?,
) {
    val ext = FitBudThemeTokens.extended
    val sleepVal = sleepMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "--"
    val hrvVal = hrvMillis?.let { "${it.roundToInt()} ms" } ?: "--"
    val rhrVal = rhrBpm?.let { "$it bpm" } ?: "--"
    Column(verticalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
        Text("Bienestar diario", style = MaterialTheme.typography.titleMedium, color = ext.inkSecondary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FitBudDimens.SpaceSm)) {
            WellnessMiniCard("Sueño", sleepVal, FitBudIcons.SleepMoon, ext.violetSecondary, Modifier.weight(1f))
            WellnessMiniCard("HRV", hrvVal, FitBudIcons.HrvWave, ext.coralEffort, Modifier.weight(1f))
            WellnessMiniCard("RHR", rhrVal, FitBudIcons.HeartRhr, ext.coralDeep, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WellnessMiniCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    Surface(
        modifier = modifier.height(104.dp),
        shape = RoundedCornerShape(14.dp),
        color = ext.surfaceGlass,
        border = BorderStroke(1.dp, ext.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(26.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent)),
                                radius = size.maxDimension * 0.85f,
                            )
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.bodySmall, color = ext.inkSecondary, maxLines = 1)
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = ext.inkPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}
