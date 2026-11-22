package com.devop.m_feishin.ui.tv.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.devop.m_feishin.domain.model.Song
import com.devop.m_feishin.ui.components.AlbumArt
import com.devop.m_feishin.ui.components.formatDuration
import com.devop.m_feishin.ui.screens.albums.AlbumViewModel
import com.devop.m_feishin.ui.screens.artists.ArtistViewModel
import com.devop.m_feishin.ui.screens.genres.GenreViewModel
import com.devop.m_feishin.ui.screens.playlists.PlaylistViewModel
import com.devop.m_feishin.ui.tv.*

/**
 * Two-pane detail layout: artwork, metadata and actions on the left, track list on the right.
 * D-pad right from the buttons jumps into the list; left comes back.
 */
@Composable
private fun TvTrackListDetail(
    imageUrl: String?,
    eyebrow: String,
    title: String,
    subtitle: String?,
    meta: String?,
    songs: List<Song>,
    nav: TvNavigator,
    focus: TvFocusMemory,
    onSubtitleClick: (() -> Unit)? = null,
    numbered: Boolean = true,
    extraActions: @Composable () -> Unit = {},
) {
    val playing by nav.player.stableUiState.collectAsStateWithLifecycle()
    val multiDisc = songs.map { it.discNumber }.distinct().size > 1
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(380.dp)
                .fillMaxHeight()
                .padding(start = TvDimens.ScreenPadding, top = 40.dp, end = 24.dp),
        ) {
            AlbumArt(imageUrl, Modifier.size(260.dp))
            Spacer(Modifier.height(20.dp))
            Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = TvColors.Primary)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = TvColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.titleMedium, color = TvColors.TextDim, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            if (!meta.isNullOrBlank()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = TvColors.TextDim)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionButton("Play", Icons.Default.PlayArrow, { nav.play(songs) },
                    Modifier.tvFocus(focus, "play"), primary = true)
                TvActionButton("Shuffle", Icons.Default.Shuffle, { nav.shuffle(songs) })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onSubtitleClick != null) {
                    TvActionButton("Artist", Icons.Default.Person, onSubtitleClick)
                }
                extraActions()
            }
        }
        LazyColumn(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(top = 40.dp, bottom = 48.dp, end = TvDimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) {
            songRows(songs, nav, focus, playing.currentSong?.song?.id, numbered = numbered, multiDisc = numbered && multiDisc)
        }
    }
}

fun LazyListScope.songRows(
    songs: List<Song>,
    nav: TvNavigator,
    focus: TvFocusMemory,
    currentSongId: String?,
    numbered: Boolean,
    multiDisc: Boolean = false,
    keyPrefix: String = "t",
) {
    itemsIndexed(songs, key = { i, s -> "$keyPrefix:$i:${s.id}" }) { index, song ->
        if (multiDisc && (index == 0 || songs[index - 1].discNumber != song.discNumber)) {
            Text(
                "Disc ${song.discNumber}" + (song.discSubtitle?.let { " — $it" } ?: ""),
                style = MaterialTheme.typography.titleSmall,
                color = TvColors.Primary,
                modifier = Modifier.padding(top = if (index == 0) 0.dp else 16.dp, bottom = 4.dp, start = 16.dp),
            )
        }
        TvSongRow(
            song = song,
            index = if (numbered) song.trackNumber.takeIf { it > 0 } ?: (index + 1) else null,
            showArt = !numbered,
            isCurrent = currentSongId == song.id,
            onClick = { nav.play(songs, index) },
            onLongClick = { nav.openSongMenu(song) },
            modifier = Modifier.tvFocus(focus, "$keyPrefix:$index:${song.id}"),
        )
    }
}

// ─── Album ────────────────────────────────────────────────────────────────────

