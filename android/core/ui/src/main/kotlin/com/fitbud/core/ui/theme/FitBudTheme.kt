@file:Suppress("MagicNumber")

package com.fitbud.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.model.HeartRateZone
import com.fitbud.core.ui.R

val LocalIsObsidianTheme = staticCompositionLocalOf { true }

/**
 * Extended semantic palette for Kinetic Ribbon × Split Horizon (`UI-0006`).
 */
@Immutable
data class KineticExtendedColors(
    val canvasTop: Color,
    val canvasBottom: Color,
    val surfaceGlass: Color,
    val surfaceGlassRail: Color,
    val surfaceWing: Color,
    val surfaceStage: Color,
    val surfaceStageHighlight: Color,
    val borderSubtle: Color,
    val borderHighlight: Color,
    val mintPrimary: Color,
    val onMintPrimary: Color,
    val cyanMid: Color,
    val violetSecondary: Color,
    val coralEffort: Color,
    val coralDeep: Color,
    val coralSoftText: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkDim: Color,
    val danger: Color,
    val ecorcheBaseTop: Color,
    val ecorcheBaseBottom: Color,
    val ecorcheRim: Color,
    val ecorcheCoreHot: Color,
)

val KineticDarkExtendedColors =
    KineticExtendedColors(
        canvasTop = Color(0xFF0D131F),
        canvasBottom = Color(0xFF080C14),
        surfaceGlass = Color(0xC7141D2C),
        surfaceGlassRail = Color(0xE0121C2C),
        surfaceWing = Color(0xA30B121E),
        surfaceStage = Color(0xFF070B14),
        surfaceStageHighlight = Color(0xFF131F36),
        borderSubtle = Color(0x2494AED6),
        borderHighlight = Color(0x3D94AED6),
        mintPrimary = Color(0xFF38E2C8),
        onMintPrimary = Color(0xFF08121B),
        cyanMid = Color(0xFF4CC2FF),
        violetSecondary = Color(0xFF8364FF),
        coralEffort = Color(0xFFFF6B42),
        coralDeep = Color(0xFFE54D2E),
        coralSoftText = Color(0xFFFF997A),
        inkPrimary = Color(0xFFF3F6FB),
        inkSecondary = Color(0xFF8A9BB5),
        inkDim = Color(0xFF5A6B85),
        danger = Color(0xFFFF4D5E),
        ecorcheBaseTop = Color(0xFF2B3E5B),
        ecorcheBaseBottom = Color(0xFF0F1726),
        ecorcheRim = Color(0x578AC6F8),
        ecorcheCoreHot = Color(0xFFFFE0B6),
    )

val KineticDayExtendedColors =
    KineticExtendedColors(
        canvasTop = Color(0xFFEEF3F9),
        canvasBottom = Color(0xFFE2EBF6),
        surfaceGlass = Color(0xEBFFFFFF),
        surfaceGlassRail = Color(0xF0F7FAFE),
        surfaceWing = Color(0xD9F8FBFF),
        surfaceStage = Color(0xFF0C1626),
        surfaceStageHighlight = Color(0xFF182946),
        borderSubtle = Color(0xFFCFDCEB),
        borderHighlight = Color(0xFFB5C7DD),
        mintPrimary = Color(0xFF0FA692),
        onMintPrimary = Color(0xFFFFFFFF),
        cyanMid = Color(0xFF1D89CC),
        violetSecondary = Color(0xFF6646E8),
        coralEffort = Color(0xFFE6502A),
        coralDeep = Color(0xFFC93D1B),
        coralSoftText = Color(0xFFC23F1F),
        inkPrimary = Color(0xFF0D1524),
        inkSecondary = Color(0xFF475873),
        inkDim = Color(0xFF74849C),
        danger = Color(0xFFD92D45),
        ecorcheBaseTop = Color(0xFF2B3E5B),
        ecorcheBaseBottom = Color(0xFF0F1726),
        ecorcheRim = Color(0x668AC6F8),
        ecorcheCoreHot = Color(0xFFFFE0B6),
    )

