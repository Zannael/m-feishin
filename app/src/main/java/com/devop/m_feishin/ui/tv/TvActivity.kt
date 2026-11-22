package com.devop.m_feishin.ui.tv

import android.content.ComponentName
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.player.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Android TV entry point (LEANBACK_LAUNCHER). Shares the player, repositories and
 * ViewModels with the phone UI; only the Compose layer is TV-specific.
 */
@AndroidEntryPoint
class TvActivity : ComponentActivity() {

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null

    @Inject lateinit var authPreferences: AuthPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Binding a controller keeps PlaybackService (and its MediaSession) alive, which is
        // also what routes the remote's media keys to the player.
        val sessionToken = SessionToken(
            applicationContext,
            ComponentName(applicationContext, PlaybackService::class.java),
        )
        mediaControllerFuture = MediaController.Builder(applicationContext, sessionToken).buildAsync()
        Log.d(TAG, "MediaController connection requested")

        setContent {
            TvTheme {
                TvApp(authPreferences = authPreferences)
            }
        }
    }

    override fun onDestroy() {
        mediaControllerFuture?.let(MediaController::releaseFuture)
        mediaControllerFuture = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "M-TvActivity"
    }
}
