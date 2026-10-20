package com.devop.m_feishin.data.api.controller

import com.devop.m_feishin.data.api.jellyfin.JellyfinApi
import com.devop.m_feishin.data.api.jellyfin.JellyfinRepository
import com.devop.m_feishin.data.api.navidrome.NavidromeRepository
import com.devop.m_feishin.data.api.subsonic.SubsonicApi
import com.devop.m_feishin.data.api.subsonic.SubsonicRepository
import com.devop.m_feishin.data.datastore.AuthPreferences
import com.devop.m_feishin.domain.model.*
import com.devop.m_feishin.domain.repository.MusicRepository
import kotlinx.coroutines.flow.first
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiController @Inject constructor(
    private val authPreferences: AuthPreferences,
    private val okHttpClient: OkHttpClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
    private val retrofitByBaseUrl = ConcurrentHashMap<String, Retrofit>()
    private val repositoryByServer = ConcurrentHashMap<RepositoryKey, MusicRepository>()

    private fun buildRetrofit(baseUrl: String): Retrofit {
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return retrofitByBaseUrl.getOrPut(url) {
            Retrofit.Builder()
                .baseUrl(url)
                .client(okHttpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
        }
    }

    suspend fun getRepository(): MusicRepository {
        val server = authPreferences.currentServer.first()
            ?: throw IllegalStateException("No server selected")
        val credential = authPreferences.credential.first() ?: ""
        val repository = buildRepository(server, credential)
        val selectedMusicFolderId = server.musicFolderId?.firstOrNull()
        return withMusicFolderScope(repository, selectedMusicFolderId)
    }

    fun buildRepository(server: ServerListItem, credential: String): MusicRepository {
        val key = RepositoryKey(server.id, server.url, server.type, server.username, server.userId, credential)
        return repositoryByServer.getOrPut(key) {
            when (server.type) {
                ServerType.SUBSONIC, ServerType.NAVIDROME -> {
                    val api = buildRetrofit(server.url).create(SubsonicApi::class.java)
                    if (server.type == ServerType.NAVIDROME) {
                        NavidromeRepository(api, server.url, server.username, credential, server.id)
                    } else {
                        SubsonicRepository(api, server.url, server.username, credential, server.id)
                    }
                }
                ServerType.JELLYFIN -> {
                    val api = buildRetrofit(server.url).create(JellyfinApi::class.java)
                    JellyfinRepository(api, server.url, server.userId ?: "", credential, server.id)
                }
            }
        }
    }

    private data class RepositoryKey(
        val id: String,
        val url: String,
        val type: ServerType,
        val username: String,
        val userId: String?,
        val credential: String,
    )

    private fun withMusicFolderScope(
        repository: MusicRepository,
        musicFolderId: String?,
    ): MusicRepository {
        if (musicFolderId.isNullOrBlank()) {
            return repository
        }

        val scopedMusicFolderId = musicFolderId

        return object : MusicRepository by repository {
            override suspend fun getAlbumList(query: AlbumListQuery): BasePaginatedResponse<List<Album>> {
                return repository.getAlbumList(query.copy(musicFolderId = query.musicFolderId ?: musicFolderId))
            }

            override suspend fun getArtistList(query: ArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
                return repository.getArtistList(query.copy(musicFolderId = query.musicFolderId ?: musicFolderId))
            }

            override suspend fun getAlbumArtistList(query: AlbumArtistListQuery): BasePaginatedResponse<List<AlbumArtist>> {
                return repository.getAlbumArtistList(query.copy(musicFolderId = query.musicFolderId ?: musicFolderId))
            }

            override suspend fun getSongList(query: SongListQuery): BasePaginatedResponse<List<Song>> {
                return repository.getSongList(query.copy(musicFolderId = query.musicFolderId ?: musicFolderId))
            }

            override suspend fun getRandomSongs(limit: Int, musicFolderId: String?): List<Song> {
                return repository.getRandomSongs(limit, musicFolderId ?: scopedMusicFolderId)
            }

            override suspend fun getFolder(id: String, musicFolderId: String?): Folder {
                return repository.getFolder(id, musicFolderId ?: scopedMusicFolderId)
            }

            override suspend fun getGenreList(query: GenreListQuery): BasePaginatedResponse<List<Genre>> {
                return repository.getGenreList(query.copy(musicFolderId = query.musicFolderId ?: musicFolderId))
            }
        }
    }
}