val LocalFitBudExtendedColors = staticCompositionLocalOf { KineticDarkExtendedColors }

/**
 * Semantic FitBud palette mapped to Kinetic Ribbon × Split Horizon (`UI-0006`).
 * Preserves legacy token names from `UI-0002` for non-breaking cross-module usage.
 */
object FitBudColors {
    val BackgroundDark = Color(0xFF080C14)
    val SurfaceDark = Color(0xFF141D2C)
    val SurfaceElevatedDark = Color(0xFF1B273B)
    val SurfaceHighestDark = Color(0xFF24344D)
    val BorderDark = Color(0x2494AED6)
    val OutlineDark = Color(0x3D94AED6)
    val HudBorderCyan = Color(0x6B38E2C8)
    val HudGlowCyan = Color(0xFF38E2C8)
    val HudGlassObsidian = Color(0xA30B121E)
    val HudGlassFallback = Color(0xDB0B121E)
    val ScrimDark = Color(0xB8060A12)

    val BackgroundLight = Color(0xFFEEF3F9)
    val SurfaceLight = Color(0xFFEEF3F9)
    val SurfaceContainerLight = Color(0xFFFFFFFF)
    val SurfaceElevatedLight = Color(0xFFE5EDF7)
    val SurfaceHighestLight = Color(0xFFD8E3F0)
    val OutlineLight = Color(0xFF9FB4CC)
    val OutlineVariantLight = Color(0xFFCFDCEB)

    val PrimaryEmerald = Color(0xFF38E2C8)
    val PrimaryEmeraldLight = Color(0xFF0FA692)
    val PrimaryContainerDark = Color(0x2438E2C8)
    val PrimaryContainerLight = Color(0xFFD6F7F1)
    val OnPrimaryContainerLight = Color(0xFF082622)
    val SecondaryTeal = Color(0xFF8364FF)
    val SecondaryDay = Color(0xFF6646E8)
    val SecondaryContainerDark = Color(0x268364FF)
    val SecondaryContainerLight = Color(0xFFE6E0FF)
    val OnSecondaryContainerLight = Color(0xFF251666)

    val TextPrimaryDark = Color(0xFFF3F6FB)
    val TextSecondaryDark = Color(0xFF8A9BB5)
    val TextPrimaryLight = Color(0xFF0D1524)
    val TextSecondaryLight = Color(0xFF475873)

    val AlertDark = Color(0xFFFF6B42)
    val AlertLight = Color(0xFFE6502A)
    val DangerDark = Color(0xFFFF4D5E)
    val DangerLight = Color(0xFFD92D45)

    val TechGridDark = Color(0x0A94AED6)
    val TechGridLight = Color(0x0F0D1524)

    val Zone1Blue = Color(0xFF4CC2FF)
    val Zone2Emerald = Color(0xFF38E2C8)
    val Zone3Amber = Color(0xFF8364FF)
    val Zone4Orange = Color(0xFFFF9A6C)
    val Zone5Coral = Color(0xFFFF6B42)
    val ZoneBelowMuted = Color(0xFF5A6B85)

    val WarmupAmber = Color(0xFFFF997A)
    val DropSetBlue = Color(0xFF4CC2FF)
    val FailureRed = Color(0xFFFF4D5E)
    val PrGold = Color(0xFFFF6B42)
    val SupersetCyan = Color(0xFF8364FF)
}

/**
 * Design tokens for spacing, Kinetic Ribbon radii, and accessible touch targets (`>= 48dp` / `>= 56dp`).
 */
class FitBudDimens private constructor() {
    companion object {
        val SpaceXxs = 2.dp
        val SpaceXs = 4.dp
        val SpaceSm = 8.dp
        val SpaceMd = 12.dp
        val SpaceLg = 16.dp
        val SpaceXl = 20.dp

        val CornerXs = 6.dp
        val CornerSm = 9.dp
        val CornerMd = 12.dp
        val CornerLg = 16.dp
        val CornerSheet = 20.dp
        val CornerRail = 26.dp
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
        val ThumbRailWidth = 54.dp
        val ThumbRailCompactWidth = 48.dp
        val ThumbRailSafePadding = 62.dp
        val ThumbRailStrengthSafePadding = 56.dp
    }
}

