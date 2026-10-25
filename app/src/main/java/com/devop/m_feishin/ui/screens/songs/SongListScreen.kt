package com.devop.m_feishin.ui.screens.songs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SongListUiState(
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val sortBy: SongListSort = SongListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val totalCount: Int? = null,
)

@HiltViewModel
class SongListViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(SongListUiState(isLoading = true))
    val state: StateFlow<SongListUiState> = _state.asStateFlow()

    private var page = 0
    private val pageSize = 100
    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private var reachedEnd = false

    init { load() }

    fun load(reset: Boolean = true) {
        if (!reset && (loadJob?.isActive == true || reachedEnd)) return

        if (reset) {
            loadJob?.cancel()
            page = 0
            reachedEnd = false
            _state.update { it.copy(isLoading = true, isLoadingMore = false, error = null, totalCount = null) }
        } else {
            _state.update { it.copy(isLoadingMore = true, error = null) }
        }
        val generation = ++loadGeneration
        val currentState = _state.value
        val startIndex = page * pageSize
        loadJob = viewModelScope.launch {
            try {
                val response = apiController.getRepository().getSongList(
                    SongListQuery(
                        sortBy = currentState.sortBy,
                        sortOrder = currentState.sortOrder,
                        limit = pageSize,
                        startIndex = startIndex,
                    ),
                )
                if (generation != loadGeneration) return@launch

                val existingSongs = if (reset) emptyList() else _state.value.songs
                val knownIds = existingSongs.mapTo(mutableSetOf()) { it.id }
                val newSongs = response.items.filter { knownIds.add(it.id) }
                val songs = existingSongs + newSongs
                reachedEnd = response.items.isEmpty() || response.items.size < pageSize || newSongs.isEmpty() ||
                    (response.totalRecordCount != null && songs.size >= response.totalRecordCount)
                if (!reachedEnd) page++
                _state.update {
                    it.copy(
                        songs = songs,
                        isLoading = false,
                        isLoadingMore = false,
                        totalCount = response.totalRecordCount,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (generation == loadGeneration) {
                    _state.update { it.copy(isLoading = false, isLoadingMore = false, error = error.message) }
                }
            }
        }
    }

    fun loadMore() {
        if (loadJob?.isActive == true || _state.value.isLoadingMore || reachedEnd) return
        val total = _state.value.totalCount
        if (total != null && _state.value.songs.size >= total) return
        load(reset = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListScreen(
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    viewModel: SongListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()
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
            TopAppBar(
                title = { Text("Songs") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        when {
            state.isLoading && state.songs.isEmpty() -> LoadingScreen()
            state.error != null && state.songs.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.load() })
            state.songs.isEmpty() -> EmptyScreen("No songs found")
            else -> {
                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                val shouldLoadMore by remember {
                    derivedStateOf {
                        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        last >= state.songs.size - 15
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore && !state.isLoading && !state.isLoadingMore) viewModel.loadMore()
                }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.load() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(state = listState, contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                        itemsIndexed(state.songs, key = { _, s -> s.id }) { index, song ->
                            SongRow(
                                song = song, index = index + 1,
                                isPlaying = playerState.currentSong?.song?.id == song.id,
                                showAlbumArt = true, imageUrl = song.imageUrl,
                                onClick = { playerViewModel.playNow(state.songs, index) },
                                onMoreClick = { contextSong = song },
                            )
                            if (index < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                        }
                    }
                }
            }
        }
    }

    contextSong?.let { song ->
        SongContextMenu(
            song = song, onDismiss = { contextSong = null },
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
