@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.devop.m_feishin.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.tv.material3.*
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.domain.model.ServerListItem
import com.devop.m_feishin.domain.model.Song
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.components.AlbumArt
import com.devop.m_feishin.ui.navigation.Routes
import com.devop.m_feishin.ui.screens.servers.ServerListScreen
import com.devop.m_feishin.ui.tv.screens.*
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.map

private data class TvDrawerEntry(val route: String, val label: String, val icon: ImageVector)

private val drawerEntries = listOf(
    TvDrawerEntry(Routes.Home.route, "Home", Icons.Default.Home),
    TvDrawerEntry(Routes.Search.route, "Search", Icons.Default.Search),
    TvDrawerEntry(Routes.Albums.route, "Albums", Icons.Default.Album),
    TvDrawerEntry(Routes.AlbumArtists.route, "Artists", Icons.Default.Person),
    TvDrawerEntry(Routes.Playlists.route, "Playlists", Icons.AutoMirrored.Filled.QueueMusic),
    TvDrawerEntry(Routes.Genres.route, "Genres", Icons.Default.Category),
    TvDrawerEntry(Routes.Favorites.route, "Favorites", Icons.Default.Favorite),
    TvDrawerEntry(Routes.Settings.route, "Settings", Icons.Default.Settings),
)

private val fullScreenRoutes = setOf(
    Routes.Login.route, Routes.AddServer.route, Routes.Servers.route, Routes.NowPlaying.route,
)

/** Navigation + shared actions handed to every TV screen. */
class TvNavigator(
    private val navController: NavHostController,
    val player: PlayerViewModel,
) {
    var songMenu by mutableStateOf<Song?>(null)
        private set

    fun album(id: String) = navController.navigate(Routes.AlbumDetail.build(id))
    fun artist(id: String) = navController.navigate(Routes.AlbumArtistDetail.build(id))
    fun playlist(id: String) = navController.navigate(Routes.PlaylistDetail.build(id))
    fun genre(id: String) = navController.navigate(Routes.GenreDetail.build(id))
    fun nowPlaying() = navController.navigate(Routes.NowPlaying.route) { launchSingleTop = true }
    fun back() = navController.popBackStack()

    /** Plays [songs] from [index] and opens the full-screen player, as on a TV that's the main view. */
    fun play(songs: List<Song>, index: Int = 0) {
        if (songs.isEmpty()) return
        player.playNow(songs, index)
        nowPlaying()
    }

    fun shuffle(songs: List<Song>) = play(songs.shuffled())

    fun openSongMenu(song: Song) { songMenu = song }
    fun closeSongMenu() { songMenu = null }
}

@Composable
fun TvApp(authPreferences: AuthPreferences) {
    // Wait for DataStore before choosing the start screen, so a logged-in user never sees login.
    val serverState by remember {
        authPreferences.currentServer.map { Loaded(it) }
    }.collectAsStateWithLifecycle(initialValue = null)

    Box(Modifier.fillMaxSize().background(TvColors.Background)) {
        val loaded = serverState ?: return@Box
        TvAppContent(startLoggedIn = loaded.server != null, authPreferences = authPreferences)
    }
}

private data class Loaded(val server: ServerListItem?)

