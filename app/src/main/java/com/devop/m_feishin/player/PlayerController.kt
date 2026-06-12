package com.devop.m_feishin.player

import android.content.Context
import android.util.Log
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.data.connectivity.BatteryObserver
import com.devop.m_feishin.data.connectivity.ConnectivityObserver
import com.devop.m_feishin.data.connectivity.NetworkStatus
import com.devop.m_feishin.data.datastore.QueuePreferences
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "M-PlayerController"

@UnstableApi
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiController: ApiController,
    private val settingsPreferences: SettingsPreferences,
    private val queuePreferences: QueuePreferences,
    private val cacheDataSourceFactory: CacheDataSource.Factory,
    private val connectivityObserver: ConnectivityObserver,
    private val batteryObserver: BatteryObserver,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Buffer targets are deliberately generous so playback rides out short network
    // stalls without rebuffering. The 120s max is an upper bound; AdaptiveLoadControl
    // caps the *effective* target lower on cellular/low-battery and raises it after
    // rebuffers. The 60s back-buffer keeps small backward seeks instant.
    private val loadControl = AdaptiveLoadControl(
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 120_000,
                /* bufferForPlaybackMs = */ 2_500,
                /* bufferForPlaybackAfterRebufferMs = */ 5_000,
            )
            .setBackBuffer(/* backBufferDurationMs = */ 60_000, /* retainBackBufferFromKeyframe = */ true)
            .build()
    )

    // Shared bandwidth meter so the player's transfer estimates and our adaptive policy
    // agree on how fast the network is.
    private val bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
        .setLoadControl(loadControl)
        .setBandwidthMeter(bandwidthMeter)
        .setHandleAudioBecomingNoisy(true)
        .build()

    // ─── Queue state ──────────────────────────────────────────────────────────
    private val _queue = MutableStateFlow<List<QueueSong>>(emptyList())
    val queue: StateFlow<List<QueueSong>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _shuffleMode = MutableStateFlow(ShuffleMode.NONE)
    val shuffleMode: StateFlow<ShuffleMode> = _shuffleMode.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.NONE)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    // Explicit playback status (loading / buffering / playing / paused / error) so the
    // UI can show buffering spinners and error states, not just a play/pause icon.
    private val _playbackStatus = MutableStateFlow(PlaybackStatus.IDLE)
    val playbackStatus: StateFlow<PlaybackStatus> = _playbackStatus.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    // Crossfade: a position-derived volume envelope (fade-in at track start, fade-out at end).
    // targetVolume is the user's chosen level; the ticker scales player.volume toward it.
    @Volatile private var targetVolume = 1f
    @Volatile private var crossfadeMs = 0L

    // Snapshot of transcoding preferences, refreshed from settings. Applied when
    // building stream URLs so the server can downscale bitrate/format on slow links.
    @Volatile private var transcodeEnabled = false
    @Volatile private var transcodeFormat = "mp3"
    @Volatile private var transcodeBitRate = 320

    val currentSong: StateFlow<QueueSong?> = combine(queue, currentIndex) { q, idx ->
        q.getOrNull(idx)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // Position/duration ticker (250ms); persist position every ~5s while playing
        var lastPersistedPositionTick = 0
        scope.launch {
            while (true) {
                _currentPosition.value = player.currentPosition
                _duration.value = if (player.duration == androidx.media3.common.C.TIME_UNSET) 0L else player.duration
                applyCrossfadeEnvelope()
                if (player.isPlaying) {
                    lastPersistedPositionTick++
                    if (lastPersistedPositionTick >= 20) {
                        lastPersistedPositionTick = 0
                        persistQueueState()
                    }
                }
                delay(250)
            }
        }

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                updatePlaybackStatus()
                if (!isPlaying) scope.launch { persistQueueState() }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updatePlaybackStatus()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                updatePlaybackStatus()
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "playback error", error)
                _playbackError.value = error.errorCodeName
                _playbackStatus.value = PlaybackStatus.ERROR
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _currentIndex.value = player.currentMediaItemIndex
                _playbackError.value = null
                scope.launch { persistQueueState() }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                // synced from our state
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                // synced from our state
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                _audioSessionId.value = audioSessionId
            }
        })

        _audioSessionId.value = player.audioSessionId

        scope.launch {
            settingsPreferences.settings.collect { settings ->
                targetVolume = settings.volume
                crossfadeMs = settings.crossfadeDuration * 1000L
                // When crossfade is off, drive volume directly; otherwise the ticker envelope owns it.
                if (crossfadeMs == 0L) player.volume = settings.volume
                applyRepeatMode(settings.repeatMode)
                applyShuffleMode(settings.shuffleMode)
                transcodeEnabled = settings.transcodeEnabled
                transcodeFormat = settings.transcodeFormat
                transcodeBitRate = settings.transcodeBitRate
            }
        }

        // Network-aware resilience: when connectivity returns after a stream failure,
        // automatically re-prepare so playback recovers without the user re-tapping.
        scope.launch {
            connectivityObserver.isOnline
                .filter { it }
                .collect {
                    if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0 &&
                        _playbackStatus.value == PlaybackStatus.ERROR
                    ) {
                        Log.d(TAG, "network restored — retrying playback")
                        _playbackError.value = null
                        player.prepare()
                    }
                }
        }

        // Adaptive buffering/prefetch: recompute the effective buffer target whenever the
        // network class or battery state changes, and on a slow tick to fold in live
        // bandwidth and recent-rebuffer signals.
        scope.launch {
            combine(
                connectivityObserver.networkStatus,
                batteryObserver.batteryStatus,
            ) { net, batt -> net to batt }
                .collectLatest { (net, batt) ->
                    while (true) {
                        loadControl.targetBufferDurationUs = computeBufferTargetUs(net, batt.lowPower)
                        delay(3_000)
                    }
                }
        }

        // Restore queue on startup if resumeOnStart is enabled
        scope.launch {
            val settings = settingsPreferences.settings.first()
            if (!settings.resumeOnStart) return@launch
            val persisted = queuePreferences.state.first()
            if (persisted.songs.isEmpty()) return@launch
            Log.d(TAG, "restoring queue: ${persisted.songs.size} songs, index=${persisted.currentIndex}, pos=${persisted.positionMs}ms")
            _queue.value = persisted.songs
            _currentIndex.value = persisted.currentIndex.coerceIn(0, persisted.songs.lastIndex)
            try {
                val repo = apiController.getRepository()
                val mediaItems = persisted.songs.map { buildMediaItem(it, streamUrlFor(repo, it.song)) }
                player.setMediaItems(mediaItems, persisted.currentIndex.coerceIn(0, persisted.songs.lastIndex), persisted.positionMs)
                player.prepare()
            } catch (e: Exception) {
                Log.e(TAG, "queue restore failed", e)
            }
        }
    }

    /**
     * Scales player volume by a fade envelope derived from playback position.
     * Fades in over the first [crossfadeMs] of a track and out over the last [crossfadeMs].
     * No-op (snaps to target) when crossfade is disabled. Derived from position each tick,
     * so it self-corrects on seek/skip and can never get stuck at a low volume.
     */
    private fun applyCrossfadeEnvelope() {
        val cf = crossfadeMs
        if (cf <= 0L) {
            if (player.volume != targetVolume) player.volume = targetVolume
            return
        }
        val dur = player.duration
        if (dur <= 0L || dur == androidx.media3.common.C.TIME_UNSET) {
            if (player.volume != targetVolume) player.volume = targetVolume
            return
        }
        // Don't let fade-in and fade-out overlap on short tracks.
        val eff = minOf(cf, dur / 2).coerceAtLeast(1L)
        val pos = player.currentPosition.coerceIn(0L, dur)
        val fadeIn = if (pos < eff) pos.toFloat() / eff else 1f
        val remaining = dur - pos
        val fadeOut = if (remaining < eff) remaining.toFloat() / eff else 1f
        val env = minOf(fadeIn, fadeOut).coerceIn(0f, 1f)
        player.volume = targetVolume * env
    }

    /**
     * Maps ExoPlayer's playbackState + playWhenReady into our explicit [PlaybackStatus].
     * BUFFERING while play is intended = rebuffering/loading; while paused = just paused.
     */
    private fun updatePlaybackStatus() {
        if (_playbackStatus.value == PlaybackStatus.ERROR && player.playerError != null) return
        _playbackStatus.value = when (player.playbackState) {
            Player.STATE_IDLE -> PlaybackStatus.IDLE
            Player.STATE_ENDED -> PlaybackStatus.PAUSED
            Player.STATE_BUFFERING ->
                // First fill of the buffer counts as LOADING; a stall mid-stream is BUFFERING.
                if (player.currentPosition <= 0L) PlaybackStatus.LOADING else PlaybackStatus.BUFFERING
            Player.STATE_READY ->
                if (player.playWhenReady) PlaybackStatus.PLAYING else PlaybackStatus.PAUSED
            else -> PlaybackStatus.IDLE
        }
    }

    /**
     * Policy for how far ahead to buffer (and therefore how aggressively to prefetch the
     * next track), balancing responsiveness against data use, battery, and stalls:
     *  - Low battery (unplugged): minimal lookahead — don't burn radio/CPU.
     *  - Cellular / metered: modest lookahead to limit data and prefetch spend.
     *  - Wi-Fi / unmetered: aggressive lookahead for gapless, low-latency transitions.
     * On any non-battery-constrained network, recent rebuffering adds headroom so playback
     * can ride out an unstable link, and a very low bandwidth estimate nudges it up too.
     */
    private fun computeBufferTargetUs(net: NetworkStatus, lowPower: Boolean): Long {
        val secondsBase = when {
            lowPower -> 30L
            net.metered || net.cellular -> 45L
            else -> 90L
        }
        var seconds = secondsBase
        if (!lowPower) {
            if (loadControl.rebufferedWithinMs(30_000)) seconds += 45L
            // < 1.5 Mbps estimate ⇒ treat the link as weak and buffer further ahead.
            val estimate = bandwidthMeter.bitrateEstimate
            if (estimate in 1..1_500_000) seconds += 30L
        }
        val target = seconds.coerceAtMost(180L) * 1_000_000L
        return target.coerceAtLeast(AdaptiveLoadControl.MIN_TARGET_US)
    }

    private suspend fun persistQueueState() {
        val q = _queue.value
        if (q.isEmpty()) return
        runCatching {
            queuePreferences.save(q, player.currentMediaItemIndex, player.currentPosition)
        }.onFailure { Log.w(TAG, "queue persist failed", it) }
    }

    // ─── Playback controls ────────────────────────────────────────────────────

    fun play() = player.play()
    fun pause() = player.pause()
    fun stop() = player.stop()

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    fun seekToNext() = player.seekToNextMediaItem()
    fun seekToPrevious() = player.seekToPreviousMediaItem()

    fun skipForward(seconds: Int = 10) = player.seekTo(player.currentPosition + seconds * 1000L)
    fun skipBackward(seconds: Int = 10) = player.seekTo(maxOf(0, player.currentPosition - seconds * 1000L))

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        targetVolume = v
        // With crossfade on, the ticker envelope applies the new target on the next frame.
        if (crossfadeMs == 0L) player.volume = v
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackParameters(PlaybackParameters(speed.coerceIn(0.25f, 4f)))
    }

    fun toggleRepeat() {
        val next = when (_repeatMode.value) {
            RepeatMode.NONE -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.NONE
        }
        _repeatMode.value = next
        applyRepeatMode(next)
    }

    fun setRepeatMode(mode: RepeatMode) {
        _repeatMode.value = mode
        applyRepeatMode(mode)
    }

    fun toggleShuffle() {
        val next = if (_shuffleMode.value == ShuffleMode.NONE) ShuffleMode.TRACK else ShuffleMode.NONE
        _shuffleMode.value = next
        applyShuffleMode(next)
    }

    private fun applyRepeatMode(mode: RepeatMode) {
        player.repeatMode = when (mode) {
            RepeatMode.NONE -> Player.REPEAT_MODE_OFF
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
    }

    private fun applyShuffleMode(mode: ShuffleMode) {
        player.shuffleModeEnabled = mode == ShuffleMode.TRACK
    }

    // ─── Queue management ──────────────────────────────────────────────────────

    fun setQueue(songs: List<Song>, startIndex: Int = 0) {
        scope.launch {
            val queueSongs = songs.map { QueueSong(it, UUID.randomUUID().toString()) }
            _queue.value = queueSongs
            _currentIndex.value = startIndex.coerceIn(0, (songs.size - 1).coerceAtLeast(0))

            val repo = apiController.getRepository()
            val mediaItems = queueSongs.map { buildMediaItem(it, streamUrlFor(repo, it.song)) }
            player.clearMediaItems()
            player.setMediaItems(mediaItems, startIndex, C.TIME_UNSET)
            player.prepare()
            player.play()
            persistQueueState()
        }
    }

    fun addToQueueNext(songs: List<Song>) {
        scope.launch {
            val newItems = songs.map { QueueSong(it, UUID.randomUUID().toString()) }
            val insertAt = _currentIndex.value + 1
            val updated = _queue.value.toMutableList().also { list ->
                list.addAll(insertAt.coerceAtMost(list.size), newItems)
            }
            _queue.value = updated
            val repo = apiController.getRepository()
            newItems.forEachIndexed { i, qs ->
                val mediaItem = buildMediaItem(qs, streamUrlFor(repo, qs.song))
                player.addMediaItem(insertAt + i, mediaItem)
            }
            persistQueueState()
        }
    }

    fun addToQueueLast(songs: List<Song>) {
        scope.launch {
            val newItems = songs.map { QueueSong(it, UUID.randomUUID().toString()) }
            val updated = _queue.value + newItems
            _queue.value = updated
            val repo = apiController.getRepository()
            newItems.forEach { qs ->
                player.addMediaItem(buildMediaItem(qs, streamUrlFor(repo, qs.song)))
            }
            persistQueueState()
        }
    }

    fun removeFromQueue(index: Int) {
        if (index < 0 || index >= _queue.value.size) return
        val updated = _queue.value.toMutableList().also { it.removeAt(index) }
        _queue.value = updated
        player.removeMediaItem(index)
        scope.launch { persistQueueState() }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _currentIndex.value = 0
        player.clearMediaItems()
        player.stop()
        scope.launch { runCatching { queuePreferences.clear() } }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from < 0 || from >= list.size || to < 0 || to >= list.size) return
        val item = list.removeAt(from)
        list.add(to, item)
        _queue.value = list
        player.moveMediaItem(from, to)
        scope.launch { persistQueueState() }
    }

    fun playAt(index: Int) {
        player.seekTo(index, C.TIME_UNSET)
        player.play()
    }

    // ─── URL building ─────────────────────────────────────────────────────────

    /**
     * Stream URL honouring the user's transcoding preference. When enabled, the server
     * downscales to [transcodeFormat]/[transcodeBitRate]; otherwise the original is served.
     */
    private fun streamUrlFor(repo: MusicRepository, song: Song): String {
        return if (transcodeEnabled) {
            repo.getStreamUrl(song, bitRate = transcodeBitRate, format = transcodeFormat)
        } else {
            repo.getStreamUrl(song)
        }
    }

    private fun buildMediaItem(qs: QueueSong, streamUrl: String): MediaItem {
        val song = qs.song
        val metadata = MediaMetadata.Builder()
            .setTitle(song.name)
            .setArtist(song.artistName)
            .setAlbumTitle(song.album)
            .setAlbumArtist(song.albumArtistName)
            .setTrackNumber(song.trackNumber)
            .setDiscNumber(song.discNumber)
            .build()
        return MediaItem.Builder()
            .setMediaId(qs.uniqueId)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)
            .build()
    }

    suspend fun resolveStreamUrl(songId: String): String {
        val repo = apiController.getRepository()
        val song = repo.getSongDetail(songId)
        return repo.getStreamUrl(song)
    }
}
