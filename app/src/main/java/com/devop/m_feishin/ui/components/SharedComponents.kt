package com.devop.m_feishin.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.devop.m_feishin.domain.model.*
import androidx.compose.ui.platform.LocalContext
import android.net.Uri

// ─── Album art ────────────────────────────────────────────────────────────────

@Composable
fun AlbumArt(
    url: String?,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(4.dp),
) {
    if (url != null) {
        val cacheKey = artworkCacheKey(url)
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.MusicNote, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
    }
}

private fun artworkCacheKey(url: String): String {
    val uri = Uri.parse(url)
    return uri.buildUpon()
        .clearQuery()
        .apply {
            uri.queryParameterNames
                .asSequence()
                .filterNot { it in setOf("api_key", "s", "t", "u") }
                .sorted()
                .forEach { name ->
                    uri.getQueryParameters(name).forEach { appendQueryParameter(name, it) }
                }
        }
        .build()
        .toString()
}

// ─── Song row ─────────────────────────────────────────────────────────────────

@Composable
fun SongRow(
    song: Song,
    index: Int? = null,
    isPlaying: Boolean = false,
    showAlbumArt: Boolean = true,
    imageUrl: String? = null,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onMoreClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showAlbumArt) {
            AlbumArt(url = imageUrl, modifier = Modifier.size(48.dp))
        } else if (index != null) {
            Text(
                text = if (isPlaying) "▶" else index.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(24.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(song.artistName)
                    if (!song.album.isNullOrEmpty()) append(" • ${song.album}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatDuration(song.duration),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onMoreClick != null) {
            IconButton(onClick = onMoreClick, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "More",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ─── Album card (grid) ────────────────────────────────────────────────────────

@Composable
fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
    /** Second line under the title; defaults to the album artist. */
    subtitle: String = album.albumArtistName,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .pressScaleClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
    ) {
        AlbumArt(
            url = album.imageUrl,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

// ─── Artist card ──────────────────────────────────────────────────────────────

@Composable
fun ArtistCard(
    artist: AlbumArtist,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .pressScaleClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AlbumArt(
            url = artist.imageUrl,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = CircleShape,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        artist.albumCount?.let {
            Text(
                text = "$it albums",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ─── Playlist row ─────────────────────────────────────────────────────────────

@Composable
fun PlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AlbumArt(url = playlist.imageUrl, modifier = Modifier.size(52.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    playlist.songCount?.let { append("$it songs") }
                    if (playlist.owner != null) {
                        if (isNotEmpty()) append(" • ")
                        append(playlist.owner)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumContextMenu(
    album: Album,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onView: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            ContextMenuItem(Icons.Default.Album, album.name, onView)
            ContextMenuItem(Icons.Default.PlayArrow, "Play album", onPlay)
            ContextMenuItem(Icons.Default.Shuffle, "Shuffle album", onShuffle)
            ContextMenuItem(
                if (album.userFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                if (album.userFavorite) "Remove from favorites" else "Add to favorites",
                onToggleFavorite,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistContextMenu(
    artist: AlbumArtist,
    onDismiss: () -> Unit,
    onPlayTopSongs: () -> Unit,
    onView: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            ContextMenuItem(Icons.Default.Person, artist.name, onView)
            ContextMenuItem(Icons.Default.PlayArrow, "Play top songs", onPlayTopSongs)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistContextMenu(
    playlist: Playlist,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            ContextMenuItem(Icons.Default.QueueMusic, playlist.name, onOpen)
            ContextMenuItem(Icons.Default.Delete, "Delete playlist", onDelete)
        }
    }
}

// ─── Context menu bottom sheet ────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongContextMenu(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartTrackMix: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onViewInfo: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onViewAlbum: (() -> Unit)? = null,
    onViewArtist: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(bottom = 32.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(url = song.imageUrl, modifier = Modifier.size(56.dp))
                Column {
                    Text(song.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artistName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider()
            ContextMenuItem(Icons.Default.PlayArrow, "Play now", onPlayNow)
            ContextMenuItem(Icons.Default.QueuePlayNext, "Play next", onPlayNext)
            ContextMenuItem(Icons.Default.AddToQueue, "Add to queue", onAddToQueue)
            if (onStartTrackMix != null) ContextMenuItem(Icons.Default.GraphicEq, "Start track mix", onStartTrackMix)
            if (onAddToPlaylist != null) ContextMenuItem(Icons.Default.PlaylistAdd, "Add to playlist", onAddToPlaylist)
            if (onViewInfo != null) ContextMenuItem(Icons.Default.Info, "Track info", onViewInfo)
            ContextMenuItem(
                if (song.userFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                if (song.userFavorite) "Remove from favorites" else "Add to favorites",
                onToggleFavorite,
            )
            if (onViewAlbum != null) ContextMenuItem(Icons.Default.Album, "View album", onViewAlbum)
            if (onViewArtist != null) ContextMenuItem(Icons.Default.Person, "View artist", onViewArtist)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
	playlists: List<Playlist>,
	isLoading: Boolean,
	error: String?,
	onDismiss: () -> Unit,
	onRetry: () -> Unit,
	onSelectPlaylist: (Playlist) -> Unit,
) {
	val sheetState = rememberModalBottomSheetState()
	ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
		Column(modifier = Modifier.padding(bottom = 24.dp)) {
			Text(
				text = "Add to playlist",
				style = MaterialTheme.typography.titleMedium,
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
			)
			HorizontalDivider()

			when {
				isLoading -> {
					Box(
						modifier = Modifier.fillMaxWidth().padding(24.dp),
						contentAlignment = Alignment.Center,
					) {
						CircularProgressIndicator()
					}
				}

				error != null -> {
					Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
						Text(error, color = MaterialTheme.colorScheme.error)
						TextButton(onClick = onRetry) { Text("Retry") }
					}
				}

				playlists.isEmpty() -> {
					Text(
						text = "No playlists available",
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(16.dp),
					)
				}

				else -> {
					LazyColumn {
						items(playlists, key = { it.id }) { playlist ->
							PlaylistRow(
								playlist = playlist,
								onClick = { onSelectPlaylist(playlist) },
							)
							HorizontalDivider()
						}
					}
				}
			}
		}
	}
}

@Composable
fun TrackInfoDialog(
	song: Song,
	onDismiss: () -> Unit,
) {
	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text("Track info") },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
				Text("Title: ${song.name}")
				Text("Artist: ${song.artistName}")
				if (song.album != null) Text("Album: ${song.album}")
				Text("Duration: ${formatDuration(song.duration)}")
				if (song.genres.isNotEmpty()) {
					Text("Genres: ${song.genres.joinToString { it.name }}")
				}
				if (song.moods.isNotEmpty()) {
					Text("Moods: ${song.moods.joinToString()}")
				}
				if (song.bpm != null) Text("BPM: ${song.bpm}")
				if (song.releaseYear != null) Text("Year: ${song.releaseYear}")
			}
		},
		confirmButton = {
			TextButton(onClick = onDismiss) { Text("Close") }
		},
	)
}

@Composable
fun ContextMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

// ─── Offline banner ──────────────────────────────────────────────────────────

@Composable
fun OfflineBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = !isOnline,
        enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "No internet connection",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

// ─── Mini player ─────────────────────────────────────────────────────────────

@Composable
fun MiniPlayer(
    song: QueueSong?,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
) {
    if (song == null) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 8.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .clickable(onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AlbumArt(url = song.song.imageUrl, modifier = Modifier.size(44.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.song.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.song.artistName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onTogglePlayPause) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next")
                }
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                trackColor = Color.Transparent,
            )
        }
    }
}

// ─── Slider ───────────────────────────────────────────────────────────────────

/**
 * Minimal app-wide slider: a thin rounded bar that fills up, no thumb at rest.
 * While the user presses/drags, the bar thickens and a small round thumb appears.
 * Wraps Material's Slider, so touch handling, steps and accessibility are unchanged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    val active = pressed || dragged

    val thumbScale by animateFloatAsState(if (active) 1f else 0f, label = "sliderThumb")
    val trackHeight by animateDpAsState(if (active) 6.dp else 4.dp, label = "sliderTrack")

    val activeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val thumbColor = MaterialTheme.colorScheme.onSurface

    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        interactionSource = interaction,
        thumb = {
            // Fixed-size slot so the track inset doesn't shift as the thumb animates in.
            Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(14.dp)
                        .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
                        .background(thumbColor, CircleShape),
                )
            }
        },
        track = { state ->
            val range = state.valueRange.endInclusive - state.valueRange.start
            val fraction = if (range > 0f) ((state.value - state.valueRange.start) / range).coerceIn(0f, 1f) else 0f
            Canvas(Modifier.fillMaxWidth().height(trackHeight)) {
                val y = size.height / 2
                val stroke = size.height
                drawLine(inactiveColor, Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
                if (fraction > 0f) {
                    drawLine(activeColor, Offset(0f, y), Offset(size.width * fraction, y), stroke, StrokeCap.Round)
                }
            }
        },
    )
}

// ─── Utilities ────────────────────────────────────────────────────────────────

/** Clickable that subtly scales down while pressed — a tactile, premium feel for cards. */
fun Modifier.pressScaleClickable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "pressScale")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
}

fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Error, contentDescription = null,
            tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
fun EmptyScreen(message: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Default.LibraryMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
