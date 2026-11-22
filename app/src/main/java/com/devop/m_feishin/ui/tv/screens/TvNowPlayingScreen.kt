@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.devop.m_feishin.ui.tv.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.*
import com.devop.m_feishin.domain.model.LyricLine
import com.devop.m_feishin.domain.model.Lyrics
import com.devop.m_feishin.domain.model.RepeatMode
import com.devop.m_feishin.domain.model.ShuffleMode
import com.devop.m_feishin.domain.model.Song
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.AlbumArt
import com.devop.m_feishin.ui.components.formatDuration
import com.devop.m_feishin.ui.tv.*
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

private enum class SidePanel { NONE, LYRICS, QUEUE }

@Composable
fun TvNowPlayingScreen(nav: TvNavigator) {
    val player = nav.player
    val state by player.stableUiState.collectAsStateWithLifecycle()
    val song = state.currentSong?.song

    if (song == null) {
        // Right after "Play" the queue is still being set; only leave if it stays empty
        // (queue cleared, or nothing to play).
        TvLoading()
        LaunchedEffect(Unit) {
            delay(2500)
            if (player.stableUiState.value.currentSong == null) nav.back()
        }
        return
    }

    // Music on a TV is a lean-back experience: keep the panel lit while this screen is up and
    // playing, instead of letting the screensaver cover the lyrics.
    val view = LocalView.current
    DisposableEffect(state.isPlaying) {
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    var panel by rememberSaveable { mutableStateOf(SidePanel.LYRICS) }
    var lyrics by remember(song.id) { mutableStateOf<Lyrics?>(null) }
    var lyricsLoading by remember(song.id) { mutableStateOf(true) }
    LaunchedEffect(song.id) {
        lyricsLoading = true
        lyrics = player.getLyrics(song)
            ?: song.lyrics?.takeIf { it.isNotBlank() }?.let { Lyrics(plain = it, synced = null) }
        lyricsLoading = false
    }
    val hasLyrics = lyrics?.synced?.isNotEmpty() == true || !lyrics?.plain.isNullOrBlank()

    BackHandler(enabled = panel == SidePanel.QUEUE) { panel = SidePanel.LYRICS }

    Box(Modifier.fillMaxSize().background(TvColors.Background)) {
        // Backdrop: blurred cover + scrims.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlbumArt(song.imageUrl, Modifier.fillMaxSize().blur(60.dp))
        }
        Box(Modifier.fillMaxSize().background(TvColors.Background.copy(alpha = 0.72f)))
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.5f to Color.Transparent, 1f to TvColors.Background)
            )
        )

        // Remote lyric lookups can take a while; keep the full-width layout until there is something to show.
        val showSide = panel == SidePanel.QUEUE || (panel == SidePanel.LYRICS && hasLyrics)
        Row(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp)) {
            PlayerPane(
                song = song,
                player = player,
                nav = nav,
                panel = panel,
                hasLyrics = hasLyrics,
                onTogglePanel = { target -> panel = if (panel == target) SidePanel.NONE else target },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                compact = showSide,
            )
            AnimatedVisibility(
                visible = showSide,
                enter = fadeIn() + slideInHorizontally { it / 4 },
                exit = fadeOut() + slideOutHorizontally { it / 4 },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                Box(Modifier.padding(start = 40.dp)) {
                    when (panel) {
                        SidePanel.QUEUE -> QueuePanel(player)
                        else -> LyricsPanel(player, lyrics, lyricsLoading)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerPane(
    song: Song,
    player: PlayerViewModel,
    nav: TvNavigator,
    panel: SidePanel,
    hasLyrics: Boolean,
    onTogglePanel: (SidePanel) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by player.stableUiState.collectAsStateWithLifecycle()
    val playFocus = remember { FocusRequester() }
    var favorite by remember(song.id) { mutableStateOf(song.userFavorite) }

    // Fits the 960x540dp TV canvas: cover and metadata side by side, transport controls below.
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AlbumArt(
                song.imageUrl,
                Modifier.size(if (compact) 190.dp else 240.dp),
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.width(28.dp))
            Column {
                Text(
                    song.name,
                    style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    song.artistName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TvColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(song.album, song.releaseYear?.toString()).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                audioQuality(song)?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.labelMedium, color = TvColors.Primary)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        SeekBar(player, Modifier.widthIn(max = 720.dp))
        Spacer(Modifier.height(20.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.focusRestorer { playFocus },
        ) {
            ToggleIcon(Icons.Default.Shuffle, "Shuffle", state.shuffleMode != ShuffleMode.NONE) { player.toggleShuffle() }
            RoundIcon(Icons.Default.SkipPrevious, "Previous") { player.seekToPrevious() }
            RoundIcon(
                if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                "Play/pause",
                large = true,
                modifier = Modifier.focusRequester(playFocus),
            ) { player.togglePlayPause() }
            RoundIcon(Icons.Default.SkipNext, "Next") { player.seekToNext() }
            ToggleIcon(
                if (state.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                "Repeat",
                state.repeatMode != RepeatMode.NONE,
            ) { player.toggleRepeat() }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToggleIcon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", favorite) {
                player.toggleFavorite(song.copy(userFavorite = favorite)); favorite = !favorite
            }
            ToggleIcon(Icons.Default.Lyrics, "Lyrics", panel == SidePanel.LYRICS && hasLyrics) { onTogglePanel(SidePanel.LYRICS) }
            ToggleIcon(Icons.AutoMirrored.Filled.QueueMusic, "Queue", panel == SidePanel.QUEUE) { onTogglePanel(SidePanel.QUEUE) }
            ToggleIcon(Icons.Default.Radio, "Track mix", false) { player.startTrackMix(song) }
            if (song.albumId.isNotBlank()) {
                ToggleIcon(Icons.Default.Album, "Go to album", false) { nav.album(song.albumId) }
            }
        }
        state.playbackError?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
    // Initial focus, and again whenever the queue panel closes (its focused row disappears).
    LaunchedEffect(panel == SidePanel.QUEUE) {
        if (panel != SidePanel.QUEUE) { awaitFrame(); runCatching { playFocus.requestFocus() } }
    }
}

private fun audioQuality(song: Song): String? = listOfNotNull(
    song.container?.uppercase(),
    song.bitDepth?.takeIf { it > 0 }?.let { "$it-bit" },
    song.sampleRate?.takeIf { it > 0 }?.let { "%.1f kHz".format(it / 1000f) },
    song.bitRate.takeIf { it > 0 }?.let { "$it kbps" },
).takeIf { it.isNotEmpty() }?.joinToString(" • ")

/** Progress bar that is itself focusable: left/right on the remote seek backwards/forwards. */
@Composable
private fun SeekBar(player: PlayerViewModel, modifier: Modifier = Modifier) {
    val progress by player.progress.collectAsStateWithLifecycle()
    val state by player.stableUiState.collectAsStateWithLifecycle()
    var focused by remember { mutableStateOf(false) }
    val fraction = if (progress.duration > 0) (progress.position.toFloat() / progress.duration).coerceIn(0f, 1f) else 0f

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> { player.skipBackward(); true }
                        Key.DirectionRight -> { player.skipForward(); true }
                        else -> false
                    }
                }
                .focusable(),
            contentAlignment = Alignment.CenterStart,
        ) {
            val barHeight = if (focused) 10.dp else 5.dp
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f))
                    .then(if (focused) Modifier.border(1.dp, TvColors.Primary, RoundedCornerShape(50)) else Modifier),
            )
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(if (state.isBuffering) TvColors.TextDim else TvColors.Primary),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration((progress.position / 1000).toInt()), style = MaterialTheme.typography.labelMedium, color = TvColors.TextDim)
            Spacer(Modifier.weight(1f))
            if (focused) {
                Text("◀ ▶ seek", style = MaterialTheme.typography.labelMedium, color = TvColors.Primary)
                Spacer(Modifier.weight(1f))
            } else if (state.isBuffering) {
                Text("Buffering…", style = MaterialTheme.typography.labelMedium, color = TvColors.TextDim)
                Spacer(Modifier.weight(1f))
            }
            Text(formatDuration((progress.duration / 1000).toInt()), style = MaterialTheme.typography.labelMedium, color = TvColors.TextDim)
        }
    }
}

