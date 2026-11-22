package com.devop.m_feishin.ui.tv.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.*
import com.devop.m_feishin.ui.screens.settings.SettingsViewModel
import com.devop.m_feishin.ui.tv.TvColors
import com.devop.m_feishin.ui.tv.TvDimens
import com.devop.m_feishin.ui.tv.rememberTvFocusMemory
import com.devop.m_feishin.ui.tv.tvFocus

/**
 * Remote-friendly settings: every option is a single focusable row; OK toggles a switch or
 * cycles to the next value. Text-entry settings (path replace) stay phone-only, since a text
 * field grabs focus and pops the keyboard while scrolling past it.
 */
@Composable
fun TvSettingsScreen(
    onLogout: () -> Unit,
    onManageServers: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val server by viewModel.currentServer.collectAsStateWithLifecycle()
    val folders by viewModel.musicFolders.collectAsStateWithLifecycle()
    val serverInfo by viewModel.serverInfo.collectAsStateWithLifecycle()
    val focus = rememberTvFocusMemory()

    LaunchedEffect(Unit) {
        viewModel.loadMusicFolders()
        viewModel.loadServerInfo()
    }

    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = TvDimens.ScreenPadding, end = TvDimens.ScreenPadding, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { TvScreenHeader("Settings", horizontalPadding = 0.dp) }

        item { Section("Server") }
        item {
            Row(
                Icons.Default.Dns, server?.name ?: "No server",
                listOfNotNull(server?.type?.name?.lowercase(), server?.url, server?.username).joinToString(" • "),
                Modifier.tvFocus(focus, "server"),
            ) { onManageServers() }
        }
        item {
            val selectedId = server?.musicFolderId?.firstOrNull()
            val options = listOf<Pair<String?, String>>(null to "All libraries") + folders.map { it.id to it.name }
            val current = options.indexOfFirst { it.first == selectedId }.coerceAtLeast(0)
            Row(Icons.Default.LibraryMusic, "Music library", options[current].second) {
                if (options.size > 1) viewModel.setMusicFolder(options[(current + 1) % options.size].first)
            }
        }
        item { Row(Icons.AutoMirrored.Filled.Logout, "Log out", "Disconnect from this server") { viewModel.logout(); onLogout() } }

        item { Section("Playback") }
        item { Toggle(Icons.Default.QueueMusic, "Up next queue", "Play next keeps songs in the order you add them", settings.upNextQueue) { viewModel.update { copy(upNextQueue = it) } } }
        item { Toggle(Icons.Default.Restore, "Resume on start", "Restore the last track when the app opens", settings.resumeOnStart) { viewModel.update { copy(resumeOnStart = it) } } }
        item {
            Cycle(Icons.Default.Tune, "Crossfade", "${settings.crossfadeDuration}s", listOf(0, 2, 4, 6, 8, 10), settings.crossfadeDuration) {
                viewModel.update { copy(crossfadeDuration = it) }
            }
        }
        item {
            Cycle(Icons.Default.Forward10, "Skip forward", "${settings.skipForwardSeconds}s", listOf(5, 10, 15, 30, 60), settings.skipForwardSeconds) {
                viewModel.update { copy(skipForwardSeconds = it) }
            }
        }
        item {
            Cycle(Icons.Default.Replay10, "Skip backward", "${settings.skipBackwardSeconds}s", listOf(5, 10, 15, 30, 60), settings.skipBackwardSeconds) {
                viewModel.update { copy(skipBackwardSeconds = it) }
            }
        }

        item { Section("Audio quality") }
        item {
            Toggle(Icons.Default.Compress, "Transcoding", "Off streams the original files (best on a home network)", settings.transcodeEnabled) {
                viewModel.update { copy(transcodeEnabled = it) }
            }
        }
        if (settings.transcodeEnabled) {
            item {
                Cycle(Icons.Default.AudioFile, "Format", settings.transcodeFormat, listOf("mp3", "aac", "ogg", "opus", "flac"), settings.transcodeFormat) {
                    viewModel.update { copy(transcodeFormat = it) }
                }
            }
            item {
                Cycle(Icons.Default.GraphicEq, "Bitrate", "${settings.transcodeBitRate} kbps", listOf(128, 192, 256, 320), settings.transcodeBitRate) {
                    viewModel.update { copy(transcodeBitRate = it) }
                }
            }
        }

        item { Section("Lyrics") }
        item {
            Cycle(Icons.Default.Lyrics, "Lyrics source", settings.lyricsSource.replace('_', ' '),
                listOf("auto", "synced_first", "plain_first", "embedded_first"), settings.lyricsSource) {
                viewModel.update { copy(lyricsSource = it) }
            }
        }
        item {
            Toggle(Icons.Default.CloudDownload, "Online lyrics", "Search lyric providers when the server has none", settings.remoteLyricsEnabled) {
                viewModel.update { copy(remoteLyricsEnabled = it) }
            }
        }
        if (settings.remoteLyricsEnabled) {
            listOf("lrclib" to "LRCLib", "netease" to "NetEase", "genius" to "Genius", "simpmusic" to "SimpMusic").forEach { (key, label) ->
                item(key = "lyr:$key") {
                    Toggle(Icons.Default.Public, label, null, key in settings.remoteLyricSources) { on ->
                        viewModel.update {
                            copy(remoteLyricSources = if (on) remoteLyricSources + key else remoteLyricSources - key)
                        }
                    }
                }
            }
        }

        item { Section("Privacy") }
        item {
            Toggle(Icons.Default.VisibilityOff, "Private mode", "Don't scrobble or report play stats", settings.privateMode) {
                viewModel.update { copy(privateMode = it) }
            }
        }

        if (serverInfo.isNotEmpty()) {
            item { Section("About server") }
            serverInfo.forEach { (k, v) ->
                item(key = "info:$k") { Row(Icons.Default.Info, k, v) {} }
            }
        }
    }
    LaunchedEffect(Unit) { focus.restore("server") }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = TvColors.Primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp, start = 16.dp),
    )
}

@Composable
private fun Row(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    ListItem(
        selected = false,
        onClick = onClick,
        modifier = modifier,
        leadingContent = { Icon(icon, null, Modifier.size(22.dp)) },
        supportingContent = subtitle?.let { { Text(it, maxLines = 2) } },
        trailingContent = trailing,
        headlineContent = { Text(title) },
    )
}

@Composable
private fun Toggle(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(icon, title, subtitle, trailing = { Switch(checked = checked, onCheckedChange = null) }) { onChange(!checked) }

@Composable
private fun <T> Cycle(icon: ImageVector, title: String, label: String, options: List<T>, current: T, onChange: (T) -> Unit) =
    Row(icon, title, null, trailing = { Text(label, color = TvColors.Primary) }) {
        val i = options.indexOf(current)
        onChange(options[(i + 1).mod(options.size)])
    }
