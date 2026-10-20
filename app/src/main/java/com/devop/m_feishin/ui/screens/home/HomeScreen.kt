package com.devop.m_feishin.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

data class HomeUiState(
    val recentlyAdded: List<Album> = emptyList(),
    val recentlyPlayed: List<Album> = emptyList(),
    val randomAlbums: List<Album> = emptyList(),
    val randomSongs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(isLoading = true))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                val recentlyAdded = repo.getAlbumList(AlbumListQuery(
                    sortBy = AlbumListSort.RECENTLY_ADDED, sortOrder = SortOrder.DESC, limit = 20, startIndex = 0)).items
                val random = repo.getAlbumList(AlbumListQuery(
                    sortBy = AlbumListSort.RANDOM, sortOrder = SortOrder.ASC, limit = 20, startIndex = 0)).items
                val randomSongs = repo.getRandomSongs(20)
                val recentlyPlayed = runCatching {
                    repo.getAlbumList(AlbumListQuery(sortBy = AlbumListSort.RECENTLY_PLAYED, sortOrder = SortOrder.DESC, limit = 20, startIndex = 0)).items
                }.getOrElse { emptyList() }
                _state.update { it.copy(
                    recentlyAdded = recentlyAdded,
                    recentlyPlayed = recentlyPlayed,
                    randomAlbums = random,
                    randomSongs = randomSongs,
                    isLoading = false,
                ) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    playerViewModel: PlayerViewModel,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onMoreClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(com.devop.m_feishin.R.string.app_display_name)) },
            actions = {
                IconButton(onClick = { viewModel.load() }) { Icon(Icons.Default.Refresh, "Refresh") }
            },
        )
    }) { padding ->
        when {
            state.isLoading && state.recentlyAdded.isEmpty() -> LoadingScreen()
            state.error != null && state.recentlyAdded.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.load() })
            else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.load() },
                modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            ) {
                LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                // Greeting
                item {
                    Text(
                        text = greeting(),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                // Random songs quick play
                if (state.randomSongs.isNotEmpty()) {
                    item {
                        SectionHeader("Quick play", onMore = null)
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { playerViewModel.playNow(state.randomSongs) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Random songs")
                            }
                            OutlinedButton(onClick = { playerViewModel.playNow(state.randomSongs.shuffled()) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Shuffle")
                            }
                        }
                    }
                }

                // Recently added
                if (state.recentlyAdded.isNotEmpty()) {
                    item {
                        SectionHeader("Recently added", onMore = onMoreClick)
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(state.recentlyAdded, key = { "ra_${it.id}" }) { album ->
                                AlbumCard(album = album, onClick = { onAlbumClick(album.id) }, modifier = Modifier.width(160.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                // Recently played
                if (state.recentlyPlayed.isNotEmpty()) {
                    item {
                        SectionHeader("Recently played", onMore = null)
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(state.recentlyPlayed, key = { "rp_${it.id}" }) { album ->
                                AlbumCard(album = album, onClick = { onAlbumClick(album.id) }, modifier = Modifier.width(160.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                // Random picks
                if (state.randomAlbums.isNotEmpty()) {
                    item {
                        SectionHeader("Random picks", onMore = null)
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(state.randomAlbums, key = { "rand_${it.id}" }) { album ->
                                AlbumCard(album = album, onClick = { onAlbumClick(album.id) }, modifier = Modifier.width(160.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
}

@Composable
private fun SectionHeader(title: String, onMore: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (onMore != null) {
            TextButton(onClick = onMore) { Text("More") }
        }
    }
}

private fun greeting(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
