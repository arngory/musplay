package my.polik.musplay.repository

import android.content.Context
import android.content.Intent
import android.net.Uri

class SAFManager(private val context: Context) {

    /**
     * Persist permissions for the given folder URI
     */
    fun persistFolderPermission(uri: Uri) {
        // Only request the read grant - the picker intent only grants read access,
        // and a music player has no business requesting write access to user storage.
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }
}
