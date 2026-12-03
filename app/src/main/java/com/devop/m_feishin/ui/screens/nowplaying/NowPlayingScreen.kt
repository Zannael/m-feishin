package com.devop.m_feishin.ui.screens.nowplaying

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.player.PlaybackStatus
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.*
import com.devop.m_feishin.ui.theme.rememberDominantColor
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSongActions by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var playlistLoading by remember { mutableStateOf(false) }
    var playlistError by remember { mutableStateOf<String?>(null) }
    var infoSong by remember { mutableStateOf<Song?>(null) }

    if (state.currentSong == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val song = state.currentSong!!.song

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
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, "Back") }
                },
                actions = {
                    IconButton(onClick = { onAlbumClick(song.albumId) }) {
                        Icon(Icons.Default.Album, "Go to album")
                    }
                    IconButton(onClick = { showSongActions = true }) {
                        Icon(Icons.Default.MoreVert, "Song actions")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            NowPlayingBackdrop(imageUrl = song.imageUrl)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Now Playing") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Queue") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Lyrics") })
                }

                when (selectedTab) {
                    0 -> NowPlayingTab(
                        playerViewModel = playerViewModel,
                        onAlbumClick = onAlbumClick,
                        onArtistClick = onArtistClick,
                    )
                    1 -> QueueTab(playerViewModel = playerViewModel)
                    2 -> LyricsTab(playerViewModel = playerViewModel)
                }
            }
        }
    }

    if (showSongActions) {
        SongContextMenu(
            song = song,
            onDismiss = { showSongActions = false },
            onPlayNow = {
                playerViewModel.playNow(listOf(song))
                showSongActions = false
            },
            onPlayNext = {
                playerViewModel.playNext(listOf(song))
                showSongActions = false
            },
            onAddToQueue = {
                playerViewModel.playLast(listOf(song))
                showSongActions = false
            },
            onStartTrackMix = {
                playerViewModel.startTrackMix(song)
                showSongActions = false
            },
            onAddToPlaylist = {
                showSongActions = false
                showPlaylistPicker = true
                loadPlaylistsForPicker()
            },
            onToggleFavorite = {
                playerViewModel.toggleFavorite(song)
                showSongActions = false
            },
            onViewAlbum = {
                onAlbumClick(song.albumId)
                showSongActions = false
            },
            onViewArtist = {
                song.albumArtists.firstOrNull()?.let { onArtistClick(it.id) }
                showSongActions = false
            },
            onViewInfo = {
                playerViewModel.loadSongDetail(song.id) { result ->
                    infoSong = result.getOrDefault(song)
                }
                showSongActions = false
            },
        )
    }

    if (showPlaylistPicker) {
        AddToPlaylistSheet(
            playlists = playlists,
            isLoading = playlistLoading,
            error = playlistError,
            onDismiss = { showPlaylistPicker = false },
            onRetry = { loadPlaylistsForPicker() },
            onSelectPlaylist = { playlist ->
                playerViewModel.addSongToPlaylist(playlist.id, song.id) {
                    showPlaylistPicker = false
                }
            },
        )
    }

    infoSong?.let { detailedSong ->
        TrackInfoDialog(song = detailedSong, onDismiss = { infoSong = null })
    }
}

@Composable
private fun NowPlayingBackdrop(imageUrl: String?) {
    val background = MaterialTheme.colorScheme.background
    val dominant = rememberDominantColor(imageUrl, fallback = background)
    // Ambient vertical gradient from the album's dominant color fading into the app background.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to dominant.copy(alpha = 0.95f),
                    0.45f to dominant.copy(alpha = 0.35f),
                    1.0f to background,
                ),
            ),
    )
}

