package my.polik.musplay.complication

import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import my.polik.musplay.R
import my.polik.musplay.service.MusicService

/**
 * Skeleton for complication data source that returns short text.
 */
class MainComplicationService : SuspendingComplicationDataSourceService() {
    companion object {
        private const val TAG = "MainComplicationService"
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        Log.d(TAG, "getPreviewData called for type: $type")
        if (type != ComplicationType.SHORT_TEXT) {
            return null
        }
        return createComplicationData("Mon", "Monday")
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        Log.d(TAG, "onComplicationRequest called: ${request.toString()}")
        val mediaSession = MusicService.instance?.mediaSession
        
        val text = if (mediaSession != null && mediaSession.player.currentMediaItem != null) {
            mediaSession.player.currentMediaItem?.mediaMetadata?.title?.toString()
                ?: getString(R.string.unknown_title)
        } else {
            getString(R.string.nothing_playing)
        }

        return createComplicationData(text, getString(R.string.app_name))
    }

    private fun createComplicationData(text: String, contentDescription: String) =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder(contentDescription).build()
        ).build()
}
