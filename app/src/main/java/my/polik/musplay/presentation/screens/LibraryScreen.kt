package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.AppScaffold
import my.polik.musplay.R
import my.polik.musplay.data.local.PlaylistEntity
import my.polik.musplay.data.local.TrackEntity
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.presentation.components.TextInputScreen
import my.polik.musplay.presentation.screens.components.TrackItem
import my.polik.musplay.ui.viewmodel.LibraryUiState
import my.polik.musplay.ui.viewmodel.LibraryViewModel
import my.polik.musplay.ui.viewmodel.PlayerViewModel

/**
 * Nodes of the library tree. Navigation is a simple back-stack of states: the
 * round screen is small, so each level shows EXACTLY one kind of entity
 * (categories / artists / albums / tracks), without mixing.
 */
private sealed class LibraryNode {
    object Root : LibraryNode()
    object Artists : LibraryNode()
    data class Artist(val name: String) : LibraryNode()
    data class Album(val artist: String, val name: String) : LibraryNode()
    object Favorites : LibraryNode()
    object Recent : LibraryNode()
    object MostPlayed : LibraryNode()
    object Playlists : LibraryNode()
    data class Playlist(val playlist: PlaylistEntity) : LibraryNode()
    object NewPlaylist : LibraryNode()
    object SearchInput : LibraryNode()
    data class SearchResults(val query: String) : LibraryNode()
    data class TrackActions(val track: TrackEntity) : LibraryNode()
    data class PickPlaylist(val track: TrackEntity) : LibraryNode()
    data class DeleteTrack(val track: TrackEntity) : LibraryNode()
}

