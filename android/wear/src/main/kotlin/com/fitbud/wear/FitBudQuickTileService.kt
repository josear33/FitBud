package com.fitbud.wear

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Wear OS Quick Launch Tile (`PROTO-0003` v2.0 / `TASK-0006`) allowing one-tap launch into FitBud.
 */
class FitBudQuickTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val launchAction =
            ActionBuilders.LaunchAction
                .Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity
                        .Builder()
                        .setPackageName(packageName)
                        .setClassName(WearMainActivity::class.java.name)
                        .build(),
                ).build()
        val clickable =
            ModifiersBuilders.Clickable
                .Builder()
                .setId(CLICK_ID_LAUNCH)
                .setOnClick(launchAction)
                .build()
        val content =
            LayoutElementBuilders.Column
                .Builder()
                .addContent(
                    LayoutElementBuilders.Text
                        .Builder()
                        .setText("FitBud")
                        .build(),
                ).addContent(
                    LayoutElementBuilders.Text
                        .Builder()
                        .setText("Entrenar ahora")
                        .build(),
                ).setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(clickable).build())
                .build()
        val timeline =
            TimelineBuilders.Timeline
                .Builder()
                .addTimelineEntry(
                    TimelineBuilders.TimelineEntry
                        .Builder()
                        .setLayout(LayoutElementBuilders.Layout.Builder().setRoot(content).build())
                        .build(),
                ).build()
        val tile =
            TileBuilders.Tile
                .Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setTileTimeline(timeline)
                .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(
            ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build(),
        )

    companion object {
        private const val RESOURCES_VERSION = "1"
        private const val CLICK_ID_LAUNCH = "fitbud_tile_launch"
    }
}
