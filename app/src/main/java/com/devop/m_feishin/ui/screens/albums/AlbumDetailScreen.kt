package com.devop.m_feishin.ui.screens.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onArtistClick: (String) -> Unit,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    LaunchedEffect(albumId) { viewModel.ensureAlbumDetail(albumId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()

    var contextSong by remember { mutableStateOf<com.devop.m_feishin.domain.model.Song?>(null) }
    var pickerSong by remember { mutableStateOf<com.devop.m_feishin.domain.model.Song?>(null) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<com.devop.m_feishin.domain.model.Playlist>>(emptyList()) }
    var playlistLoading by remember { mutableStateOf(false) }
    var playlistError by remember { mutableStateOf<String?>(null) }
    var infoSong by remember { mutableStateOf<com.devop.m_feishin.domain.model.Song?>(null) }

    fun loadPlaylistsForPicker() {
        playlistLoading = true
        playlistError = null
        playerViewModel.loadPlaylists { result ->
            result.onSuccess { playlists = it }
                .onFailure { playlistError = it.message ?: "Failed to load playlists" }
            playlistLoading = false
        }
    }

    when {
        state.isLoading -> LoadingScreen()
        state.error != null -> ErrorScreen(state.error!!, onRetry = { viewModel.loadAlbumDetail(albumId) })
        state.album != null -> {
            val album = state.album!!
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                        if (album.imageUrl != null) {
                            AsyncImage(
                                model = album.imageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                        }
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                                    startY = 150f,
                                )
                            )
                        )
                        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                            Text(album.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                text = album.albumArtistName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = buildString {
                                    album.releaseYear?.let { append("$it") }
                                    album.songCount?.let { if (isNotEmpty()) append(" • "); append("$it songs") }
                                    album.duration?.let { if (isNotEmpty()) append(" • "); append(formatDuration(it)) }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }
                    }
                }

                // Play controls
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { album.songs?.let { playerViewModel.playNow(it) } },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { album.songs?.shuffled()?.let { playerViewModel.playNow(it) } },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle")
                        }
                        IconButton(onClick = {
                            album.songs?.let { playerViewModel.playLast(it) }
                        }) {
                            Icon(Icons.Default.AddToQueue, "Add to queue")
                        }
                    }
                }

                // Songs
                val songs = album.songs ?: emptyList()
                itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    val isCurrentSong = playerState.currentSong?.song?.id == song.id
                    SongRow(
                        song = song,
                        index = index + 1,
                        isPlaying = isCurrentSong,
                        showAlbumArt = false,
                        onClick = { playerViewModel.playNow(songs, index) },
                        onMoreClick = { contextSong = song },
                    )
                    if (index < songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
                }

                // Metadata footer
                item {
                    Spacer(Modifier.height(80.dp))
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
                    onViewArtist = {
                        album.albumArtists.firstOrNull()?.let { onArtistClick(it.id) }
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
    }
}
