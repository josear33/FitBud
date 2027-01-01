@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.fitbud.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.analytics.ReadinessLevel
import com.fitbud.core.domain.analytics.ReadinessSnapshot
import com.fitbud.core.ui.components.MeridianCellGrid3
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianMetricCell
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianViewfinderBox
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.core.ui.theme.tabular
import kotlin.math.roundToInt

data class QuickLaunchCallbacks(
    val onStartStrength: () -> Unit,
    val onStartRowing: () -> Unit,
    val onStartHiit: () -> Unit,
    val onStartHybrid: () -> Unit,
    val onCreatePlan: () -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * Deep-Pine Altimeter Readiness Hero module with Electric Lichen score, `-45°` hatched horizon bar,
 * and 3-cell architectural vitals grid (`Sueño | VFC | FC Reposo`).
 */
@Composable
fun MeridianAltimeterReadinessCard(
    snapshot: ReadinessSnapshot,
    sleepMinutes: Int?,
    hrvMillis: Double?,
    rhrBpm: Int?,
    modifier: Modifier = Modifier,
) {
    val sleepVal = sleepMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "--"
    val hrvVal = hrvMillis?.let { "${it.roundToInt()} ms" } ?: "--"
    val rhrVal = rhrBpm?.let { "$it ppm" } ?: "--"
    val statusTitle =
        when (snapshot.recoveryLevel) {
            ReadinessLevel.OPTIMAL -> "Óptimo · Carga Alta"
            ReadinessLevel.MODERATE -> "Moderado · Carga Media"
            ReadinessLevel.LOW -> "Recuperación Activa"
        }

    MeridianFieldModule(
        modifier = modifier,
        pineDeck = {
            AltimeterDeckHeader(
                score = snapshot.score,
                statusTitle = statusTitle,
                subtitle = "Carga 7d: ${snapshot.acuteLoad7d.roundToInt()} · ACWR ${"%.2f".format(snapshot.acwr)}",
            )
            AltimeterHorizonBar(scoreFraction = snapshot.score.coerceIn(0, 100) / 100f)
        },
        footerGrid = {
            MeridianCellGrid3(
                cells =
                    listOf(
                        MeridianMetricCell(value = sleepVal, label = "Sueño"),
                        MeridianMetricCell(value = hrvVal, label = "VFC"),
                        MeridianMetricCell(value = rhrVal, label = "FC Reposo"),
                    ),
            )
        },
    )
}

@Composable
private fun AltimeterDeckHeader(
    score: Int,
    statusTitle: String,
    subtitle: String,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "RECUPERACIÓN DIARIA",
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = ext.electricLichen,
            )
            Text(
                text = statusTitle,
                fontFamily = DisplayFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.tabular(),
                fontSize = 11.sp,
                color = Color(0xFFA5B8B0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "$score",
                fontFamily = DisplayFontFamily,
                fontSize = 40.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.electricLichen,
            )
            Text(
                text = "/100",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9BB0A8),
                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun AltimeterHorizonBar(scoreFraction: Float) {
    val ext = FitBudThemeTokens.extended
    val animatedFraction by animateFloatAsState(
        targetValue = scoreFraction.coerceIn(0.06f, 1f),
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "altimeterProgress",
    )
    val shape = RoundedCornerShape(6.dp)
    Canvas(
        modifier =
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(11.dp)
                .clip(shape)
                .border(1.5.dp, Color(0xFF2F4D43), shape),
    ) {
        drawRect(color = Color(0xFF1A332B))
        clipRect {
            val total = size.width + size.height
            var x = -size.height
            while (x <= total) {
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = 1.5.dp.toPx(),
                )
                x += 7.dp.toPx()
            }
        }
        val fillW = size.width * animatedFraction
        drawRect(
            brush = Brush.horizontalGradient(listOf(ext.glacierFjord, ext.electricLichen)),
            size = Size(fillW, size.height),
        )
        drawLine(Color.White, Offset(fillW, 0f), Offset(fillW, size.height), strokeWidth = 2.dp.toPx())
    }
}

/**
 * Left column tile of the `01 · INICIO` asymmetric Bento grid: 3D Alpine Rowing viewfinder + `ZARPAR ↗`.
 */
@Composable
fun MeridianRemoBentoTile(
    courseTitle: String,
    distanceLabel: String,
    hasFtmsMachine: Boolean,
    onLaunchRowing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    MeridianFieldModule(
        modifier = modifier.fillMaxHeight(),
        config =
            MeridianModuleConfig(
                headerLeft = "REMO 3D",
                headerRight = if (hasFtmsMachine) "● CONECTADO" else "● LIBRE",
                headerRightColor = ext.glacierFjord,
                bodyPadding = PaddingValues(10.dp),
            ),
    ) {
        Column(modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            MeridianViewfinderBox(modifier = Modifier.fillMaxWidth().height(128.dp)) {
                MeridianAlpineSceneGraphic(modifier = Modifier.fillMaxSize())
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xE011241E))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = distanceLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.electricLichen,
                    )
                }
            }
            RemoBentoFooter(
                courseTitle = courseTitle,
                hasFtmsMachine = hasFtmsMachine,
                onLaunchRowing = onLaunchRowing,
            )
        }
    }
}

