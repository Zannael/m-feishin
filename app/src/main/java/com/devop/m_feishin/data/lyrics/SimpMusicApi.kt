package com.devop.m_feishin.data.lyrics

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class SimpMusicLyric(
    val id: String = "",
    val videoId: String = "",
    val songTitle: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val durationSeconds: Double? = null,
    val plainLyric: String? = null,
    val syncedLyrics: String? = null,
    val richSyncLyrics: String? = null,
)

@Serializable
data class SimpMusicResponse(
    val success: Boolean = false,
    val data: List<SimpMusicLyric> = emptyList(),
)

interface SimpMusicApi {
    @GET("v1/search")
    suspend fun search(@Query("q") q: String): SimpMusicResponse

    @GET("v1/{id}")
    suspend fun getById(@Path("id") id: String): SimpMusicResponse
}

class SimpMusicProvider(private val api: SimpMusicApi) : RemoteLyricProvider {
    override val source = LyricSource.SIMPMUSIC

    override suspend fun search(query: LyricSearchQuery): List<RemoteLyricSearchResult> {
        val name = query.name.trim()
        if (name.isEmpty()) return emptyList()
        val response = runCatching { api.search(name) }.getOrElse { return emptyList() }
        return response.data.map { song ->
            RemoteLyricSearchResult(
                source = LyricSource.SIMPMUSIC,
                id = song.videoId.ifBlank { song.id },
                name = song.songTitle,
                artist = song.artistName,
                isSynced = !song.syncedLyrics.isNullOrBlank(),
                score = 1.0,
            )
        }
    }

    override suspend fun fetchLyrics(id: String): String? {
        val response = runCatching { api.getById(id) }.getOrElse { return null }
        val first = response.data.firstOrNull() ?: return null
        return first.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: first.plainLyric?.takeIf { it.isNotBlank() }
    }
}
