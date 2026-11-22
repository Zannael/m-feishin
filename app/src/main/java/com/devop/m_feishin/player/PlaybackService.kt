package com.devop.m_feishin.player

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var playerController: PlayerController

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Playback service created")
        val player = playerController.player
        // On Android TV the session activity must open the TV UI, not the phone one.
        val intent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?.takeIf { isTelevision() }
            ?: packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    Log.d(TAG, "Controller connected: ${controller.packageName}")
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(mediaSession).build()
                }

                override fun onDisconnected(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ) {
                    Log.d(TAG, "Controller disconnected: ${controller.packageName}")
                }

                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: List<MediaItem>,
                ): ListenableFuture<List<MediaItem>> {
                    val updatedItems = mediaItems.map { item ->
                        item.buildUpon()
                            .setUri(item.requestMetadata.mediaUri)
                            .build()
                    }
                    return Futures.immediateFuture(updatedItems)
                }
            })
            .build()
        Log.d(TAG, "MediaSession created")
    }

    private fun isTelevision(): Boolean =
        (getSystemService(UI_MODE_SERVICE) as android.app.UiModeManager).currentModeType ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player?.playWhenReady == false || player?.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // The player belongs to the application-scoped PlayerController and may outlive
        // this service instance; only this service's session is torn down here.
        mediaSession?.release()
        mediaSession = null
        Log.d(TAG, "MediaSession released; service destroyed")
        super.onDestroy()
    }

    private companion object {
        const val TAG = "M-PlaybackService"
    }
}