@Composable
private fun RoundIcon(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(if (large) 72.dp else 56.dp),
        colors = IconButtonDefaults.colors(
            containerColor = if (large) TvColors.Primary else Color.White.copy(alpha = 0.08f),
            contentColor = if (large) TvColors.OnPrimary else TvColors.Text,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(if (large) 40.dp else 30.dp))
    }
}

@Composable
private fun ToggleIcon(icon: ImageVector, description: String, active: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = if (active) TvColors.Primary else TvColors.TextDim,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp))
    }
}

// ─── Lyrics ───────────────────────────────────────────────────────────────────

@Composable
private fun LyricsPanel(player: PlayerViewModel, lyrics: Lyrics?, loading: Boolean) {
    val synced = lyrics?.synced?.takeIf { it.isNotEmpty() }
    when {
        loading -> TvLoading()
        synced != null -> SyncedLyrics(player, synced)
        !lyrics?.plain.isNullOrBlank() -> {
            // Plain lyrics: focusable so the user can scroll them with up/down.
            LazyColumn(
                contentPadding = PaddingValues(vertical = 40.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(lyrics!!.plain!!.lines()) { _, line ->
                    var focused by remember { mutableStateOf(false) }
                    Text(
                        line.ifBlank { " " },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (focused) TvColors.Text else TvColors.TextDim,
                        modifier = Modifier
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
        else -> TvEmpty("No lyrics available")
    }
}

@Composable
private fun SyncedLyrics(player: PlayerViewModel, lines: List<LyricLine>) {
    val progress by player.progress.collectAsStateWithLifecycle()
    val current = lines.indexOfLast { (it.timestamp ?: 0L) <= progress.position }
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(index = maxOf(0, current - 2))
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 120.dp, bottom = 320.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == current
            Text(
                line.text.ifBlank { "♪" },
                style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    active -> TvColors.Text
                    index < current -> TvColors.TextDim.copy(alpha = 0.5f)
                    else -> TvColors.TextDim
                },
            )
        }
    }
}

// ─── Queue ────────────────────────────────────────────────────────────────────

@Composable
private fun QueuePanel(player: PlayerViewModel) {
    val state by player.stableUiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, state.currentIndex - 1))
    val currentFocus = remember { FocusRequester() }
    // After a removal, keep focus on the row that slid into the removed one's place.
    val rowFocus = remember { HashMap<String, FocusRequester>() }
    var refocusId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.queue) {
        val id = refocusId ?: return@LaunchedEffect
        refocusId = null
        awaitFrame()
        runCatching { rowFocus[id]?.requestFocus() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TvColors.Surface.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Queue", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = TvColors.Text)
            Spacer(Modifier.width(12.dp))
            Text("${state.currentIndex + 1} / ${state.queue.size}", color = TvColors.TextDim)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            itemsIndexed(state.queue, key = { _, q -> q.uniqueId }) { index, item ->
                val song = item.song
                ListItem(
                    selected = index == state.currentIndex,
                    onClick = { player.playAt(index) },
                    onLongClick = {
                        if (index != state.currentIndex) {
                            refocusId = (state.queue.getOrNull(index + 1) ?: state.queue.getOrNull(index - 1))?.uniqueId
                            player.removeFromQueue(index)
                        }
                    },
                    leadingContent = { AlbumArt(song.imageUrl, Modifier.size(36.dp)) },
                    supportingContent = { Text(song.artistName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { Text(formatDuration(song.duration)) },
                    modifier = Modifier
                        .focusRequester(rowFocus.getOrPut(item.uniqueId) { FocusRequester() })
                        .then(if (index == state.currentIndex) Modifier.focusRequester(currentFocus) else Modifier),
                    headlineContent = { Text(song.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }
        Text(
            "OK: play  •  Hold OK: remove  •  Back: close",
            style = MaterialTheme.typography.labelSmall,
            color = TvColors.TextDim,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    LaunchedEffect(Unit) {
        repeat(5) { awaitFrame() }
        runCatching { currentFocus.requestFocus() }
    }
}
