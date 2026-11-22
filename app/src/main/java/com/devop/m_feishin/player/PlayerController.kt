package com.devop.m_feishin.player

import android.content.Context
import android.util.Log
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.data.connectivity.BatteryObserver
import com.devop.m_feishin.data.connectivity.ConnectivityObserver
import com.devop.m_feishin.data.connectivity.NetworkStatus
import com.devop.m_feishin.data.datastore.QueuePreferences
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.diagnostics.PlaybackDiagnostics
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.BufferOverflow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "M-PlayerController"
private const val MAX_QUEUE_SIZE = 1_000

private sealed interface QueueContentPersistenceRequest {
    data class Save(
        val queue: List<QueueSong>,
        val currentIndex: Int,
        val positionMs: Long,
        val upNext: List<String>,
    ) : QueueContentPersistenceRequest

    data object Clear : QueueContentPersistenceRequest
}

private data class PlaybackPositionPersistenceRequest(
    val currentIndex: Int,
    val positionMs: Long,
)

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
    private val diagnostics: PlaybackDiagnostics,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Buffer targets are deliberately generous so playback rides out short network
    // stalls without rebuffering. The 120s max is an upper bound; AdaptiveLoadControl
    // caps the effective target lower on cellular/low-battery and raises it after rebuffers.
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
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                cacheDataSourceFactory,
                // Transcoded streams carry no seek index (no Xing/VBRI header). With an estimated
                // Content-Length from the server, constant-bitrate seeking makes them seekable and
                // gives them a duration, so backward seeks are served from the local cache instead
                // of restarting the track from 0.
                DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true),
            )
        )
        .setLoadControl(loadControl)
        .setBandwidthMeter(bandwidthMeter)
        .setHandleAudioBecomingNoisy(true)
        // Hold wake + Wi-Fi locks while playing or buffering. Without them the CPU and radio
        // may sleep during a screen-off rebuffer (no audio output holds a wake lock then).
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    // ─── Diagnostics state (main thread) ─────────────────────────────────────
    private val stallTimes = ArrayDeque<Long>()
    private var stallStartedAt = 0L
    private var lastSeekAt = 0L
    private var lastStormSnapshotAt = 0L
    private var lastBandwidthLogAt = 0L
    private var wasReady = false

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

    // Up Next (Feishin's queue.priority): uniqueIds added with "Play next", kept as a contiguous
    // block directly after the current song in the order they were added.
    private val _upNext = MutableStateFlow<List<String>>(emptyList())
    val upNext: StateFlow<List<String>> = _upNext.asStateFlow()
    @Volatile private var upNextQueueEnabled = true

    // Keep at most one pending write of each kind. Queue JSON is expensive to encode, so
    // rapid edits replace an outdated snapshot instead of queuing more serialization work.
    private val queueContentPersistenceRequests = MutableSharedFlow<QueueContentPersistenceRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val playbackPositionPersistenceRequests = MutableSharedFlow<PlaybackPositionPersistenceRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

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
        scope.launch {
            queueContentPersistenceRequests.collect { request ->
                runCatching {
                    when (request) {
                        is QueueContentPersistenceRequest.Save -> {
                            val start = android.os.SystemClock.elapsedRealtime()
                            val chars = queuePreferences.saveQueueContent(request.queue, request.currentIndex, request.upNext)
                            queuePreferences.savePlaybackPosition(request.currentIndex, request.positionMs)
                            diagnostics.log(
                                "PERSIST",
                                "queue songs=${request.queue.size} jsonChars=$chars " +
                                    "ms=${android.os.SystemClock.elapsedRealtime() - start}",
                            )
                        }
                        QueueContentPersistenceRequest.Clear -> queuePreferences.clear()
                    }
                }.onFailure { Log.w(TAG, "queue content persist failed", it) }
            }
        }
        scope.launch {
            playbackPositionPersistenceRequests.collect { request ->
                runCatching {
                    val start = android.os.SystemClock.elapsedRealtime()
                    queuePreferences.savePlaybackPosition(request.currentIndex, request.positionMs)
                    val ms = android.os.SystemClock.elapsedRealtime() - start
                    if (ms >= 100) diagnostics.log("PERSIST", "position slow ms=$ms")
                }.onFailure { Log.w(TAG, "playback position persist failed", it) }
            }
        }

        // Keep playback progress smooth, but poll less frequently while paused or idle.
        var lastPersistedPositionTick = 0
        scope.launch {
            while (true) {
                _currentPosition.value = player.currentPosition
                _duration.value = effectiveDurationMs()
                applyCrossfadeEnvelope()
                logVolumeChange()
                if (player.isPlaying) {
                    lastPersistedPositionTick++
                    if (lastPersistedPositionTick >= 20) {
                        lastPersistedPositionTick = 0
                        persistPlaybackPosition()
                    }
                }
                delay(
                    when {
                        player.isPlaying -> 250L
                        player.playbackState == Player.STATE_BUFFERING -> 500L
                        player.playbackState == Player.STATE_IDLE -> 5_000L
                        else -> 1_000L
                    }
                )
            }
        }

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                updatePlaybackStatus()
                if (!isPlaying) persistPlaybackPosition()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updatePlaybackStatus()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                updatePlaybackStatus()
            }

            override fun onPlayerError(error: PlaybackException) {
                val index = player.currentMediaItemIndex
                val songId = _queue.value.getOrNull(index)?.song?.id
                Log.e(
                    TAG,
                    "playback error code=${error.errorCode} name=${error.errorCodeName} " +
                        "causes=${causeTypes(error)} songId=$songId index=$index " +
                        "positionMs=${player.currentPosition}",
                )
                _playbackError.value = error.errorCodeName
                _playbackStatus.value = PlaybackStatus.ERROR
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Songs leave Up Next when they start playing; playing a song past the block
                // moves the block after it.
                val reordered = syncUpNext()
                _currentIndex.value = player.currentMediaItemIndex
                if (reordered) persistQueueContent() else persistPlaybackPosition()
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
            while (true) {
                delay(60_000)
                if (player.playWhenReady && player.mediaItemCount > 0) {
                    diagnostics.snapshot("HEARTBEAT", diagnosticState())
                }
            }
        }
        scope.launch {
            connectivityObserver.networkStatus.distinctUntilChanged().collect {
                diagnostics.log("NET", "online=${it.online} cellular=${it.cellular} metered=${it.metered}")
            }
        }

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
                upNextQueueEnabled = settings.upNextQueue
                if (!upNextQueueEnabled && _upNext.value.isNotEmpty()) {
                    _upNext.value = emptyList()
                    persistQueueContent()
                }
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
                        Log.d(TAG, "network restored; retrying current item")
                        retryCurrentItem()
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
            _upNext.value = persisted.upNext
            try {
                val repo = apiController.getRepository()
                val mediaItems = persisted.songs.map { buildMediaItem(it, streamUrlFor(repo, it.song)) }
                player.setMediaItems(mediaItems, persisted.currentIndex.coerceIn(0, persisted.songs.lastIndex), persisted.positionMs)
                syncUpNext()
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
     * Player duration, falling back to the server's track duration while the stream's own
     * duration is unknown (e.g. a transcoded stream before its length is known).
     */
    private fun effectiveDurationMs(): Long {
        val d = player.duration
        if (d != C.TIME_UNSET && d > 0) return d
        val songSeconds = _queue.value.getOrNull(player.currentMediaItemIndex)?.song?.duration ?: 0
        return songSeconds * 1000L
    }

    private var lastLoggedVolume = -1f

    /** Diagnostics: records effective output volume changes (crossfade envelope or user). */
    private fun logVolumeChange() {
        val v = player.volume
        if (kotlin.math.abs(v - lastLoggedVolume) < 0.05f) return
        lastLoggedVolume = v
        diagnostics.log(
            "VOLUME",
            "effective=${"%.2f".format(v)} target=${"%.2f".format(targetVolume)} crossfadeMs=$crossfadeMs " +
                "pos=${player.currentPosition} dur=${player.duration}",
        )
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

    private fun persistQueueContent() {
        val q = _queue.value
        queueContentPersistenceRequests.tryEmit(
            QueueContentPersistenceRequest.Save(
                queue = q,
                currentIndex = _currentIndex.value.coerceIn(0, (q.size - 1).coerceAtLeast(0)),
                positionMs = player.currentPosition,
                upNext = _upNext.value,
            ),
        )
    }

    private fun persistPlaybackPosition() {
        if (_queue.value.isEmpty()) return
        playbackPositionPersistenceRequests.tryEmit(
            PlaybackPositionPersistenceRequest(
                currentIndex = player.currentMediaItemIndex.coerceAtLeast(0),
                positionMs = player.currentPosition,
            ),
        )
    }

    // ─── Playback controls ────────────────────────────────────────────────────

    fun play() {
        if (player.playerError != null || _playbackStatus.value == PlaybackStatus.ERROR) {
            retryCurrentItem()
        } else {
            player.play()
        }
    }

    fun retryCurrentItem() {
        if (player.playerError == null && player.playbackState != Player.STATE_IDLE) return
        val index = player.currentMediaItemIndex
        val queueSong = _queue.value.getOrNull(index) ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)

        scope.launch {
            runCatching {
                val repo = apiController.getRepository()
                val mediaItem = buildMediaItem(queueSong, streamUrlFor(repo, queueSong.song))
                player.replaceMediaItem(index, mediaItem)
                player.seekTo(index, positionMs)
                player.prepare()
                player.play()
            }.onSuccess {
                _playbackError.value = null
            }.onFailure {
                Log.w(
                    TAG,
                    "retry failed songId=${queueSong.song.id} index=$index positionMs=$positionMs " +
                        "cause=${it.javaClass.simpleName}",
                )
            }
        }
    }

    fun pause() = player.pause()
    fun stop() = player.stop()

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)
    fun seekToNext() = player.seekToNextMediaItem()
    fun seekToPrevious() = player.seekToPreviousMediaItem()

    // Mirrors Feishin #2659: never seek past the end of the track (would skip to the next item).
    fun skipForward(seconds: Int = 10) {
        val target = player.currentPosition + seconds * 1000L
        val duration = player.duration
        player.seekTo(if (duration > 1000L) minOf(target, duration - 1000L) else target)
    }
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
        val enabled = mode == ShuffleMode.TRACK
        if (player.shuffleModeEnabled == enabled) return
        player.shuffleModeEnabled = enabled
        // Up Next stays next when the queue is shuffled
        if (syncUpNext()) persistQueueContent()
    }

    // ─── Queue management ──────────────────────────────────────────────────────

    fun setQueue(songs: List<Song>, startIndex: Int = 0) {
        scope.launch {
            val requestedIndex = startIndex.coerceIn(0, (songs.size - 1).coerceAtLeast(0))
            // Keep the selected item in a bounded queue instead of silently playing a
            // different track when callers provide a collection larger than the cap.
            val firstQueueIndex = (requestedIndex - MAX_QUEUE_SIZE / 2)
                .coerceIn(0, (songs.size - MAX_QUEUE_SIZE).coerceAtLeast(0))
            val newSongs = songs.drop(firstQueueIndex).take(MAX_QUEUE_SIZE)
                .map { QueueSong(it, UUID.randomUUID().toString()) }
            val selectedIndex = (requestedIndex - firstQueueIndex)
                .coerceIn(0, (newSongs.size - 1).coerceAtLeast(0))

            val repo = apiController.getRepository()
            // Up Next carries over to the new queue
            val carried = upNextSongs().take(MAX_QUEUE_SIZE - newSongs.size)
            val queueSongs = newSongs + carried
            val mediaItems = queueSongs.map { buildMediaItem(it, streamUrlFor(repo, it.song)) }
            _queue.value = queueSongs
            _currentIndex.value = selectedIndex
            _upNext.value = carried.map { it.uniqueId }
            player.clearMediaItems()
            player.setMediaItems(mediaItems, selectedIndex, C.TIME_UNSET)
            syncUpNext()
            player.prepare()
            player.play()
            persistQueueContent()
        }
    }

    fun addToQueueNext(songs: List<Song>) {
        scope.launch {
            val capacity = MAX_QUEUE_SIZE - _queue.value.size
            if (capacity <= 0) return@launch
            val newItems = songs.take(capacity).map { QueueSong(it, UUID.randomUUID().toString()) }
            if (newItems.isEmpty()) return@launch
            val repo = apiController.getRepository()
            val mediaItems = newItems.map { buildMediaItem(it, streamUrlFor(repo, it.song)) }

            // Resolve the insert position after suspending so it reflects the live queue.
            val queue = _queue.value
            val useUpNext = upNextQueueEnabled && queue.isNotEmpty()
            val lastUpNextIndex = if (useUpNext) {
                _upNext.value.lastOrNull()?.let { id -> queue.indexOfFirst { it.uniqueId == id } } ?: -1
            } else -1
            // With Up Next, append after the block so songs play in the order they were added.
            val insertAt = (if (lastUpNextIndex != -1) lastUpNextIndex + 1 else player.currentMediaItemIndex + 1)
                .coerceIn(0, queue.size)
            _queue.value = queue.toMutableList().also { it.addAll(insertAt, newItems) }
            player.addMediaItems(insertAt, mediaItems)
            _currentIndex.value = player.currentMediaItemIndex
            if (useUpNext) {
                _upNext.value = _upNext.value + newItems.map { it.uniqueId }
                syncUpNext()
            }
            persistQueueContent()
        }
    }

    fun addToQueueLast(songs: List<Song>) {
        scope.launch {
            val capacity = MAX_QUEUE_SIZE - _queue.value.size
            if (capacity <= 0) return@launch
            val newItems = songs.take(capacity).map { QueueSong(it, UUID.randomUUID().toString()) }
            if (newItems.isEmpty()) return@launch
            val updated = _queue.value + newItems
            _queue.value = updated
            val repo = apiController.getRepository()
            newItems.forEach { qs ->
                player.addMediaItem(buildMediaItem(qs, streamUrlFor(repo, qs.song)))
            }
            persistQueueContent()
        }
    }

    fun removeFromQueue(index: Int) {
        if (index < 0 || index >= _queue.value.size) return
        val updated = _queue.value.toMutableList().also { it.removeAt(index) }
        _queue.value = updated
        player.removeMediaItem(index)
        _currentIndex.value = player.currentMediaItemIndex
        syncUpNext()
        persistQueueContent()
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _currentIndex.value = 0
        _upNext.value = emptyList()
        player.clearMediaItems()
        player.stop()
        queueContentPersistenceRequests.tryEmit(QueueContentPersistenceRequest.Clear)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from < 0 || from >= list.size || to < 0 || to >= list.size) return
        val item = list.removeAt(from)
        list.add(to, item)
        _queue.value = list
        player.moveMediaItem(from, to)
        _currentIndex.value = player.currentMediaItemIndex
        if (_upNext.value.isNotEmpty()) {
            // A song moved out of the block leaves Up Next; one dropped inside it joins.
            _upNext.value = regroupUpNext(
                ids = list.map { it.uniqueId },
                currentId = list.getOrNull(player.currentMediaItemIndex)?.uniqueId,
                upNext = _upNext.value,
                moved = setOf(item.uniqueId),
            )
            syncUpNext()
        }
        persistQueueContent()
    }

    // ─── Up Next ──────────────────────────────────────────────────────────────

    private fun upNextSongs(): List<QueueSong> {
        if (!upNextQueueEnabled) return emptyList()
        val byId = _queue.value.associateBy { it.uniqueId }
        return _upNext.value.mapNotNull { byId[it] }
    }

    /**
     * Port of Feishin's syncUpNext: keeps the Up Next songs a contiguous block after the current
     * song, in both the queue order and ExoPlayer's shuffle order. Songs that are playing or were
     * removed leave Up Next. Returns true when the queue order changed.
     */
    private fun syncUpNext(): Boolean {
        if (_upNext.value.isEmpty()) return false
        if (!upNextQueueEnabled) {
            _upNext.value = emptyList()
            return false
        }

        val queue = _queue.value
        val currentId = queue.getOrNull(player.currentMediaItemIndex)?.uniqueId
        val inQueue = queue.mapTo(HashSet()) { it.uniqueId }
        val upNext = _upNext.value.filter { it != currentId && it in inQueue }
        if (upNext != _upNext.value) _upNext.value = upNext
        if (upNext.isEmpty()) return false

        // Capture the shuffled play order by id before reordering: moving items keeps the
        // shuffle order's indexes, not the songs they pointed at.
        val playOrder = if (player.shuffleModeEnabled) {
            shuffledPlayOrder().takeIf { it.size == queue.size }?.map { queue[it].uniqueId }
        } else null

        val ids = queue.map { it.uniqueId }
        val newIds = settleUpNext(ids, currentId, upNext)
        val reordered = newIds != ids
        if (reordered) applyQueueOrder(newIds)

        if (playOrder != null) {
            val newPlayOrder = settleUpNext(playOrder, currentId, upNext)
            if (reordered || newPlayOrder != playOrder) {
                val position = newIds.withIndex().associate { (i, id) -> id to i }
                val shuffled = newPlayOrder.map { position.getValue(it) }.toIntArray()
                player.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(shuffled, System.nanoTime()))
            }
        }
        return reordered
    }

    /** Window indexes in ExoPlayer's shuffled play order. */
    private fun shuffledPlayOrder(): List<Int> {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return emptyList()
        val order = ArrayList<Int>(timeline.windowCount)
        var i = timeline.getFirstWindowIndex(/* shuffleModeEnabled = */ true)
        while (i != C.INDEX_UNSET) {
            order += i
            i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, /* shuffleModeEnabled = */ true)
        }
        return order
    }

    /** Reorders the queue and the player's playlist to [target] (same ids) without rebuilding it. */
    private fun applyQueueOrder(target: List<String>) {
        val working = _queue.value.toMutableList()
        target.forEachIndexed { i, id ->
            val j = working.indexOfFirst { it.uniqueId == id }
            if (j != i && j != -1) {
                working.add(i, working.removeAt(j))
                player.moveMediaItem(j, i)
            }
        }
        _queue.value = working
        _currentIndex.value = player.currentMediaItemIndex
    }

    fun playAt(index: Int) {
        player.seekTo(index, C.TIME_UNSET)
        player.play()
    }

    // ─── Diagnostics ──────────────────────────────────────────────────────────

    private fun diagnosticState(): String {
        val f = player.audioFormat
        return "state=${stateName(player.playbackState)} pwr=${player.playWhenReady} " +
            "playing=${player.isPlaying} pos=${player.currentPosition} " +
            "buffered=${player.totalBufferedDuration}ms loading=${player.isLoading} " +
            "idx=${player.currentMediaItemIndex}/${player.mediaItemCount} " +
            "bw=${bandwidthMeter.bitrateEstimate / 1000}kbps " +
            "target=${loadControl.targetBufferDurationUs / 1_000_000}s stalls2m=${stallTimes.size} " +
            "fmt=${f?.sampleMimeType}/${f?.bitrate}/${f?.sampleRate} " +
            "transcode=${if (transcodeEnabled) "$transcodeFormat@$transcodeBitRate" else "off"} " +
            "queue=${_queue.value.size}"
    }

    private fun stateName(state: Int) = when (state) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> "?$state"
    }

    private val diagnosticsListener = object : AnalyticsListener {
        override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
            val now = android.os.SystemClock.elapsedRealtime()
            diagnostics.log(
                "PLAYER",
                "state=${stateName(state)} pwr=${player.playWhenReady} pos=${player.currentPosition} " +
                    "buffered=${player.totalBufferedDuration}ms",
            )
            if (state == Player.STATE_BUFFERING && wasReady && player.playWhenReady && now - lastSeekAt > 1_000) {
                // Mid-stream stall (not a seek or track start)
                stallStartedAt = now
                stallTimes.addLast(now)
                while (stallTimes.isNotEmpty() && now - stallTimes.first() > 120_000) stallTimes.removeFirst()
                diagnostics.snapshot("STALL", diagnosticState())
                if (stallTimes.size >= 3 && now - lastStormSnapshotAt > 60_000) {
                    lastStormSnapshotAt = now
                    diagnostics.snapshot("STALL_STORM", diagnosticState())
                }
            } else if (state == Player.STATE_READY && stallStartedAt != 0L) {
                diagnostics.log("STALL_END", "ms=${now - stallStartedAt} buffered=${player.totalBufferedDuration}ms")
                stallStartedAt = 0L
            }
            wasReady = state == Player.STATE_READY
        }

        override fun onPlayWhenReadyChanged(eventTime: AnalyticsListener.EventTime, playWhenReady: Boolean, reason: Int) {
            val why = when (reason) {
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> "user"
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> "audioFocusLoss"
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> "becomingNoisy"
                Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE -> "remote"
                Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> "endOfItem"
                Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG -> "suppressedTooLong"
                else -> "?$reason"
            }
            diagnostics.log("PLAYER", "playWhenReady=$playWhenReady reason=$why")
        }

        override fun onPositionDiscontinuity(
            eventTime: AnalyticsListener.EventTime,
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                lastSeekAt = android.os.SystemClock.elapsedRealtime()
                diagnostics.log("PLAYER", "seek ${oldPosition.positionMs} -> ${newPosition.positionMs}")
            }
        }

        override fun onIsLoadingChanged(eventTime: AnalyticsListener.EventTime, isLoading: Boolean) {
            diagnostics.log("LOAD", "isLoading=$isLoading buffered=${player.totalBufferedDuration}ms")
        }

        override fun onLoadStarted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
            retryCount: Int,
        ) {
            diagnostics.log(
                "LOAD",
                "start retry=$retryCount pos=${loadEventInfo.dataSpec.position} " +
                    "url=${PlaybackDiagnostics.sanitize(loadEventInfo.uri)}",
            )
        }

        override fun onLoadCompleted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
        ) {
            diagnostics.log("LOAD", "done bytes=${loadEventInfo.bytesLoaded} ms=${loadEventInfo.loadDurationMs}")
        }

        override fun onLoadCanceled(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
        ) {
            diagnostics.log("LOAD", "canceled bytes=${loadEventInfo.bytesLoaded} ms=${loadEventInfo.loadDurationMs}")
        }

        override fun onLoadError(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData,
            error: java.io.IOException,
            wasCanceled: Boolean,
        ) {
            val code = (error as? HttpDataSource.InvalidResponseCodeException)?.responseCode
            diagnostics.log(
                "LOAD",
                "error canceled=$wasCanceled code=$code bytes=${loadEventInfo.bytesLoaded} " +
                    "ms=${loadEventInfo.loadDurationMs} cause=${causeChain(error)}",
            )
        }

        override fun onBandwidthEstimate(
            eventTime: AnalyticsListener.EventTime,
            totalLoadTimeMs: Int,
            totalBytesLoaded: Long,
            bitrateEstimate: Long,
        ) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastBandwidthLogAt < 30_000) return
            lastBandwidthLogAt = now
            diagnostics.log("BW", "estimate=${bitrateEstimate / 1000}kbps sample=${totalBytesLoaded}B/${totalLoadTimeMs}ms")
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
        ) {
            diagnostics.log(
                "FORMAT",
                "mime=${format.sampleMimeType} bitrate=${format.bitrate} rate=${format.sampleRate} ch=${format.channelCount}",
            )
        }

        override fun onAudioUnderrun(
            eventTime: AnalyticsListener.EventTime,
            bufferSize: Int,
            bufferSizeMs: Long,
            elapsedSinceLastFeedMs: Long,
        ) {
            // Audio output starved while data was available: points to CPU starvation, not network.
            diagnostics.snapshot("UNDERRUN", "bufferMs=$bufferSizeMs sinceFeedMs=$elapsedSinceLastFeedMs ${diagnosticState()}")
        }

        override fun onAudioSinkError(eventTime: AnalyticsListener.EventTime, audioSinkError: Exception) {
            diagnostics.log("AUDIO", "sinkError ${causeChain(audioSinkError)}")
        }

        override fun onPlayerError(eventTime: AnalyticsListener.EventTime, error: PlaybackException) {
            diagnostics.snapshot("ERROR", "code=${error.errorCodeName} cause=${causeChain(error)} ${diagnosticState()}")
        }

        override fun onMediaItemTransition(eventTime: AnalyticsListener.EventTime, mediaItem: MediaItem?, reason: Int) {
            diagnostics.log("PLAYER", "transition reason=$reason idx=${player.currentMediaItemIndex}/${player.mediaItemCount}")
        }
    }

    init {
        // Separate init: must run after diagnosticsListener is initialized.
        player.addAnalyticsListener(diagnosticsListener)
    }

    private fun causeChain(error: Throwable): String {
        val parts = mutableListOf<String>()
        var cause: Throwable? = error
        while (cause != null && parts.size < 5) {
            parts += "${cause.javaClass.simpleName}(${cause.message?.take(120)})"
            cause = cause.cause
        }
        return parts.joinToString(" > ")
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
            // Subsonic stream URLs carry a fresh auth salt each time they're built, so the URL
            // can't be the cache key: retries, restores and re-queues would never hit the cache.
            .setCustomCacheKey(cacheKeyFor(song))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun cacheKeyFor(song: Song): String =
        if (transcodeEnabled) "${song.serverId}:${song.id}:$transcodeFormat@$transcodeBitRate"
        else "${song.serverId}:${song.id}:original"

    private fun causeTypes(error: Throwable): String {
        val types = mutableListOf<String>()
        var cause: Throwable? = error
        while (cause != null && types.size < 5) {
            types += cause.javaClass.simpleName
            cause = cause.cause
        }
        return types.joinToString(">").ifEmpty { "none" }
    }

    suspend fun resolveStreamUrl(songId: String): String {
        val repo = apiController.getRepository()
        val song = repo.getSongDetail(songId)
        return repo.getStreamUrl(song)
    }
}
