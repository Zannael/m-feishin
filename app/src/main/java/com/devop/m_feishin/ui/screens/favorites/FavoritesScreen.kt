package com.devop.m_feishin.ui.screens.favorites

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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

data class FavoritesUiState(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<AlbumArtist> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesUiState(isLoading = true))
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                val songs = repo.getSongList(SongListQuery(sortBy = SongListSort.NAME, sortOrder = SortOrder.ASC, limit = 200, startIndex = 0, favorite = true)).items
                val albums = repo.getAlbumList(AlbumListQuery(sortBy = AlbumListSort.NAME, sortOrder = SortOrder.ASC, limit = 200, startIndex = 0, favorite = true)).items
                _state.update { it.copy(songs = songs, albums = albums, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    playerViewModel: PlayerViewModel,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Favorites") },
            actions = { IconButton(onClick = { viewModel.load() }) { Icon(Icons.Default.Refresh, "Refresh") } },
        )
    }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Songs (${state.songs.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Albums (${state.albums.size})") })
            }
            when {
                state.isLoading && state.songs.isEmpty() && state.albums.isEmpty() -> LoadingScreen()
                state.error != null && state.songs.isEmpty() && state.albums.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.load() })
                else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.load() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when (selectedTab) {
                        0 -> if (state.songs.isEmpty()) EmptyScreen("No favorite songs") else {
                            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 80.dp)) {
                                itemsIndexed(state.songs, key = { _, s -> s.id }) { i, song ->
                                    SongRow(song = song, isPlaying = playerState.currentSong?.song?.id == song.id,
                                        showAlbumArt = true, imageUrl = song.imageUrl,
                                        onClick = { playerViewModel.playNow(state.songs, i) })
                                    if (i < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                                }
                            }
                        }
                        1 -> if (state.albums.isEmpty()) EmptyScreen("No favorite albums") else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 160.dp),
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(state.albums, key = { it.id }) { album ->
                                    AlbumCard(album = album, onClick = { onAlbumClick(album.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
