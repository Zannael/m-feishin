package com.devop.m_feishin.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

private const val SEARCH_URL = "https://genius.com/api/search/song"
private const val MAX_LYRICS_HTML_BYTES = 2 * 1024 * 1024

private val excludeAttrPattern = Regex(
    """<[^>]+data-exclude-from-selection="true"[^>]*>.*?</[^>]+>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val lyricsContainerPattern = Regex(
    """<div[^>]+data-lyrics-container="true"[^>]*>(.*?)</div>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val tagPattern = Regex("<[^>]+>")
private val brPattern = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

class GeniusProvider(
    private val httpClient: OkHttpClient,
    private val json: Json,
) : RemoteLyricProvider {
    override val source = LyricSource.GENIUS

    override suspend fun search(query: LyricSearchQuery): List<RemoteLyricSearchResult> =
        withContext(Dispatchers.IO) {
            val terms = listOfNotNull(query.artist?.trim(), query.name.trim()).filter { it.isNotEmpty() }
            if (terms.isEmpty()) return@withContext emptyList()
            val url = SEARCH_URL.toHttpUrl().newBuilder()
                .addQueryParameter("per_page", "5")
                .addQueryParameter("q", terms.joinToString(" "))
                .build()
            val body = runCatching {
                httpClient.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList<RemoteLyricSearchResult>()
                    resp.body?.string()
                }
            }.getOrNull() ?: return@withContext emptyList()
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                ?: return@withContext emptyList()
            val hits = root["response"]?.jsonObject
                ?.get("sections")?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("hits")?.jsonArray
                ?: return@withContext emptyList()
            hits.mapNotNull { hit ->
                val result = hit.jsonObject["result"]?.jsonObject ?: return@mapNotNull null
                val url2 = result["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val title = result["title"]?.jsonPrimitive?.content ?: ""
                val artistNames = result["artist_names"]?.jsonPrimitive?.content ?: ""
                RemoteLyricSearchResult(
                    source = LyricSource.GENIUS,
                    id = url2,
                    name = title,
                    artist = artistNames,
                    isSynced = false,
                    score = 1.0,
                )
            }
        }

    override suspend fun fetchLyrics(id: String): String? = withContext(Dispatchers.IO) {
        val html = runCatching {
            httpClient.newCall(Request.Builder().url(id).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.readBoundedUtf8(MAX_LYRICS_HTML_BYTES)
            }
        }.getOrNull() ?: return@withContext null
        val withNewlines = brPattern.replace(html, "\n")
        val matches = lyricsContainerPattern.findAll(withNewlines)
            .map { it.groupValues[1] }
            .map { excludeAttrPattern.replace(it, "") }
            .map { tagPattern.replace(it, "") }
            .map {
                it.replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&#x27;", "'")
                    .replace("&quot;", "\"")
            }
            .toList()
        if (matches.isEmpty()) null else matches.joinToString("\n").trim().takeIf { it.isNotBlank() }
    }
}

private fun ResponseBody.readBoundedUtf8(maxBytes: Int): String? {
    if (contentLength() > maxBytes) return null
    byteStream().use { input ->
        val bytes = ByteArray(maxBytes + 1)
        var offset = 0
        while (offset <= maxBytes) {
            val read = input.read(bytes, offset, maxBytes + 1 - offset)
            if (read < 0) break
            offset += read
        }
        return if (offset > maxBytes) null else bytes.decodeToString(0, offset)
    }
}
