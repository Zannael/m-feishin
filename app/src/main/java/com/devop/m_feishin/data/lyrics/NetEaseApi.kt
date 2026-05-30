package com.devop.m_feishin.data.lyrics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

@Serializable
data class NetEaseSearchResponse(
    val code: Int = 0,
    val result: NetEaseSearchResult? = null,
)

@Serializable
data class NetEaseSearchResult(
    val songCount: Int = 0,
    val songs: List<NetEaseSong> = emptyList(),
)

@Serializable
data class NetEaseSong(
    val id: Long,
    val name: String = "",
    val artists: List<NetEaseArtist> = emptyList(),
)

@Serializable
data class NetEaseArtist(
    val id: Long = 0,
    val name: String = "",
)

@Serializable
data class NetEaseLyricResponse(
    val lrc: NetEaseLyricBody? = null,
    val tlyric: NetEaseLyricBody? = null,
)

@Serializable
data class NetEaseLyricBody(
    @SerialName("lyric") val lyric: String? = null,
)

interface NetEaseApi {
    @GET("api/search/get")
    suspend fun search(
        @Query("s") s: String,
        @Query("type") type: String = "1",
        @Query("limit") limit: Int = 5,
        @Query("offset") offset: Int = 0,
    ): NetEaseSearchResponse

    @GET("api/song/lyric")
    suspend fun getLyric(
        @Query("id") id: String,
        @Query("lv") lv: String = "-1",
        @Query("kv") kv: String = "-1",
        @Query("tv") tv: String = "-1",
    ): NetEaseLyricResponse
}

class NetEaseProvider(private val api: NetEaseApi) : RemoteLyricProvider {
    override val source = LyricSource.NETEASE

    override suspend fun search(query: LyricSearchQuery): List<RemoteLyricSearchResult> {
        val terms = listOfNotNull(query.artist?.trim(), query.name.trim()).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        val response = runCatching { api.search(terms.joinToString(" ")) }.getOrElse { return emptyList() }
        return response.result?.songs.orEmpty().map { song ->
            RemoteLyricSearchResult(
                source = LyricSource.NETEASE,
                id = song.id.toString(),
                name = song.name,
                artist = song.artists.joinToString(", ") { it.name },
                isSynced = null,
                score = 1.0,
            )
        }
    }

    override suspend fun fetchLyrics(id: String): String? {
        val response = runCatching { api.getLyric(id) }.getOrElse { return null }
        return response.lrc?.lyric?.takeIf { it.isNotBlank() }
    }
}
