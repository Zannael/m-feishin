package com.devop.m_feishin.ui.screens.artists

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistListScreen(
    playerViewModel: PlayerViewModel,
    onArtistClick: (String) -> Unit,
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.initList(isAlbumArtist = false) }
    val state by viewModel.listState.collectAsStateWithLifecycle()
    var contextArtist by remember { mutableStateOf<com.devop.m_feishin.domain.model.AlbumArtist?>(null) }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Artists") })
    }) { padding ->
        when {
            state.isLoading && state.artists.isEmpty() -> LoadingScreen()
            state.error != null && state.artists.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadArtists() })
            state.artists.isEmpty() -> EmptyScreen("No artists found")
            else -> {
                val gridState = rememberLazyGridState()
                val shouldLoadMore by remember {
                    derivedStateOf {
                        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        last >= state.artists.size - 10
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore && !state.isLoading && !state.isLoadingMore) viewModel.loadMore()
                }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.loadArtists() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        state = gridState,
                        contentPadding = PaddingValues(start = 8.dp, top = padding.calculateTopPadding() + 8.dp, end = 8.dp, bottom = 80.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.artists, key = { it.id }) { artist ->
                            ArtistCard(
                                artist = artist,
                                onClick = { onArtistClick(artist.id) },
                                onLongClick = { contextArtist = artist },
                            )
                        }
                    }
                }
            }
        }
    }

    contextArtist?.let { artist ->
        ArtistContextMenu(
            artist = artist,
            onDismiss = { contextArtist = null },
            onView = { onArtistClick(artist.id); contextArtist = null },
            onPlayTopSongs = {
                viewModel.loadTopSongsForArtist(artist) { result ->
                    result.getOrNull()?.let { songs -> if (songs.isNotEmpty()) playerViewModel.playNow(songs) }
                }
                contextArtist = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumArtistListScreen(
    playerViewModel: PlayerViewModel,
    onArtistClick: (String) -> Unit,
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.initList(isAlbumArtist = true) }
    val state by viewModel.listState.collectAsStateWithLifecycle()
    var contextArtist by remember { mutableStateOf<com.devop.m_feishin.domain.model.AlbumArtist?>(null) }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Album Artists") })
    }) { padding ->
        when {
            state.isLoading && state.artists.isEmpty() -> LoadingScreen()
            state.error != null && state.artists.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadArtists() })
            state.artists.isEmpty() -> EmptyScreen("No album artists found")
            else -> {
                val gridState = rememberLazyGridState()
                val shouldLoadMore by remember {
                    derivedStateOf {
                        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        last >= state.artists.size - 10
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore && !state.isLoading && !state.isLoadingMore) viewModel.loadMore()
                }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.isLoading,
                    onRefresh = { viewModel.loadArtists() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        state = gridState,
                        contentPadding = PaddingValues(start = 8.dp, top = padding.calculateTopPadding() + 8.dp, end = 8.dp, bottom = 80.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.artists, key = { it.id }) { artist ->
                            ArtistCard(
                                artist = artist,
                                onClick = { onArtistClick(artist.id) },
                                onLongClick = { contextArtist = artist },
                            )
                        }
                    }
                }
            }
        }
    }

    contextArtist?.let { artist ->
        ArtistContextMenu(
            artist = artist,
            onDismiss = { contextArtist = null },
            onView = { onArtistClick(artist.id); contextArtist = null },
            onPlayTopSongs = {
                viewModel.loadTopSongsForArtist(artist) { result ->
                    result.getOrNull()?.let { songs -> if (songs.isNotEmpty()) playerViewModel.playNow(songs) }
                }
                contextArtist = null
            },
        )
    }
}
