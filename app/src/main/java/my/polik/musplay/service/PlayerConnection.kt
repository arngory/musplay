package my.polik.musplay.service

import android.content.ComponentName
import android.content.Context
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/**
 * Process-wide owner of the single [MediaController].
 *
 * ViewModels come and go with screens/activity recreations; if each of them
 * built its own controller and re-ran queue restore, a fresh instance could
 * issue setMediaItems/prepare/seek on top of an already playing player —
 * audible glitches and corrupted playback state. The controller is created
 * once per process and intentionally never released: it dies with the process,
 * which is the lifetime of the playback UI anyway.
 */
object PlayerConnection {

    @Volatile
    private var future: ListenableFuture<MediaController>? = null

    fun controllerFuture(context: Context): ListenableFuture<MediaController> {
        return future ?: synchronized(this) {
            future ?: MediaController.Builder(
                context.applicationContext,
                SessionToken(
                    context.applicationContext,
                    ComponentName(context.applicationContext, MusicService::class.java)
                )
            ).buildAsync().also { future = it }
        }
    }
}