private const val SMART_LIST_LIMIT = 50

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onTrackSelected: (List<TrackEntity>, Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val playbackState by playerViewModel.playbackState.collectAsState()
    val playlists by viewModel.playlists.collectAsState()

    // Back-stack of nodes: the last element is the current screen.
    val stack = remember { mutableStateListOf<LibraryNode>(LibraryNode.Root) }
    val node = stack.last()
    fun push(next: LibraryNode) = stack.add(next)
    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else onBack()
    }

    val allTracks = (uiState as? LibraryUiState.Loaded)?.tracks ?: emptyList()

    // Text input screens — full-screen, outside the list scaffold.
    when (node) {
        is LibraryNode.NewPlaylist -> {
            TextInputScreen(
                title = stringResource(R.string.new_playlist),
                onDone = { name ->
                    viewModel.createPlaylist(name)
                    pop()
                },
                onBack = { pop() }
            )
            return
        }
        is LibraryNode.SearchInput -> {
            TextInputScreen(
                title = stringResource(R.string.search),
                onDone = { query ->
                    stack.removeAt(stack.lastIndex)
                    push(LibraryNode.SearchResults(query))
                },
                onBack = { pop() }
            )
            return
        }
        else -> Unit
    }

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
            ScreenScaffold(
                scrollState = listState,
            ) { contentPadding ->
                TransformingLazyColumn(
                    contentPadding = contentPadding,
                    state = listState
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                        ) {
                            ListHeader(
                                modifier = Modifier.fillMaxWidth(),
                                transformation = SurfaceTransformation(transformationSpec),
                            ) {
                                Text(
                                    text = nodeTitle(node),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = { pop() },
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                            if (node is LibraryNode.Root) {
                                IconButton(
                                    onClick = { push(LibraryNode.SearchInput) },
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                ) {
                                    Icon(
                                        Icons.Filled.Search,
                                        contentDescription = stringResource(R.string.search)
                                    )
                                }
                            }
                        }
                    }

                    when (val state = uiState) {
                        is LibraryUiState.Empty -> message(transformationSpec) {
                            stringResource(R.string.library_empty)
                        }
                        is LibraryUiState.Scanning -> message(transformationSpec) {
                            stringResource(
                                R.string.library_scanning,
                                state.currentFile,
                                (state.progress * 100).toInt()
                            )
                        }
                        is LibraryUiState.Error -> message(transformationSpec) {
                            stringResource(R.string.library_error, state.message)
                        }
                        is LibraryUiState.Loaded -> {
                            if (state.tracks.isEmpty() && node is LibraryNode.Root) {
                                message(transformationSpec) { stringResource(R.string.library_no_tracks) }
                            } else {
                                libraryNodeContent(
                                    node = node,
                                    allTracks = state.tracks,
                                    playlists = playlists,
                                    viewModel = viewModel,
                                    transformationSpec = transformationSpec,
                                    onTrackSelected = onTrackSelected,
                                    onDeleteConfirmed = { track ->
                                        // The file from the device + the DB row (inside),
                                        // plus clearing it out of the current queue.
                                        viewModel.deleteTrackFromDevice(track)
                                        playerViewModel.removeFromQueueByUri(track.uri)
                                        // Return from the confirmation and from the track actions.
                                        pop()
                                        pop()
                                    },
                                    push = ::push,
                                    pop = ::pop
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun nodeTitle(node: LibraryNode): String = when (node) {
    is LibraryNode.Root -> stringResource(R.string.library)
    is LibraryNode.Artists -> stringResource(R.string.artists)
    is LibraryNode.Artist -> node.name
    is LibraryNode.Album -> node.name
    is LibraryNode.Favorites -> stringResource(R.string.favorites)
    is LibraryNode.Recent -> stringResource(R.string.recently_played)
    is LibraryNode.MostPlayed -> stringResource(R.string.most_played)
    is LibraryNode.Playlists -> stringResource(R.string.playlists)
    is LibraryNode.Playlist -> node.playlist.name
    is LibraryNode.SearchResults -> node.query
    is LibraryNode.TrackActions -> node.track.title
    is LibraryNode.PickPlaylist -> stringResource(R.string.add_to_playlist)
    is LibraryNode.DeleteTrack -> node.track.title
    else -> ""
}

/**
 * A node's content. Split out of [LibraryScreen] so the tree reads clearly:
 * each node is a short, self-contained block.
 */
private fun TransformingLazyColumnScope.libraryNodeContent(
    node: LibraryNode,
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    viewModel: LibraryViewModel,
    transformationSpec: TransformationSpec,
    onTrackSelected: (List<TrackEntity>, Int) -> Unit,
    onDeleteConfirmed: (TrackEntity) -> Unit,
    push: (LibraryNode) -> Unit,
    pop: () -> Unit
) {
    when (node) {
        is LibraryNode.Root -> {
            categoryButton(transformationSpec, iconRes = R.drawable.ic_shuffle,
                primary = true, label = { stringResource(R.string.shuffle_all) }) {
                onTrackSelected(allTracks.shuffled(), 0)
            }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Favorite,
                label = { stringResource(R.string.favorites) }) { push(LibraryNode.Favorites) }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Refresh,
                label = { stringResource(R.string.recently_played) }) { push(LibraryNode.Recent) }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Star,
                label = { stringResource(R.string.most_played) }) { push(LibraryNode.MostPlayed) }
            categoryButton(transformationSpec, iconVector = Icons.AutoMirrored.Filled.List,
                label = { stringResource(R.string.playlists) }) { push(LibraryNode.Playlists) }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Person,
                label = { stringResource(R.string.artists) }) { push(LibraryNode.Artists) }
        }

        is LibraryNode.Artists -> {
            val artists = allTracks
                .groupBy { it.artist ?: "" }
                .keys.sortedBy { it.lowercase() }
            artists.forEach { artist ->
                item {
                    NavRowButton(
                        label = artist.ifEmpty { stringResource(R.string.unknown_artist) },
                        modifier = Modifier.fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    ) { push(LibraryNode.Artist(artist)) }
                }
            }
        }

        is LibraryNode.Artist -> {
            val artistTracks = allTracks.filter { (it.artist ?: "") == node.name }
            shuffleButton(transformationSpec) { onTrackSelected(artistTracks.shuffled(), 0) }
            val albums = artistTracks.groupBy { it.album ?: "" }.keys.sortedBy { it.lowercase() }
            albums.forEach { album ->
                item {
                    NavRowButton(
                        label = album.ifEmpty { stringResource(R.string.unknown_album) },
                        modifier = Modifier.fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    ) { push(LibraryNode.Album(node.name, album)) }
                }
            }
        }

        is LibraryNode.Album -> {
            val albumTracks = allTracks.filter {
                (it.artist ?: "") == node.artist && (it.album ?: "") == node.name
            }
            shuffleButton(transformationSpec) { onTrackSelected(albumTracks.shuffled(), 0) }
            trackList(albumTracks, transformationSpec, onTrackSelected, push)
        }

        is LibraryNode.Favorites -> {
            val favs = allTracks.filter { it.isFavorite }
            if (favs.isEmpty()) {
                message(transformationSpec) { stringResource(R.string.empty_list) }
            } else {
                shuffleButton(transformationSpec) { onTrackSelected(favs.shuffled(), 0) }
                trackList(favs, transformationSpec, onTrackSelected, push)
            }
        }

        is LibraryNode.Recent -> {
            val recent = allTracks.filter { it.lastPlayedAt > 0 }
                .sortedByDescending { it.lastPlayedAt }
                .take(SMART_LIST_LIMIT)
            if (recent.isEmpty()) {
                message(transformationSpec) { stringResource(R.string.empty_list) }
            } else {
                trackList(recent, transformationSpec, onTrackSelected, push)
            }
        }

        is LibraryNode.MostPlayed -> {
            val top = allTracks.filter { it.playCount > 0 }
                .sortedByDescending { it.playCount }
                .take(SMART_LIST_LIMIT)
            if (top.isEmpty()) {
                message(transformationSpec) { stringResource(R.string.empty_list) }
            } else {
                trackList(top, transformationSpec, onTrackSelected, push)
            }
        }

        is LibraryNode.Playlists -> {
            categoryButton(transformationSpec, iconVector = Icons.Filled.Add,
                label = { stringResource(R.string.new_playlist) }) { push(LibraryNode.NewPlaylist) }
            playlists.forEach { playlist ->
                item {
                    NavRowButton(
                        label = playlist.name,
                        modifier = Modifier.fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    ) { push(LibraryNode.Playlist(playlist)) }
                }
            }
        }

        is LibraryNode.Playlist -> {
            item {
                val tracks by viewModel.playlistTracks(node.playlist.id)
                    .collectAsState(initial = emptyList())
                // A single item container isn't ideal for a list — but the
                // playlist's contents arrive asynchronously, so a simple column:
                // playlists on a watch are short.
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                ) {
                    if (tracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.empty_list),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        )
                    } else {
                        ShuffleRowButton { onTrackSelected(tracks.shuffled(), 0) }
                        tracks.forEachIndexed { index, track ->
                            TrackItem(
                                track = track,
                                onClick = { onTrackSelected(tracks, index) },
                                onLongClick = {
                                    viewModel.removeTrackFromPlaylist(node.playlist.id, track)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (!node.playlist.fromM3u) {
                        Button(
                            onClick = {
                                viewModel.deletePlaylist(node.playlist.id)
                                pop()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            CenteredButtonContent(iconVector = Icons.Filled.Delete) {
                                stringResource(R.string.delete_playlist)
                            }
                        }
                    }
                }
            }
        }

        is LibraryNode.SearchResults -> {
            val q = node.query.trim().lowercase()
            val results = allTracks.filter {
                it.title.lowercase().contains(q) ||
                    (it.artist ?: "").lowercase().contains(q) ||
                    (it.album ?: "").lowercase().contains(q)
            }
            if (results.isEmpty()) {
                message(transformationSpec) { stringResource(R.string.search_no_results) }
            } else {
                trackList(results, transformationSpec, onTrackSelected, push)
            }
        }

        is LibraryNode.TrackActions -> {
            val track = node.track
            categoryButton(transformationSpec, iconVector = Icons.Filled.Favorite, label = {
                if (track.isFavorite) stringResource(R.string.favorite_remove)
                else stringResource(R.string.favorite_add)
            }) {
                viewModel.toggleFavorite(track)
                pop()
            }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Add,
                label = { stringResource(R.string.add_to_playlist) }) {
                push(LibraryNode.PickPlaylist(track))
            }
            categoryButton(transformationSpec, iconVector = Icons.Filled.Delete,
                label = { stringResource(R.string.delete_track) }) {
                push(LibraryNode.DeleteTrack(track))
            }
        }

        is LibraryNode.DeleteTrack -> {
            message(transformationSpec) { stringResource(R.string.delete_track_confirm) }
            item {
                Button(
                    onClick = { onDeleteConfirmed(node.track) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                ) {
                    CenteredButtonContent(iconVector = Icons.Filled.Delete) {
                        stringResource(R.string.action_delete)
                    }
                }
            }
            item {
                NavRowButton(
                    label = stringResource(R.string.action_cancel),
                    modifier = Modifier.fillMaxWidth()
                        .transformedHeight(this, transformationSpec)
                ) { pop() }
            }
        }

        is LibraryNode.PickPlaylist -> {
            val manual = playlists.filter { !it.fromM3u }
            if (manual.isEmpty()) {
                message(transformationSpec) { stringResource(R.string.empty_list) }
            }
            manual.forEach { playlist ->
                item {
                    NavRowButton(
                        label = playlist.name,
                        modifier = Modifier.fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                    ) {
                        viewModel.addTrackToPlaylist(playlist.id, node.track)
                        pop()
                        pop()
                    }
                }
            }
        }

        else -> Unit
    }
}

// --- Small list building blocks ---

private fun TransformingLazyColumnScope.message(
    transformationSpec: TransformationSpec,
    text: @Composable () -> String
) {
    item {
        Text(
            text = text(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(8.dp)
                .transformedHeight(this, transformationSpec)
        )
    }
}

private fun TransformingLazyColumnScope.trackList(
    tracks: List<TrackEntity>,
    transformationSpec: TransformationSpec,
    onTrackSelected: (List<TrackEntity>, Int) -> Unit,
    push: (LibraryNode) -> Unit
) {
    tracks.forEachIndexed { index, track ->
        item {
            TrackItem(
                track = track,
                onClick = { onTrackSelected(tracks, index) },
                onLongClick = { push(LibraryNode.TrackActions(track)) },
                modifier = Modifier.fillMaxWidth()
                    .transformedHeight(this, transformationSpec)
            )
        }
    }
}

/** A category button: a single neutral style (icon + label on the left). */
private fun TransformingLazyColumnScope.categoryButton(
    transformationSpec: TransformationSpec,
    iconVector: ImageVector? = null,
    iconRes: Int? = null,
    primary: Boolean = false,
    label: @Composable () -> String,
    onClick: () -> Unit
) {
    item {
        Button(
            onClick = onClick,
            colors = if (primary) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            },
            modifier = Modifier.fillMaxWidth()
                .transformedHeight(this, transformationSpec)
        ) {
            CenteredButtonContent(iconVector, iconRes, label)
        }
    }
}

private fun TransformingLazyColumnScope.shuffleButton(
    transformationSpec: TransformationSpec,
    onClick: () -> Unit
) {
    item {
        Box(
            modifier = Modifier.fillMaxWidth()
                .transformedHeight(this, transformationSpec)
        ) {
            ShuffleRowButton(onClick)
        }
    }
}

@Composable
private fun ShuffleRowButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        CenteredButtonContent(iconRes = R.drawable.ic_shuffle) {
            stringResource(R.string.shuffle)
        }
    }
}

/** A button that drills down a level (artist/album/playlist). */
@Composable
private fun NavRowButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
    ) {
        Text(label, maxLines = 1)
    }
}

/**
 * Button content: icon + label, on the left, in a single style for all
 * categories (wear-m3 Button aligns the slot to the left itself — that's what's
 * used here).
 */
@Composable
private fun CenteredButtonContent(
    iconVector: ImageVector? = null,
    iconRes: Int? = null,
    label: @Composable () -> String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            iconVector != null -> Icon(
                imageVector = iconVector,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            iconRes != null -> Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label(),
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
