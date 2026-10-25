package com.devop.m_feishin.ui.screens.artists

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devop.m_feishin.domain.model.Album
import com.devop.m_feishin.domain.model.Playlist
import com.devop.m_feishin.domain.model.Song
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*

private val TABS = listOf("Discography", "Top Songs", "All Songs", "Similar")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ArtistDetailScreen(
    artistId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    LaunchedEffect(artistId) { viewModel.ensureArtistDetail(artistId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    val currentSongId = playerState.currentSong?.song?.id
    // Saveable so the tab and scroll position survive opening an album and coming back.
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val albumColumns = (LocalConfiguration.current.screenWidthDp / 170).coerceAtLeast(2)

    var contextSong by remember { mutableStateOf<Song?>(null) }
    var contextAlbum by remember { mutableStateOf<Album?>(null) }
    var pickerSong by remember { mutableStateOf<Song?>(null) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var playlistLoading by remember { mutableStateOf(false) }
    var playlistError by remember { mutableStateOf<String?>(null) }
    var infoSong by remember { mutableStateOf<Song?>(null) }

    fun loadPlaylistsForPicker() {
        playlistLoading = true
        playlistError = null
        playerViewModel.loadPlaylists { result ->
            result.onSuccess { playlists = it }
                .onFailure { playlistError = it.message ?: "Failed to load playlists" }
            playlistLoading = false
        }
    }

    // Play all / Shuffle use every song by the artist; top songs are the fallback when the
    // full list is unavailable.
    val playableSongs = state.allSongs.ifEmpty { state.topSongs }
    val songsPending = state.isLoadingAllSongs && playableSongs.isEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.artist?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        when {
            state.isLoading && state.artist == null -> LoadingScreen()
            state.error != null && state.artist == null ->
                ErrorScreen(state.error!!, onRetry = { viewModel.loadArtistDetail(artistId) })
            state.artist != null -> {
                val artist = state.artist!!
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp),
                ) {
                    item(key = "header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AlbumArt(url = artist.imageUrl, modifier = Modifier.size(104.dp), shape = CircleShape)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    artist.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val albumCount = state.albums.size.takeIf { it > 0 } ?: artist.albumCount
                                val stats = buildList {
                                    albumCount?.let { add(if (it == 1) "1 album" else "$it albums") }
                                    if (state.allSongs.isNotEmpty()) add("${state.allSongs.size} songs")
                                }.joinToString(" • ")
                                if (stats.isNotEmpty()) {
                                    Text(stats, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    item(key = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { playerViewModel.playNow(playableSongs) },
                                enabled = playableSongs.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) {
                                ButtonContent(Icons.Default.PlayArrow, "Play all", loading = songsPending)
                            }
                            OutlinedButton(
                                onClick = { playerViewModel.playNow(playableSongs.shuffled()) },
                                enabled = playableSongs.isNotEmpty(),
                                modifier = Modifier.weight(1f),
                            ) {
                                ButtonContent(Icons.Default.Shuffle, "Shuffle", loading = songsPending)
                            }
                        }
                    }

                    stickyHeader(key = "tabs") {
                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            edgePadding = 8.dp,
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                        ) {
                            TABS.forEachIndexed { i, tab ->
                                Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(tab) })
                            }
                        }
                    }

                    when (selectedTab) {
                        0 -> albumRows(
                            albums = state.albums,
                            columns = albumColumns,
                            loading = state.isLoadingAlbums,
                            onAlbumClick = onAlbumClick,
                            onAlbumLongClick = { contextAlbum = it },
                        )
                        1 -> songRows(
                            keyPrefix = "top",
                            songs = state.topSongs,
                            loading = state.isLoadingTopSongs,
                            emptyText = "No top songs",
                            currentSongId = currentSongId,
                            onPlay = { i -> playerViewModel.playNow(state.topSongs, i) },
                            onMore = { contextSong = it },
                        )
                        2 -> songRows(
                            keyPrefix = "all",
                            songs = state.allSongs,
                            loading = state.isLoadingAllSongs,
                            emptyText = "No songs",
                            currentSongId = currentSongId,
                            onPlay = { i -> playerViewModel.playNow(state.allSongs, i) },
                            onMore = { contextSong = it },
                        )
                        3 -> {
                            val similar = artist.similarArtists.orEmpty()
                            if (similar.isEmpty()) {
                                item(key = "similar-empty") { SectionMessage("No similar artists") }
                            } else {
                                items(similar, key = { "similar-${it.id}" }) { related ->
                                    ListItem(
                                        headlineContent = { Text(related.name) },
                                        leadingContent = { AlbumArt(url = related.imageUrl, modifier = Modifier.size(40.dp), shape = CircleShape) },
                                        trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                        modifier = Modifier.clickable { onArtistClick(related.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    contextAlbum?.let { album ->
        AlbumContextMenu(
            album = album,
            onDismiss = { contextAlbum = null },
            onView = { onAlbumClick(album.id); contextAlbum = null },
            onPlay = {
                viewModel.loadAlbumSongs(album.id) { if (it.isNotEmpty()) playerViewModel.playNow(it) }
                contextAlbum = null
            },
            onShuffle = {
                viewModel.loadAlbumSongs(album.id) { if (it.isNotEmpty()) playerViewModel.playNow(it.shuffled()) }
                contextAlbum = null
            },
            onToggleFavorite = { viewModel.toggleAlbumFavorite(album); contextAlbum = null },
        )
    }

    contextSong?.let { song ->
        SongContextMenu(
            song = song,
            onDismiss = { contextSong = null },
            onPlayNow = { playerViewModel.playNow(listOf(song)); contextSong = null },
            onPlayNext = { playerViewModel.playNext(listOf(song)); contextSong = null },
            onAddToQueue = { playerViewModel.playLast(listOf(song)); contextSong = null },
            onStartTrackMix = { playerViewModel.startTrackMix(song); contextSong = null },
            onAddToPlaylist = {
                pickerSong = song
                contextSong = null
                loadPlaylistsForPicker()
            },
            onToggleFavorite = { playerViewModel.toggleFavorite(song); contextSong = null },
            onViewAlbum = { onAlbumClick(song.albumId); contextSong = null },
            onViewInfo = {
                playerViewModel.loadSongDetail(song.id) { result -> infoSong = result.getOrDefault(song) }
                contextSong = null
            },
        )
    }

    pickerSong?.let { song ->
        AddToPlaylistSheet(
            playlists = playlists,
            isLoading = playlistLoading,
            error = playlistError,
            onDismiss = { pickerSong = null },
            onRetry = { loadPlaylistsForPicker() },
            onSelectPlaylist = { playlist ->
                playerViewModel.addSongToPlaylist(playlist.id, song.id) { pickerSong = null }
            },
        )
    }

    infoSong?.let { detailedSong ->
        TrackInfoDialog(song = detailedSong, onDismiss = { infoSong = null })
    }
}

@Composable
private fun ButtonContent(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, loading: Boolean) {
    if (loading) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    } else {
        Icon(icon, null, Modifier.size(18.dp))
    }
    Spacer(Modifier.width(6.dp))
    Text(label)
}

@Composable
private fun SectionMessage(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionLoading() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
    }
}

/** Album grid laid out as rows inside the page's single LazyColumn so everything scrolls together. */
private fun LazyListScope.albumRows(
    albums: List<Album>,
    columns: Int,
    loading: Boolean,
    onAlbumClick: (String) -> Unit,
    onAlbumLongClick: (Album) -> Unit,
) {
    when {
        loading && albums.isEmpty() -> item(key = "albums-loading") { SectionLoading() }
        albums.isEmpty() -> item(key = "albums-empty") { SectionMessage("No albums") }
        else -> items(albums.chunked(columns), key = { row -> "albums-${row.first().id}" }) { rowAlbums ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                rowAlbums.forEach { album ->
                    AlbumCard(
                        album = album,
                        subtitle = album.releaseYear?.toString() ?: "",
                        onClick = { onAlbumClick(album.id) },
                        onLongClick = { onAlbumLongClick(album) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun LazyListScope.songRows(
    keyPrefix: String,
    songs: List<Song>,
    loading: Boolean,
    emptyText: String,
    currentSongId: String?,
    onPlay: (Int) -> Unit,
    onMore: (Song) -> Unit,
) {
    when {
        loading && songs.isEmpty() -> item(key = "$keyPrefix-loading") { SectionLoading() }
        songs.isEmpty() -> item(key = "$keyPrefix-empty") { SectionMessage(emptyText) }
        // Index in the key: top-song lists can repeat a song id.
        else -> itemsIndexed(songs, key = { i, s -> "$keyPrefix-$i-${s.id}" }) { i, song ->
            SongRow(
                song = song,
                isPlaying = song.id == currentSongId,
                showAlbumArt = true,
                imageUrl = song.imageUrl,
                onClick = { onPlay(i) },
                onMoreClick = { onMore(song) },
            )
            if (i < songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 76.dp))
        }
    }
}

@Composable
fun AlbumArtistDetailScreen(
    artistId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: ArtistViewModel = hiltViewModel(),
) = ArtistDetailScreen(
    artistId = artistId,
    playerViewModel = playerViewModel,
    onBack = onBack,
    onAlbumClick = onAlbumClick,
    onArtistClick = onArtistClick,
    viewModel = viewModel,
)
