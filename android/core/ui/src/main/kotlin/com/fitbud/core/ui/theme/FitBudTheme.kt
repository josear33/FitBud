@file:Suppress("MagicNumber")

package com.fitbud.core.ui.theme

import android.graphics.Typeface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.model.HeartRateZone

val LocalIsObsidianTheme = staticCompositionLocalOf { true }

/**
 * Semantic FitBud palette aligned with UI-0002 (Volt & Obsidian + Day High-Contrast + Zones Z1–Z5).
 */
object FitBudColors {
    val BackgroundDark = Color(0xFF0E1012)
    val SurfaceDark = Color(0xFF181C20)
    val SurfaceElevatedDark = Color(0xFF22272D)
    val SurfaceHighestDark = Color(0xFF2B3139)
    val BorderDark = Color(0xFF2D333B)
    val OutlineDark = Color(0xFF3C444F)
    val HudBorderCyan = Color(0xFF3C444F)
    val HudGlowCyan = Color(0xFF00E5FF)
    val HudGlassObsidian = Color(0xC70E1012)
    val HudGlassFallback = Color(0xDB0E1012)
    val ScrimDark = Color(0xB3000000)

    val BackgroundLight = Color(0xFFF4F6F8)
    val SurfaceLight = Color(0xFFF4F6F8)
    val SurfaceContainerLight = Color(0xFFFFFFFF)
    val SurfaceElevatedLight = Color(0xFFE8ECEF)
    val SurfaceHighestLight = Color(0xFFDCE2E7)
    val OutlineLight = Color(0xFF9CA3AF)
    val OutlineVariantLight = Color(0xFFD8DFE6)

    val PrimaryEmerald = Color(0xFFD4FF00)
    val PrimaryEmeraldLight = Color(0xFFB8E000)
    val PrimaryContainerDark = Color(0x24D4FF00)
    val PrimaryContainerLight = Color(0xFFE9F7A8)
    val OnPrimaryContainerLight = Color(0xFF111418)
    val SecondaryTeal = Color(0xFF00E5FF)
    val SecondaryDay = Color(0xFF007791)
    val SecondaryContainerDark = Color(0x1F00E5FF)
    val SecondaryContainerLight = Color(0xFFD8F3F8)
    val OnSecondaryContainerLight = Color(0xFF004E60)

    val TextPrimaryDark = Color(0xFFF3F5F7)
    val TextSecondaryDark = Color(0xFF94A0AD)
    val TextPrimaryLight = Color(0xFF111418)
    val TextSecondaryLight = Color(0xFF4B5563)

    val AlertDark = Color(0xFFFF5A36)
    val AlertLight = Color(0xFFE04320)
    val DangerDark = Color(0xFFFF4D4D)
    val DangerLight = Color(0xFFDC2626)

    val TechGridDark = Color(0x08FFFFFF)
    val TechGridLight = Color(0x0A0E1012)

    val Zone1Blue = Color(0xFF60A5FA)
    val Zone2Emerald = Color(0xFF10B981)
    val Zone3Amber = Color(0xFFFBBF24)
    val Zone4Orange = Color(0xFFF97316)
    val Zone5Coral = Color(0xFFF43F5E)
    val ZoneBelowMuted = Color(0xFF6E7681)

    val WarmupAmber = Color(0xFFFF5A36)
    val DropSetBlue = Color(0xFF00E5FF)
    val FailureRed = Color(0xFFFF4D4D)
    val PrGold = Color(0xFFD4FF00)
    val SupersetCyan = Color(0xFF00E5FF)
}

/**
 * Design tokens for spacing, technical corners, and accessible workout touch targets (`>= 48dp` / `>= 56dp`).
 */
class FitBudDimens private constructor() {
    companion object {
        val SpaceXxs = 2.dp
        val SpaceXs = 4.dp
        val SpaceSm = 8.dp
        val SpaceMd = 12.dp
        val SpaceLg = 16.dp
        val SpaceXl = 20.dp

        val CornerXs = 4.dp
        val CornerSm = 8.dp
        val CornerMd = 12.dp
        val CornerLg = 16.dp
        val CornerSheet = 20.dp
        val CornerFull = 9999.dp

        val TouchMin = 48.dp
        val TouchWorkout = 56.dp
        val IconButtonSize = 36.dp
        val TechAvatarSize = 56.dp
        val SupersetBarWidth = 3.dp
        val StatusDotSize = 8.dp
        val ZoneBarHeight = 6.dp
        val SceneryPortraitHeight = 220.dp
        val CourseProfileHeight = 36.dp
        val TechGridStep = 20.dp
    }
}

