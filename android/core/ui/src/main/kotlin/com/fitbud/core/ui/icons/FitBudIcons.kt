@file:Suppress("MagicNumber")

package com.fitbud.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Custom lightweight Material-style 24dp vector icons for FitBud tabs and actions.
 */
object FitBudIcons {
    val Train: ImageVector by lazy {
        buildIcon(
            "FitBudTrain",
            "M13 2L4 14h6l-1 8 9-12h-6l1-8z",
        )
    }
    val Explore: ImageVector by lazy {
        buildIcon(
            "FitBudExplore",
            "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm3.8 6.2l-2.3 5.3-5.3 2.3 2.3-5.3 5.3-2.3z",
        )
    }
    val History: ImageVector by lazy {
        buildIcon(
            "FitBudHistory",
            "M5 19h3v-7H5v7zm5.5 0h3V5h-3v14zm5.5 0h3v-4h-3v4z",
        )
    }
    val Devices: ImageVector by lazy {
        buildIcon(
            "FitBudDevices",
            "M17.71 7.71L12 2h-1v7.59L6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 11 14.41V22h1l5.71-5.71" +
                "-4.3-4.29 4.3-4.29zM13 5.83l1.88 1.88L13 9.59V5.83zm1.88 10.46L13 18.17v-3.76l1.88 1.88z",
        )
    }
    val Profile: ImageVector by lazy {
        buildIcon(
            "FitBudProfile",
            "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-4.4 0-8 2-8 4.5V21h16v-2.5c0-2.5-3.6-4.5-8-4.5z",
        )
    }
    val Home: ImageVector by lazy {
        buildIcon(
            "FitBudHome",
            "M12 3l9 8h-3v9h-5v-6h-2v6H6v-9H3l9-8z",
        )
    }
    val Add: ImageVector by lazy {
        buildIcon(
            "FitBudAdd",
            "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
        )
    }
    val Edit: ImageVector by lazy {
        buildIcon(
            "FitBudEdit",
            "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zm17.71-10.21a1 1 0 0 0 0-1.41l-2.34-2.34" +
                "a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z",
        )
    }
    val Delete: ImageVector by lazy {
        buildIcon(
            "FitBudDelete",
            "M6 19a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
        )
    }
    val Export: ImageVector by lazy {
        buildIcon(
            "FitBudExport",
            "M5 20h14v-2H5v2zm7-16l-5 5h3v5h4V9h3l-5-5z",
        )
    }

    val Import: ImageVector by lazy {
        buildIcon(
            "FitBudImport",
            "M5 20h14v-2H5v2zm14-9h-4V3H9v6H5l7 7 7-7z",
        )
    }

    val Timer: ImageVector by lazy {
        buildIcon(
            "FitBudTimer",
            "M15 1H9v2h6V1zm-4 13h2V8h-2v6zm8.03-6.61l1.42-1.42c-.43-.51-.9-.99-1.41-1.41l-1.42 1.42" +
                "C16.07 4.74 14.12 4 12 4c-4.97 0-9 4.03-9 9s4.02 9 9 9 9-4.03 9-9c0-2.12-.74-4.07-1.97-5.61z" +
                "M12 20c-3.87 0-7-3.13-7-7s3.13-7 7-7 7 3.13 7 7-3.13 7-7 7z",
        )
    }

    val Visibility: ImageVector by lazy {
        buildIcon(
            "FitBudVisibility",
            "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5z" +
                "M12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5z" +
                "m0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z",
        )
    }

    val VisibilityOff: ImageVector by lazy {
        buildIcon(
            "FitBudVisibilityOff",
            "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92" +
                "c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16" +
                "C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12" +
                "c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27z" +
                "M7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55" +
                "c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2z" +
                "m4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z",
        )
    }

    val Tune: ImageVector by lazy {
        buildIcon(
            "FitBudTune",
            "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2z" +
                "M7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z",
        )
    }

    private fun buildIcon(
        name: String,
        svgPathData: String,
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
                    fill = SolidColor(Color.Black),
                )
            }.build()
}