private val FitBudDarkColorScheme =
    darkColorScheme(
        primary = FitBudColors.PrimaryEmerald,
        onPrimary = KineticDarkExtendedColors.onMintPrimary,
        primaryContainer = FitBudColors.PrimaryContainerDark,
        onPrimaryContainer = FitBudColors.PrimaryEmerald,
        secondary = FitBudColors.SecondaryTeal,
        onSecondary = Color.White,
        secondaryContainer = FitBudColors.SecondaryContainerDark,
        onSecondaryContainer = FitBudColors.SecondaryTeal,
        tertiary = FitBudColors.AlertDark,
        onTertiary = Color(0xFF1A0904),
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
        onPrimary = Color.White,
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

private val GoogleFontProvider: GoogleFont.Provider =
    GoogleFont.Provider(
        providerAuthority = "com.google.android.gms.fonts",
        providerPackage = "com.google.android.gms",
        certificates = R.array.com_google_android_gms_fonts_certs,
    )

private val SpaceGroteskFont = GoogleFont("Space Grotesk")
private val InterFont = GoogleFont("Inter")
private val JetBrainsMonoFont = GoogleFont("JetBrains Mono")

val DisplayFontFamily: FontFamily =
    runCatching {
        FontFamily(
            Font(googleFont = SpaceGroteskFont, fontProvider = GoogleFontProvider, weight = FontWeight.Bold),
            Font(googleFont = SpaceGroteskFont, fontProvider = GoogleFontProvider, weight = FontWeight.ExtraBold),
        )
    }.getOrDefault(FontFamily.SansSerif)

val BodyFontFamily: FontFamily =
    runCatching {
        FontFamily(
            Font(googleFont = InterFont, fontProvider = GoogleFontProvider, weight = FontWeight.Normal),
            Font(googleFont = InterFont, fontProvider = GoogleFontProvider, weight = FontWeight.Medium),
            Font(googleFont = InterFont, fontProvider = GoogleFontProvider, weight = FontWeight.SemiBold),
            Font(googleFont = InterFont, fontProvider = GoogleFontProvider, weight = FontWeight.Bold),
        )
    }.getOrDefault(FontFamily.SansSerif)

val MonoFontFamily: FontFamily =
    runCatching {
        FontFamily(
            Font(googleFont = JetBrainsMonoFont, fontProvider = GoogleFontProvider, weight = FontWeight.Bold),
            Font(googleFont = JetBrainsMonoFont, fontProvider = GoogleFontProvider, weight = FontWeight.ExtraBold),
        )
    }.getOrDefault(FontFamily.Monospace)

private val FitBudTypography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 46.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.9).sp,
                fontFeatureSettings = "tnum",
            ),
        headlineMedium =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 22.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
        titleMedium =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        titleSmall =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
            ),
        bodySmall =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
            ),
        labelLarge =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        labelSmall =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            ),
    )

/**
 * Applies monospaced tabular numerals (`tnum`) to prevent horizontal digit jitter during live updates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum")

val FitBudMicroLabelStyle =
    TextStyle(
        fontFamily = BodyFontFamily,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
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

object FitBudThemeTokens {
    val extended: KineticExtendedColors
        @Composable get() = LocalFitBudExtendedColors.current
}

@Composable
fun FitBudTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FitBudDarkColorScheme else FitBudLightColorScheme
    val extendedColors = if (darkTheme) KineticDarkExtendedColors else KineticDayExtendedColors
    CompositionLocalProvider(
        LocalIsObsidianTheme provides darkTheme,
        LocalFitBudExtendedColors provides extendedColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FitBudTypography,
            shapes = FitBudShapes,
            content = content,
        )
    }
}
