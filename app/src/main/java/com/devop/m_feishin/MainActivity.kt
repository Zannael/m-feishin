package com.devop.m_feishin

import android.Manifest
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.devop.m_feishin.data.connectivity.ConnectivityObserver
import com.devop.m_feishin.data.datastore.AppSettings
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.player.PlayerViewModel
import com.devop.m_feishin.player.PlaybackService
import com.devop.m_feishin.ui.components.MiniPlayer
import com.devop.m_feishin.ui.components.OfflineBanner
import com.devop.m_feishin.ui.navigation.AppNavigation
import com.devop.m_feishin.ui.navigation.Routes
import com.devop.m_feishin.ui.theme.FeishinTheme
import dagger.hilt.android.AndroidEntryPoint
import com.google.common.util.concurrent.ListenableFuture
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null

    @Inject lateinit var authPreferences: AuthPreferences
    @Inject lateinit var settingsPreferences: SettingsPreferences
    @Inject lateinit var connectivityObserver: ConnectivityObserver

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sessionToken = SessionToken(
            applicationContext,
            ComponentName(applicationContext, PlaybackService::class.java),
        )
        mediaControllerFuture = MediaController.Builder(applicationContext, sessionToken).buildAsync()
        Log.d(TAG, "MediaController connection requested")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val settings by settingsPreferences.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val isDarkTheme = settings.theme != "defaultLight"

            FeishinTheme(
                darkTheme = isDarkTheme,
                dynamicColor = settings.dynamicColors,
            ) {
                val playerViewModel: PlayerViewModel = hiltViewModel()
                MainScaffold(
                    playerViewModel = playerViewModel,
                    authPreferences = authPreferences,
                    connectivityObserver = connectivityObserver,
                )
            }
        }
    }

    override fun onDestroy() {
        mediaControllerFuture?.let(MediaController::releaseFuture)
        mediaControllerFuture = null
        Log.d(TAG, "MediaController connection released")
        super.onDestroy()
    }

    private companion object {
        const val TAG = "M-MainActivity"
    }
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    playerViewModel: PlayerViewModel,
    authPreferences: AuthPreferences,
    connectivityObserver: ConnectivityObserver,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val currentServer by authPreferences.currentServer.collectAsStateWithLifecycle(initialValue = null)
    val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle(initialValue = true)

    val bottomNavItems = listOf(
        BottomNavItem(Routes.Home.route, "Home", Icons.Default.Home),
        BottomNavItem(Routes.Search.route, "Search", Icons.Default.Search),
        BottomNavItem(Routes.Playlists.route, "Playlists", Icons.Default.QueueMusic),
        BottomNavItem(Routes.Tracks.route, "Tracks", Icons.Default.LibraryMusic),
        BottomNavItem(Routes.Settings.route, "Settings", Icons.Default.Settings),
    )

    val fullScreenRoutes = setOf(Routes.Login.route, Routes.Servers.route, Routes.AddServer.route, Routes.NowPlaying.route, Routes.Queue.route)
    val isFullScreen = currentDestination?.route in fullScreenRoutes || currentServer == null

    Scaffold(
        bottomBar = {
            Column {
                OfflineBanner(isOnline = isOnline)
                if (!isFullScreen) {
                    MiniPlayer(
                        song = playerState.currentSong,
                        isPlaying = playerState.isPlaying,
                        progress = if (playerState.duration > 0) playerState.position.toFloat() / playerState.duration else 0f,
                        onTogglePlayPause = { playerViewModel.togglePlayPause() },
                        onNext = { playerViewModel.seekToNext() },
                        onClick = { navController.navigate(Routes.NowPlaying.route) },
                        isBuffering = playerState.isBuffering,
                    )
                    NavigationBar {
                        bottomNavItems.forEach { item ->
                            NavigationBarItem(
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        AppNavigation(
            navController = navController,
            playerViewModel = playerViewModel,
            authPreferences = authPreferences,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
