package my.polik.musplay.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val uri: String,  // SAF document URI
    val title: String,
    val artist: String?,
    val album: String?,
    val duration: Long,
    val folderPath: String,
    val fileSize: Long,
    val addedDate: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    // File name (basename) — for matching .m3u playlist lines to tracks:
    // neither MediaStore URIs nor SAF URIs contain a readable path.
    val fileName: String = "",
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val lastPositionMs: Long = 0L
)

@Entity(tableName = "root_folders")
data class RootFolderEntity(
    @PrimaryKey val id: Int = 1,
    val uri: String,
    val name: String,
    val lastScanned: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    // Playlists from .m3u are recreated on every rescan; hand-made ones (on the
    // watch) are left untouched by the import.
    val fromM3u: Boolean = false
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackUri"])
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackUri: String,
    val position: Int
)
