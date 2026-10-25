package com.devop.m_feishin.ui.screens.genres

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GenreUiState(
    val genres: List<Genre> = emptyList(),
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class GenreViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(GenreUiState(isLoading = true))
    val state: StateFlow<GenreUiState> = _state.asStateFlow()

    // Load once per back-stack entry so returning to the screen keeps its content and scroll;
    // refresh / retry call the load function directly.
    private var loadedKey: String? = null

    fun ensureGenres() {
        if (loadedKey == "" && _state.value.error == null) return
        loadedKey = ""
        loadGenres()
    }

    fun ensureGenreSongs(genreId: String) {
        if (loadedKey == genreId && _state.value.error == null) return
        loadedKey = genreId
        loadGenreSongs(genreId)
    }

    fun loadGenres() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val response = apiController.getRepository().getGenreList(GenreListQuery())
                _state.update { it.copy(genres = response.items, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun loadGenreSongs(genreId: String) {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val response = apiController.getRepository().getSongList(
                    SongListQuery(sortBy = SongListSort.NAME, sortOrder = SortOrder.ASC,
                        limit = 200, startIndex = 0, genreIds = listOf(genreId))
                )
                _state.update { it.copy(songs = response.items, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreListScreen(
    onGenreClick: (String) -> Unit,
    viewModel: GenreViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.ensureGenres() }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("Genres") }) }) { padding ->
        when {
            state.isLoading && state.genres.isEmpty() -> LoadingScreen()
            state.error != null && state.genres.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadGenres() })
            state.genres.isEmpty() -> EmptyScreen("No genres found")
            else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.loadGenres() },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                    items(state.genres, key = { it.id }) { genre ->
                        ListItem(
                            headlineContent = { Text(genre.name) },
                            supportingContent = {
                                Text(buildString {
                                    genre.songCount?.let { append("$it songs") }
                                    genre.albumCount?.let { if (isNotEmpty()) append(" • "); append("$it albums") }
                                })
                            },
                            leadingContent = { Icon(Icons.Default.Category, null) },
                            modifier = Modifier.clickable { onGenreClick(genre.id) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreDetailScreen(
    genreId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    viewModel: GenreViewModel = hiltViewModel(),
) {
    LaunchedEffect(genreId) { viewModel.ensureGenreSongs(genreId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(genreId) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { padding ->
        when {
            state.isLoading && state.songs.isEmpty() -> LoadingScreen()
            state.error != null && state.songs.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadGenreSongs(genreId) })
            state.songs.isEmpty() -> EmptyScreen("No songs in this genre")
            else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.loadGenreSongs(genreId) },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { playerViewModel.playNow(state.songs) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Play all")
                            }
                            OutlinedButton(onClick = { playerViewModel.playNow(state.songs.shuffled()) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Shuffle")
                            }
                        }
                    }
                    itemsIndexed(state.songs, key = { _, s -> s.id }) { i, song ->
                        SongRow(song = song, isPlaying = playerState.currentSong?.song?.id == song.id,
                            showAlbumArt = true, imageUrl = song.imageUrl,
                            onClick = { playerViewModel.playNow(state.songs, i) })
                        if (i < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                    }
                }
            }
        }
    }
}
