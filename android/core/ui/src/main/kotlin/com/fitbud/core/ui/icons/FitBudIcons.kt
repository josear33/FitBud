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
