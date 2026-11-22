package com.devop.m_feishin.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.*
import com.devop.m_feishin.domain.model.Album
import com.devop.m_feishin.domain.model.AlbumArtist
import com.devop.m_feishin.domain.model.Playlist
import com.devop.m_feishin.domain.model.Song
import com.devop.m_feishin.ui.components.AlbumArt
import com.devop.m_feishin.ui.components.formatDuration
import kotlinx.coroutines.android.awaitFrame

// ─── Focus memory ─────────────────────────────────────────────────────────────

/**
 * Remembers which item had focus on a screen (saved with the back-stack entry) so that
 * coming back from a detail screen puts the D-pad focus where the user left it.
 */
@Stable
class TvFocusMemory internal constructor(private val saved: MutableState<String?>) {
    private val requesters = HashMap<String, FocusRequester>()
    private var restored = false

    fun requester(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun onFocused(key: String) {
        saved.value = key
        lastActive = java.lang.ref.WeakReference(this)
    }

    /** Puts focus back on the last focused item, e.g. after a dialog opened from it closes. */
    suspend fun refocus() {
        val key = saved.value ?: return
        repeat(30) {
            awaitFrame()
            if (runCatching { requesters[key]?.requestFocus() }.getOrNull() == true) return
        }
    }

    companion object {
        private var lastActive: java.lang.ref.WeakReference<TvFocusMemory>? = null

        /** Memory of the screen that most recently had focus. */
        val active: TvFocusMemory? get() = lastActive?.get()
    }

    /**
     * Focuses the remembered item, else [defaultKey]. Runs once per composition of the screen.
     * Returns whether something got focus.
     */
    suspend fun restore(defaultKey: String?): Boolean {
        if (restored) return false
        restored = true
        val keys = listOfNotNull(saved.value, defaultKey).distinct()
        if (keys.isEmpty()) return false
        // Items appear over a few frames (lazy layout, navigation transition), so keep retrying briefly.
        repeat(45) {
            awaitFrame()
            for (key in keys) {
                val r = requesters[key] ?: continue
                if (runCatching { r.requestFocus() }.getOrDefault(false)) return true
            }
        }
        return false
    }
}

@Composable
fun rememberTvFocusMemory(): TvFocusMemory {
    val saved = rememberSaveable { mutableStateOf<String?>(null) }
    return remember { TvFocusMemory(saved) }
}

fun Modifier.tvFocus(memory: TvFocusMemory?, key: String): Modifier =
    if (memory == null) this
    else this
        .focusRequester(memory.requester(key))
        .onFocusChanged { if (it.isFocused) memory.onFocused(key) }

/**
 * Single-line text fields swallow up/down D-pad presses, which traps remote users inside them.
 * Treat up/down as focus moves (left/right still move the cursor).
 */
fun Modifier.dpadLeavesTextField(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
            Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
            else -> false
        }
    }
}

// ─── Cards ────────────────────────────────────────────────────────────────────

@Composable
fun TvMediaCard(
    title: String,
    subtitle: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 160.dp,
    circle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(8.dp)
    Column(modifier = modifier.width(width)) {
        Card(
            onClick = onClick,
            onLongClick = onLongClick,
            shape = CardDefaults.shape(shape),
            scale = CardDefaults.scale(focusedScale = 1.08f),
            border = CardDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, TvColors.Primary), shape = shape),
            ),
            modifier = Modifier.size(width),
        ) {
            AlbumArt(
                url = imageUrl,
                modifier = Modifier.fillMaxSize(),
                shape = if (circle) RoundedCornerShape(50) else RoundedCornerShape(8.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = TvColors.Text,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = TvColors.TextDim,
            )
        }
    }
}

@Composable
fun TvAlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) =
    TvMediaCard(
        title = album.name,
        subtitle = listOfNotNull(album.albumArtistName.takeIf { it.isNotBlank() }, album.releaseYear?.toString())
            .joinToString(" • "),
        imageUrl = album.imageUrl,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    )

