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

val LocalIsObsidianTheme = staticCompositionLocalOf { false }

/**
 * Extended semantic palette for FitBud Meridian — Alpine Field OS (`UI-0007`),
 * preserving legacy property aliases for seamless cross-module compatibility.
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
    val canvasLimestone: Color = Color(0xFFE4DFD1),
    val surfaceParchment: Color = Color(0xFFF8F5EC),
    val surfaceParchmentWarm: Color = Color(0xFFEFEBE0),
    val surfaceRecessedTrack: Color = Color(0xFFD7D1C1),
    val pineInk: Color = Color(0xFF11241E),
    val pineContainerMid: Color = Color(0xFF19322A),
    val borderStrong: Color = Color(0xFF11241E),
    val bevelShadow: Color = Color(0xFF11241E),
    val electricLichen: Color = Color(0xFFC9F23A),
    val signalPersimmon: Color = Color(0xFFFF521B),
    val persimmonTint: Color = Color(0xFFFFE6DD),
    val glacierFjord: Color = Color(0xFF158086),
    val fjordTint: Color = Color(0xFFDCEEEF),
)

/**
 * Primary Daylight palette: Piedra Caliza (#E4DFD1), Pergamino (#F8F5EC), Pino Profundo (#11241E),
 * Liquen Eléctrico (#C9F23A), Naranja Señal (#FF521B) and Azul Fiordo (#158086).
 */
val MeridianDayExtendedColors =
    KineticExtendedColors(
        canvasTop = Color(0xFFE4DFD1),
        canvasBottom = Color(0xFFDDD7C7),
        surfaceGlass = Color(0xFFF8F5EC),
        surfaceGlassRail = Color(0xFFF8F5EC),
        surfaceWing = Color(0xEFF8F5EC),
        surfaceStage = Color(0xFFFFFFFF),
        surfaceStageHighlight = Color(0xFFF5F1E6),
        borderSubtle = Color(0x3811241E),
        borderHighlight = Color(0xFF11241E),
        mintPrimary = Color(0xFF158086),
        onMintPrimary = Color(0xFFFFFFFF),
        cyanMid = Color(0xFF158086),
        violetSecondary = Color(0xFF11241E),
        coralEffort = Color(0xFFFF521B),
        coralDeep = Color(0xFFC23308),
        coralSoftText = Color(0xFFB82E04),
        inkPrimary = Color(0xFF11241E),
        inkSecondary = Color(0xFF55635D),
        inkDim = Color(0xFF7E8A84),
        danger = Color(0xFFC92A2A),
        ecorcheBaseTop = Color(0xFFF2EDE2),
        ecorcheBaseBottom = Color(0xFFDDD6C7),
        ecorcheRim = Color(0x3311241E),
        ecorcheCoreHot = Color(0xFFFFE6D5),
        canvasLimestone = Color(0xFFE4DFD1),
        surfaceParchment = Color(0xFFF8F5EC),
        surfaceParchmentWarm = Color(0xFFEFEBE0),
        surfaceRecessedTrack = Color(0xFFD7D1C1),
        pineInk = Color(0xFF11241E),
        pineContainerMid = Color(0xFF19322A),
        borderStrong = Color(0xFF11241E),
        bevelShadow = Color(0xFF11241E),
        electricLichen = Color(0xFFC9F23A),
        signalPersimmon = Color(0xFFFF521B),
        persimmonTint = Color(0xFFFFE6DD),
        glacierFjord = Color(0xFF158086),
        fjordTint = Color(0xFFDCEEEF),
    )

/**
 * Optional nocturnal variant: Pino Nocturno (`UI-0007` §4.1).
 */
val MeridianNightExtendedColors =
    KineticExtendedColors(
        canvasTop = Color(0xFF0E1A16),
        canvasBottom = Color(0xFF0A1310),
        surfaceGlass = Color(0xFF152620),
        surfaceGlassRail = Color(0xFF152620),
        surfaceWing = Color(0xEB152620),
        surfaceStage = Color(0xFFF6F3EA),
        surfaceStageHighlight = Color(0xFFEAE5D7),
        borderSubtle = Color(0x4D8BB0A3),
        borderHighlight = Color(0xFF3A5E52),
        mintPrimary = Color(0xFFC9F23A),
        onMintPrimary = Color(0xFF11241E),
        cyanMid = Color(0xFF28A5AC),
        violetSecondary = Color(0xFF28A5AC),
        coralEffort = Color(0xFFFF521B),
        coralDeep = Color(0xFFD93D0C),
        coralSoftText = Color(0xFFFF8F6B),
        inkPrimary = Color(0xFFF4F1E8),
        inkSecondary = Color(0xFFA3B5AE),
        inkDim = Color(0xFF72877F),
        danger = Color(0xFFFF5A5F),
        ecorcheBaseTop = Color(0xFFF2EDE2),
        ecorcheBaseBottom = Color(0xFFDDD6C7),
        ecorcheRim = Color(0x3311241E),
        ecorcheCoreHot = Color(0xFFFFE6D5),
        canvasLimestone = Color(0xFF0E1A16),
        surfaceParchment = Color(0xFF152620),
        surfaceParchmentWarm = Color(0xFF1B3029),
        surfaceRecessedTrack = Color(0xFF0B1512),
        pineInk = Color(0xFF091411),
        pineContainerMid = Color(0xFF132620),
        borderStrong = Color(0xFF3A5E52),
        bevelShadow = Color(0xFF050B09),
        electricLichen = Color(0xFFC9F23A),
        signalPersimmon = Color(0xFFFF521B),
        persimmonTint = Color(0xFF3B1D14),
        glacierFjord = Color(0xFF28A5AC),
        fjordTint = Color(0xFF123336),
    )

