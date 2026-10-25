package com.devop.m_feishin.ui.screens.folders

import androidx.compose.foundation.clickable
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

data class FolderUiState(
    val subfolders: List<Folder> = emptyList(),
    val songs: List<Song> = emptyList(),
    val musicFolders: List<MusicFolder> = emptyList(),
    val parentName: String = "Music Library",
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class FolderViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(FolderUiState(isLoading = true))
    val state: StateFlow<FolderUiState> = _state.asStateFlow()

    // Load once per back-stack entry so returning to the screen keeps its content and scroll;
    // refresh / retry call the load function directly.
    private var loadedFolderId: String? = null

    fun ensureFolder(folderId: String) {
        if (folderId == loadedFolderId && _state.value.error == null) return
        loadedFolderId = folderId
        loadFolder(folderId)
    }

    fun loadFolder(folderId: String) {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                if (folderId.isEmpty()) {
                    val musicFolders = repo.getMusicFolders()
                    _state.update { it.copy(musicFolders = musicFolders, subfolders = emptyList(), songs = emptyList(), parentName = "Music Library", isLoading = false) }
                } else {
                    val result = repo.getFolder(folderId)
                    _state.update { it.copy(
                        subfolders = result.subfolders ?: emptyList(),
                        songs = result.songs ?: emptyList(),
                        musicFolders = emptyList(),
                        parentName = result.name,
                        isLoading = false,
                    ) }
                }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onFolderClick: (String) -> Unit,
    viewModel: FolderViewModel = hiltViewModel(),
) {
    LaunchedEffect(folderId) { viewModel.ensureFolder(folderId) }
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
                title = { Text(state.parentName) },
                navigationIcon = {
                    if (folderId.isNotEmpty()) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadFolder(folderId) }) { Icon(Icons.Default.Refresh, "Refresh") }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingScreen()
            state.error != null -> ErrorScreen(state.error!!, onRetry = { viewModel.loadFolder(folderId) })
            state.subfolders.isEmpty() && state.musicFolders.isEmpty() && state.songs.isEmpty() -> EmptyScreen("Empty folder")
            else -> LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                // Play all button when songs exist
                if (state.songs.isNotEmpty()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { playerViewModel.playNow(state.songs) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play all")
                            }
                            OutlinedButton(onClick = { playerViewModel.playNow(state.songs.shuffled()) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                }

                // Root-level music folders
                itemsIndexed(state.musicFolders, key = { _, mf -> "mf_${mf.id}" }) { _, mf ->
                    ListItem(
                        headlineContent = { Text(mf.name) },
                        leadingContent = { Icon(Icons.Default.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { onFolderClick(mf.id) },
                    )
                    HorizontalDivider()
                }

                // Subfolders
                itemsIndexed(state.subfolders, key = { _, f -> "folder_${f.id}" }) { _, folder ->
                    ListItem(
                        headlineContent = { Text(folder.name) },
                        leadingContent = { Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { onFolderClick(folder.id) },
                    )
                    HorizontalDivider()
                }

                // Songs
                itemsIndexed(state.songs, key = { _, s -> "song_${s.id}" }) { i, song ->
                    SongRow(
                        song = song,
                        isPlaying = playerState.currentSong?.song?.id == song.id,
                        showAlbumArt = true,
                        imageUrl = song.imageUrl,
                        onClick = { playerViewModel.playNow(state.songs, i) },
                        onMoreClick = { contextSong = song },
                    )
                    if (i < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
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