@Composable
fun TvArtistCard(artist: AlbumArtist, onClick: () -> Unit, modifier: Modifier = Modifier) =
    TvMediaCard(
        title = artist.name,
        subtitle = artist.albumCount?.let { "$it albums" },
        imageUrl = artist.imageUrl,
        onClick = onClick,
        modifier = modifier,
        circle = true,
    )

@Composable
fun TvPlaylistCard(playlist: Playlist, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) =
    TvMediaCard(
        title = playlist.name,
        subtitle = playlist.songCount?.let { "$it songs" },
        imageUrl = playlist.imageUrl,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
    )

@Composable
fun TvSongCard(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) =
    TvMediaCard(
        title = song.name,
        subtitle = song.artistName,
        imageUrl = song.imageUrl,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        width = 140.dp,
    )

// ─── Rows / sections ──────────────────────────────────────────────────────────

@Composable
fun TvSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = TvColors.Text,
        modifier = modifier.padding(start = TvDimens.ScreenPadding, bottom = 12.dp),
    )
}

/** Horizontal row of cards; re-entering the row focuses the last focused card. */
@Composable
fun <T> TvCardRow(
    title: String,
    items: List<T>,
    key: (T) -> String,
    modifier: Modifier = Modifier,
    content: @Composable (item: T, itemModifier: Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        TvSectionTitle(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = TvDimens.ScreenPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.focusRestorer(),
        ) {
            items(items, key = key) { item -> content(item, Modifier) }
        }
    }
}

// ─── Song list row ────────────────────────────────────────────────────────────

@Composable
fun TvSongRow(
    song: Song,
    index: Int?,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArt: Boolean = false,
) {
    ListItem(
        selected = isCurrent,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        leadingContent = when {
            showArt -> { { AlbumArt(song.imageUrl, Modifier.size(40.dp)) } }
            index != null -> { {
                Text(
                    "$index",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.width(32.dp),
                )
            } }
            else -> null
        },
        supportingContent = {
            Text(
                listOfNotNull(song.artistName.takeIf { it.isNotBlank() }, song.album).joinToString(" • "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.userFavorite) {
                    Icon(Icons.Default.Favorite, null, Modifier.size(16.dp), tint = TvColors.Primary)
                    Spacer(Modifier.width(12.dp))
                }
                Text(formatDuration(song.duration), style = MaterialTheme.typography.bodyMedium)
            }
        },
        headlineContent = {
            Text(song.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

// ─── Buttons ──────────────────────────────────────────────────────────────────

@Composable
fun TvActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = if (primary) ButtonDefaults.colors() else ButtonDefaults.colors(
            containerColor = TvColors.SurfaceHigh,
            contentColor = TvColors.Text,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}

// ─── States ───────────────────────────────────────────────────────────────────

@Composable
fun TvLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator(color = TvColors.Primary)
    }
}

@Composable
fun TvError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, color = TvColors.TextDim, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        TvActionButton("Retry", Icons.Default.Refresh, onRetry, Modifier.focusRequester(focus), primary = true)
    }
    LaunchedEffect(Unit) { awaitFrame(); runCatching { focus.requestFocus() } }
}

@Composable
fun TvEmpty(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, color = TvColors.TextDim, style = MaterialTheme.typography.bodyLarge)
    }
}

// ─── Song actions dialog (long-press / menu) ─────────────────────────────────

data class TvSongAction(val label: String, val icon: ImageVector, val run: () -> Unit)

@Composable
fun TvActionDialog(
    title: String,
    subtitle: String?,
    actions: List<TvSongAction>,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(420.dp)
                .background(TvColors.Surface, RoundedCornerShape(16.dp))
                .padding(24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TvColors.TextDim, maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
            actions.forEachIndexed { i, action ->
                ListItem(
                    selected = false,
                    onClick = { onDismiss(); action.run() },
                    leadingContent = { Icon(action.icon, null, Modifier.size(22.dp)) },
                    headlineContent = { Text(action.label) },
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                )
            }
        }
    }
    LaunchedEffect(Unit) { awaitFrame(); runCatching { first.requestFocus() } }
}

object TvDimens {
    val ScreenPadding = 48.dp
}
