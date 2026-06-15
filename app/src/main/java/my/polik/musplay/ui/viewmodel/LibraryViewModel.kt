package my.polik.musplay.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.polik.musplay.data.local.MusicDatabase
import my.polik.musplay.data.local.PlaylistEntity
import my.polik.musplay.data.local.TrackEntity
import my.polik.musplay.presentation.MainActivityHolder
import my.polik.musplay.repository.MusicRepository
import my.polik.musplay.repository.MusicScanner

sealed class LibraryUiState {
    object Empty : LibraryUiState()
    data class Scanning(val progress: Float, val currentFile: String) : LibraryUiState()
    data class Loaded(val tracks: List<TrackEntity>) : LibraryUiState()
    data class Error(val message: String) : LibraryUiState()
}

class LibraryViewModel(
    application: Application,
    private val repository: MusicRepository
) : AndroidViewModel(application) {

    private val db = MusicDatabase.getInstance(application)
    private val playlistDao = db.playlistDao()
    private val scanner =
        MusicScanner(application, db.trackDao(), db.rootFolderDao(), playlistDao)

    private val _scanState = MutableStateFlow<MusicScanner.ScanState?>(null)

    private val tracks: StateFlow<List<TrackEntity>> = db.trackDao().getAllTracks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val playlists: StateFlow<List<PlaylistEntity>> = playlistDao.getAllPlaylists()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val uiState: StateFlow<LibraryUiState> = combine(
        _scanState,
        tracks,
        repository.selectedFolderUri,
        repository.useMediaStore
    ) { scanState, tracks, folderUri, useMediaStore ->
        when {
            scanState is MusicScanner.ScanState.Scanning ->
                LibraryUiState.Scanning(scanState.progress, scanState.currentFile)
            scanState is MusicScanner.ScanState.Error ->
                LibraryUiState.Error(scanState.message)
            folderUri == null && !useMediaStore -> LibraryUiState.Empty
            else -> LibraryUiState.Loaded(tracks)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState.Empty
    )

    init {
        // Re-scan on every launch so the library reflects files added/removed
        // since the last run (e.g. tracks pushed onto shared storage).
        viewModelScope.launch {
            val folderUri = repository.selectedFolderUri.value
            when {
                folderUri != null -> scanFolder(folderUri)
                repository.useMediaStore.value -> scanMediaStore()
            }
        }
    }

    fun scanFolder(uri: Uri) {
        viewModelScope.launch {
            repository.setFolder(uri)
            scanner.scanFolder(uri) { state ->
                _scanState.value = when (state) {
                    is MusicScanner.ScanState.Completed -> null
                    else -> state
                }
            }
        }
    }

    fun scanMediaStore() {
        viewModelScope.launch {
            scanner.scanMediaStore { state ->
                _scanState.value = when (state) {
                    is MusicScanner.ScanState.Completed -> null
                    else -> state
                }
            }
        }
    }

    fun removeTrack(track: TrackEntity) {
        viewModelScope.launch {
            db.trackDao().deleteTrackByUri(track.uri)
        }
    }

    /**
     * Deletes the track's actual file from the watch. A SAF URI is deleted
     * directly (the tree grant already exists); a MediaStore URI directly only
     * for files owned by the app (received over Wi-Fi); for foreign ones (adb
     * push) API 30+ throws SecurityException — then a system confirmation via
     * [my.polik.musplay.presentation.MainActivity.launchDeleteRequest].
     */
    fun deleteTrackFromDevice(track: TrackEntity) {
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val uri = track.uri.toUri()
            val resolver = context.contentResolver
            val deletedNow = try {
                if (DocumentsContract.isDocumentUri(context, uri)) {
                    DocumentsContract.deleteDocument(resolver, uri)
                } else {
                    resolver.delete(uri, null, null) > 0
                }
            } catch (e: SecurityException) {
                val request = MediaStore.createDeleteRequest(resolver, listOf(uri))
                withContext(Dispatchers.Main) {
                    MainActivityHolder.activity.launchDeleteRequest(request.intentSender) { confirmed ->
                        if (confirmed) removeTrack(track)
                    }
                }
                false
            } catch (e: Exception) {
                Log.w("LibraryViewModel", "Failed to delete ${track.uri}", e)
                false
            }
            if (deletedNow) {
                db.trackDao().deleteTrackByUri(track.uri)
            }
        }
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch {
            db.trackDao().setFavorite(track.uri, !track.isFavorite)
        }
    }

    /** Tracks of one playlist, in playlist order. */
    fun playlistTracks(playlistId: Long): Flow<List<TrackEntity>> =
        playlistDao.getPlaylistTracks(playlistId)

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: TrackEntity) {
        viewModelScope.launch {
            playlistDao.appendTrack(playlistId, track.uri)
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, track: TrackEntity) {
        viewModelScope.launch {
            playlistDao.removeTrack(playlistId, track.uri)
        }
    }
}
