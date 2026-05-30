package com.devop.m_feishin.data.lyrics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class LrcLibSearchEntry(
    val id: Long,
    @SerialName("trackName") val trackName: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("artistName") val artistName: String? = null,
    @SerialName("albumName") val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

interface LrcLibApi {
    @GET("api/search")
    suspend fun search(@Query("q") q: String): List<LrcLibSearchEntry>

    @GET("api/get/{id}")
    suspend fun getById(@Path("id") id: String): LrcLibSearchEntry
}

class LrcLibProvider(private val api: LrcLibApi) : RemoteLyricProvider {
    override val source = LyricSource.LRCLIB

    override suspend fun search(query: LyricSearchQuery): List<RemoteLyricSearchResult> {
        val name = query.name.trim()
        val artist = query.artist?.trim().orEmpty()
        if (name.isEmpty() && artist.isEmpty()) return emptyList()
        val q = listOf(name, artist).filter { it.isNotEmpty() }.joinToString(" ")
        val raw = runCatching { api.search(q) }.getOrElse { return emptyList() }
        return raw.map { entry ->
            RemoteLyricSearchResult(
                source = LyricSource.LRCLIB,
                id = entry.id.toString(),
                name = entry.trackName ?: entry.name.orEmpty(),
                artist = entry.artistName.orEmpty(),
                isSynced = !entry.syncedLyrics.isNullOrBlank(),
                score = 1.0,
            )
        }
    }

    override suspend fun fetchLyrics(id: String): String? {
        val entry = runCatching { api.getById(id) }.getOrElse { return null }
        return entry.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: entry.plainLyrics?.takeIf { it.isNotBlank() }
    }
}
