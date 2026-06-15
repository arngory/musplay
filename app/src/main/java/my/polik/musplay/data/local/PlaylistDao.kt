package my.polik.musplay.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY name ASC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    /**
     * Tracks of one playlist in playlist order. A JOIN keeps deleted tracks
     * out automatically — entries whose file disappeared just don't resolve.
     */
    @Query(
        """SELECT tracks.* FROM tracks
           INNER JOIN playlist_tracks ON playlist_tracks.trackUri = tracks.uri
           WHERE playlist_tracks.playlistId = :playlistId
           ORDER BY playlist_tracks.position ASC"""
    )
    fun getPlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(tracks: List<PlaylistTrackEntity>)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Transaction
    suspend fun appendTrack(playlistId: Long, trackUri: String) {
        insertPlaylistTracks(
            listOf(PlaylistTrackEntity(playlistId, trackUri, nextPosition(playlistId)))
        )
    }

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackUri = :trackUri")
    suspend fun removeTrack(playlistId: Long, trackUri: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylistRow(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracks(playlistId: Long)

    @Transaction
    suspend fun deletePlaylist(playlistId: Long) {
        deletePlaylistTracks(playlistId)
        deletePlaylistRow(playlistId)
    }

    @Query("SELECT id FROM playlists WHERE fromM3u = 1")
    suspend fun getM3uPlaylistIds(): List<Long>

    /**
     * Replaces all .m3u-imported playlists with a fresh import result.
     * Hand-made (on-watch) playlists are untouched.
     */
    @Transaction
    suspend fun replaceM3uPlaylists(playlists: List<Pair<PlaylistEntity, List<String>>>) {
        getM3uPlaylistIds().forEach { deletePlaylist(it) }
        playlists.forEach { (playlist, uris) ->
            val id = insertPlaylist(playlist)
            insertPlaylistTracks(
                uris.mapIndexed { index, uri -> PlaylistTrackEntity(id, uri, index) }
            )
        }
    }
}
