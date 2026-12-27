@file:Suppress("MagicNumber")

package com.fitbud.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Unified Kinetic Ribbon geometric stroke icon set (`24dp`, `1.85dp` stroke, rounded caps/joins).
 * Legacy icon names are preserved for backward compatibility across modules.
 */
object FitBudIcons {
    // Primary Thumb Rail & Navigation Icons
    val RailHome: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudRailHome",
            "M4 11.2L12 4.5l8 6.7V19a1.5 1.5 0 0 1-1.5 1.5H14.5v-5.5h-5v5.5H5.5A1.5 1.5 0 0 1 4 19v-7.8z",
        )
    }
    val RailTrain: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudRailTrain",
            "M3 10.5v3M6 8v8M18 8v8M21 10.5v3M6 12h12",
        )
    }
    val RailRowing: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudRailRowing",
            "M4 18c2-1.4 4-1.4 6 0s4 1.4 6 0 3.2-1.1 4-.4M7.5 13l5-6.5M11.5 13.5l6.5-5M15.5 6.5l2.5 2",
        )
    }
    val RailStrength: ImageVector by lazy { RailTrain }
    val RailHealth: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudRailHealth",
            "M3.5 12h3.5l2.2-5 3.6 10 2.2-5h5.5",
        )
    }
    val RailSettings: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudRailSettings",
            "M12 8.8a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4z" +
                "M12 3.5v2.2M12 18.3v2.2M3.5 12h2.2M18.3 12h2.2" +
                "M6 6l1.6 1.6M16.4 16.4L18 18M18 6l-1.6 1.6M7.6 16.4L6 18",
        )
    }
    val BackChevron: ImageVector by lazy {
        buildStrokeIcon("FitBudBackChevron", "M15 5l-7 7 7 7")
    }

    // Contextual Rail Action Icons
    val ActionAdd: ImageVector by lazy {
        buildStrokeIcon("FitBudActionAdd", "M12 5v14M5 12h14")
    }
    val ActionNotes: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudActionNotes",
            "M6 4.5h9l3.5 3.5V19a1.5 1.5 0 0 1-1.5 1.5H6A1.5 1.5 0 0 1 4.5 19V6A1.5 1.5 0 0 1 6 4.5z" +
                "M8.5 11h7M8.5 15h4.5",
        )
    }
    val ActionDone: ImageVector by lazy {
        buildStrokeIcon("FitBudActionDone", "M5 12.5l4.5 4.5L19 7.5")
    }

    // Exercise Thread Icons
    val ExBench: ImageVector by lazy {
        buildStrokeIcon("FitBudExBench", "M4 13h16M7 9v8M17 9v8M9.5 16.5h5")
    }
    val ExRow: ImageVector by lazy {
        buildStrokeIcon("FitBudExRow", "M4.5 14l5-6M9.5 16l6.5-7M4 19c2.5-1.2 5.5-1.2 8 0s5.5 1.2 8 0")
    }
    val ExSquat: ImageVector by lazy {
        buildStrokeIcon("FitBudExSquat", "M12 5.5a1.5 1.5 0 1 0 0 .01M6.5 8.5h11M8 19l2-5.5 2 2 2-2 2 5.5")
    }
    val ExCore: ImageVector by lazy {
        buildStrokeIcon("FitBudExCore", "M12 4.5l7 7.5-7 7.5-7-7.5zM12 9v6M9 12h6")
    }
    val ExOverhead: ImageVector by lazy {
        buildStrokeIcon("FitBudExOverhead", "M12 19V6M7 10.5l5-4.5 5 4.5M5 6h14")
    }
    val ExDeadlift: ImageVector by lazy {
        buildStrokeIcon("FitBudExDeadlift", "M4 17.5h16M6 14v7M18 14v7M9.5 17.5l2.5-9 2.5 9")
    }
    val ExPullup: ImageVector by lazy {
        buildStrokeIcon("FitBudExPullup", "M4 6h16M12 10.5a1.5 1.5 0 1 0 0 .01M8 14l4-3 4 3M10 19l2-5 2 5")
    }

    // Telemetry & Wellness Icons
    val SleepMoon: ImageVector by lazy {
        buildStrokeIcon("FitBudSleepMoon", "M18.5 14.5A7 7 0 0 1 9.5 5.5a7.5 7.5 0 1 0 9 9z")
    }
    val HrvWave: ImageVector by lazy {
        buildStrokeIcon("FitBudHrvWave", "M3 13h3.2l1.8-4.5 3.2 8 2.4-6 1.8 2.5H21")
    }
    val HeartRhr: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudHeartRhr",
            "M12 19.5s-7-4.4-7-9.6a4 4 0 0 1 7-2.6 4 4 0 0 1 7 2.6c0 5.2-7 9.6-7 9.6z",
        )
    }
    val FlameKcal: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudFlameKcal",
            "M12 3.8c1.5 2.5 4.8 4.4 4.8 9a4.8 4.8 0 0 1-9.6 0" +
                "c0-2.5 1.4-4.7 2.8-6 .2 1.7 1.1 2.5 2 2.5.4-1.8.4-3.7 0-5.5z",
        )
    }
    val DistanceWave: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudDistanceWave",
            "M3.5 9c2.5-2 5.5-2 8.5 0s6 2 8.5 0M3.5 15c2.5-2 5.5-2 8.5 0s6 2 8.5 0",
        )
    }
    val TimerClock: ImageVector by lazy {
        buildStrokeIcon("FitBudTimerClock", "M12 4.5a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15zM12 8v4l2.8 1.8")
    }
    val BleFtms: ImageVector by lazy {
        buildStrokeIcon("FitBudBleFtms", "M7.5 7.5l9 9-4.5 4v-17l4.5 4-9 9")
    }
    val WearOsWatch: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudWearOsWatch",
            "M8 8.5a4 4 0 0 1 8 0v7a4 4 0 0 1-8 0zM9.5 4.5h5M9.5 19.5h5",
        )
    }
    val AiSparkle: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudAiSparkle",
            "M12 3.5l1.9 5.6 5.6 1.9-5.6 1.9L12 18.5l-1.9-5.6-5.6-1.9 5.6-1.9z",
        )
    }
    val TrophyPr: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudTrophyPr",
            "M7.5 5h9v4.5a4.5 4.5 0 0 1-9 0V5zM7.5 6.5H5v2a3 3 0 0 0 2.8 3" +
                "M16.5 6.5H19v2a3 3 0 0 1-2.8 3M12 14v4M9 19h6",
        )
    }

    // Legacy Aliases (Unified Kinetic Stroke Style)
    val Train: ImageVector by lazy { RailTrain }
    val Explore: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudExplore",
            "M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM14.8 9.2l-1.8 4.4-4.4 1.8 1.8-4.4z",
        )
    }
    val History: ImageVector by lazy {
        buildStrokeIcon("FitBudHistory", "M5.5 19v-5.5M12 19V5.5M18.5 19v-8.5")
    }
    val Devices: ImageVector by lazy { BleFtms }
    val Profile: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudProfile",
            "M12 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM5.5 19.5c0-3.2 2.9-5.5 6.5-5.5s6.5 2.3 6.5 5.5",
        )
    }
    val Home: ImageVector by lazy { RailHome }
    val Add: ImageVector by lazy { ActionAdd }
    val Edit: ImageVector by lazy {
        buildStrokeIcon("FitBudEdit", "M4.5 19.5h4l10-10-4-4-10 10v4zM13 7l4 4")
    }
    val Delete: ImageVector by lazy {
        buildStrokeIcon("FitBudDelete", "M5.5 7h13M9.5 7V4.5h5V7M7.5 7l.8 12h7.4l.8-12")
    }
    val Export: ImageVector by lazy {
        buildStrokeIcon("FitBudExport", "M12 15V4.5M8 8.5l4-4 4 4M5 18.5h14")
    }
    val Import: ImageVector by lazy {
        buildStrokeIcon("FitBudImport", "M12 4.5V15M8 11l4 4 4-4M5 18.5h14")
    }
    val Timer: ImageVector by lazy { TimerClock }
    val Visibility: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudVisibility",
            "M2.8 12s3.5-6 9.2-6 9.2 6 9.2 6-3.5 6-9.2 6-9.2-6-9.2-6zM12 9.5a2.5 2.5 0 1 0 0 5",
        )
    }
    val VisibilityOff: ImageVector by lazy {
        buildStrokeIcon(
            "FitBudVisibilityOff",
            "M4 4l16 16M9.9 6.3A9.6 9.6 0 0 1 12 6c5.7 0 9.2 6 9.2 6a14 14 0 0 1-2.5 3.2" +
                "M6.5 8.2A14 14 0 0 0 2.8 12s3.5 6 9.2 6c1.5 0 2.9-.4 4.1-1",
        )
    }
    val Tune: ImageVector by lazy {
        buildStrokeIcon("FitBudTune", "M4 7h9M17 7h3M4 17h3M11 17h9M15 5v4M9 15v4")
    }

    private fun buildStrokeIcon(
        name: String,
        svgPathData: String,
        strokeWidth: Float = 1.85f,
    ): ImageVector =
        ImageVector
            .Builder(
                name = name,
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                addPath(
                    pathData = PathParser().parsePathString(svgPathData).toNodes(),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }.build()
}
