package com.devop.m_feishin.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.ui.screens.albums.AlbumDetailScreen
import com.devop.m_feishin.ui.screens.albums.AlbumListScreen
import com.devop.m_feishin.ui.screens.artists.AlbumArtistDetailScreen
import com.devop.m_feishin.ui.screens.artists.AlbumArtistListScreen
import com.devop.m_feishin.ui.screens.artists.ArtistDetailScreen
import com.devop.m_feishin.ui.screens.artists.ArtistListScreen
import com.devop.m_feishin.ui.screens.favorites.FavoritesScreen
import com.devop.m_feishin.ui.screens.tracks.TracksScreen
import com.devop.m_feishin.ui.screens.folders.FolderDetailScreen
import com.devop.m_feishin.ui.screens.genres.GenreDetailScreen
import com.devop.m_feishin.ui.screens.genres.GenreListScreen
import com.devop.m_feishin.ui.screens.home.HomeScreen
import com.devop.m_feishin.ui.screens.login.LoginScreen
import com.devop.m_feishin.ui.screens.nowplaying.NowPlayingScreen
import com.devop.m_feishin.ui.screens.playlists.PlaylistDetailScreen
import com.devop.m_feishin.ui.screens.playlists.PlaylistListScreen
import com.devop.m_feishin.ui.screens.radio.RadioScreen
import com.devop.m_feishin.ui.screens.search.SearchScreen
import com.devop.m_feishin.ui.screens.servers.ServerListScreen
import com.devop.m_feishin.ui.screens.settings.SettingsScreen
import com.devop.m_feishin.ui.screens.songs.SongListScreen

@Composable
fun AppNavigation(
    navController: NavHostController,
    playerViewModel: PlayerViewModel,
    authPreferences: AuthPreferences,
    modifier: Modifier = androidx.compose.ui.Modifier,
) {
    val currentServer by authPreferences.currentServer.collectAsStateWithLifecycle(initialValue = null)
    var startDestination by rememberSaveable {
        mutableStateOf(if (currentServer != null) Routes.Home.route else Routes.Login.route)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(currentServer, currentRoute) {
        if (currentServer == null && currentRoute != Routes.Login.route) {
            navController.navigate(Routes.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        } else if (currentServer != null && currentRoute == Routes.Login.route) {
            navController.navigate(Routes.Home.route) {
                popUpTo(Routes.Login.route) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 } },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { it / 12 } },
    ) {
        // Auth
        composable(Routes.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                    }
                },
                onManageServers = { navController.navigate(Routes.Servers.route) },
            )
        }
        composable(Routes.Servers.route) {
            ServerListScreen(
                onBack = { navController.popBackStack() },
                onServerSelected = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onAddServer = { navController.navigate(Routes.AddServer.route) },
            )
        }
        composable(Routes.AddServer.route) {
            LoginScreen(
                onLoginSuccess = { navController.popBackStack() },
                onManageServers = { navController.popBackStack() },
            )
        }

        // Main screens
        composable(Routes.Home.route) {
            HomeScreen(
                playerViewModel = playerViewModel,
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
                onSongClick = { song -> playerViewModel.playSong(song) },
                onMoreClick = { navController.navigate(Routes.Albums.route) },
            )
        }
        composable(Routes.Search.route) {
            SearchScreen(
                playerViewModel = playerViewModel,
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
                onSongClick = { song -> playerViewModel.playSong(song) },
            )
        }
        composable(Routes.Settings.route) {
            SettingsScreen(
                onLogout = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onManageServers = { navController.navigate(Routes.Servers.route) },
            )
        }
        composable(Routes.Queue.route) {
            NowPlayingScreen(
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }
        composable(Routes.NowPlaying.route) {
            NowPlayingScreen(
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }

        // Albums
        composable(Routes.Albums.route) {
            AlbumListScreen(
                playerViewModel = playerViewModel,
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
            )
        }
        composable(
            route = Routes.AlbumDetail.route,
            arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
        ) { backStackEntry ->
            AlbumDetailScreen(
                albumId = backStackEntry.arguments?.getString("albumId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }

        // Artists
        composable(Routes.Artists.route) {
            ArtistListScreen(
                playerViewModel = playerViewModel,
                onArtistClick = { navController.navigate(Routes.ArtistDetail.build(it)) },
            )
        }
        composable(
            route = Routes.ArtistDetail.route,
            arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
        ) { backStackEntry ->
            ArtistDetailScreen(
                artistId = backStackEntry.arguments?.getString("artistId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.ArtistDetail.build(it)) },
            )
        }
        composable(Routes.AlbumArtists.route) {
            AlbumArtistListScreen(
                playerViewModel = playerViewModel,
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }
        composable(
            route = Routes.AlbumArtistDetail.route,
            arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
        ) { backStackEntry ->
            AlbumArtistDetailScreen(
                artistId = backStackEntry.arguments?.getString("artistId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }

        // Songs
        composable(Routes.Songs.route) {
            SongListScreen(
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        // Genres
        composable(Routes.Genres.route) {
            GenreListScreen(
                onGenreClick = { navController.navigate(Routes.GenreDetail.build(it)) },
            )
        }
        composable(
            route = Routes.GenreDetail.route,
            arguments = listOf(navArgument("genreId") { type = NavType.StringType }),
        ) { backStackEntry ->
            GenreDetailScreen(
                genreId = backStackEntry.arguments?.getString("genreId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
            )
        }

        // Folders
        composable(Routes.Folders.route) {
            FolderDetailScreen(
                folderId = "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onFolderClick = { navController.navigate(Routes.FolderDetail.build(it)) },
            )
        }
        composable(
            route = Routes.FolderDetail.route,
            arguments = listOf(navArgument("folderId") { type = NavType.StringType }),
        ) { backStackEntry ->
            FolderDetailScreen(
                folderId = backStackEntry.arguments?.getString("folderId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onFolderClick = { navController.navigate(Routes.FolderDetail.build(it)) },
            )
        }

        // Playlists
        composable(Routes.Playlists.route) {
            PlaylistListScreen(
                playerViewModel = playerViewModel,
                onPlaylistClick = { navController.navigate(Routes.PlaylistDetail.build(it)) },
            )
        }
        composable(
            route = Routes.PlaylistDetail.route,
            arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
        ) { backStackEntry ->
            PlaylistDetailScreen(
                playlistId = backStackEntry.arguments?.getString("playlistId") ?: "",
                playerViewModel = playerViewModel,
                onBack = { navController.popBackStack() },
            )
        }

        // Radio
        composable(Routes.Radio.route) {
            RadioScreen(playerViewModel = playerViewModel)
        }

        // Favorites (legacy — no longer in bottom nav, kept for backward compat)
        composable(Routes.Favorites.route) {
            FavoritesScreen(
                playerViewModel = playerViewModel,
                onAlbumClick = { navController.navigate(Routes.AlbumDetail.build(it)) },
                onArtistClick = { navController.navigate(Routes.AlbumArtistDetail.build(it)) },
            )
        }
        // Tracks (replaces Favorites in bottom nav)
        composable(Routes.Tracks.route) {
            TracksScreen(playerViewModel = playerViewModel)
        }
    }
}
