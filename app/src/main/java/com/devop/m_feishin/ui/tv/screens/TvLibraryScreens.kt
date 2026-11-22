@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.devop.m_feishin.ui.tv.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.*
import com.devop.m_feishin.domain.model.AlbumListSort
import com.devop.m_feishin.domain.model.SortOrder
import com.devop.m_feishin.ui.screens.albums.AlbumViewModel
import com.devop.m_feishin.ui.screens.artists.ArtistViewModel
import com.devop.m_feishin.ui.screens.favorites.FavoritesViewModel
import com.devop.m_feishin.ui.screens.genres.GenreViewModel
import com.devop.m_feishin.ui.screens.playlists.PlaylistViewModel
import com.devop.m_feishin.ui.tv.*

private val GridPadding = PaddingValues(
    start = TvDimens.ScreenPadding, end = TvDimens.ScreenPadding, top = 8.dp, bottom = 48.dp,
)

@Composable
fun TvScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = TvDimens.ScreenPadding,
) {
    Column(modifier.padding(start = horizontalPadding, end = horizontalPadding, top = 32.dp, bottom = 16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = TvColors.Text)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TvColors.TextDim)
        }
    }
}

/** Header that spans the whole grid, so it scrolls away with the content. */
private fun LazyGridScope.header(content: @Composable () -> Unit) {
    item(key = "header", span = { GridItemSpan(maxLineSpan) }) { content() }
}

// ─── Albums ───────────────────────────────────────────────────────────────────

private val albumSorts = listOf(
    AlbumListSort.RECENTLY_ADDED to "Recently added",
    AlbumListSort.NAME to "Name",
    AlbumListSort.ALBUM_ARTIST to "Artist",
    AlbumListSort.YEAR to "Year",
    AlbumListSort.PLAY_COUNT to "Most played",
    AlbumListSort.RANDOM to "Random",
)

@Composable
fun TvAlbumGridScreen(nav: TvNavigator, viewModel: AlbumViewModel = hiltViewModel()) {
    val state by viewModel.listState.collectAsStateWithLifecycle()
    val actions: TvActionsViewModel = hiltViewModel()
    val focus = rememberTvFocusMemory()
    val gridState = rememberLazyGridState()

    // Infinite scroll: fetch the next page once the user nears the end of what's loaded.
    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= gridState.layoutInfo.totalItemsCount - 12
        }
    }
    LaunchedEffect(nearEnd, state.albums.size) { if (nearEnd && state.albums.isNotEmpty()) viewModel.loadMore() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        state = gridState,
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        header {
            Column {
                TvScreenHeader("Albums", subtitle = state.totalCount?.let { "$it albums" }, horizontalPadding = 0.dp)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.focusRestorer(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(albumSorts, key = { it.first.name }) { (sort, label) ->
                        FilterChip(
                            selected = state.sortBy == sort,
                            onClick = {
                                if (state.sortBy == sort) {
                                    viewModel.setSortOrder(if (state.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC)
                                } else {
                                    viewModel.setSortOrder(defaultOrder(sort))
                                    viewModel.setSortBy(sort)
                                }
                            },
                            modifier = Modifier.tvFocus(focus, "sort:${sort.name}"),
                            trailingIcon = if (state.sortBy == sort && sort != AlbumListSort.RANDOM) {
                                {
                                    Icon(
                                        if (state.sortOrder == SortOrder.ASC) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                        null, Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                        ) { Text(label) }
                    }
                }
            }
        }
        if (state.isLoading && state.albums.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvLoading(Modifier.height(300.dp)) }
        } else if (state.error != null && state.albums.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvError(state.error!!, { viewModel.loadAlbums() }, Modifier.height(300.dp)) }
        }
        itemsIndexed(state.albums, key = { _, a -> a.id }) { _, album ->
            TvAlbumCard(
                album,
                onClick = { nav.album(album.id) },
                onLongClick = { actions.albumSongs(album.id) { nav.play(it) } },
                modifier = Modifier.tvFocus(focus, album.id),
            )
        }
    }
    LaunchedEffect(state.albums.isNotEmpty()) {
        if (state.albums.isNotEmpty()) focus.restore(state.albums.first().id)
    }
}

private fun defaultOrder(sort: AlbumListSort) = when (sort) {
    AlbumListSort.RECENTLY_ADDED, AlbumListSort.YEAR, AlbumListSort.PLAY_COUNT -> SortOrder.DESC
    else -> SortOrder.ASC
}

// ─── Artists ──────────────────────────────────────────────────────────────────

@Composable
fun TvArtistGridScreen(nav: TvNavigator, viewModel: ArtistViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.initList(isAlbumArtist = true) }
    val state by viewModel.listState.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= gridState.layoutInfo.totalItemsCount - 12
        }
    }
    LaunchedEffect(nearEnd, state.artists.size) { if (nearEnd && state.artists.isNotEmpty()) viewModel.loadMore() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        state = gridState,
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        header { TvScreenHeader("Artists", subtitle = state.totalCount?.let { "$it artists" }, horizontalPadding = 0.dp) }
        if (state.isLoading && state.artists.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvLoading(Modifier.height(300.dp)) }
        } else if (state.error != null && state.artists.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvError(state.error!!, { viewModel.loadArtists() }, Modifier.height(300.dp)) }
        }
        itemsIndexed(state.artists, key = { _, a -> a.id }) { _, artist ->
            TvArtistCard(artist, onClick = { nav.artist(artist.id) }, modifier = Modifier.tvFocus(focus, artist.id))
        }
    }
    LaunchedEffect(state.artists.isNotEmpty()) {
        if (state.artists.isNotEmpty()) focus.restore(state.artists.first().id)
    }
}