@Composable
private fun RemoBentoFooter(
    courseTitle: String,
    hasFtmsMachine: Boolean,
    onLaunchRowing: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = courseTitle,
            fontFamily = DisplayFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ext.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (hasFtmsMachine) "MÁQUINA LISTA" else "4 ESCENARIOS 3D",
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = ext.inkSecondary,
            maxLines = 1,
        )
        MeridianKeycapButton("ZARPAR ↗", onLaunchRowing, Modifier.fillMaxWidth(), MeridianKeycapStyle.FJORD)
    }
}

/**
 * Vector painterly low-poly Alpine Lake illustration (shaded clouds, misty distant peaks,
 * 3 forest layers, wooden KM arch, and mirror water) matching the approved Meridian mockups.
 */
@Composable
fun MeridianAlpineSceneGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.58f
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFDCE5DF), Color(0xFFF3ECDA)), 0f, horizonY),
            size = Size(w, horizonY),
        )
        drawFacetedCloudsAndPeaks(w, h, horizonY)
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF7CB7B8), Color(0xFF287C80)), horizonY, h),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )
        drawLayeredConiferBanksAndArch(w, h, horizonY)
    }
}

private fun DrawScope.drawFacetedCloudsAndPeaks(
    w: Float,
    h: Float,
    horizonY: Float,
) {
    val cloudLit =
        Path().apply {
            moveTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.28f, h * 0.08f)
            lineTo(w * 0.42f, h * 0.16f)
            close()
        }
    val cloudShade =
        Path().apply {
            moveTo(w * 0.14f, h * 0.18f)
            lineTo(w * 0.42f, h * 0.16f)
            lineTo(w * 0.36f, h * 0.22f)
            close()
        }
    drawPath(cloudLit, Color(0xFFFCF7EA))
    drawPath(cloudShade, Color(0xFFD3D6CE))
    val farPeak =
        Path().apply {
            moveTo(w * 0.18f, horizonY)
            lineTo(w * 0.38f, h * 0.22f)
            lineTo(w * 0.55f, h * 0.45f)
            lineTo(w * 0.76f, h * 0.17f)
            lineTo(w * 0.96f, horizonY)
            close()
        }
    drawPath(farPeak, Color(0xFFC2CEC9))
    val leftRidge =
        Path().apply {
            moveTo(0f, horizonY)
            lineTo(0f, h * 0.14f)
            lineTo(w * 0.34f, horizonY)
            close()
        }
    val rightRidge =
        Path().apply {
            moveTo(w, horizonY)
            lineTo(w, h * 0.16f)
            lineTo(w * 0.66f, horizonY)
            close()
        }
    drawPath(leftRidge, Color(0xFFA7B7B0))
    drawPath(rightRidge, Color(0xFF9FB0A9))
}

