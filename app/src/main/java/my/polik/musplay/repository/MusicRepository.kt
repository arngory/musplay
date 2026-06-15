package my.polik.musplay.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MusicRepository private constructor(
    context: Context,
    private val safManager: SAFManager
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _selectedFolderUri = MutableStateFlow(
        prefs.getString(KEY_FOLDER_URI, null)?.toUri()
    )
    val selectedFolderUri: StateFlow<Uri?> = _selectedFolderUri.asStateFlow()

    private val _useMediaStore = MutableStateFlow(prefs.getBoolean(KEY_USE_MEDIA_STORE, false))
    val useMediaStore: StateFlow<Boolean> = _useMediaStore.asStateFlow()

    fun setFolder(uri: Uri?) {
        _selectedFolderUri.value = uri
        prefs.edit { putString(KEY_FOLDER_URI, uri?.toString()) }
        if (uri != null) {
            safManager.persistFolderPermission(uri)
        }
    }

    fun setUseMediaStore(value: Boolean) {
        _useMediaStore.value = value
        prefs.edit { putBoolean(KEY_USE_MEDIA_STORE, value) }
    }

    /** Whether the user has granted access to a music source (SAF folder or shared library). */
    fun hasAccess(): Boolean {
        return _selectedFolderUri.value != null || _useMediaStore.value
    }

    fun getLastTrackUri(): String? = prefs.getString(KEY_LAST_TRACK_URI, null)

    fun getLastPositionMs(): Long = prefs.getLong(KEY_LAST_POSITION_MS, 0L)

    fun saveLastPlayback(trackUri: String, positionMs: Long) {
        prefs.edit {
            putString(KEY_LAST_TRACK_URI, trackUri)
            putLong(KEY_LAST_POSITION_MS, positionMs)
        }
    }

    companion object {
        private const val PREFS_NAME = "musplay_prefs"
        private const val KEY_FOLDER_URI = "selected_folder_uri"
        private const val KEY_USE_MEDIA_STORE = "use_media_store"
        private const val KEY_LAST_TRACK_URI = "last_track_uri"
        private const val KEY_LAST_POSITION_MS = "last_position_ms"

        @Volatile
        private var INSTANCE: MusicRepository? = null

        fun getInstance(context: Context): MusicRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MusicRepository(
                    context.applicationContext,
                    SAFManager(context.applicationContext)
                ).also { INSTANCE = it }
            }
        }
    }
}