val LocalFitBudExtendedColors = staticCompositionLocalOf { MeridianDayExtendedColors }

/**
 * Semantic FitBud color constants aligned to FitBud Meridian (`UI-0007`).
 */
object FitBudColors {
    val BackgroundDark = Color(0xFF0E1A16)
    val SurfaceDark = Color(0xFF152620)
    val SurfaceElevatedDark = Color(0xFF1B3029)
    val SurfaceHighestDark = Color(0xFF233D34)
    val BorderDark = Color(0x4D8BB0A3)
    val OutlineDark = Color(0xFF3A5E52)
    val ScrimDark = Color(0xB8091310)

    val BackgroundLight = Color(0xFFE4DFD1)
    val SurfaceLight = Color(0xFFE4DFD1)
    val SurfaceContainerLight = Color(0xFFF8F5EC)
    val SurfaceElevatedLight = Color(0xFFEFEBE0)
    val SurfaceHighestLight = Color(0xFFD7D1C1)
    val OutlineLight = Color(0xFF11241E)
    val OutlineVariantLight = Color(0x3811241E)

    val PrimaryEmerald = Color(0xFFC9F23A)
    val PrimaryEmeraldLight = Color(0xFF158086)
    val PrimaryContainerDark = Color(0xFF1F382F)
    val PrimaryContainerLight = Color(0xFFDCEEEF)
    val OnPrimaryContainerLight = Color(0xFF11241E)
    val SecondaryTeal = Color(0xFF28A5AC)
    val SecondaryDay = Color(0xFF11241E)
    val SecondaryContainerDark = Color(0xFF183638)
    val SecondaryContainerLight = Color(0xFFEFEBE0)
    val OnSecondaryContainerLight = Color(0xFF11241E)

    val TextPrimaryDark = Color(0xFFF4F1E8)
    val TextSecondaryDark = Color(0xFFA3B5AE)
    val TextPrimaryLight = Color(0xFF11241E)
    val TextSecondaryLight = Color(0xFF55635D)

    val AlertDark = Color(0xFFFF521B)
    val AlertLight = Color(0xFFFF521B)
    val DangerDark = Color(0xFFFF5A5F)
    val DangerLight = Color(0xFFC92A2A)

    val Zone1Blue = Color(0xFF2B8A9E)
    val Zone2Emerald = Color(0xFF158086)
    val Zone3Amber = Color(0xFF6B8E23)
    val Zone4Orange = Color(0xFFE86F1C)
    val Zone5Coral = Color(0xFFFF521B)
    val ZoneBelowMuted = Color(0xFF7E8A84)

    val WarmupAmber = Color(0xFFD97706)
    val DropSetBlue = Color(0xFF158086)
    val FailureRed = Color(0xFFC92A2A)
    val PrGold = Color(0xFFFF521B)
    val SupersetCyan = Color(0xFF158086)
}

/**
 * Design tokens for spacing, Meridian architectural radii, borders, bevels, and accessible touch targets.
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
        val CornerSm = 10.dp
        val CornerMd = 13.dp
        val CornerLg = 18.dp
        val CornerSheet = 22.dp
        val CornerRail = 18.dp
        val CornerFull = 9999.dp

        val BorderArchitectural = 1.5.dp
        val BevelModule = 3.dp
        val BevelKeycap = 2.5.dp

        val TouchMin = 48.dp
        val TouchWorkout = 56.dp
        val IconButtonSize = 36.dp
        val TechAvatarSize = 56.dp
        val SupersetBarWidth = 3.dp
        val StatusDotSize = 8.dp
        val ZoneBarHeight = 8.dp
        val SceneryPortraitHeight = 220.dp
        val CourseProfileHeight = 36.dp
        val TechGridStep = 14.dp
    }
}

private val FitBudDarkColorScheme =
    darkColorScheme(
        primary = FitBudColors.PrimaryEmerald,
        onPrimary = Color(0xFF11241E),
        primaryContainer = FitBudColors.PrimaryContainerDark,
        onPrimaryContainer = FitBudColors.PrimaryEmerald,
        secondary = FitBudColors.SecondaryTeal,
        onSecondary = Color.White,
        secondaryContainer = FitBudColors.SecondaryContainerDark,
        onSecondaryContainer = Color(0xFFA7E8EC),
        tertiary = FitBudColors.AlertDark,
        onTertiary = Color.White,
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
        primary = FitBudColors.AlertLight,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFE6DD),
        onPrimaryContainer = Color(0xFF11241E),
        secondary = FitBudColors.PrimaryEmeraldLight,
        onSecondary = Color.White,
        secondaryContainer = FitBudColors.PrimaryContainerLight,
        onSecondaryContainer = FitBudColors.OnPrimaryContainerLight,
        tertiary = Color(0xFF11241E),
        onTertiary = Color(0xFFC9F23A),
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
                fontSize = 44.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.1).sp,
                fontFeatureSettings = "tnum",
            ),
        headlineMedium =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 26.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 20.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                fontFeatureSettings = "tnum",
            ),
        titleMedium =
            TextStyle(
                fontFamily = BodyFontFamily,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
            ),
        titleSmall =
            TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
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
                fontWeight = FontWeight.Medium,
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
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                fontFeatureSettings = "tnum",
            ),
        labelSmall =
            TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
            ),
    )

/**
 * Applies monospaced tabular numerals (`tnum`) to prevent horizontal digit jitter during live updates.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum")

val FitBudMicroLabelStyle =
    TextStyle(
        fontFamily = MonoFontFamily,
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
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
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) FitBudDarkColorScheme else FitBudLightColorScheme
    val extendedColors = if (darkTheme) MeridianNightExtendedColors else MeridianDayExtendedColors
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