@Composable
fun TvAlbumDetailScreen(albumId: String, nav: TvNavigator, viewModel: AlbumViewModel = hiltViewModel()) {
    LaunchedEffect(albumId) { viewModel.ensureAlbumDetail(albumId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val album = state.album

    when {
        album == null && state.error != null -> TvError(state.error!!, { viewModel.loadAlbumDetail(albumId) })
        album == null -> TvLoading()
        else -> {
            val songs = album.songs.orEmpty()
            var favorite by remember(album.id) { mutableStateOf(album.userFavorite) }
            TvTrackListDetail(
                imageUrl = album.imageUrl,
                eyebrow = album.releaseType?.uppercase() ?: "ALBUM",
                title = album.name,
                subtitle = album.albumArtistName,
                meta = listOfNotNull(
                    album.releaseYear?.toString(),
                    "${songs.size} tracks",
                    album.duration?.let { formatDuration(it) },
                    album.genres.firstOrNull()?.name,
                ).joinToString(" • "),
                songs = songs,
                nav = nav,
                focus = focus,
                onSubtitleClick = album.albumArtists.firstOrNull()?.id?.takeIf { it.isNotBlank() }
                    ?.let { id -> { nav.artist(id) } },
                extraActions = {
                    TvActionButton(
                        if (favorite) "Favorited" else "Favorite",
                        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        { viewModel.toggleFavorite(album.copy(userFavorite = favorite)); favorite = !favorite },
                    )
                },
            )
            LaunchedEffect(album.id) { focus.restore("play") }
        }
    }
}

// ─── Playlist ─────────────────────────────────────────────────────────────────

@Composable
fun TvPlaylistDetailScreen(playlistId: String, nav: TvNavigator, viewModel: PlaylistViewModel = hiltViewModel()) {
    LaunchedEffect(playlistId) { viewModel.ensurePlaylistDetail(playlistId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val playlist = state.currentPlaylist

    when {
        playlist == null && state.error != null -> TvError(state.error!!, { viewModel.loadPlaylistDetail(playlistId) })
        playlist == null || (state.isLoading && state.songs.isEmpty()) -> TvLoading()
        else -> {
            TvTrackListDetail(
                imageUrl = playlist.imageUrl,
                eyebrow = if (playlist.isSmart) "SMART PLAYLIST" else "PLAYLIST",
                title = playlist.name,
                subtitle = playlist.owner,
                meta = listOfNotNull(
                    "${state.songs.size} songs",
                    playlist.duration?.let { formatDuration(it) },
                ).joinToString(" • "),
                songs = state.songs,
                nav = nav,
                focus = focus,
                numbered = false,
            )
            LaunchedEffect(playlist.id) { focus.restore("play") }
        }
    }
}

// ─── Genre ────────────────────────────────────────────────────────────────────

@Composable
fun TvGenreDetailScreen(genreId: String, nav: TvNavigator, viewModel: GenreViewModel = hiltViewModel()) {
    LaunchedEffect(genreId) { viewModel.ensureGenreSongs(genreId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()

    when {
        state.isLoading && state.songs.isEmpty() -> TvLoading()
        state.error != null && state.songs.isEmpty() -> TvError(state.error!!, { viewModel.loadGenreSongs(genreId) })
        state.songs.isEmpty() -> TvEmpty("No songs in this genre")
        else -> {
            TvTrackListDetail(
                imageUrl = state.songs.firstOrNull { it.imageUrl != null }?.imageUrl,
                eyebrow = "GENRE",
                title = state.songs.firstNotNullOfOrNull { s -> s.genres.firstOrNull { it.id == genreId }?.name } ?: genreId,
                subtitle = null,
                meta = "${state.songs.size} songs",
                songs = state.songs,
                nav = nav,
                focus = focus,
                numbered = false,
            )
            LaunchedEffect(genreId) { focus.restore("play") }
        }
    }
}

// ─── Artist ───────────────────────────────────────────────────────────────────

@Composable
fun TvArtistDetailScreen(artistId: String, nav: TvNavigator, viewModel: ArtistViewModel = hiltViewModel()) {
    LaunchedEffect(artistId) { viewModel.ensureArtistDetail(artistId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val playing by nav.player.stableUiState.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val artist = state.artist

    when {
        artist == null && state.error != null -> TvError(state.error!!, { viewModel.loadArtistDetail(artistId) })
        artist == null -> TvLoading()
        else -> {
            LazyColumn(
                state = rememberLazyListState(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    TvHero(
                        imageUrl = artist.imageUrl,
                        eyebrow = "ARTIST",
                        title = artist.name,
                        subtitle = listOfNotNull(
                            artist.albumCount?.let { "$it albums" },
                            artist.songCount?.let { "$it songs" },
                            artist.genres.take(3).joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                        ).joinToString(" • "),
                    ) {
                        val all = state.allSongs
                        TvActionButton("Play all", Icons.Default.PlayArrow, { nav.play(all) },
                            Modifier.tvFocus(focus, "play"), primary = true)
                        TvActionButton("Shuffle", Icons.Default.Shuffle, { nav.shuffle(all) })
                        if (state.topSongs.isNotEmpty()) {
                            TvActionButton("Top songs", Icons.Default.TrendingUp, { nav.play(state.topSongs) })
                        }
                    }
                }
                if (state.isLoadingAlbums) {
                    item(key = "albumsLoading") { TvLoading(Modifier.height(200.dp)) }
                }
                item(key = "albums") {
                    TvCardRow("Albums", state.albums, key = { it.id }) { album, _ ->
                        TvAlbumCard(album, onClick = { nav.album(album.id) }, modifier = Modifier.tvFocus(focus, "a:${album.id}"))
                    }
                }
                if (state.topSongs.isNotEmpty()) {
                    item(key = "topTitle") { TvSectionTitle("Top songs") }
                    item(key = "topList") {
                        Column(
                            Modifier.padding(horizontal = TvDimens.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            state.topSongs.take(10).forEachIndexed { index, song ->
                                TvSongRow(
                                    song = song,
                                    index = index + 1,
                                    isCurrent = playing.currentSong?.song?.id == song.id,
                                    onClick = { nav.play(state.topSongs, index) },
                                    onLongClick = { nav.openSongMenu(song) },
                                    modifier = Modifier.tvFocus(focus, "top:$index"),
                                )
                            }
                        }
                    }
                }
            }
            LaunchedEffect(artist.id) { focus.restore("play") }
        }
    }
}