// ─── Playlists ────────────────────────────────────────────────────────────────

@Composable
fun TvPlaylistGridScreen(nav: TvNavigator, viewModel: PlaylistViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.ensurePlaylists() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: TvActionsViewModel = hiltViewModel()
    val focus = rememberTvFocusMemory()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        state = rememberLazyGridState(),
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        header { TvScreenHeader("Playlists", subtitle = "${state.playlists.size} playlists", horizontalPadding = 0.dp) }
        when {
            state.isLoading && state.playlists.isEmpty() ->
                item(span = { GridItemSpan(maxLineSpan) }) { TvLoading(Modifier.height(300.dp)) }
            state.error != null && state.playlists.isEmpty() ->
                item(span = { GridItemSpan(maxLineSpan) }) { TvError(state.error!!, viewModel::loadPlaylists, Modifier.height(300.dp)) }
            !state.isLoading && state.playlists.isEmpty() ->
                item(span = { GridItemSpan(maxLineSpan) }) { TvEmpty("No playlists", Modifier.height(300.dp)) }
        }
        itemsIndexed(state.playlists, key = { _, p -> p.id }) { _, playlist ->
            TvPlaylistCard(
                playlist,
                onClick = { nav.playlist(playlist.id) },
                onLongClick = { actions.playlistSongs(playlist.id) { nav.play(it) } },
                modifier = Modifier.tvFocus(focus, playlist.id),
            )
        }
    }
    LaunchedEffect(state.playlists.isNotEmpty()) {
        if (state.playlists.isNotEmpty()) focus.restore(state.playlists.first().id)
    }
}

// ─── Genres ───────────────────────────────────────────────────────────────────

@Composable
fun TvGenreGridScreen(nav: TvNavigator, viewModel: GenreViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.ensureGenres() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(220.dp),
        state = rememberLazyGridState(),
        contentPadding = GridPadding,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        header { TvScreenHeader("Genres", subtitle = "${state.genres.size} genres", horizontalPadding = 0.dp) }
        if (state.isLoading && state.genres.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvLoading(Modifier.height(300.dp)) }
        } else if (state.error != null && state.genres.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { TvError(state.error!!, viewModel::loadGenres, Modifier.height(300.dp)) }
        }
        itemsIndexed(state.genres, key = { _, g -> g.id }) { _, genre ->
            Surface(
                onClick = { nav.genre(genre.id) },
                shape = ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = TvColors.SurfaceHigh,
                    contentColor = TvColors.Text,
                    focusedContainerColor = TvColors.Primary,
                    focusedContentColor = TvColors.OnPrimary,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                modifier = Modifier.height(96.dp).fillMaxWidth().tvFocus(focus, genre.id),
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
                    Text(genre.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val counts = listOfNotNull(genre.albumCount?.let { "$it albums" }, genre.songCount?.let { "$it songs" })
                    if (counts.isNotEmpty()) {
                        Text(counts.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    LaunchedEffect(state.genres.isNotEmpty()) {
        if (state.genres.isNotEmpty()) focus.restore(state.genres.first().id)
    }
}

// ─── Favorites ────────────────────────────────────────────────────────────────

@Composable
fun TvFavoritesScreen(nav: TvNavigator, viewModel: FavoritesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val playing by nav.player.stableUiState.collectAsStateWithLifecycle()

    when {
        state.isLoading && state.songs.isEmpty() && state.albums.isEmpty() -> TvLoading()
        state.error != null && state.songs.isEmpty() -> TvError(state.error!!, viewModel::load)
        state.songs.isEmpty() && state.albums.isEmpty() -> TvEmpty("No favorites yet")
        else -> LazyColumn(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { TvScreenHeader("Favorites") }
            if (state.songs.isNotEmpty()) {
                item {
                    Row(
                        Modifier.padding(horizontal = TvDimens.ScreenPadding).padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TvActionButton("Play favorites", Icons.Default.PlayArrow, { nav.play(state.songs) },
                            Modifier.tvFocus(focus, "play"), primary = true)
                        TvActionButton("Shuffle", Icons.Default.Shuffle, { nav.shuffle(state.songs) })
                    }
                }
            }
            if (state.albums.isNotEmpty()) {
                item {
                    TvCardRow("Albums", state.albums, key = { it.id }, Modifier.padding(bottom = 16.dp)) { album, _ ->
                        TvAlbumCard(album, onClick = { nav.album(album.id) }, modifier = Modifier.tvFocus(focus, "a:${album.id}"))
                    }
                }
            }
            if (state.songs.isNotEmpty()) {
                item { TvSectionTitle("Songs") }
                itemsIndexed(state.songs, key = { _, s -> "s:${s.id}" }) { index, song ->
                    TvSongRow(
                        song = song,
                        index = null,
                        showArt = true,
                        isCurrent = playing.currentSong?.song?.id == song.id,
                        onClick = { nav.play(state.songs, index) },
                        onLongClick = { nav.openSongMenu(song) },
                        modifier = Modifier.padding(horizontal = TvDimens.ScreenPadding).tvFocus(focus, "s:${song.id}"),
                    )
                }
            }
        }
    }
    LaunchedEffect(state.songs.isNotEmpty() || state.albums.isNotEmpty()) {
        if (state.songs.isNotEmpty() || state.albums.isNotEmpty()) {
            focus.restore(if (state.songs.isNotEmpty()) "play" else state.albums.firstOrNull()?.let { "a:${it.id}" })
        }
    }
}
