@file:Suppress("MagicNumber")

package com.fitbud.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.model.HeartRateZone

/**
 * Semantic FitBud palette aligned with UI-0001 (Default Dark athletic theme + Zone Z1–Z5).
 */
object FitBudColors {
    val BackgroundDark = Color(0xFF0D1117)
    val SurfaceDark = Color(0xFF161B22)
    val SurfaceElevatedDark = Color(0xFF21262D)
    val BorderDark = Color(0xFF30363D)
    val ScrimDark = Color(0xD90D1117)

    val BackgroundLight = Color(0xFFF6F8FA)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceElevatedLight = Color(0xFFEAF0F6)

    val PrimaryEmerald = Color(0xFF10B981)
    val SecondaryTeal = Color(0xFF14B8A6)
    val TextPrimaryDark = Color(0xFFF0F6FC)
    val TextSecondaryDark = Color(0xFF8B949E)

    val Zone1Blue = Color(0xFF60A5FA)
    val Zone2Emerald = Color(0xFF10B981)
    val Zone3Amber = Color(0xFFFBBF24)
    val Zone4Orange = Color(0xFFF97316)
    val Zone5Coral = Color(0xFFF43F5E)
    val ZoneBelowMuted = Color(0xFF6E7681)

    val WarmupAmber = Color(0xFFF59E0B)
    val DropSetBlue = Color(0xFF3B82F6)
    val FailureRed = Color(0xFFEF4444)
    val PrGold = Color(0xFFF59E0B)
    val SupersetCyan = Color(0xFF06B6D4)
}

/**
 * Design tokens for spacing, corners, and accessible workout touch targets (`>= 48dp` / `>= 56dp`).
 */
class FitBudDimens private constructor() {
    companion object {
        val SpaceXxs = 2.dp
        val SpaceXs = 4.dp
        val SpaceSm = 8.dp
        val SpaceMd = 12.dp
        val SpaceLg = 16.dp
        val SpaceXl = 24.dp

        val CornerSm = 8.dp
        val CornerMd = 14.dp
        val CornerLg = 18.dp
        val CornerFull = 28.dp

        val TouchMin = 48.dp
        val TouchWorkout = 56.dp
        val SupersetBarWidth = 4.dp
        val StatusDotSize = 8.dp
        val ZoneBarHeight = 8.dp
        val SceneryPortraitHeight = 220.dp
        val CourseProfileHeight = 36.dp
    }
}

private val FitBudDarkColorScheme =
    darkColorScheme(
        primary = FitBudColors.PrimaryEmerald,
        onPrimary = FitBudColors.BackgroundDark,
        secondary = FitBudColors.SecondaryTeal,
        onSecondary = FitBudColors.BackgroundDark,
        background = FitBudColors.BackgroundDark,
        onBackground = FitBudColors.TextPrimaryDark,
        surface = FitBudColors.SurfaceDark,
        onSurface = FitBudColors.TextPrimaryDark,
        surfaceVariant = FitBudColors.SurfaceElevatedDark,
        onSurfaceVariant = FitBudColors.TextSecondaryDark,
        outline = FitBudColors.BorderDark,
        error = FitBudColors.FailureRed,
    )

private val FitBudLightColorScheme =
    lightColorScheme(
        primary = FitBudColors.PrimaryEmerald,
        secondary = FitBudColors.SecondaryTeal,
        background = FitBudColors.BackgroundLight,
        surface = FitBudColors.SurfaceLight,
        surfaceVariant = FitBudColors.SurfaceElevatedLight,
        error = FitBudColors.FailureRed,
    )

private val FitBudShapes =
    Shapes(
        small = RoundedCornerShape(FitBudDimens.CornerSm),
        medium = RoundedCornerShape(FitBudDimens.CornerMd),
        large = RoundedCornerShape(FitBudDimens.CornerLg),
    )

private val FitBudTypography =
    Typography(
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    )

/**
 * Applies monospaced tabular numerals (`tnum`) to prevent horizontal digit jitter during live updates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

fun colorForHeartRateZone(zone: HeartRateZone?): Color =
    when (zone) {
        HeartRateZone.Z1 -> FitBudColors.Zone1Blue
        HeartRateZone.Z2 -> FitBudColors.Zone2Emerald
        HeartRateZone.Z3 -> FitBudColors.Zone3Amber
        HeartRateZone.Z4 -> FitBudColors.Zone4Orange
        HeartRateZone.Z5 -> FitBudColors.Zone5Coral
        HeartRateZone.BELOW_Z1, null -> FitBudColors.ZoneBelowMuted
    }

fun labelForHeartRateZone(zone: HeartRateZone?): String =
    when (zone) {
        HeartRateZone.BELOW_Z1 -> "<Z1"
        HeartRateZone.Z1 -> "Z1"
        HeartRateZone.Z2 -> "Z2"
        HeartRateZone.Z3 -> "Z3"
        HeartRateZone.Z4 -> "Z4"
        HeartRateZone.Z5 -> "Z5"
        null -> "--"
    }

@Composable
fun FitBudTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FitBudDarkColorScheme else FitBudLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FitBudTypography,
        shapes = FitBudShapes,
        content = content,
    )
}
