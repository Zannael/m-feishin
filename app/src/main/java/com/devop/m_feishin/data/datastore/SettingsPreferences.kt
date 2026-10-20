package com.devop.m_feishin.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.devop.m_feishin.domain.model.RepeatMode
import com.devop.m_feishin.domain.model.ShuffleMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    // Playback
    val resumeOnStart: Boolean = false,
    val autoplay: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeDuration: Int = 0,
    val skipForwardSeconds: Int = 10,
    val skipBackwardSeconds: Int = 10,
    val preservePitch: Boolean = true,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.NONE,
    val shuffleMode: ShuffleMode = ShuffleMode.NONE,
    // "Play next" adds to an Up Next block that plays in the order songs were added
    val upNextQueue: Boolean = true,
    // Audio quality
    val transcodeEnabled: Boolean = false,
    val transcodeFormat: String = "mp3",
    val transcodeBitRate: Int = 320,
    // Display
    val theme: String = "defaultDark",
    val dynamicColors: Boolean = true,
    // Behavior
    val privateMode: Boolean = false,
    // Advanced
    val pathReplace: String = "",
    val pathReplaceWith: String = "",
    val lyricsSource: String = "auto",
    // Remote lyrics fallback (server lyrics still take precedence)
    val remoteLyricsEnabled: Boolean = true,
    val remoteLyricSources: Set<String> = setOf("lrclib", "netease"),
)

