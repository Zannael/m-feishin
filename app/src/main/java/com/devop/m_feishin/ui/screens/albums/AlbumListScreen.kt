package com.devop.m_feishin.ui.screens.albums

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
import com.devop.m_feishin.domain.model.AlbumListSort
import com.devop.m_feishin.domain.model.SortOrder
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumListScreen(
    playerViewModel: PlayerViewModel,
    onAlbumClick: (String) -> Unit,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    val state by viewModel.listState.collectAsStateWithLifecycle()
    var showSortMenu by remember { mutableStateOf(false) }
    var searchActive by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var contextAlbum by remember { mutableStateOf<com.devop.m_feishin.domain.model.Album?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Albums") },
                actions = {
                    IconButton(onClick = { searchActive = !searchActive }) {
                        Icon(Icons.Default.Search, "Search")
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Default.Sort, "Sort")
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            AlbumListSort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }) },
                                    onClick = { viewModel.setSortBy(sort); showSortMenu = false },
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
                    value = searchText,
                    onValueChange = { searchText = it; viewModel.setSearchTerm(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("Search albums…") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (searchText.isNotEmpty()) IconButton(onClick = { searchText = ""; viewModel.setSearchTerm("") }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    },
                    singleLine = true,
                )
            }

            when {
                state.isLoading && state.albums.isEmpty() -> LoadingScreen()
                state.error != null && state.albums.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadAlbums() })
                state.albums.isEmpty() -> EmptyScreen("No albums found")
                else -> {
                    val gridState = rememberLazyGridState()
                    val shouldLoadMore by remember {
                        derivedStateOf {
                            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            lastVisible >= state.albums.size - 10
                        }
                    }
                    LaunchedEffect(shouldLoadMore) {
                        if (shouldLoadMore && !state.isLoading && !state.isLoadingMore) viewModel.loadMore()
                    }
                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = state.isLoading,
                        onRefresh = { viewModel.loadAlbums() },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            state = gridState,
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(state.albums, key = { it.id }) { album ->
                                AlbumCard(
                                    album = album,
                                    onClick = { onAlbumClick(album.id) },
                                    onLongClick = { contextAlbum = album },
                                )
                            }
                            if (state.isLoadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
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

    contextAlbum?.let { album ->
        AlbumContextMenu(
            album = album,
            onDismiss = { contextAlbum = null },
            onView = { onAlbumClick(album.id); contextAlbum = null },
            onPlay = {
                viewModel.loadAlbumSongs(album.id) { result ->
                    result.getOrNull()?.let { songs -> if (songs.isNotEmpty()) playerViewModel.playNow(songs) }
                }
                contextAlbum = null
            },
            onShuffle = {
                viewModel.loadAlbumSongs(album.id) { result ->
                    result.getOrNull()?.let { songs -> if (songs.isNotEmpty()) playerViewModel.playNow(songs.shuffled()) }
                }
                contextAlbum = null
            },
            onToggleFavorite = {
                viewModel.toggleFavorite(album)
                contextAlbum = null
            },
        )
    }
}