@Composable
private fun NowPlayingTab(
    playerViewModel: PlayerViewModel,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    val song = state.currentSong?.song ?: return
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))

        // Album art — responsive, with animated swipe-to-change-track feedback
        var offsetX by remember { mutableFloatStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .aspectRatio(1f)
                .graphicsLayer {
                    translationX = offsetX
                    alpha = 1f - (abs(offsetX) / 700f).coerceIn(0f, 0.4f)
                }
                .clip(RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val o = offsetX
                            if (o < -120) playerViewModel.seekToNext()
                            else if (o > 120) playerViewModel.seekToPrevious()
                            scope.launch { animate(offsetX, 0f) { value, _ -> offsetX = value } }
                        },
                        onHorizontalDrag = { _, delta ->
                            offsetX += delta
                        },
                    )
                },
        ) {
            AsyncImage(
                model = song.imageUrl,
                contentDescription = song.album,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(24.dp))

        // Song info
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artistName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.then(
                        song.albumArtists.firstOrNull()?.id?.let { artistId ->
                            Modifier.clickable { onArtistClick(artistId) }
                        } ?: Modifier,
                    ),
                )
                song.album?.let { album ->
                    Text(
                        text = album,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onAlbumClick(song.albumId) },
                    )
                }
            }
            IconButton(onClick = { playerViewModel.toggleFavorite(song) }) {
                Icon(
                    imageVector = if (song.userFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (song.userFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Seek bar
        ProgressBar(playerViewModel = playerViewModel)

        // Playback status text (Buffering / Connecting / Error) so the user always
        // knows what the player is doing beyond the play/pause icon.
        PlaybackStatusText(playerViewModel = playerViewModel)

        Spacer(Modifier.height(8.dp))

        // Main controls
        MainControls(playerViewModel = playerViewModel)

        Spacer(Modifier.height(16.dp))

        // Secondary controls (shuffle, repeat, volume, speed)
        SecondaryControls(playerViewModel = playerViewModel)
    }
}

@Composable
private fun ProgressBar(playerViewModel: PlayerViewModel) {
    val progress by playerViewModel.progress.collectAsStateWithLifecycle()
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }

    val position = if (seeking) seekValue else (progress.position / 1000f)
    val duration = progress.duration / 1000f

    Column {
        AppSlider(
            value = if (duration > 0) (position / duration).coerceIn(0f, 1f) else 0f,
            onValueChange = {
                seeking = true
                seekValue = it * duration
            },
            onValueChangeFinished = {
                playerViewModel.seekTo((seekValue * 1000).toLong())
                seeking = false
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(position.toInt()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatDuration(duration.toInt()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaybackStatusText(playerViewModel: PlayerViewModel) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    val text = when {
        state.playbackStatus == PlaybackStatus.ERROR -> "Playback error — tap play to retry"
        state.playbackStatus == PlaybackStatus.LOADING -> "Connecting…"
        state.playbackStatus == PlaybackStatus.BUFFERING -> "Buffering…"
        else -> null
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (state.playbackStatus == PlaybackStatus.ERROR)
                    MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MainControls(playerViewModel: PlayerViewModel) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { playerViewModel.skipBackward() }) {
            Icon(Icons.Default.Replay10, "Skip backward", modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = { playerViewModel.seekToPrevious() }, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Default.SkipPrevious, "Previous", modifier = Modifier.size(36.dp))
        }
        FloatingActionButton(
            onClick = { playerViewModel.togglePlayPause() },
            modifier = Modifier.size(64.dp),
            containerColor = MaterialTheme.colorScheme.primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (state.isBuffering) {
                    // Buffering/loading: spinner replaces the icon so the user knows the
                    // player is waiting on data rather than just paused.
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        strokeWidth = 3.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
        IconButton(onClick = { playerViewModel.seekToNext() }, modifier = Modifier.size(52.dp)) {
            Icon(Icons.Default.SkipNext, "Next", modifier = Modifier.size(36.dp))
        }
        IconButton(onClick = { playerViewModel.skipForward() }) {
            Icon(Icons.Default.Forward30, "Skip forward", modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun SecondaryControls(
    playerViewModel: PlayerViewModel,
) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    val sleepTimer by playerViewModel.sleepTimer.collectAsStateWithLifecycle()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Shuffle
        IconButton(onClick = { playerViewModel.toggleShuffle() }) {
            Icon(
                Icons.Default.Shuffle,
                "Shuffle",
                tint = if (state.shuffleMode != ShuffleMode.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Volume
        var showVolumeDialog by remember { mutableStateOf(false) }
        IconButton(onClick = { showVolumeDialog = true }) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, "Volume", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Sleep timer
        var showSleepDialog by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { showSleepDialog = true }) {
                Icon(
                    Icons.Default.Bedtime,
                    "Sleep timer",
                    tint = if (sleepTimer.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (sleepTimer.isActive) {
                val mins = sleepTimer.remainingSeconds / 60
                val secs = sleepTimer.remainingSeconds % 60
                Text(
                    text = "%d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
                )
            }
        }
        // Speed
        var showSpeedDialog by remember { mutableStateOf(false) }
        IconButton(onClick = { showSpeedDialog = true }) {
            Icon(Icons.Default.Speed, "Speed", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Repeat
        IconButton(onClick = { playerViewModel.toggleRepeat() }) {
            Icon(
                imageVector = when (state.repeatMode) {
                    RepeatMode.ONE -> Icons.Default.RepeatOne
                    else -> Icons.Default.Repeat
                },
                contentDescription = "Repeat",
                tint = if (state.repeatMode != RepeatMode.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (showVolumeDialog) {
            VolumeDialog(volume = state.volume, onVolumeChange = { playerViewModel.setVolume(it) }, onDismiss = { showVolumeDialog = false })
        }
        if (showSpeedDialog) {
            SpeedDialog(speed = state.speed, onSpeedChange = { playerViewModel.setSpeed(it) }, onDismiss = { showSpeedDialog = false })
        }
        if (showSleepDialog) {
            SleepTimerDialog(
                isActive = sleepTimer.isActive,
                onStart = { minutes -> playerViewModel.startSleepTimer(minutes); showSleepDialog = false },
                onCancel = { playerViewModel.cancelSleepTimer(); showSleepDialog = false },
                onDismiss = { showSleepDialog = false },
            )
        }
    }
}

@Composable
private fun SleepTimerDialog(
    isActive: Boolean,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(15, 30, 45, 60, 90)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                presets.forEach { mins ->
                    TextButton(
                        onClick = { onStart(mins) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("$mins minutes", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            if (isActive) {
                TextButton(onClick = onCancel) { Text("Cancel timer") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun VolumeDialog(volume: Float, onVolumeChange: (Float) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Volume") },
        text = {
            Column {
                AppSlider(value = volume, onValueChange = onVolumeChange, valueRange = 0f..1f)
                Text("${(volume * 100).toInt()}%", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun SpeedDialog(speed: Float, onSpeedChange: (Float) -> Unit, onDismiss: () -> Unit) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback speed") },
        text = {
            Column {
                speeds.forEach { s ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSpeedChange(s) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${s}x")
                        if (abs(speed - s) < 0.01f) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun QueueTab(playerViewModel: PlayerViewModel) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()

    if (state.queue.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Queue is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    // Up Next is a contiguous block after the current song; label it and the queue that follows.
    val upNextIds = remember(state.upNext) { state.upNext.toHashSet() }
    val firstUpNextIndex = remember(state.queue, upNextIds) { state.queue.indexOfFirst { it.uniqueId in upNextIds } }
    val lastUpNextIndex = remember(state.queue, upNextIds) { state.queue.indexOfLast { it.uniqueId in upNextIds } }

    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        itemsIndexed(state.queue, key = { _, q -> q.uniqueId }) { index, queueSong ->
            val isPlaying = index == state.currentIndex
            if (firstUpNextIndex != -1 && index == firstUpNextIndex) {
                QueueSectionHeader("Up next", upNextIds.size)
            } else if (firstUpNextIndex != -1 && index == lastUpNextIndex + 1) {
                QueueSectionHeader("Queue", state.queue.size - index)
            }
            ListItem(
                headlineContent = {
                    Text(
                        queueSong.song.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                        color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                },
                supportingContent = { Text(queueSong.song.artistName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingContent = {
                    if (isPlaying) {
                        Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    } else {
                        Text("${index + 1}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                    }
                },
                trailingContent = {
                    IconButton(onClick = { playerViewModel.removeFromQueue(index) }) {
                        Icon(Icons.Default.Close, "Remove", modifier = Modifier.size(20.dp))
                    }
                },
                modifier = Modifier.clickable { playerViewModel.playAt(index) },
            )
            if (index < state.queue.lastIndex) HorizontalDivider(modifier = Modifier.padding(start = 56.dp))
        }
    }
}

@Composable
private fun QueueSectionHeader(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LyricsTab(playerViewModel: PlayerViewModel) {
    val state by playerViewModel.stableUiState.collectAsStateWithLifecycle()
    val progress by playerViewModel.progress.collectAsStateWithLifecycle()
    val song = state.currentSong?.song
    var richLyrics by remember { mutableStateOf<com.devop.m_feishin.domain.model.Lyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }

    if (song == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No song playing", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LaunchedEffect(song.id) {
        lyricsLoading = true
        richLyrics = null
        runCatching {
            richLyrics = playerViewModel.getLyrics(song)
        }
        lyricsLoading = false
    }

    when {
        lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

        // Synchronized (rich) lyrics
        richLyrics?.synced != null && richLyrics!!.synced!!.isNotEmpty() -> {
            val lines = richLyrics!!.synced!!
            val currentLineIndex = lines.lastIndexAtOrBefore(progress.position)
            val lyricsListState = rememberLazyListState()

            LaunchedEffect(song.id, lines, currentLineIndex) {
                if (currentLineIndex >= 0 && lines.isNotEmpty()) {
                    val safeIndex = currentLineIndex.coerceIn(0, lines.lastIndex)
                    lyricsListState.animateScrollToItem(index = safeIndex)
                }
            }

            LazyColumn(
                state = lyricsListState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(lines) { index, line ->
                    val isActive = index == currentLineIndex
                    Text(
                        text = line.text,
                        style = if (isActive) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable { line.timestamp?.let { playerViewModel.seekTo(it) } },
                    )
                }
            }
        }

        // Plain rich lyrics
        richLyrics?.plain != null -> LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)) {
            item {
                Text(richLyrics!!.plain!!, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }

        // Embedded song lyrics string
        song.lyrics != null -> LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)) {
            item {
                Text(song.lyrics, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }

        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No lyrics available", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun List<LyricLine>.lastIndexAtOrBefore(positionMs: Long): Int {
    return indexOfLast { (it.timestamp ?: 0L) <= positionMs }
}
