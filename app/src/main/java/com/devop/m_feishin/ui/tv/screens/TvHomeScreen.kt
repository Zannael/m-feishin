package com.devop.m_feishin.ui.tv.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.devop.m_feishin.domain.model.Album
import com.devop.m_feishin.ui.components.AlbumArt
import com.devop.m_feishin.ui.screens.home.HomeViewModel
import com.devop.m_feishin.ui.tv.*

@Composable
fun TvHomeScreen(nav: TvNavigator, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playerState by nav.player.stableUiState.collectAsStateWithLifecycle()
    val actions: TvActionsViewModel = hiltViewModel()
    val focus = rememberTvFocusMemory()

    when {
        state.isLoading && state.recentlyAdded.isEmpty() -> TvLoading()
        state.error != null && state.recentlyAdded.isEmpty() -> TvError(state.error!!, viewModel::load)
        else -> {
            val featured = state.randomAlbums.firstOrNull() ?: state.recentlyAdded.firstOrNull()
            LazyColumn(
                state = rememberLazyListState(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    val current = playerState.currentSong?.song
                    if (current != null) {
                        TvHero(
                            imageUrl = current.imageUrl,
                            eyebrow = if (playerState.isPlaying) "NOW PLAYING" else "PAUSED",
                            title = current.name,
                            subtitle = listOfNotNull(current.artistName, current.album).joinToString(" • "),
                        ) {
                            TvActionButton("Open player", Icons.Default.GraphicEq, { nav.nowPlaying() },
                                Modifier.tvFocus(focus, "hero"), primary = true)
                            TvActionButton(if (playerState.isPlaying) "Pause" else "Resume",
                                if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                { nav.player.togglePlayPause() })
                        }
                    } else if (featured != null) {
                        TvHero(
                            imageUrl = featured.imageUrl,
                            eyebrow = "DISCOVER",
                            title = featured.name,
                            subtitle = listOfNotNull(featured.albumArtistName, featured.releaseYear?.toString())
                                .joinToString(" • "),
                        ) {
                            TvActionButton("Play", Icons.Default.PlayArrow, {
                                actions.albumSongs(featured.id) { nav.play(it) }
                            }, Modifier.tvFocus(focus, "hero"), primary = true)
                            TvActionButton("Open album", Icons.Default.Album, { nav.album(featured.id) })
                            TvActionButton("Shuffle library", Icons.Default.Shuffle, {
                                actions.randomSongs(300) { nav.play(it) }
                            })
                        }
                    }
                }
                item(key = "recentlyAdded") { AlbumRow("Recently added", "ra", state.recentlyAdded, nav, focus) }
                item(key = "recentlyPlayed") { AlbumRow("Recently played", "rp", state.recentlyPlayed, nav, focus) }
                item(key = "random") { AlbumRow("Discover albums", "rnd", state.randomAlbums, nav, focus) }
                item(key = "songs") {
                    TvCardRow("Random tracks", state.randomSongs, key = { it.id }) { song, _ ->
                        TvSongCard(
                            song,
                            onClick = { nav.play(state.randomSongs, state.randomSongs.indexOf(song)) },
                            onLongClick = { nav.openSongMenu(song) },
                            modifier = Modifier.tvFocus(focus, "song:${song.id}"),
                        )
                    }
                }
            }
            LaunchedEffect(Unit) { focus.restore("hero") }
        }
    }
}

@Composable
private fun AlbumRow(title: String, prefix: String, albums: List<Album>, nav: TvNavigator, focus: TvFocusMemory) {
    TvCardRow(title, albums, key = { it.id }) { album, _ ->
        TvAlbumCard(
            album,
            onClick = { nav.album(album.id) },
            modifier = Modifier.tvFocus(focus, "$prefix:${album.id}"),
        )
    }
}

/** Big banner with a blurred cover backdrop, used at the top of Home and on detail screens. */
@Composable
fun TvHero(
    imageUrl: String?,
    eyebrow: String?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth().height(300.dp)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlbumArt(imageUrl, Modifier.fillMaxSize().blur(40.dp))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to TvColors.Background,
                    0.55f to TvColors.Background.copy(alpha = 0.85f),
                    1f to TvColors.Background.copy(alpha = 0.35f),
                )
            )
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.6f to Color.Transparent, 1f to TvColors.Background)
            )
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = TvDimens.ScreenPadding, vertical = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArt(imageUrl, Modifier.size(220.dp))
            Spacer(Modifier.width(36.dp))
            Column(Modifier.weight(1f)) {
                if (eyebrow != null) {
                    Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = TvColors.Primary)
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = TvColors.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, style = MaterialTheme.typography.titleMedium, color = TvColors.TextDim, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), content = actions)
            }
        }
    }
}