private val FitBudDarkColorScheme =
    darkColorScheme(
        primary = FitBudColors.PrimaryEmerald,
        onPrimary = FitBudColors.BackgroundDark,
        primaryContainer = FitBudColors.PrimaryContainerDark,
        onPrimaryContainer = FitBudColors.PrimaryEmerald,
        secondary = FitBudColors.SecondaryTeal,
        onSecondary = FitBudColors.BackgroundDark,
        secondaryContainer = FitBudColors.SecondaryContainerDark,
        onSecondaryContainer = FitBudColors.SecondaryTeal,
        tertiary = FitBudColors.AlertDark,
        onTertiary = FitBudColors.BackgroundDark,
        background = FitBudColors.BackgroundDark,
        onBackground = FitBudColors.TextPrimaryDark,
        surface = FitBudColors.BackgroundDark,
        onSurface = FitBudColors.TextPrimaryDark,
        surfaceVariant = FitBudColors.SurfaceElevatedDark,
        onSurfaceVariant = FitBudColors.TextSecondaryDark,
        surfaceContainer = FitBudColors.SurfaceDark,
        surfaceContainerHigh = FitBudColors.SurfaceElevatedDark,
        surfaceContainerHighest = FitBudColors.SurfaceHighestDark,
        outline = FitBudColors.OutlineDark,
        outlineVariant = FitBudColors.BorderDark,
        error = FitBudColors.DangerDark,
        onError = Color.White,
    )

private val FitBudLightColorScheme =
    lightColorScheme(
        primary = FitBudColors.PrimaryEmeraldLight,
        onPrimary = FitBudColors.BackgroundDark,
        primaryContainer = FitBudColors.PrimaryContainerLight,
        onPrimaryContainer = FitBudColors.OnPrimaryContainerLight,
        secondary = FitBudColors.SecondaryDay,
        onSecondary = Color.White,
        secondaryContainer = FitBudColors.SecondaryContainerLight,
        onSecondaryContainer = FitBudColors.OnSecondaryContainerLight,
        tertiary = FitBudColors.AlertLight,
        onTertiary = Color.White,
        background = FitBudColors.BackgroundLight,
        onBackground = FitBudColors.TextPrimaryLight,
        surface = FitBudColors.SurfaceLight,
        onSurface = FitBudColors.TextPrimaryLight,
        surfaceVariant = FitBudColors.SurfaceElevatedLight,
        onSurfaceVariant = FitBudColors.TextSecondaryLight,
        surfaceContainer = FitBudColors.SurfaceContainerLight,
        surfaceContainerHigh = FitBudColors.SurfaceElevatedLight,
        surfaceContainerHighest = FitBudColors.SurfaceHighestLight,
        outline = FitBudColors.OutlineLight,
        outlineVariant = FitBudColors.OutlineVariantLight,
        error = FitBudColors.DangerLight,
        onError = Color.White,
    )

private val FitBudShapes =
    Shapes(
        extraSmall = RoundedCornerShape(FitBudDimens.CornerXs),
        small = RoundedCornerShape(FitBudDimens.CornerSm),
        medium = RoundedCornerShape(FitBudDimens.CornerMd),
        large = RoundedCornerShape(FitBudDimens.CornerLg),
        extraLarge = RoundedCornerShape(FitBudDimens.CornerSheet),
    )

private val CondensedDisplayFamily: FontFamily =
    runCatching {
        FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
    }.getOrDefault(FontFamily.SansSerif)

private val FitBudTypography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = CondensedDisplayFamily,
                fontSize = 56.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                fontFeatureSettings = "tnum",
            ),
        headlineMedium =
            TextStyle(
                fontFamily = CondensedDisplayFamily,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = CondensedDisplayFamily,
                fontSize = 24.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        titleMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
            ),
        bodySmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
            ),
        labelLarge =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            ),
    )

/**
 * Applies monospaced tabular numerals (`tnum`) to prevent horizontal digit jitter during live updates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val FitBudMicroLabelStyle =
    TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
    )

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
    CompositionLocalProvider(LocalIsObsidianTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FitBudTypography,
            shapes = FitBudShapes,
            content = content,
        )
    }
}
