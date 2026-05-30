package com.devop.m_feishin.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.devop.m_feishin.domain.model.ServerListItem
import com.devop.m_feishin.domain.model.ServerType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

@Singleton
class AuthPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.authDataStore
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val CURRENT_SERVER_ID = stringPreferencesKey("current_server_id")
        val SERVER_LIST = stringPreferencesKey("server_list")
        val CREDENTIAL = stringPreferencesKey("credential")
        val ND_CREDENTIAL = stringPreferencesKey("nd_credential")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val currentServer: Flow<ServerListItem?> = dataStore.data.map { prefs ->
        val id = prefs[Keys.CURRENT_SERVER_ID] ?: return@map null
        val listJson = prefs[Keys.SERVER_LIST] ?: return@map null
        val list = runCatching {
            json.decodeFromString<List<ServerListItem>>(listJson)
        }.getOrElse { emptyList() }
        list.find { it.id == id }
    }

    val serverList: Flow<List<ServerListItem>> = dataStore.data.map { prefs ->
        val listJson = prefs[Keys.SERVER_LIST] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<ServerListItem>>(listJson) }.getOrElse { emptyList() }
    }

    val credential: Flow<String?> = dataStore.data.map { it[Keys.CREDENTIAL] }
    val ndCredential: Flow<String?> = dataStore.data.map { it[Keys.ND_CREDENTIAL] }

    val deviceId: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.DEVICE_ID] ?: UUID.randomUUID().toString()
    }

    suspend fun setCurrentServer(server: ServerListItem, credential: String, ndCredential: String? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_SERVER_ID] = server.id
            prefs[Keys.CREDENTIAL] = credential
            if (ndCredential != null) prefs[Keys.ND_CREDENTIAL] = ndCredential
            else prefs.remove(Keys.ND_CREDENTIAL)

            // Add to server list if not present
            val listJson = prefs[Keys.SERVER_LIST] ?: "[]"
            val list = runCatching {
                json.decodeFromString<List<ServerListItem>>(listJson).toMutableList()
            }.getOrElse { mutableListOf() }
            val existing = list.indexOfFirst { it.id == server.id }
            if (existing >= 0) list[existing] = server else list.add(server)
            prefs[Keys.SERVER_LIST] = json.encodeToString(list)

            if (!prefs.contains(Keys.DEVICE_ID)) {
                prefs[Keys.DEVICE_ID] = UUID.randomUUID().toString()
            }
        }
    }

    suspend fun addServer(server: ServerListItem) {
        dataStore.edit { prefs ->
            val listJson = prefs[Keys.SERVER_LIST] ?: "[]"
            val list = runCatching {
                json.decodeFromString<List<ServerListItem>>(listJson).toMutableList()
            }.getOrElse { mutableListOf() }
            val existing = list.indexOfFirst { it.id == server.id }
            if (existing >= 0) list[existing] = server else list.add(server)
            prefs[Keys.SERVER_LIST] = json.encodeToString(list)
        }
    }

    suspend fun removeServer(id: String) {
        dataStore.edit { prefs ->
            val listJson = prefs[Keys.SERVER_LIST] ?: "[]"
            val list = runCatching {
                json.decodeFromString<List<ServerListItem>>(listJson).toMutableList()
            }.getOrElse { mutableListOf() }
            list.removeAll { it.id == id }
            prefs[Keys.SERVER_LIST] = json.encodeToString(list)
            if (prefs[Keys.CURRENT_SERVER_ID] == id) {
                prefs.remove(Keys.CURRENT_SERVER_ID)
                prefs.remove(Keys.CREDENTIAL)
            }
        }
    }

    suspend fun clearCurrentServer() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CURRENT_SERVER_ID)
            prefs.remove(Keys.CREDENTIAL)
            prefs.remove(Keys.ND_CREDENTIAL)
        }
    }

    suspend fun updateMusicFolderId(musicFolderId: List<String>?) {
        dataStore.edit { prefs ->
            val id = prefs[Keys.CURRENT_SERVER_ID] ?: return@edit
            val listJson = prefs[Keys.SERVER_LIST] ?: return@edit
            val list = runCatching {
                json.decodeFromString<List<ServerListItem>>(listJson).toMutableList()
            }.getOrElse { return@edit }
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) {
                list[idx] = list[idx].copy(musicFolderId = musicFolderId)
                prefs[Keys.SERVER_LIST] = json.encodeToString(list)
            }
        }
    }
}
