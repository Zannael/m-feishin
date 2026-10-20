package com.devop.m_feishin.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.devop.m_feishin.domain.model.QueueSong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.queueDataStore: DataStore<Preferences> by preferencesDataStore(name = "queue_state")

data class PersistedQueue(
    val songs: List<QueueSong> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val upNext: List<String> = emptyList(),
)

@Singleton
class QueuePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val dataStore = context.queueDataStore

    private object Keys {
        val QUEUE_JSON = stringPreferencesKey("queue_json")
        val CURRENT_INDEX = intPreferencesKey("current_index")
        val POSITION_MS = longPreferencesKey("position_ms")
        val UP_NEXT_JSON = stringPreferencesKey("up_next_json")
    }

    val state: Flow<PersistedQueue> = dataStore.data.map { prefs ->
        val queueJson = prefs[Keys.QUEUE_JSON]
        val songs = if (queueJson.isNullOrBlank()) emptyList()
        else runCatching {
            json.decodeFromString<List<QueueSong>>(queueJson)
        }.getOrElse { emptyList() }
        PersistedQueue(
            songs = songs,
            currentIndex = prefs[Keys.CURRENT_INDEX] ?: 0,
            positionMs = prefs[Keys.POSITION_MS] ?: 0L,
            upNext = prefs[Keys.UP_NEXT_JSON]?.takeIf { it.isNotBlank() }
                ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
                ?: emptyList(),
        )
    }

    /** Returns the encoded queue length in chars (for diagnostics). */
    suspend fun saveQueueContent(queue: List<QueueSong>, currentIndex: Int, upNext: List<String>): Int {
        var chars = 0
        dataStore.edit { prefs ->
            val queueJson = if (queue.isEmpty()) "" else json.encodeToString(queue)
            chars = queueJson.length
            prefs[Keys.QUEUE_JSON] = queueJson
            prefs[Keys.CURRENT_INDEX] = currentIndex
            prefs[Keys.UP_NEXT_JSON] = if (upNext.isEmpty()) "" else json.encodeToString(upNext)
        }
        return chars
    }

    suspend fun savePlaybackPosition(currentIndex: Int, positionMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_INDEX] = currentIndex
            prefs[Keys.POSITION_MS] = positionMs
        }
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            prefs[Keys.QUEUE_JSON] = ""
            prefs[Keys.UP_NEXT_JSON] = ""
            prefs[Keys.CURRENT_INDEX] = 0
            prefs[Keys.POSITION_MS] = 0L
        }
    }
}
