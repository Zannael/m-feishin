package com.devop.m_feishin.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devop.m_feishin.data.api.controller.ApiController
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.data.lyrics.RemoteLyricsRepository
import com.devop.m_feishin.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val currentSong: QueueSong? = null,
    val queue: List<QueueSong> = emptyList(),
    val currentIndex: Int = 0,
    /** uniqueIds in the Up Next block, in play order. */
    val upNext: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val playbackStatus: PlaybackStatus = PlaybackStatus.IDLE,
    val playbackError: String? = null,
    val position: Long = 0L,
    val duration: Long = 0L,
    val audioSessionId: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.NONE,
    val shuffleMode: ShuffleMode = ShuffleMode.NONE,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
) {
    /** True whenever the player is waiting on data — initial load or a mid-stream stall. */
    val isBuffering: Boolean
        get() = playbackStatus == PlaybackStatus.LOADING || playbackStatus == PlaybackStatus.BUFFERING
}

data class PlayerProgress(
    val position: Long = 0L,
    val duration: Long = 0L,
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    val playerController: PlayerController,
    private val settingsPreferences: SettingsPreferences,
    private val apiController: ApiController,
    private val remoteLyricsRepository: RemoteLyricsRepository,
) : ViewModel() {
    private var isTrackMixEnabled = false

    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()
    private var sleepTimerJob: Job? = null


    private val playbackUiState: StateFlow<PlayerUiState> = combine(
        playerController.currentSong,
        playerController.queue,
        playerController.currentIndex,
        playerController.isPlaying,
        playerController.repeatMode,
        playerController.shuffleMode,
        playerController.audioSessionId,
        playerController.playbackStatus,
        playerController.playbackError,
        playerController.upNext,
    ) { values ->
        val currentSong = values[0] as QueueSong?
        @Suppress("UNCHECKED_CAST")
        val queue = values[1] as List<QueueSong>
        val currentIndex = values[2] as Int
        val isPlaying = values[3] as Boolean
        val repeatMode = values[4] as RepeatMode
        val shuffleMode = values[5] as ShuffleMode
        val audioSessionId = values[6] as Int
        val playbackStatus = values[7] as PlaybackStatus
        val playbackError = values[8] as String?
        @Suppress("UNCHECKED_CAST")
        val upNext = values[9] as List<String>
        PlayerUiState(
            currentSong = currentSong,
            queue = queue,
            currentIndex = currentIndex,
            upNext = upNext,
            isPlaying = isPlaying,
            playbackStatus = playbackStatus,
            playbackError = playbackError,
            repeatMode = repeatMode,
            shuffleMode = shuffleMode,
            audioSessionId = audioSessionId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerUiState())

    /** State that excludes the high-frequency playback clock for broad UI collectors. */
    val stableUiState: StateFlow<PlayerUiState> = playbackUiState

    /** High-frequency playback clock for UI that renders elapsed time or synced lyrics. */
    val progress: StateFlow<PlayerProgress> = combine(
        playerController.currentPosition,
        playerController.duration,
        ::PlayerProgress,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProgress())

    /** @deprecated Prefer [stableUiState] and [progress] to avoid broad progress recompositions. */
    val uiState: StateFlow<PlayerUiState> = combine(playbackUiState, progress) { state, progress ->
        state.copy(position = progress.position, duration = progress.duration)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerUiState())

    fun playNow(songs: List<Song>, startIndex: Int = 0) {
        disableTrackMix()
        playerController.setQueue(songs, startIndex)
    }

    fun playSong(song: Song) = playNow(listOf(song), 0)

    fun playNext(songs: List<Song>) = playerController.addToQueueNext(songs)

    fun playLast(songs: List<Song>) = playerController.addToQueueLast(songs)

    fun togglePlayPause() {
        if (playerController.player.isPlaying) playerController.pause()
        else playerController.play()
    }

    fun retryCurrentItem() = playerController.retryCurrentItem()

    fun seekToNext() = playerController.seekToNext()
    fun seekToPrevious() = playerController.seekToPrevious()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun skipForward() {
        viewModelScope.launch {
            val seconds = settingsPreferences.settings.first().skipForwardSeconds
            playerController.skipForward(seconds)
        }
    }
    fun skipBackward() {
        viewModelScope.launch {
            val seconds = settingsPreferences.settings.first().skipBackwardSeconds
            playerController.skipBackward(seconds)
        }
    }

    fun toggleRepeat() = playerController.toggleRepeat()
    fun toggleShuffle() = playerController.toggleShuffle()
    fun setVolume(v: Float) = playerController.setVolume(v)
    fun setSpeed(s: Float) = playerController.setSpeed(s)

    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)
    fun clearQueue() = playerController.clearQueue()
    fun moveQueueItem(from: Int, to: Int) = playerController.moveQueueItem(from, to)
    fun playAt(index: Int) = playerController.playAt(index)

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            runCatching {
                val repo = apiController.getRepository()
                if (song.userFavorite) repo.deleteFavorite(listOf(song.id), LibraryItem.SONG)
                else repo.createFavorite(listOf(song.id), LibraryItem.SONG)
            }
        }
    }

    fun startTrackMix(song: Song) {
        isTrackMixEnabled = true
        viewModelScope.launch {
            val repo = apiController.getRepository()
            val seen = mutableSetOf(song.id)

            val similar = runCatching { repo.getSimilarSongs(song.id, 80) }.getOrDefault(emptyList())
                .filter { seen.add(it.id) }

            val seedGenre = song.genres.firstOrNull()
            val genreSongs = if (seedGenre != null) {
                runCatching {
                    repo.getSongList(
                        SongListQuery(
                            sortBy = SongListSort.RANDOM,
                            limit = 80,
                            genreIds = listOf(seedGenre.id),
                        )
                    ).items
                }.getOrDefault(emptyList()).filter { seen.add(it.id) }
            } else emptyList()

            val albumArtist = song.albumArtists.firstOrNull()
            val artistSongs = if (albumArtist != null) {
                runCatching {
                    repo.getSongList(
                        SongListQuery(
                            sortBy = SongListSort.RANDOM,
                            limit = 80,
                            albumArtistIds = listOf(albumArtist.id),
                        )
                    ).items
                }.getOrDefault(emptyList()).filter { seen.add(it.id) }
            } else emptyList()

            val random = runCatching { repo.getRandomSongs(120) }.getOrDefault(emptyList())
                .filter { seen.add(it.id) }

            val all = listOf(song) + similar + genreSongs + artistSongs + random
            playerController.setQueue(all, 0)
        }
    }

    private fun disableTrackMix() {
        isTrackMixEnabled = false
    }

    fun loadPlaylists(onResult: (Result<List<Playlist>>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                apiController.getRepository().getPlaylistList(PlaylistListQuery(limit = 500)).items
            }
            onResult(result)
        }
    }

    fun addSongToPlaylist(
        playlistId: String,
        songId: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                apiController.getRepository().addSongsToPlaylist(playlistId, listOf(songId))
            }
            onResult(result)
        }
    }

    fun loadSongDetail(songId: String, onResult: (Result<Song>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                apiController.getRepository().getSongDetail(songId)
            }
            onResult(result)
        }
    }

    suspend fun getLyrics(song: Song): com.devop.m_feishin.domain.model.Lyrics? {
        val tag = "M-Lyrics"
        val serverLyrics = runCatching { apiController.getRepository().getLyrics(song) }
            .onFailure { android.util.Log.w(tag, "server getLyrics failed for ${song.name}", it) }
            .getOrNull()
        val hasServerLyrics = serverLyrics != null &&
                (!serverLyrics.plain.isNullOrBlank() || !serverLyrics.synced.isNullOrEmpty())
        if (hasServerLyrics) {
            android.util.Log.d(tag, "server lyrics OK for ${song.name} (plain=${!serverLyrics!!.plain.isNullOrBlank()}, synced=${!serverLyrics.synced.isNullOrEmpty()})")
            return serverLyrics
        }
        android.util.Log.d(tag, "server lyrics empty for ${song.name} — trying remote providers")
        return runCatching { remoteLyricsRepository.fetch(song) }
            .onFailure { android.util.Log.e(tag, "remote lyrics fetch threw", it) }
            .getOrNull()
            .also { android.util.Log.d(tag, "remote lyrics result for ${song.name}: ${if (it == null) "null" else "plain=${!it.plain.isNullOrBlank()} synced=${it.synced?.size ?: 0}"}") }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        var remaining = minutes * 60
        _sleepTimer.value = SleepTimerState(isActive = true, remainingSeconds = remaining)
        sleepTimerJob = viewModelScope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _sleepTimer.value = _sleepTimer.value.copy(remainingSeconds = remaining)
            }
            playerController.pause()
            _sleepTimer.value = SleepTimerState()
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimer.value = SleepTimerState()
    }
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingSeconds: Int = 0,
)
