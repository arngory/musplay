package my.polik.musplay.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RootFolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRootFolder(folder: RootFolderEntity)

    @Query("SELECT * FROM root_folders WHERE id = 1")
    fun getRootFolder(): Flow<RootFolderEntity?>

    @Query("SELECT uri FROM root_folders WHERE id = 1")
    suspend fun getRootFolderUri(): String?

    @Query("UPDATE root_folders SET lastScanned = :timestamp WHERE id = 1")
    suspend fun updateLastScanned(timestamp: Long)

    @Query("DELETE FROM root_folders")
    suspend fun clear()
}
