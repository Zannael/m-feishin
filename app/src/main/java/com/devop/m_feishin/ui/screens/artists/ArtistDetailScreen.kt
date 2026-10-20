package com.devop.m_feishin.ui.screens.artists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artistId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit = {},
    viewModel: ArtistViewModel = hiltViewModel(),
) {
    LaunchedEffect(artistId) { viewModel.loadArtistDetail(artistId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Discography", "Top Songs", "All Songs", "Similar")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.artist?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingScreen()
            state.error != null -> ErrorScreen(state.error!!, onRetry = { viewModel.loadArtistDetail(artistId) })
            state.artist != null -> {
                val artist = state.artist!!
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    // Artist header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AlbumArt(url = artist.imageUrl, modifier = Modifier.size(96.dp), shape = androidx.compose.foundation.shape.CircleShape)
                        Column {
                            Text(artist.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            artist.albumCount?.let { Text("$it albums", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }

                    // Action buttons
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val songs = state.albums.flatMap { it.songs ?: emptyList() }
                                if (songs.isNotEmpty()) playerViewModel.playNow(songs)
                            },
                            modifier = Modifier.weight(1f),
                        ) { Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Play all") }
                        OutlinedButton(
                            onClick = {
                                val songs = state.albums.flatMap { it.songs ?: emptyList() }.shuffled()
                                if (songs.isNotEmpty()) playerViewModel.playNow(songs)
                            },
                            modifier = Modifier.weight(1f),
                        ) { Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Shuffle") }
                    }

                    // Tabs
                    ScrollableTabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { i, tab ->
                            Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(tab) })
                        }
                    }

                    when (selectedTab) {
                        0 -> AlbumGrid(albums = state.albums, onAlbumClick = onAlbumClick)
                        1 -> TopSongsList(songs = state.topSongs, playerViewModel = playerViewModel)
                        2 -> AllSongsList(songs = state.allSongs, playerViewModel = playerViewModel)
                        3 -> SimilarArtistsList(similarArtists = artist.similarArtists ?: emptyList(), onArtistClick = onArtistClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumGrid(albums: List<com.devop.m_feishin.domain.model.Album>, onAlbumClick: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            AlbumCard(album = album, onClick = { onAlbumClick(album.id) })
        }
    }
}

@Composable
private fun TopSongsList(songs: List<com.devop.m_feishin.domain.model.Song>, playerViewModel: PlayerViewModel) {
    LazyColumn {
        itemsIndexed(songs, key = { _, s -> s.id }) { i, song ->
            SongRow(song = song, index = i + 1, showAlbumArt = true,
                imageUrl = song.imageUrl, onClick = { playerViewModel.playNow(songs, i) })
            if (i < songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
        }
    }
}

@Composable
private fun AllSongsList(songs: List<com.devop.m_feishin.domain.model.Song>, playerViewModel: PlayerViewModel) {
    if (songs.isEmpty()) {
        EmptyScreen("No songs")
        return
    }
    LazyColumn {
        itemsIndexed(songs, key = { _, s -> s.id }) { i, song ->
            SongRow(song = song, index = i + 1, showAlbumArt = true,
                imageUrl = song.imageUrl, onClick = { playerViewModel.playNow(songs, i) })
            if (i < songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
        }
    }
}

@Composable
private fun SimilarArtistsList(
    similarArtists: List<com.devop.m_feishin.domain.model.RelatedArtist>,
    onArtistClick: (String) -> Unit,
) {
    if (similarArtists.isEmpty()) {
        EmptyScreen("No similar artists")
        return
    }
    LazyColumn {
        items(similarArtists, key = { it.id }) { artist ->
            ListItem(
                headlineContent = { Text(artist.name) },
                leadingContent = { AlbumArt(url = artist.imageUrl, modifier = Modifier.size(40.dp), shape = androidx.compose.foundation.shape.CircleShape) },
                trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                modifier = Modifier.clickable { onArtistClick(artist.id) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
