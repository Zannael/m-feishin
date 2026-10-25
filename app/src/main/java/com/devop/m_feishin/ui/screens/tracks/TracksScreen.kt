package com.devop.m_feishin.ui.screens.tracks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

data class TracksUiState(
    val songs: List<Song> = emptyList(),
    val genres: List<Genre> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val totalCount: Int? = null,
    val searchTerm: String = "",
    val favoritesOnly: Boolean = true,
    val sortBy: SongListSort = SongListSort.NAME,
    val sortOrder: SortOrder = SortOrder.ASC,
    val genreId: String? = null,
)

@HiltViewModel
class TracksViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(TracksUiState(isLoading = true))
    val state: StateFlow<TracksUiState> = _state.asStateFlow()
    private val pageSize = 200
    private var page = 0
    private var searchJob: Job? = null

    init {
        loadGenres()
        load(reset = true)
    }

    private fun loadGenres() {
        viewModelScope.launch {
            runCatching { apiController.getRepository().getGenreList(GenreListQuery()).items }
                .onSuccess { genres -> _state.update { it.copy(genres = genres) } }
        }
    }

    fun load(reset: Boolean = true) {
        if (reset) {
            page = 0
            _state.update { it.copy(isLoading = true, error = null) }
        } else {
            _state.update { it.copy(isLoadingMore = true) }
        }
        viewModelScope.launch {
            runCatching {
                val s = _state.value
                val response = apiController.getRepository().getSongList(
                    SongListQuery(
                        sortBy = s.sortBy,
                        sortOrder = s.sortOrder,
                        limit = pageSize,
                        startIndex = page * pageSize,
                        searchTerm = s.searchTerm.ifBlank { null },
                        favorite = if (s.favoritesOnly) true else null,
                        genreIds = s.genreId?.let { listOf(it) },
                    )
                )
                val songs = if (reset) response.items else _state.value.songs + response.items
                _state.update { it.copy(
                    songs = songs,
                    isLoading = false,
                    isLoadingMore = false,
                    totalCount = response.totalRecordCount,
                ) }
                page++
            }.onFailure { e ->
                _state.update { it.copy(isLoading = false, isLoadingMore = false, error = e.message) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.isLoadingMore) return
        val total = s.totalCount
        if (total != null && s.songs.size >= total) return
        load(reset = false)
    }

    fun setSearch(term: String) {
        _state.update { it.copy(searchTerm = term) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            load(reset = true)
        }
    }

    fun toggleFavoritesOnly() {
        _state.update { it.copy(favoritesOnly = !it.favoritesOnly) }
        load(reset = true)
    }

    fun setSort(sort: SongListSort) {
        _state.update { it.copy(sortBy = sort) }
        load(reset = true)
    }

    fun setSortOrder(order: SortOrder) {
        _state.update { it.copy(sortOrder = order) }
        load(reset = true)
    }

    fun setGenre(id: String?) {
        _state.update { it.copy(genreId = id) }
        load(reset = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracksScreen(
    playerViewModel: PlayerViewModel,
    viewModel: TracksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    var contextSong by remember { mutableStateOf<Song?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showGenreMenu by remember { mutableStateOf(false) }
    var searchActive by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tracks") },
                actions = {
                    IconButton(onClick = { searchActive = !searchActive }) {
                        Icon(Icons.Default.Search, "Search")
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, "Sort")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            listOf(SongListSort.NAME, SongListSort.ARTIST, SongListSort.ALBUM, SongListSort.RECENTLY_ADDED, SongListSort.RANDOM, SongListSort.YEAR).forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }) },
                                    onClick = { viewModel.setSort(sort); showSortMenu = false },
                                    leadingIcon = {
                                        if (state.sortBy == sort) Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (state.sortOrder == SortOrder.ASC) "Ascending" else "Descending") },
                                onClick = {
                                    viewModel.setSortOrder(if (state.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC)
                                    showSortMenu = false
                                },
                                leadingIcon = { Icon(if (state.sortOrder == SortOrder.ASC) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, null) },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (searchActive) {
                OutlinedTextField(
                    value = state.searchTerm,
                    onValueChange = { viewModel.setSearch(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("Search tracks…") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (state.searchTerm.isNotEmpty()) IconButton(onClick = { viewModel.setSearch("") }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    },
                    singleLine = true,
                )
            }

            // Filter chips
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = state.favoritesOnly,
                    onClick = { viewModel.toggleFavoritesOnly() },
                    label = { Text("Favorites") },
                    leadingIcon = if (state.favoritesOnly) {
                        { Icon(Icons.Default.Favorite, null, modifier = Modifier.size(16.dp)) }
                    } else null,
                )
                Box {
                    val selectedGenre = state.genres.firstOrNull { it.id == state.genreId }
                    FilterChip(
                        selected = state.genreId != null,
                        onClick = { showGenreMenu = true },
                        label = { Text(selectedGenre?.name ?: "Genre") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp)) },
                    )
                    DropdownMenu(expanded = showGenreMenu, onDismissRequest = { showGenreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("All genres") },
                            onClick = { viewModel.setGenre(null); showGenreMenu = false },
                            leadingIcon = { if (state.genreId == null) Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) },
                        )
                        state.genres.forEach { g ->
                            DropdownMenuItem(
                                text = { Text(g.name) },
                                onClick = { viewModel.setGenre(g.id); showGenreMenu = false },
                                leadingIcon = { if (state.genreId == g.id) Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading && state.songs.isEmpty() -> LoadingScreen()
                state.error != null && state.songs.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.load() })
                state.songs.isEmpty() -> EmptyScreen("No tracks match these filters")
                else -> {
                    val listState = rememberLazyListState()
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
                        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 80.dp)) {
                            itemsIndexed(state.songs, key = { _, s -> s.id }) { index, song ->
                                SongRow(
                                    song = song,
                                    index = index + 1,
                                    isPlaying = playerState.currentSong?.song?.id == song.id,
                                    showAlbumArt = true,
                                    imageUrl = song.imageUrl,
                                    onClick = { playerViewModel.playNow(state.songs, index) },
                                    onMoreClick = { contextSong = song },
                                )
                                if (index < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                            }
                            if (state.isLoadingMore) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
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
            onAddToPlaylist = { contextSong = null },
            onToggleFavorite = {
                playerViewModel.toggleFavorite(song)
                contextSong = null
                viewModel.load(reset = true)
            },
            onViewInfo = { contextSong = null },
        )
    }
}