private fun DrawScope.drawLayeredConiferBanksAndArch(
    w: Float,
    h: Float,
    horizonY: Float,
) {
    val treeXs = floatArrayOf(0.09f, 0.20f, 0.30f, 0.70f, 0.80f, 0.91f)
    val treeScales = floatArrayOf(1.0f, 0.78f, 0.52f, 0.52f, 0.78f, 1.0f)
    for (i in treeXs.indices) {
        val cx = w * treeXs[i]
        val sc = treeScales[i]
        val base = horizonY + (1f - sc) * 2f + sc * h * 0.08f
        val th = h * 0.34f * sc
        val tw = w * 0.085f * sc
        val col = if (sc < 0.6f) Color(0xFF6B8E6E) else Color(0xFF3E6E3B)
        val tri =
            Path().apply {
                moveTo(cx, base - th)
                lineTo(cx - tw, base)
                lineTo(cx + tw, base)
                close()
            }
        drawPath(tri, col)
    }
    val postCol = Color(0xFF6E4B32)
    val archTop = horizonY - h * 0.16f
    val archBot = horizonY + h * 0.08f
    drawRect(postCol, Offset(w * 0.39f, archTop), Size(w * 0.022f, archBot - archTop))
    drawRect(postCol, Offset(w * 0.59f, archTop), Size(w * 0.022f, archBot - archTop))
    drawRect(postCol, Offset(w * 0.37f, archTop), Size(w * 0.26f, h * 0.032f))
    drawRect(Color(0xFF9C724C), Offset(w * 0.44f, archTop + h * 0.045f), Size(w * 0.12f, h * 0.06f))
    for (r in 1..4) {
        val ry = horizonY + (h - horizonY) * (r * 0.20f)
        drawLine(Color.White.copy(alpha = 0.24f), Offset(w * 0.32f, ry), Offset(w * 0.68f, ry), 1.2.dp.toPx())
    }
}

/**
 * Modal launched by the Signal Persimmon `+` keycap on `MeridianFieldDock`.
 */
@Composable
fun MeridianQuickLaunchDialog(callbacks: QuickLaunchCallbacks) {
    val ext = FitBudThemeTokens.extended
    AlertDialog(
        onDismissRequest = callbacks.onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = ext.surfaceParchment,
        title = {
            Column {
                Text(
                    text = "INICIAR ENTRENAMIENTO",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = ext.inkSecondary,
                )
                Text(
                    text = "NUEVA SESIÓN",
                    fontFamily = DisplayFontFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ext.inkPrimary,
                )
            }
        },
        text = { QuickLaunchActionsColumn(callbacks) },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = callbacks.onDismiss) {
                Text("CERRAR", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = ext.inkSecondary)
            }
        },
    )
}

@Composable
private fun QuickLaunchActionsColumn(callbacks: QuickLaunchCallbacks) {
    val full = Modifier.fillMaxWidth()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MeridianKeycapButton("FUERZA LIBRE →", callbacks.onStartStrength, full, MeridianKeycapStyle.PERSIMMON)
        MeridianKeycapButton("REMO 3D LIBRE ↗", callbacks.onStartRowing, full, MeridianKeycapStyle.FJORD)
        MeridianKeycapButton("INTERVALOS HIIT / TABATA →", callbacks.onStartHiit, full, MeridianKeycapStyle.PINE)
        MeridianKeycapButton(
            label = "SESIÓN HÍBRIDA (REMO + FUERZA)",
            onClick = callbacks.onStartHybrid,
            modifier = full,
            style = MeridianKeycapStyle.LICHEN,
        )
        MeridianKeycapButton("+ CREAR NUEVO PLAN", callbacks.onCreatePlan, full, MeridianKeycapStyle.PARCHMENT)
    }
}
