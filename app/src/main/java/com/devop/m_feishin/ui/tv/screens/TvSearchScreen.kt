package com.devop.m_feishin.ui.tv.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.devop.m_feishin.ui.screens.search.SearchViewModel
import com.devop.m_feishin.ui.tv.*
import kotlinx.coroutines.android.awaitFrame

@Composable
fun TvSearchScreen(nav: TvNavigator, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playing by nav.player.stableUiState.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()
    val fieldFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val results = if (state.query.isBlank()) null else state.results

    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "field") {
            Column(Modifier.padding(start = TvDimens.ScreenPadding, end = TvDimens.ScreenPadding, top = 32.dp)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = { Text("Search artists, albums, songs") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboard?.hide()
                        focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvColors.Primary,
                        focusedTextColor = TvColors.Text,
                        unfocusedTextColor = TvColors.Text,
                    ),
                    modifier = Modifier.width(640.dp).focusRequester(fieldFocus).dpadLeavesTextField(),
                )
                if (state.isLoading) {
                    Spacer(Modifier.height(8.dp))
                    Text("Searching…", color = TvColors.TextDim)
                }
            }
        }
        val artists = results?.artists ?: state.browseResults?.artists.orEmpty().take(30)
        val albums = results?.albums ?: state.browseResults?.albums.orEmpty().take(30)
        if (artists.isNotEmpty()) item(key = "artists") {
            TvCardRow(if (results == null) "Artists" else "Artists (${artists.size})", artists, key = { it.id }) { artist, _ ->
                TvArtistCard(artist, onClick = { nav.artist(artist.id) }, modifier = Modifier.tvFocus(focus, "ar:${artist.id}"))
            }
        }
        if (albums.isNotEmpty()) item(key = "albums") {
            TvCardRow(if (results == null) "Albums" else "Albums (${albums.size})", albums, key = { it.id }) { album, _ ->
                TvAlbumCard(album, onClick = { nav.album(album.id) }, modifier = Modifier.tvFocus(focus, "al:${album.id}"))
            }
        }
        if (results != null) {
            if (results.songs.isNotEmpty()) {
                item(key = "songsTitle") { TvSectionTitle("Songs (${results.songs.size})") }
                item(key = "songs") {
                    Column(Modifier.padding(horizontal = TvDimens.ScreenPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        results.songs.take(50).forEachIndexed { index, song ->
                            TvSongRow(
                                song = song,
                                index = null,
                                showArt = true,
                                isCurrent = playing.currentSong?.song?.id == song.id,
                                onClick = { nav.play(results.songs, index) },
                                onLongClick = { nav.openSongMenu(song) },
                                modifier = Modifier.tvFocus(focus, "s:${song.id}"),
                            )
                        }
                    }
                }
            }
            if (results.songs.isEmpty() && results.albums.isEmpty() && results.artists.isEmpty() && !state.isLoading) {
                item(key = "empty") { TvEmpty("No results for \"${state.query}\"", Modifier.height(200.dp)) }
            }
        }
    }
    // Land on the search field the first time; coming back restores the last result.
    LaunchedEffect(Unit) {
        awaitFrame()
        if (!focus.restore(null)) runCatching { fieldFocus.requestFocus() }
    }
}
