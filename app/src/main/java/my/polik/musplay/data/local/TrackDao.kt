package my.polik.musplay.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTracksIgnore(tracks: List<TrackEntity>): List<Long>

    @Query(
        """UPDATE tracks SET title = :title, artist = :artist, album = :album,
           duration = :duration, folderPath = :folderPath, fileSize = :fileSize,
           fileName = :fileName WHERE uri = :uri"""
    )
    suspend fun updateMetadata(
        uri: String,
        title: String,
        artist: String?,
        album: String?,
        duration: Long,
        folderPath: String,
        fileSize: Long,
        fileName: String
    )

    /**
     * Rescan-safe upsert: REPLACE would wipe user state (isFavorite, playCount,
     * lastPlayedAt, lastPositionMs) on every library rescan, so new rows are
     * inserted and existing rows only get their metadata columns refreshed.
     */
    @Transaction
    suspend fun upsertPreservingUserData(tracks: List<TrackEntity>) {
        val results = insertTracksIgnore(tracks)
        tracks.forEachIndexed { index, track ->
            if (results[index] == -1L) {
                updateMetadata(
                    uri = track.uri,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    duration = track.duration,
                    folderPath = track.folderPath,
                    fileSize = track.fileSize,
                    fileName = track.fileName
                )
            }
        }
    }

    @Query("SELECT * FROM tracks ORDER BY title ASC")
    fun getAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE title LIKE :query OR artist LIKE :query")
    fun searchTracks(query: String): Flow<List<TrackEntity>>

    @Query("DELETE FROM tracks")
    suspend fun deleteAllTracks()

    /**
     * Removes tracks that disappeared from the source since the last scan.
     * Watch libraries are small, so the IN-list stays well under SQLite's
     * variable limit.
     */
    @Query("DELETE FROM tracks WHERE uri NOT IN (:uris)")
    suspend fun deleteAllExcept(uris: List<String>)

    @Query("DELETE FROM tracks WHERE uri = :uri")
    suspend fun deleteTrackByUri(uri: String)

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun getTrackCount(): Int

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE uri = :uri")
    suspend fun setFavorite(uri: String, isFavorite: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun incrementPlayCount(uri: String, playedAt: Long)

    @Query("UPDATE tracks SET lastPositionMs = :positionMs WHERE uri = :uri")
    suspend fun setLastPosition(uri: String, positionMs: Long)
}