@Singleton
class SettingsPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.settingsDataStore

    private object Keys {
        val RESUME_ON_START = booleanPreferencesKey("resume_on_start")
        val AUTOPLAY = booleanPreferencesKey("autoplay")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_DURATION = intPreferencesKey("crossfade_duration")
        val SKIP_FORWARD = intPreferencesKey("skip_forward_seconds")
        val SKIP_BACKWARD = intPreferencesKey("skip_backward_seconds")
        val PRESERVE_PITCH = booleanPreferencesKey("preserve_pitch")
        val SPEED = floatPreferencesKey("speed")
        val VOLUME = floatPreferencesKey("volume")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SHUFFLE_MODE = stringPreferencesKey("shuffle_mode")
        val UP_NEXT_QUEUE = booleanPreferencesKey("up_next_queue")
        val TRANSCODE_ENABLED = booleanPreferencesKey("transcode_enabled")
        val TRANSCODE_FORMAT = stringPreferencesKey("transcode_format")
        val TRANSCODE_BITRATE = intPreferencesKey("transcode_bitrate")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val PRIVATE_MODE = booleanPreferencesKey("private_mode")
        val PATH_REPLACE = stringPreferencesKey("path_replace")
        val PATH_REPLACE_WITH = stringPreferencesKey("path_replace_with")
        val LYRICS_SOURCE = stringPreferencesKey("lyrics_source")
        val REMOTE_LYRICS_ENABLED = booleanPreferencesKey("remote_lyrics_enabled")
        val REMOTE_LYRIC_SOURCES = stringSetPreferencesKey("remote_lyric_sources")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            resumeOnStart = prefs[Keys.RESUME_ON_START] ?: false,
            autoplay = prefs[Keys.AUTOPLAY] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeDuration = prefs[Keys.CROSSFADE_DURATION] ?: 0,
            skipForwardSeconds = prefs[Keys.SKIP_FORWARD] ?: 10,
            skipBackwardSeconds = prefs[Keys.SKIP_BACKWARD] ?: 10,
            preservePitch = prefs[Keys.PRESERVE_PITCH] ?: true,
            speed = prefs[Keys.SPEED] ?: 1.0f,
            volume = prefs[Keys.VOLUME] ?: 1.0f,
            repeatMode = runCatching { RepeatMode.valueOf(prefs[Keys.REPEAT_MODE] ?: "NONE") }.getOrElse { RepeatMode.NONE },
            shuffleMode = runCatching { ShuffleMode.valueOf(prefs[Keys.SHUFFLE_MODE] ?: "NONE") }.getOrElse { ShuffleMode.NONE },
            upNextQueue = prefs[Keys.UP_NEXT_QUEUE] ?: true,
            transcodeEnabled = prefs[Keys.TRANSCODE_ENABLED] ?: false,
            transcodeFormat = prefs[Keys.TRANSCODE_FORMAT] ?: "mp3",
            transcodeBitRate = prefs[Keys.TRANSCODE_BITRATE] ?: 320,
            theme = prefs[Keys.THEME] ?: "defaultDark",
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
            privateMode = prefs[Keys.PRIVATE_MODE] ?: false,
            pathReplace = prefs[Keys.PATH_REPLACE] ?: "",
            pathReplaceWith = prefs[Keys.PATH_REPLACE_WITH] ?: "",
            lyricsSource = prefs[Keys.LYRICS_SOURCE] ?: "auto",
            remoteLyricsEnabled = prefs[Keys.REMOTE_LYRICS_ENABLED] ?: true,
            remoteLyricSources = prefs[Keys.REMOTE_LYRIC_SOURCES] ?: setOf("lrclib", "netease"),
        )
    }

    suspend fun update(block: AppSettings.() -> AppSettings) {
        dataStore.edit { prefs ->
            val current = AppSettings(
                resumeOnStart = prefs[Keys.RESUME_ON_START] ?: false,
                autoplay = prefs[Keys.AUTOPLAY] ?: true,
                gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
                crossfadeDuration = prefs[Keys.CROSSFADE_DURATION] ?: 0,
                skipForwardSeconds = prefs[Keys.SKIP_FORWARD] ?: 10,
                skipBackwardSeconds = prefs[Keys.SKIP_BACKWARD] ?: 10,
                preservePitch = prefs[Keys.PRESERVE_PITCH] ?: true,
                speed = prefs[Keys.SPEED] ?: 1.0f,
                volume = prefs[Keys.VOLUME] ?: 1.0f,
                repeatMode = runCatching { RepeatMode.valueOf(prefs[Keys.REPEAT_MODE] ?: "NONE") }.getOrElse { RepeatMode.NONE },
                shuffleMode = runCatching { ShuffleMode.valueOf(prefs[Keys.SHUFFLE_MODE] ?: "NONE") }.getOrElse { ShuffleMode.NONE },
            upNextQueue = prefs[Keys.UP_NEXT_QUEUE] ?: true,
                transcodeEnabled = prefs[Keys.TRANSCODE_ENABLED] ?: false,
                transcodeFormat = prefs[Keys.TRANSCODE_FORMAT] ?: "mp3",
                transcodeBitRate = prefs[Keys.TRANSCODE_BITRATE] ?: 320,
                theme = prefs[Keys.THEME] ?: "defaultDark",
                dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
                privateMode = prefs[Keys.PRIVATE_MODE] ?: false,
                pathReplace = prefs[Keys.PATH_REPLACE] ?: "",
                pathReplaceWith = prefs[Keys.PATH_REPLACE_WITH] ?: "",
                lyricsSource = prefs[Keys.LYRICS_SOURCE] ?: "auto",
                remoteLyricsEnabled = prefs[Keys.REMOTE_LYRICS_ENABLED] ?: true,
                remoteLyricSources = prefs[Keys.REMOTE_LYRIC_SOURCES] ?: setOf("lrclib", "netease"),
            )
            val updated = block(current)
            prefs[Keys.RESUME_ON_START] = updated.resumeOnStart
            prefs[Keys.AUTOPLAY] = updated.autoplay
            prefs[Keys.GAPLESS] = updated.gaplessPlayback
            prefs[Keys.CROSSFADE_DURATION] = updated.crossfadeDuration
            prefs[Keys.SKIP_FORWARD] = updated.skipForwardSeconds
            prefs[Keys.SKIP_BACKWARD] = updated.skipBackwardSeconds
            prefs[Keys.PRESERVE_PITCH] = updated.preservePitch
            prefs[Keys.SPEED] = updated.speed
            prefs[Keys.VOLUME] = updated.volume
            prefs[Keys.REPEAT_MODE] = updated.repeatMode.name
            prefs[Keys.SHUFFLE_MODE] = updated.shuffleMode.name
            prefs[Keys.UP_NEXT_QUEUE] = updated.upNextQueue
            prefs[Keys.TRANSCODE_ENABLED] = updated.transcodeEnabled
            prefs[Keys.TRANSCODE_FORMAT] = updated.transcodeFormat
            prefs[Keys.TRANSCODE_BITRATE] = updated.transcodeBitRate
            prefs[Keys.THEME] = updated.theme
            prefs[Keys.DYNAMIC_COLORS] = updated.dynamicColors
            prefs[Keys.PRIVATE_MODE] = updated.privateMode
            prefs[Keys.PATH_REPLACE] = updated.pathReplace
            prefs[Keys.PATH_REPLACE_WITH] = updated.pathReplaceWith
            prefs[Keys.LYRICS_SOURCE] = updated.lyricsSource
            prefs[Keys.REMOTE_LYRICS_ENABLED] = updated.remoteLyricsEnabled
            prefs[Keys.REMOTE_LYRIC_SOURCES] = updated.remoteLyricSources
        }
    }
}
