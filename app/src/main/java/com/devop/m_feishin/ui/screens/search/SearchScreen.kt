package com.devop.m_feishin.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val browseResults: SearchResults? = null,
    val results: SearchResults? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    init {
        loadBrowseResults()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(results = null, isLoading = false, error = null) }
            loadBrowseResults()
            return
        }
        searchJob = viewModelScope.launch {
            delay(400) // debounce
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val raw = apiController.getRepository().search(SearchQuery(query))
                val results = SearchResults(
                    albums = raw.albums.sortedBy { (it.sortName.ifBlank { it.name }).lowercase() },
                    artists = raw.artists.sortedBy { it.name.lowercase() },
                    songs = raw.songs.sortedBy { (it.sortName.ifBlank { it.name }).lowercase() },
                )
                _state.update { it.copy(results = results, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun loadBrowseResults() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val repo = apiController.getRepository()
                val albums = repo.getAlbumList(AlbumListQuery(limit = 200, startIndex = 0)).items
                val artists = repo.getAlbumArtistList(AlbumArtistListQuery(limit = 200, startIndex = 0)).items
                val songs = repo.getSongList(SongListQuery(limit = 200, startIndex = 0)).items
                SearchResults(albums = albums, artists = artists, songs = songs)
            }.onSuccess { results ->
                _state.update { it.copy(browseResults = results, isLoading = false) }
            }.onFailure { e ->
                _state.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    playerViewModel: PlayerViewModel,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("All", "Albums", "Artists", "Songs")
    var contextSong by remember { mutableStateOf<Song?>(null) }
    var pickerSong by remember { mutableStateOf<Song?>(null) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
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

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Search") })
                SearchBar(
                    query = state.query,
                    onQueryChange = viewModel::setQuery,
                    onSearch = {},
                    active = false,
                    onActiveChange = {},
                    placeholder = { Text("Search for albums, artists, songs…") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) IconButton(onClick = { viewModel.setQuery("") }) { Icon(Icons.Default.Clear, null) }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {}
                ScrollableTabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { i, tab -> Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(tab) }) }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
            state.isLoading -> LoadingScreen()
            state.error != null -> ErrorScreen(
                state.error!!,
                onRetry = {
                    if (state.query.isBlank()) viewModel.loadBrowseResults() else viewModel.setQuery(state.query)
                },
            )
            state.query.isNotBlank() && state.results == null -> EmptyScreen("No results for '${state.query}'")
                else -> {
                    val r = if (state.query.isBlank()) state.browseResults else state.results
                    if (r == null) {
                        EmptyScreen("No results")
                        return@Box
                    }
                    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                    // Albums
                    if (selectedTab == 0 || selectedTab == 1) {
                        if (r.albums.isNotEmpty()) {
                            item {
                                ListSectionHeader(
                                    title = "Albums (${r.albums.size})",
                                    actionLabel = if (selectedTab == 0) "Show all" else null,
                                    onActionClick = if (selectedTab == 0) ({ selectedTab = 1 }) else null,
                                )
                            }
                            items(r.albums.take(if (selectedTab == 0) 5 else r.albums.size), key = { "album_${it.id}" }) { album ->
                                ListItem(
                                    headlineContent = { Text(album.name) },
                                    supportingContent = { Text(album.albumArtistName) },
                                    leadingContent = { AlbumArt(url = album.imageUrl, modifier = Modifier.size(48.dp)) },
                                    modifier = Modifier.clickable { onAlbumClick(album.id) },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                    // Artists
                    if (selectedTab == 0 || selectedTab == 2) {
                        if (r.artists.isNotEmpty()) {
                            item {
                                ListSectionHeader(
                                    title = "Artists (${r.artists.size})",
                                    actionLabel = if (selectedTab == 0) "Show all" else null,
                                    onActionClick = if (selectedTab == 0) ({ selectedTab = 2 }) else null,
                                )
                            }
                            items(r.artists.take(if (selectedTab == 0) 5 else r.artists.size), key = { "artist_${it.id}" }) { artist ->
                                ListItem(
                                    headlineContent = { Text(artist.name) },
                                    leadingContent = { AlbumArt(url = artist.imageUrl, modifier = Modifier.size(48.dp), shape = CircleShape) },
                                    modifier = Modifier.clickable { onArtistClick(artist.id) },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                    // Songs
                    if (selectedTab == 0 || selectedTab == 3) {
                        if (r.songs.isNotEmpty()) {
                            item {
                                ListSectionHeader(
                                    title = "Songs (${r.songs.size})",
                                    actionLabel = if (selectedTab == 0) "Show all" else null,
                                    onActionClick = if (selectedTab == 0) ({ selectedTab = 3 }) else null,
                                )
                            }
                            itemsIndexed(r.songs.take(if (selectedTab == 0) 10 else r.songs.size), key = { _, s -> "song_${s.id}" }) { i, song ->
                                SongRow(song = song, showAlbumArt = true, imageUrl = song.imageUrl,
                                    onClick = { onSongClick(song) },
                                    onMoreClick = { contextSong = song })
                                if (i < r.songs.take(if (selectedTab == 0) 10 else r.songs.size).lastIndex) {
                                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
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
                showPlaylistPicker = true
                loadPlaylistsForPicker()
            },
            onToggleFavorite = { playerViewModel.toggleFavorite(song); contextSong = null },
            onViewAlbum = { onAlbumClick(song.albumId); contextSong = null },
            onViewArtist = {
                song.albumArtists.firstOrNull()?.let { onArtistClick(it.id) }
                contextSong = null
            },
            onViewInfo = {
                playerViewModel.loadSongDetail(song.id) { result ->
                    infoSong = result.getOrDefault(song)
                }
                contextSong = null
            },
        )
    }

    if (showPlaylistPicker && pickerSong != null) {
        val song = pickerSong!!
        AddToPlaylistSheet(
            playlists = playlists,
            isLoading = playlistLoading,
            error = playlistError,
            onDismiss = {
                showPlaylistPicker = false
                pickerSong = null
            },
            onRetry = { loadPlaylistsForPicker() },
            onSelectPlaylist = { playlist ->
                playerViewModel.addSongToPlaylist(playlist.id, song.id) {
                    showPlaylistPicker = false
                    pickerSong = null
                }
            },
        )
    }

    infoSong?.let { detailedSong ->
        TrackInfoDialog(song = detailedSong, onDismiss = { infoSong = null })
    }
}

@Composable
private fun ListSectionHeader(title: String) {
    ListSectionHeader(title = title, actionLabel = null, onActionClick = null)
}

@Composable
private fun ListSectionHeader(
    title: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel)
            }
        }
    }
}
