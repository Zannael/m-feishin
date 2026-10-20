package com.devop.m_feishin.ui.screens.radio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.player.PlayerController
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RadioUiState(
    val stations: List<RadioStation> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class RadioViewModel @Inject constructor(
    private val apiController: ApiController,
) : ViewModel() {
    private val _state = MutableStateFlow(RadioUiState(isLoading = true))
    val state: StateFlow<RadioUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val stations = apiController.getRepository().getRadioStations()
                _state.update { it.copy(stations = stations, isLoading = false) }
            }.onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun playStation(station: RadioStation, playerController: PlayerController) {
        val song = Song(
            id = station.id, name = station.name, sortName = station.name,
            album = null, albumId = "", albumArtistName = "", albumArtists = emptyList(),
            artistName = "Internet Radio", artists = emptyList(),
            bitDepth = null, bitRate = 0, bpm = null, channels = null,
            comment = null, compilation = null, container = null,
            createdAt = "", discNumber = 0, discSubtitle = null,
            duration = 0, explicitStatus = null, gain = null,
            genres = emptyList(), moods = emptyList(), imageId = null, imageUrl = station.imageUrl,
            lastPlayedAt = null, lyrics = null, mbzRecordingId = null,
            path = station.streamUrl, playCount = 0,
            releaseDate = null, releaseYear = null, sampleRate = null,
            size = 0, trackNumber = 0, updatedAt = "",
            userFavorite = false, userRating = null,
            serverId = station.serverId, serverType = station.serverType,
        )
        playerController.setQueue(listOf(song), 0)
    }

    fun createStation(name: String, streamUrl: String, homePageUrl: String?) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                apiController.getRepository().createRadioStation(name, streamUrl, homePageUrl?.takeIf { it.isNotBlank() })
            }.onFailure { e ->
                _state.update { it.copy(isSaving = false, error = e.message) }
                return@launch
            }
            _state.update { it.copy(isSaving = false) }
            load()
        }
    }

    fun updateStation(id: String, name: String, streamUrl: String, homePageUrl: String?) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                apiController.getRepository().updateRadioStation(id, name, streamUrl, homePageUrl?.takeIf { it.isNotBlank() })
            }.onFailure { e ->
                _state.update { it.copy(isSaving = false, error = e.message) }
                return@launch
            }
            _state.update { it.copy(isSaving = false) }
            load()
        }
    }

    fun deleteStation(id: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                apiController.getRepository().deleteRadioStation(id)
            }.onFailure { e ->
                _state.update { it.copy(isSaving = false, error = e.message) }
                return@launch
            }
            _state.update { it.copy(isSaving = false) }
            load()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    playerViewModel: PlayerViewModel,
    viewModel: RadioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var editStation by remember { mutableStateOf<RadioStation?>(null) }
    var deleteStation by remember { mutableStateOf<RadioStation?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Radio") },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) { Icon(Icons.Default.Add, "Add radio station") }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingScreen()
            state.error != null -> ErrorScreen(state.error!!, onRetry = { viewModel.load() })
            state.stations.isEmpty() -> EmptyScreen("No radio stations. Tap + to add one.")
            else -> LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {
                items(state.stations, key = { it.id }) { station ->
                    ListItem(
                        headlineContent = { Text(station.name) },
                        supportingContent = { Text(station.streamUrl, maxLines = 1) },
                        leadingContent = { Icon(Icons.Default.Radio, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { viewModel.playStation(station, playerViewModel.playerController) }) {
                                    Icon(Icons.Default.PlayArrow, "Play")
                                }
                                IconButton(onClick = { editStation = station }) {
                                    Icon(Icons.Default.Edit, "Edit")
                                }
                                IconButton(onClick = { deleteStation = station }) {
                                    Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        },
                        modifier = Modifier.clickable { viewModel.playStation(station, playerViewModel.playerController) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAddDialog) {
        RadioStationDialog(
            title = "Add radio station",
            initialName = "",
            initialStreamUrl = "",
            initialHomePageUrl = "",
            isSaving = state.isSaving,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, streamUrl, homePageUrl ->
                viewModel.createStation(name, streamUrl, homePageUrl)
                showAddDialog = false
            },
        )
    }

    editStation?.let { station ->
        RadioStationDialog(
            title = "Edit radio station",
            initialName = station.name,
            initialStreamUrl = station.streamUrl,
            initialHomePageUrl = station.homePageUrl ?: "",
            isSaving = state.isSaving,
            onDismiss = { editStation = null },
            onConfirm = { name, streamUrl, homePageUrl ->
                viewModel.updateStation(station.id, name, streamUrl, homePageUrl)
                editStation = null
            },
        )
    }

    deleteStation?.let { station ->
        AlertDialog(
            onDismissRequest = { deleteStation = null },
            title = { Text("Delete radio station") },
            text = { Text("Delete '${station.name}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStation(station.id)
                        deleteStation = null
                    },
                    enabled = !state.isSaving,
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteStation = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RadioStationDialog(
    title: String,
    initialName: String,
    initialStreamUrl: String,
    initialHomePageUrl: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, streamUrl: String, homePageUrl: String?) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var streamUrl by remember(initialStreamUrl) { mutableStateOf(initialStreamUrl) }
    var homePageUrl by remember(initialHomePageUrl) { mutableStateOf(initialHomePageUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    label = { Text("Stream URL") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = homePageUrl,
                    onValueChange = { homePageUrl = it },
                    label = { Text("Homepage URL (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), streamUrl.trim(), homePageUrl.trim()) },
                enabled = !isSaving && name.isNotBlank() && streamUrl.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        },
    )
}