@Composable
private fun TvAppContent(startLoggedIn: Boolean, authPreferences: AuthPreferences) {
    val navController = rememberNavController()
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val nav = remember(navController) { TvNavigator(navController, playerViewModel) }
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val currentServer by authPreferences.currentServer.collectAsStateWithLifecycle(initialValue = null)
    val playerState by playerViewModel.stableUiState.collectAsStateWithLifecycle()

    // Logging out (or deleting the active server) sends the user back to login.
    LaunchedEffect(currentServer, route) {
        if (route == null) return@LaunchedEffect
        if (currentServer == null && route !in fullScreenRoutes) {
            navController.navigate(Routes.Login.route) { popUpTo(0) { inclusive = true } }
        }
    }

    val isFullScreen = route in fullScreenRoutes
    val topLevel = drawerEntries.any { it.route == route }
    val drawerRequesters = remember { drawerEntries.associate { it.route to FocusRequester() } }
    // The menu section the user is in, also while on a detail screen opened from it.
    var section by rememberSaveable { mutableStateOf(Routes.Home.route) }
    LaunchedEffect(route) { if (topLevel && route != null) section = route }
    var drawerHasFocus by remember { mutableStateOf(false) }

    // Modal: the expanded menu overlays the screen instead of squeezing it.
    ModalNavigationDrawer(
        drawerContent = { drawerValue ->
            if (!isFullScreen) {
                Column(
                    Modifier
                        .fillMaxHeight()
                        .background(TvColors.Background)
                        .padding(vertical = 24.dp, horizontal = 12.dp)
                        .onFocusChanged { drawerHasFocus = it.hasFocus }
                        // Entering the menu with ◀ lands on the current section, not the nearest row.
                        .focusProperties {
                            enter = { drawerRequesters[section] ?: FocusRequester.Default }
                        }
                        .focusGroup(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    drawerEntries.forEach { entry ->
                        NavigationDrawerItem(
                            selected = section == entry.route,
                            onClick = { navigateTopLevel(navController, entry.route) },
                            leadingContent = { Icon(entry.icon, contentDescription = null) },
                            modifier = Modifier.focusRequester(drawerRequesters.getValue(entry.route)),
                        ) { Text(entry.label) }
                    }
                    Spacer(Modifier.weight(1f))
                    playerState.currentSong?.let { current ->
                        NavigationDrawerItem(
                            selected = false,
                            onClick = { nav.nowPlaying() },
                            leadingContent = { AlbumArt(current.song.imageUrl, Modifier.size(28.dp)) },
                            supportingContent = if (drawerValue == DrawerValue.Open) {
                                { Text(current.song.artistName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            } else null,
                        ) {
                            Text(current.song.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
    ) {
        // The collapsed rail stays on top of the content, so leave room for it.
        Box(
            Modifier
                .fillMaxSize()
                .background(TvColors.Background)
                .padding(start = if (isFullScreen) 0.dp else CollapsedDrawerWidth),
        ) {
            TvNavHost(navController, nav, startLoggedIn)
            // Registered after NavHost so they take priority over its pop-back handler.
            // Back on a top-level screen moves focus to the menu first; from the menu it goes
            // Home, and from Home's menu it leaves the app.
            BackHandler(enabled = topLevel && !drawerHasFocus) {
                runCatching { drawerRequesters[route]?.requestFocus() }
            }
            BackHandler(enabled = topLevel && drawerHasFocus && route != Routes.Home.route) {
                navigateTopLevel(navController, Routes.Home.route)
            }
        }
    }

    nav.songMenu?.let { song -> TvSongMenu(song, nav) }
    // Closing the song menu must hand focus back to the row it was opened from; otherwise it
    // lands in the side menu and the next Back press jumps to Home.
    val menuOpen = nav.songMenu != null
    var menuRoute by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(menuOpen) {
        if (menuOpen) {
            menuRoute = route
        } else if (menuRoute != null) {
            awaitFrame()
            // Skip when a menu action navigated away (play now, go to album, ...).
            if (navController.currentDestination?.route == menuRoute) TvFocusMemory.active?.refocus()
            menuRoute = null
        }
    }
}

private val CollapsedDrawerWidth = 80.dp

private fun navigateTopLevel(navController: NavHostController, route: String) {
    // No saveState/restoreState: on TV a menu section always opens at its root. Restoring would
    // bring back detail screens pushed from Home earlier, so Back would lead somewhere unexpected.
    navController.navigate(route) {
        popUpTo(Routes.Home.route)
        launchSingleTop = true
    }
}

@Composable
private fun TvNavHost(navController: NavHostController, nav: TvNavigator, startLoggedIn: Boolean) {
    NavHost(
        navController = navController,
        startDestination = if (startLoggedIn) Routes.Home.route else Routes.Login.route,
        // Short fades: the default 700ms crossfade feels sluggish on TV hardware.
        enterTransition = { fadeIn(tween(150)) },
        exitTransition = { fadeOut(tween(150)) },
        popEnterTransition = { fadeIn(tween(150)) },
        popExitTransition = { fadeOut(tween(150)) },
    ) {
        composable(Routes.Login.route) {
            TvLoginScreen(onLoginSuccess = {
                navController.navigate(Routes.Home.route) { popUpTo(0) { inclusive = true } }
            })
        }
        composable(Routes.AddServer.route) {
            TvLoginScreen(onLoginSuccess = {
                navController.navigate(Routes.Home.route) { popUpTo(0) { inclusive = true } }
            })
        }
        composable(Routes.Servers.route) {
            ServerListScreen(
                onBack = { navController.popBackStack() },
                onServerSelected = {
                    navController.navigate(Routes.Home.route) { popUpTo(0) { inclusive = true } }
                },
                onAddServer = { navController.navigate(Routes.AddServer.route) },
            )
        }

        composable(Routes.Home.route) { TvHomeScreen(nav) }
        composable(Routes.Search.route) { TvSearchScreen(nav) }
        composable(Routes.Albums.route) { TvAlbumGridScreen(nav) }
        composable(Routes.AlbumArtists.route) { TvArtistGridScreen(nav) }
        composable(Routes.Playlists.route) { TvPlaylistGridScreen(nav) }
        composable(Routes.Genres.route) { TvGenreGridScreen(nav) }
        composable(Routes.Favorites.route) { TvFavoritesScreen(nav) }
        composable(Routes.Settings.route) {
            TvSettingsScreen(
                onLogout = {
                    navController.navigate(Routes.Login.route) { popUpTo(0) { inclusive = true } }
                },
                onManageServers = { navController.navigate(Routes.Servers.route) },
            )
        }

        composable(
            Routes.AlbumDetail.route,
            arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
        ) { entry ->
            TvAlbumDetailScreen(entry.arguments?.getString("albumId") ?: "", nav)
        }
        composable(
            Routes.AlbumArtistDetail.route,
            arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
        ) { entry ->
            TvArtistDetailScreen(entry.arguments?.getString("artistId") ?: "", nav)
        }
        composable(
            Routes.PlaylistDetail.route,
            arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
        ) { entry ->
            TvPlaylistDetailScreen(entry.arguments?.getString("playlistId") ?: "", nav)
        }
        composable(
            Routes.GenreDetail.route,
            arguments = listOf(navArgument("genreId") { type = NavType.StringType }),
        ) { entry ->
            TvGenreDetailScreen(entry.arguments?.getString("genreId") ?: "", nav)
        }

        composable(Routes.NowPlaying.route) { TvNowPlayingScreen(nav) }
    }
}

@Composable
private fun TvSongMenu(song: Song, nav: TvNavigator) {
    val player = nav.player
    val actions = buildList {
        add(TvSongAction("Play now", Icons.Default.PlayArrow) { nav.play(listOf(song)) })
        add(TvSongAction("Play next", Icons.AutoMirrored.Filled.QueueMusic) { player.playNext(listOf(song)) })
        add(TvSongAction("Add to queue", Icons.Default.AddToQueue) { player.playLast(listOf(song)) })
        add(TvSongAction("Start track mix", Icons.Default.Radio) {
            player.startTrackMix(song); nav.nowPlaying()
        })
        add(TvSongAction(if (song.userFavorite) "Remove from favorites" else "Add to favorites",
            if (song.userFavorite) Icons.Default.FavoriteBorder else Icons.Default.Favorite) {
            player.toggleFavorite(song)
        })
        if (song.albumId.isNotBlank()) add(TvSongAction("Go to album", Icons.Default.Album) { nav.album(song.albumId) })
        val artistId = song.albumArtists.firstOrNull()?.id ?: song.artists.firstOrNull()?.id
        if (!artistId.isNullOrBlank()) add(TvSongAction("Go to artist", Icons.Default.Person) { nav.artist(artistId) })
    }
    TvActionDialog(
        title = song.name,
        subtitle = song.artistName,
        actions = actions,
        onDismiss = { nav.closeSongMenu() },
    )
}
