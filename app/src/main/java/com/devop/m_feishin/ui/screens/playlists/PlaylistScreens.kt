package com.devop.m_feishin.ui.screens.playlists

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

private const val LIST_KEY = "\u0000playlists"

data class PlaylistUiState(
    val playlists: List<Playlist> = emptyList(),
    val currentPlaylist: Playlist? = null,
    val songs: List<Song> = emptyList(),
	val isLoading: Boolean = false,
	val isSaving: Boolean = false,
	val error: String? = null,
)

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(PlaylistUiState(isLoading = true))
    val state: StateFlow<PlaylistUiState> = _state.asStateFlow()

    // Load once per back-stack entry so returning to the screen keeps its content and scroll;
    // refresh / retry call the load function directly.
    private var loadedKey: String? = null

    fun ensurePlaylists() {
        if (loadedKey == LIST_KEY && _state.value.error == null) return
        loadedKey = LIST_KEY
        loadPlaylists()
    }

    fun ensurePlaylistDetail(id: String) {
        if (loadedKey == id && _state.value.error == null) return
        loadedKey = id
        loadPlaylistDetail(id)
    }

    fun loadPlaylists() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val response = apiController.getRepository().getPlaylistList(PlaylistListQuery())
                _state.update { it.copy(playlists = response.items, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun loadPlaylistDetail(id: String) {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                val playlist = repo.getPlaylistDetail(id)
                val songs = repo.getPlaylistSongs(id).items
                _state.update { it.copy(currentPlaylist = playlist, songs = songs, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

	fun createPlaylist(name: String, description: String?, isPublic: Boolean?) {
		viewModelScope.launch {
			_state.update { it.copy(isSaving = true, error = null) }
			runCatching {
				apiController.getRepository().createPlaylist(
					name = name,
					comment = description?.takeIf { it.isNotBlank() },
					public = isPublic,
				)
			}.onFailure { e ->
				_state.update { it.copy(error = e.message, isSaving = false) }
				return@launch
			}
			_state.update { it.copy(isSaving = false) }
			loadPlaylists()
		}
	}

	fun updatePlaylist(id: String, name: String, description: String?, isPublic: Boolean?) {
		viewModelScope.launch {
			_state.update { it.copy(isSaving = true, error = null) }
			runCatching {
				apiController.getRepository().updatePlaylist(
					id = id,
					name = name,
					comment = description?.takeIf { it.isNotBlank() },
					public = isPublic,
				)
			}.onFailure { e ->
				_state.update { it.copy(error = e.message, isSaving = false) }
				return@launch
			}
			_state.update { it.copy(isSaving = false) }
			loadPlaylistDetail(id)
			loadPlaylists()
		}
	}

	fun deletePlaylist(id: String, onDeleted: (() -> Unit)? = null) {
		viewModelScope.launch {
			_state.update { it.copy(isSaving = true, error = null) }
			runCatching { apiController.getRepository().deletePlaylist(id) }.onFailure { e ->
				_state.update { it.copy(error = e.message, isSaving = false) }
				return@launch
			}
			_state.update { it.copy(isSaving = false) }
			loadPlaylists()
			onDeleted?.invoke()
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistListScreen(
    playerViewModel: PlayerViewModel,
    onPlaylistClick: (String) -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.ensurePlaylists() }
	val state by viewModel.state.collectAsStateWithLifecycle()
	var showCreateDialog by remember { mutableStateOf(false) }
	var contextPlaylist by remember { mutableStateOf<Playlist?>(null) }
	var createName by remember { mutableStateOf("") }
	var createDescription by remember { mutableStateOf("") }
	var createPublic by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Playlists") },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) { Icon(Icons.Default.Add, "Create playlist") }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading && state.playlists.isEmpty() -> LoadingScreen()
            state.error != null && state.playlists.isEmpty() -> ErrorScreen(state.error!!, onRetry = { viewModel.loadPlaylists() })
            state.playlists.isEmpty() -> EmptyScreen("No playlists")
            else -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = { viewModel.loadPlaylists() },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                    items(state.playlists, key = { it.id }) { playlist ->
                        Column {
                            PlaylistRow(
                                playlist = playlist,
                                onClick = { onPlaylistClick(playlist.id) },
                                onLongClick = { contextPlaylist = playlist },
                            )
                            if (playlist.isSmart) {
                                AssistChip(
                                    onClick = { onPlaylistClick(playlist.id) },
                                    label = { Text("Smart playlist") },
                                    leadingIcon = { Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

	if (showCreateDialog) {
		AlertDialog(
			onDismissRequest = { showCreateDialog = false },
			title = { Text("New playlist") },
			text = {
				Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					OutlinedTextField(
						value = createName,
						onValueChange = { createName = it },
						label = { Text("Playlist name") },
						singleLine = true,
					)
					OutlinedTextField(
						value = createDescription,
						onValueChange = { createDescription = it },
						label = { Text("Description") },
					)
					Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						Checkbox(checked = createPublic, onCheckedChange = { createPublic = it })
						Text("Public playlist", modifier = Modifier.padding(top = 12.dp))
					}
				}
			},
			confirmButton = {
				TextButton(
					onClick = {
						viewModel.createPlaylist(createName, createDescription, createPublic)
						showCreateDialog = false
						createName = ""
						createDescription = ""
						createPublic = false
					},
					enabled = createName.isNotBlank() && !state.isSaving,
				) {
					Text("Create")
				}
			},
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
        )
    }

	contextPlaylist?.let { playlist ->
		PlaylistContextMenu(
			playlist = playlist,
			onDismiss = { contextPlaylist = null },
			onOpen = { onPlaylistClick(playlist.id); contextPlaylist = null },
			onDelete = {
				viewModel.deletePlaylist(playlist.id)
				contextPlaylist = null
			},
		)
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    LaunchedEffect(playlistId) { viewModel.ensurePlaylistDetail(playlistId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
	val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()
	var contextSong by remember { mutableStateOf<Song?>(null) }
	var pickerSong by remember { mutableStateOf<Song?>(null) }
	var showPlaylistPicker by remember { mutableStateOf(false) }
	var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
	var playlistLoading by remember { mutableStateOf(false) }
	var playlistError by remember { mutableStateOf<String?>(null) }
	var infoSong by remember { mutableStateOf<Song?>(null) }
	var showEditDialog by remember { mutableStateOf(false) }
	var showDeleteDialog by remember { mutableStateOf(false) }
	var editName by remember { mutableStateOf("") }
	var editDescription by remember { mutableStateOf("") }
	var editPublic by remember { mutableStateOf(false) }

	LaunchedEffect(state.currentPlaylist?.id) {
		state.currentPlaylist?.let {
			editName = it.name
			editDescription = it.description ?: ""
			editPublic = it.public ?: false
		}
	}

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
					title = { Text(state.currentPlaylist?.name ?: "") },
					navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
					actions = {
						IconButton(onClick = { showEditDialog = true }, enabled = state.currentPlaylist != null) {
							Icon(Icons.Default.Edit, "Edit playlist")
						}
						IconButton(onClick = { showDeleteDialog = true }, enabled = state.currentPlaylist != null) {
							Icon(Icons.Default.Delete, "Delete playlist")
						}
					},
				)
			},
    ) { padding ->
        when {
            state.isLoading -> LoadingScreen()
            state.error != null -> ErrorScreen(state.error!!, onRetry = { viewModel.loadPlaylistDetail(playlistId) })
            else -> LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                state.currentPlaylist?.let { playlist ->
                    item {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            AlbumArt(url = playlist.imageUrl, modifier = Modifier.size(100.dp))
                            Column {
                                Text(playlist.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                if (playlist.isSmart) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("Smart playlist") },
                                        leadingIcon = { Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                                    )
                                }
                                playlist.owner?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                Text(buildString {
                                    playlist.songCount?.let { append("$it songs") }
                                    playlist.duration?.let { if (isNotEmpty()) append(" • "); append(formatDuration(it)) }
                                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (playlist.isSmart && !playlist.rulesJson.isNullOrBlank()) {
                            Text(
                                text = "Rules: ${playlist.rulesJson}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { playerViewModel.playNow(state.songs) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Play")
                            }
                            OutlinedButton(onClick = { playerViewModel.playNow(state.songs.shuffled()) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Shuffle")
                            }
                        }
                    }
                }
                itemsIndexed(state.songs, key = { _, s -> s.id }) { i, song ->
                    SongRow(song = song, index = i + 1,
                        isPlaying = playerState.currentSong?.song?.id == song.id,
                        showAlbumArt = true, imageUrl = song.imageUrl,
                        onClick = { playerViewModel.playNow(state.songs, i) },
                        onMoreClick = { contextSong = song })
                    if (i < state.songs.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 72.dp))
                }
            }
        }
    }

	contextSong?.let { song ->
		SongContextMenu(
			song = song, onDismiss = { contextSong = null },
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

	if (showEditDialog && state.currentPlaylist != null) {
		val playlist = state.currentPlaylist
		if (playlist == null) {
			showEditDialog = false
		} else {
		AlertDialog(
			onDismissRequest = { showEditDialog = false },
			title = { Text("Edit playlist") },
			text = {
				Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					OutlinedTextField(
						value = editName,
						onValueChange = { editName = it },
						label = { Text("Playlist name") },
						singleLine = true,
					)
					OutlinedTextField(
						value = editDescription,
						onValueChange = { editDescription = it },
						label = { Text("Description") },
					)
					Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						Checkbox(checked = editPublic, onCheckedChange = { editPublic = it })
						Text("Public playlist", modifier = Modifier.padding(top = 12.dp))
					}
				}
			},
			confirmButton = {
				TextButton(
					onClick = {
						viewModel.updatePlaylist(
							id = playlist.id,
							name = editName,
							description = editDescription,
							isPublic = editPublic,
						)
						showEditDialog = false
					},
					enabled = editName.isNotBlank() && !state.isSaving,
				) { Text("Save") }
			},
			dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
		)
		}
	}

	if (showDeleteDialog && state.currentPlaylist != null) {
		val playlist = state.currentPlaylist
		if (playlist == null) {
			showDeleteDialog = false
		} else {
		AlertDialog(
			onDismissRequest = { showDeleteDialog = false },
			title = { Text("Delete playlist") },
			text = { Text("Are you sure you want to delete '${playlist.name}'?") },
			confirmButton = {
				TextButton(
					onClick = {
						viewModel.deletePlaylist(playlist.id) { onBack() }
						showDeleteDialog = false
					},
					enabled = !state.isSaving,
				) { Text("Delete", color = MaterialTheme.colorScheme.error) }
			},
			dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } },
		)
		}
	}
}
