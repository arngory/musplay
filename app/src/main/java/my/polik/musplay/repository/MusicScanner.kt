package my.polik.musplay.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import my.polik.musplay.data.local.PlaylistDao
import my.polik.musplay.data.local.PlaylistEntity
import my.polik.musplay.data.local.RootFolderDao
import my.polik.musplay.data.local.TrackDao
import my.polik.musplay.data.local.TrackEntity
import my.polik.musplay.R
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

class MusicScanner(
    private val context: Context,
    private val trackDao: TrackDao,
    private val rootFolderDao: RootFolderDao,
    private val playlistDao: PlaylistDao? = null
) {
    sealed class ScanState {
        object Idle : ScanState()
        data class Scanning(val progress: Float, val currentFile: String) : ScanState()
        data class Completed(val tracksFound: Int) : ScanState()
        data class Error(val message: String) : ScanState()
    }

    suspend fun scanFolder(rootUri: Uri, onProgress: (ScanState) -> Unit = {}) {
        withContext(Dispatchers.IO) {
            try {
                onProgress(ScanState.Scanning(0f, context.getString(R.string.scanner_preparing)))

                val rootDoc = DocumentFile.fromTreeUri(context, rootUri)
                if (rootDoc == null || !rootDoc.isDirectory) {
                    onProgress(ScanState.Error(context.getString(R.string.scanner_invalid_folder)))
                    return@withContext
                }

                val tracks = mutableListOf<TrackEntity>()
                val playlistFiles = mutableListOf<DocumentFile>()
                val totalFiles = countFiles(rootDoc)
                var filesProcessed = 0

                scanRecursively(rootDoc, "", tracks, playlistFiles) { file ->
                    filesProcessed++
                    val progress = filesProcessed.toFloat() / totalFiles.toFloat()
                    onProgress(ScanState.Scanning(progress, file.name ?: context.getString(R.string.unknown_title)))
                }

                replaceLibrary(tracks)
                importM3uPlaylists(tracks, playlistFiles.mapNotNull { doc ->
                    val name = doc.name ?: return@mapNotNull null
                    runCatching {
                        context.contentResolver.openInputStream(doc.uri)?.use {
                            name to it.readBytes().decodeToString()
                        }
                    }.getOrNull()
                })
                rootFolderDao.updateLastScanned(System.currentTimeMillis())

                onProgress(ScanState.Completed(tracks.size))
            } catch (e: Exception) {
                onProgress(ScanState.Error(e.message ?: context.getString(R.string.scanner_unknown_error)))
            }
        }
    }

    /**
     * adb-pushed (or otherwise copied) files are invisible to MediaStore until
     * something asks the indexer to look at them — MediaProvider on API 30
     * doesn't watch the filesystem reliably (and can come up empty after an
     * emulator reboot). Sweep the public Music folder and feed every audio
     * file to [MediaScannerConnection] before querying, so "Rescan library"
     * actually picks up freshly added files.
     */
    private suspend fun indexMusicFolder() {
        val paths = publicMusicDir().walkTopDown()
            .filter { it.isFile && isMusicFileName(it.name) }
            .map { it.absolutePath }
            .toList()
        if (paths.isEmpty()) return
        withTimeoutOrNull(INDEX_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val remaining = AtomicInteger(paths.size)
                MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ ->
                    if (remaining.decrementAndGet() == 0 && cont.isActive) {
                        cont.resume(Unit)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION") // no non-deprecated path to the public Music folder
    private fun publicMusicDir(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

    /**
     * Incremental library update: upsert the scanned tracks (preserving
     * per-track user data — favorites, play stats, resume positions), then
     * drop the ones that disappeared. Unlike the old deleteAll+insertAll this
     * never leaves the table empty mid-scan, so the UI (and queue restore)
     * never observes a blinking empty library.
     */
    private suspend fun replaceLibrary(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) {
            trackDao.deleteAllTracks()
            return
        }
        trackDao.upsertPreservingUserData(tracks)
        trackDao.deleteAllExcept(tracks.map { it.uri })
    }

    /**
     * Re-imports .m3u/.m3u8 playlists found next to the music. Imported
     * playlists are fully replaced on every scan (the files on disk are the
     * source of truth); playlists created on the watch are left alone.
     */
    private suspend fun importM3uPlaylists(
        tracks: List<TrackEntity>,
        playlistContents: List<Pair<String, String>>
    ) {
        val dao = playlistDao ?: return
        val uriByFileName = tracks
            .filter { it.fileName.isNotEmpty() }
            .associate { it.fileName.lowercase() to it.uri }
        val imported = playlistContents.mapNotNull { (fileName, content) ->
            val parsed = M3uParser.parse(fileName, content)
            val uris = M3uParser.resolve(parsed, uriByFileName)
            if (uris.isEmpty()) null
            else PlaylistEntity(name = parsed.name, fromM3u = true) to uris
        }
        dao.replaceM3uPlaylists(imported)
    }

    /**
     * Scans the device's shared audio library via MediaStore. Used as a
     * fallback when no SAF folder picker is available (e.g. on Wear OS).
     */
    suspend fun scanMediaStore(onProgress: (ScanState) -> Unit = {}) {
        withContext(Dispatchers.IO) {
            try {
                onProgress(ScanState.Scanning(0f, context.getString(R.string.scanner_preparing)))

                indexMusicFolder()

                val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    MediaStore.Audio.Media.DISPLAY_NAME
                )
                val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

                val tracks = mutableListOf<TrackEntity>()
                context.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                    val total = cursor.count
                    var processed = 0

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(collection, id)
                        val title = cursor.getString(titleCol) ?: context.getString(R.string.unknown_title)

                        tracks.add(
                            TrackEntity(
                                title = title,
                                artist = cursor.getString(artistCol),
                                album = cursor.getString(albumCol),
                                uri = uri.toString(),
                                duration = cursor.getLong(durationCol),
                                folderPath = cursor.getString(pathCol) ?: "",
                                fileSize = cursor.getLong(sizeCol),
                                fileName = cursor.getString(nameCol) ?: ""
                            )
                        )

                        processed++
                        onProgress(ScanState.Scanning(processed.toFloat() / total.toFloat(), title))
                    }
                }

                replaceLibrary(tracks)
                importM3uPlaylists(tracks, publicMusicDir().walkTopDown()
                    .filter { it.isFile && M3uParser.isPlaylistFileName(it.name) }
                    .mapNotNull { file ->
                        runCatching { file.name to file.readText() }.getOrNull()
                    }
                    .toList())
                rootFolderDao.updateLastScanned(System.currentTimeMillis())

                onProgress(ScanState.Completed(tracks.size))
            } catch (e: Exception) {
                onProgress(ScanState.Error(e.message ?: context.getString(R.string.scanner_unknown_error)))
            }
        }
    }

    private fun scanRecursively(
        folder: DocumentFile,
        currentPath: String,
        tracks: MutableList<TrackEntity>,
        playlistFiles: MutableList<DocumentFile>,
        onFileProcessed: (DocumentFile) -> Unit
    ) {
        folder.listFiles().forEach { file ->
            val path = "$currentPath/${file.name}"
            if (file.isDirectory) {
                scanRecursively(file, path, tracks, playlistFiles, onFileProcessed)
            } else if (isMusicFile(file)) {
                val track = extractMetadata(file, path)
                tracks.add(track)
                onFileProcessed(file)
            } else if (M3uParser.isPlaylistFileName(file.name)) {
                playlistFiles.add(file)
            }
        }
    }

    private fun isMusicFile(file: DocumentFile): Boolean = isMusicFileName(file.name)

    companion object {
        private const val INDEX_TIMEOUT_MS = 10_000L
        private val MUSIC_EXTENSIONS = setOf("mp3", "flac", "m4a", "ogg", "opus", "wav")

        /** Pure name-based check, extracted from [isMusicFile] for unit tests. */
        fun isMusicFileName(name: String?): Boolean {
            val extension = name?.substringAfterLast('.', "")?.lowercase() ?: return false
            return extension in MUSIC_EXTENSIONS
        }
    }

    private fun extractMetadata(file: DocumentFile, path: String): TrackEntity {
        val retriever = MediaMetadataRetriever()
        return try {
            context.contentResolver.openFileDescriptor(file.uri, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)

                val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?: file.name?.removeSuffix(getExtension(file.name))
                    ?: context.getString(R.string.unknown_title)

                val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLong() ?: 0L
                val fileSize = file.length()

                TrackEntity(
                    title = title,
                    artist = artist,
                    album = album,
                    uri = file.uri.toString(),
                    duration = duration,
                    folderPath = path,
                    fileSize = fileSize,
                    fileName = file.name ?: ""
                )
            } ?: fallbackEntity(file, path)
        } catch (e: Exception) {
            fallbackEntity(file, path)
        } finally {
            retriever.release()
        }
    }

    private fun fallbackEntity(file: DocumentFile, path: String) = TrackEntity(
        title = file.name ?: context.getString(R.string.unknown_title),
        artist = null,
        album = null,
        uri = file.uri.toString(),
        duration = 0L,
        folderPath = path,
        fileSize = file.length(),
        fileName = file.name ?: ""
    )

    private fun getExtension(fileName: String?): String {
        return fileName?.substringAfterLast('.', "") ?: ""
    }

    private fun countFiles(rootDoc: DocumentFile): Int {
        var count = 0

        fun walk(folder: DocumentFile) {
            folder.listFiles().forEach { file ->
                if (file.isDirectory) {
                    walk(file)
                } else if (isMusicFile(file)) {
                    count++
                }
            }
        }

        walk(rootDoc)
        return if (count == 0) 1 else count
    }
}
