package com.devop.m_feishin.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.ui.components.AppSlider
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.data.datastore.AppSettings
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.diagnostics.PlaybackDiagnostics
import com.devop.m_feishin.domain.model.MusicFolder
import com.devop.m_feishin.domain.model.ServerListItem
import com.devop.m_feishin.domain.model.ServerType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val apiController: ApiController,
    private val settingsPreferences: SettingsPreferences,
    private val authPreferences: AuthPreferences,
    private val diagnostics: PlaybackDiagnostics,
) : ViewModel() {
    fun diagnosticsSizeKb(): Long = diagnostics.sizeBytes() / 1024

    /** Bundles the diagnostics log into a file under cacheDir/exports and hands it back for sharing. */
    fun exportDiagnostics(onReady: (java.io.File) -> Unit) {
        viewModelScope.launch { onReady(diagnostics.export()) }
    }

    val settings: StateFlow<AppSettings> = settingsPreferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun update(block: AppSettings.() -> AppSettings) {
        viewModelScope.launch { settingsPreferences.update(block) }
    }

    fun logout() {
        viewModelScope.launch { authPreferences.clearCurrentServer() }
    }

    val currentServer: StateFlow<ServerListItem?> = authPreferences.currentServer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _musicFolders = MutableStateFlow<List<MusicFolder>>(emptyList())
    val musicFolders: StateFlow<List<MusicFolder>> = _musicFolders.asStateFlow()

    private val _isLoadingMusicFolders = MutableStateFlow(false)
    val isLoadingMusicFolders: StateFlow<Boolean> = _isLoadingMusicFolders.asStateFlow()

    private val _musicFolderError = MutableStateFlow<String?>(null)
    val musicFolderError: StateFlow<String?> = _musicFolderError.asStateFlow()

    private val _serverInfo = MutableStateFlow<Map<String, String>>(emptyMap())
    val serverInfo: StateFlow<Map<String, String>> = _serverInfo.asStateFlow()

    private val _serverInfoLoading = MutableStateFlow(false)
    val serverInfoLoading: StateFlow<Boolean> = _serverInfoLoading.asStateFlow()

    private val _serverInfoError = MutableStateFlow<String?>(null)
    val serverInfoError: StateFlow<String?> = _serverInfoError.asStateFlow()

    fun loadMusicFolders() {
        viewModelScope.launch {
            _isLoadingMusicFolders.value = true
            _musicFolderError.value = null
            runCatching {
                apiController.getRepository().getMusicFolderList()
            }.onSuccess {
                _musicFolders.value = it
            }.onFailure {
                _musicFolderError.value = it.message ?: "Failed to load music folders"
            }
            _isLoadingMusicFolders.value = false
        }
    }

    fun setMusicFolder(folderId: String?) {
        viewModelScope.launch {
            val folderValue = folderId?.let { listOf(it) }
            authPreferences.updateMusicFolderId(folderValue)
        }
    }

    fun loadServerInfo() {
        viewModelScope.launch {
            _serverInfoLoading.value = true
            _serverInfoError.value = null
            runCatching {
                apiController.getRepository().getServerInfo()
            }.onSuccess {
                _serverInfo.value = it
            }.onFailure {
                _serverInfoError.value = it.message ?: "Failed to load server info"
            }
            _serverInfoLoading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    onManageServers: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentServer by viewModel.currentServer.collectAsStateWithLifecycle()
    val musicFolders by viewModel.musicFolders.collectAsStateWithLifecycle()
    val isLoadingMusicFolders by viewModel.isLoadingMusicFolders.collectAsStateWithLifecycle()
    val musicFolderError by viewModel.musicFolderError.collectAsStateWithLifecycle()
    val serverInfo by viewModel.serverInfo.collectAsStateWithLifecycle()
    val serverInfoLoading by viewModel.serverInfoLoading.collectAsStateWithLifecycle()
    val serverInfoError by viewModel.serverInfoError.collectAsStateWithLifecycle()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showMusicFolderDialog by remember { mutableStateOf(false) }
    var showLyricsSourceDialog by remember { mutableStateOf(false) }
    var showLyricProvidersDialog by remember { mutableStateOf(false) }
    var showServerInfoDialog by remember { mutableStateOf(false) }
    var pathReplace by remember { mutableStateOf(settings.pathReplace) }
    var pathReplaceWith by remember { mutableStateOf(settings.pathReplaceWith) }

    LaunchedEffect(settings.pathReplace) {
        if (settings.pathReplace != pathReplace) pathReplace = settings.pathReplace
    }
    LaunchedEffect(settings.pathReplaceWith) {
        if (settings.pathReplaceWith != pathReplaceWith) pathReplaceWith = settings.pathReplaceWith
    }
    LaunchedEffect(pathReplace) {
        kotlinx.coroutines.delay(500)
        if (pathReplace != settings.pathReplace) {
            viewModel.update { copy(pathReplace = pathReplace) }
        }
    }
    LaunchedEffect(pathReplaceWith) {
        kotlinx.coroutines.delay(500)
        if (pathReplaceWith != settings.pathReplaceWith) {
            viewModel.update { copy(pathReplaceWith = pathReplaceWith) }
        }
    }

    val supportsMusicFolders = currentServer?.type == ServerType.NAVIDROME || currentServer?.type == ServerType.SUBSONIC

    LaunchedEffect(showMusicFolderDialog) {
        if (showMusicFolderDialog && musicFolders.isEmpty() && !isLoadingMusicFolders) {
            viewModel.loadMusicFolders()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) },
    ) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 80.dp)) {

            item { SettingsSectionHeader("Server") }

            item {
                ListItem(
                    headlineContent = { Text("Manage servers") },
                    supportingContent = { Text("Add, remove, or switch servers") },
                    leadingContent = { Icon(Icons.Default.Dns, null) },
                    modifier = Modifier.clickable { onManageServers() },
                )
            }

            if (supportsMusicFolders) {
                item {
                    val selectedFolderId = currentServer?.musicFolderId?.firstOrNull()
                    val selectedFolderName = musicFolders.find { it.id == selectedFolderId }?.name
                        ?: selectedFolderId
                        ?: "All music folders"

                    ListItem(
                        headlineContent = { Text("Music folder") },
                        supportingContent = { Text(selectedFolderName) },
                        leadingContent = { Icon(Icons.Default.Folder, null) },
                        modifier = Modifier.clickable { showMusicFolderDialog = true },
                    )
                }
            }

            item { HorizontalDivider() }
            item { SettingsSectionHeader("Playback") }

            item {
                SwitchSettingItem(
                    title = "Gapless playback",
                    subtitle = "No silence between tracks",
                    icon = Icons.Default.MusicNote,
                    checked = settings.gaplessPlayback,
                    onCheckedChange = { viewModel.update { copy(gaplessPlayback = it) } },
                )
            }

            item {
                SwitchSettingItem(
                    title = "Resume on start",
                    subtitle = "Resume last playing track on app start",
                    icon = Icons.Default.PlayCircle,
                    checked = settings.resumeOnStart,
                    onCheckedChange = { viewModel.update { copy(resumeOnStart = it) } },
                )
            }

            item {
                SwitchSettingItem(
                    title = "Up next queue",
                    subtitle = "Play next adds songs to an Up next section after the current song, in the order they were added. Disable to insert each Play next directly after the current song",
                    icon = Icons.Default.QueueMusic,
                    checked = settings.upNextQueue,
                    onCheckedChange = { viewModel.update { copy(upNextQueue = it) } },
                )
            }

            item {
                SliderSettingItem(
                    title = "Crossfade duration",
                    subtitle = "${settings.crossfadeDuration}s",
                    icon = Icons.Default.Tune,
                    value = settings.crossfadeDuration.toFloat(),
                    valueRange = 0f..10f,
                    steps = 9,
                    onValueChangeFinished = { viewModel.update { copy(crossfadeDuration = it.toInt()) } },
                )
            }

            item {
                SliderSettingItem(
                    title = "Skip forward",
                    subtitle = "${settings.skipForwardSeconds}s",
                    icon = Icons.Default.Forward10,
                    value = settings.skipForwardSeconds.toFloat(),
                    valueRange = 5f..60f,
                    steps = 10,
                    onValueChangeFinished = { viewModel.update { copy(skipForwardSeconds = it.toInt()) } },
                )
            }

            item {
                SliderSettingItem(
                    title = "Skip backward",
                    subtitle = "${settings.skipBackwardSeconds}s",
                    icon = Icons.Default.Replay10,
                    value = settings.skipBackwardSeconds.toFloat(),
                    valueRange = 5f..60f,
                    steps = 10,
                    onValueChangeFinished = { viewModel.update { copy(skipBackwardSeconds = it.toInt()) } },
                )
            }

            item { HorizontalDivider() }
            item { SettingsSectionHeader("Transcoding") }

            item {
                SwitchSettingItem(
                    title = "Enable transcoding",
                    subtitle = "Transcode audio from server",
                    icon = Icons.Default.Compress,
                    checked = settings.transcodeEnabled,
                    onCheckedChange = { viewModel.update { copy(transcodeEnabled = it) } },
                )
            }

            if (settings.transcodeEnabled) {
                item {
                    var showFormatDialog by remember { mutableStateOf(false) }
                    ListItem(
                        headlineContent = { Text("Format") },
                        supportingContent = { Text(settings.transcodeFormat) },
                        leadingContent = { Icon(Icons.Default.AudioFile, null) },
                        modifier = Modifier.clickable { showFormatDialog = true },
                    )
                    if (showFormatDialog) {
                        val formats = listOf("mp3", "aac", "ogg", "opus", "flac")
                        AlertDialog(
                            onDismissRequest = { showFormatDialog = false },
                            title = { Text("Transcode format") },
                            text = {
                                Column {
                                    formats.forEach { fmt ->
                                        ListItem(
                                            headlineContent = { Text(fmt) },
                                            trailingContent = {
                                                if (settings.transcodeFormat == fmt) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                            },
                                            modifier = Modifier.clickable {
                                                viewModel.update { copy(transcodeFormat = fmt) }
                                                showFormatDialog = false
                                            },
                                        )
                                    }
                                }
                            },
                            confirmButton = { TextButton(onClick = { showFormatDialog = false }) { Text("Cancel") } },
                        )
                    }
                }

                item {
                    SliderSettingItem(
                        title = "Bitrate",
                        subtitle = "${settings.transcodeBitRate} kbps",
                        icon = Icons.Default.GraphicEq,
                        value = settings.transcodeBitRate.toFloat(),
                        valueRange = 64f..320f,
                        steps = 7,
                        onValueChangeFinished = { viewModel.update { copy(transcodeBitRate = it.toInt()) } },
                    )
                }
            }

            item { HorizontalDivider() }
            item { SettingsSectionHeader("Appearance") }

            item {
                SwitchSettingItem(
                    title = "Dark theme",
                    subtitle = "Use dark colors throughout the app",
                    icon = Icons.Default.DarkMode,
                    checked = settings.theme != "defaultLight",
                    onCheckedChange = { isDarkTheme ->
                        viewModel.update {
                            copy(theme = if (isDarkTheme) "defaultDark" else "defaultLight")
                        }
                    },
                )
            }

            item {
                SwitchSettingItem(
                    title = "Dynamic colors",
                    subtitle = "Use colors from album art (Android 12+)",
                    icon = Icons.Default.Palette,
                    checked = settings.dynamicColors,
                    onCheckedChange = { viewModel.update { copy(dynamicColors = it) } },
                )
            }

            item { HorizontalDivider() }
            item { SettingsSectionHeader("Privacy") }

            item {
                SwitchSettingItem(
                    title = "Private mode",
                    subtitle = "Don't scrobble or report play stats",
                    icon = Icons.Default.VisibilityOff,
                    checked = settings.privateMode,
                    onCheckedChange = { viewModel.update { copy(privateMode = it) } },
                )
            }

            item { HorizontalDivider() }

            item { SettingsSectionHeader("Advanced") }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = pathReplace,
                        onValueChange = { pathReplace = it },
                        label = { Text("Path replace") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pathReplaceWith,
                        onValueChange = { pathReplaceWith = it },
                        label = { Text("Path replace with") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }

            item {
                ListItem(
                    headlineContent = { Text("Lyrics source") },
                    supportingContent = { Text(settings.lyricsSource.replace('_', ' ')) },
                    leadingContent = { Icon(Icons.Default.Lyrics, null) },
                    modifier = Modifier.clickable { showLyricsSourceDialog = true },
                )
            }

            item {
                SwitchSettingItem(
                    title = "Fetch lyrics online",
                    subtitle = "Fall back to external providers when server has no lyrics",
                    icon = Icons.Default.CloudDownload,
                    checked = settings.remoteLyricsEnabled,
                    onCheckedChange = { viewModel.update { copy(remoteLyricsEnabled = it) } },
                )
            }

            if (settings.remoteLyricsEnabled) {
                item {
                    val labels = listOf(
                        "lrclib" to "LRCLib",
                        "netease" to "NetEase",
                        "genius" to "Genius",
                        "simpmusic" to "SimpMusic",
                    )
                    val selectedLabel = labels.filter { settings.remoteLyricSources.contains(it.first) }
                        .joinToString(", ") { it.second }
                        .ifEmpty { "None selected" }
                    ListItem(
                        headlineContent = { Text("Lyric providers") },
                        supportingContent = { Text(selectedLabel) },
                        leadingContent = { Icon(Icons.Default.Public, null) },
                        modifier = Modifier.clickable { showLyricProvidersDialog = true },
                    )
                }
            }

            item {
                val context = androidx.compose.ui.platform.LocalContext.current
                ListItem(
                    headlineContent = { Text("Export playback diagnostics") },
                    supportingContent = { Text("Share the playback log (${viewModel.diagnosticsSizeKb()} KB) to report buffering issues") },
                    leadingContent = { Icon(Icons.Default.BugReport, null) },
                    modifier = Modifier.clickable {
                        viewModel.exportDiagnostics { file ->
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                context, "${context.packageName}.fileprovider", file,
                            )
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, file.name)
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, "Export diagnostics"))
                        }
                    },
                )
            }

            item { HorizontalDivider() }
            item { SettingsSectionHeader("About") }

            item {
                ListItem(
                    headlineContent = { Text("Server info") },
                    supportingContent = { Text("View current server capabilities") },
                    leadingContent = { Icon(Icons.Default.Info, null) },
                    modifier = Modifier.clickable {
                        showServerInfoDialog = true
                        viewModel.loadServerInfo()
                    },
                )
            }

            item {
                ListItem(
                    headlineContent = { Text("App") },
                    supportingContent = { Text("m-feishin Android") },
                    leadingContent = { Icon(Icons.Default.PhoneAndroid, null) },
                )
            }

            item { HorizontalDivider() }

            item {
                ListItem(
                    headlineContent = { Text("Logout", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Default.Logout, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable { showLogoutDialog = true },
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Logout") },
            text = { Text("Are you sure you want to logout from the current server?") },
            confirmButton = {
                TextButton(onClick = { viewModel.logout(); onLogout(); showLogoutDialog = false }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("Logout")
                }
            },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") } },
        )
    }

    if (showMusicFolderDialog) {
        val selectedFolderId = currentServer?.musicFolderId?.firstOrNull()

        AlertDialog(
            onDismissRequest = { showMusicFolderDialog = false },
            title = { Text("Music folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isLoadingMusicFolders) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }

                    musicFolderError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                    ListItem(
                        headlineContent = { Text("All music folders") },
                        trailingContent = {
                            if (selectedFolderId == null) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier.clickable {
                            viewModel.setMusicFolder(null)
                            showMusicFolderDialog = false
                        },
                    )

                    musicFolders.forEach { folder ->
                        ListItem(
                            headlineContent = { Text(folder.name) },
                            supportingContent = { Text(folder.id) },
                            trailingContent = {
                                if (selectedFolderId == folder.id) {
                                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            modifier = Modifier.clickable {
                                viewModel.setMusicFolder(folder.id)
                                showMusicFolderDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMusicFolderDialog = false }) { Text("Close") }
            },
        )
    }

    if (showLyricsSourceDialog) {
        val options = listOf("auto", "synced_first", "plain_first", "embedded_first")
        AlertDialog(
            onDismissRequest = { showLyricsSourceDialog = false },
            title = { Text("Lyrics source") },
            text = {
                Column {
                    options.forEach { option ->
                        ListItem(
                            headlineContent = { Text(option.replace('_', ' ')) },
                            trailingContent = {
                                if (settings.lyricsSource == option) {
                                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            modifier = Modifier.clickable {
                                viewModel.update { copy(lyricsSource = option) }
                                showLyricsSourceDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLyricsSourceDialog = false }) { Text("Close") }
            },
        )
    }

    if (showLyricProvidersDialog) {
        val opts = listOf(
            "lrclib" to "LRCLib",
            "netease" to "NetEase",
            "genius" to "Genius",
            "simpmusic" to "SimpMusic",
        )
        AlertDialog(
            onDismissRequest = { showLyricProvidersDialog = false },
            title = { Text("Lyric providers") },
            text = {
                Column {
                    opts.forEach { (key, label) ->
                        val checked = settings.remoteLyricSources.contains(key)
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isOn ->
                                        viewModel.update {
                                            val next = if (isOn) remoteLyricSources + key else remoteLyricSources - key
                                            copy(remoteLyricSources = next)
                                        }
                                    },
                                )
                            },
                            modifier = Modifier.clickable {
                                viewModel.update {
                                    val next = if (checked) remoteLyricSources - key else remoteLyricSources + key
                                    copy(remoteLyricSources = next)
                                }
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLyricProvidersDialog = false }) { Text("Close") }
            },
        )
    }

    if (showServerInfoDialog) {
        AlertDialog(
            onDismissRequest = { showServerInfoDialog = false },
            title = { Text("Server info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (serverInfoLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    serverInfoError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    if (!serverInfoLoading && serverInfoError == null) {
                        if (serverInfo.isEmpty()) {
                            Text("No server info available")
                        } else {
                            serverInfo.entries.sortedBy { it.key }.forEach { (key, value) ->
                                Text("$key: $value")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showServerInfoDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SwitchSettingItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    )
}

@Composable
private fun SliderSettingItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChangeFinished: (Float) -> Unit,
) {
    var localValue by remember(value) { mutableFloatStateOf(value) }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AppSlider(
            value = localValue,
            onValueChange = { localValue = it },
            onValueChangeFinished = { onValueChangeFinished(localValue) },
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.padding(start = 40.dp),
        )
    }
}
