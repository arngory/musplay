package my.polik.musplay.tile

import android.content.Context
import android.util.Log
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.Typography.BODY_LARGE
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.Futures
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tooling.preview.devices.WearDevices
import my.polik.musplay.R
import com.google.common.util.concurrent.ListenableFuture
import my.polik.musplay.service.MusicService

private const val RESOURCES_VERSION = "0"

private const val TAG = "MainTileService"

class MainTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        Log.d(TAG, "onTileRequest called: ${requestParams.toString()}")
        return Futures.immediateFuture(tile(requestParams, this))
    }

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> {
        Log.d(TAG, "onTileResourcesRequest called: ${requestParams.toString()}")
        return Futures.immediateFuture(resources(requestParams))
    }
}

private fun resources(requestParams: ResourcesRequest): Resources {
    return Resources.Builder()
        .setVersion(RESOURCES_VERSION)
        .build()
}

private fun tile(
    requestParams: RequestBuilders.TileRequest,
    context: Context,
): TileBuilders.Tile {
    val mediaSession = MusicService.instance?.mediaSession
    val currentTrackTitle = if (mediaSession != null && mediaSession.player.currentMediaItem != null) {
        mediaSession.player.currentMediaItem?.mediaMetadata?.title
            ?: context.getString(R.string.unknown_title)
    } else {
        context.getString(R.string.nothing_playing)
    }

    val currentTrackArtist = if (mediaSession != null && mediaSession.player.currentMediaItem != null) {
        mediaSession.player.currentMediaItem?.mediaMetadata?.artist
            ?: context.getString(R.string.unknown_artist)
    } else {
        ""
    }

    return TileBuilders.Tile.Builder()
        .setResourcesVersion(RESOURCES_VERSION)
        .setTileTimeline(
            TimelineBuilders.Timeline.fromLayoutElement(
                materialScope(context, requestParams.deviceConfiguration) {
                    primaryLayout(
                        mainSlot = {
                            text(
                                currentTrackTitle.toString().layoutString,
                                typography = BODY_LARGE
                            )
                            text(
                                currentTrackArtist.toString().layoutString,
                                typography = BODY_LARGE
                            )
                        }
                    )
                }
            )
        )
        .build()
}

@Preview(device = WearDevices.SMALL_ROUND)
@Preview(device = WearDevices.LARGE_ROUND)
fun tilePreview(context: Context) = TilePreviewData(::resources) {
    tile(it, context)
}
