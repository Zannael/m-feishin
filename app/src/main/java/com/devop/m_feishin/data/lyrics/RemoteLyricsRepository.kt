package com.devop.m_feishin.data.lyrics

import android.util.Log
import com.devop.m_feishin.data.datastore.SettingsPreferences
import com.devop.m_feishin.domain.model.LyricLine
import com.devop.m_feishin.domain.model.Lyrics
import com.devop.m_feishin.domain.model.Song
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "M-RemoteLyrics"
private const val MATCH_THRESHOLD = 0.55

private val lrcLinePattern = Regex("""\[(\d{2,}):(\d{2})(?:\.(\d{2,3}))?](.*)""")

@Singleton
class RemoteLyricsRepository @Inject constructor(
    private val providers: Map<LyricSource, @JvmSuppressWildcards RemoteLyricProvider>,
    private val settingsPreferences: SettingsPreferences,
) {
    suspend fun fetch(song: Song): Lyrics? {
        val settings = settingsPreferences.settings.first()
        if (!settings.remoteLyricsEnabled) {
            Log.d(TAG, "remoteLyricsEnabled=false, skipping")
            return null
        }
        val sources = settings.remoteLyricSources
            .mapNotNull { LyricSource.fromKey(it) }
            .mapNotNull { providers[it] }
        Log.d(TAG, "active sources: ${sources.map { it.source }}; available providers: ${providers.keys}")
        if (sources.isEmpty()) {
            Log.w(TAG, "no active providers (settings.remoteLyricSources=${settings.remoteLyricSources})")
            return null
        }

        val query = LyricSearchQuery(
            name = song.name,
            artist = song.artists.firstOrNull()?.name ?: song.artistName.takeIf { it.isNotBlank() }
                ?: song.albumArtistName.takeIf { it.isNotBlank() },
            album = song.album,
            durationSeconds = song.duration.toDouble(),
        )
        Log.d(TAG, "query: name='${query.name}', artist='${query.artist}', album='${query.album}', duration=${query.durationSeconds}")

        val allResults: List<RemoteLyricSearchResult> = coroutineScope {
            sources.map { provider ->
                async {
                    val r = runCatching { provider.search(query) }
                        .onFailure { Log.e(TAG, "${provider.source} search threw", it) }
                        .getOrElse { emptyList() }
                    Log.d(TAG, "${provider.source} returned ${r.size} results")
                    r
                }
            }.flatMap { it.await() }
        }
        if (allResults.isEmpty()) {
            Log.w(TAG, "all providers returned 0 results")
            return null
        }
        val ranked = rankResults(allResults, query)
        ranked.take(5).forEachIndexed { i, r ->
            Log.d(TAG, "rank #$i: source=${r.source}, score=${"%.3f".format(r.score)}, isSynced=${r.isSynced}, name='${r.name}', artist='${r.artist}'")
        }
        val best = ranked.firstOrNull() ?: return null
        if (best.score > MATCH_THRESHOLD) {
            Log.w(TAG, "best score ${"%.3f".format(best.score)} > threshold $MATCH_THRESHOLD, rejecting")
            return null
        }
        val provider = providers[best.source] ?: run {
            Log.e(TAG, "no provider for source ${best.source}")
            return null
        }
        Log.d(TAG, "fetching lyrics from ${best.source} id=${best.id}")
        val raw = runCatching { provider.fetchLyrics(best.id) }
            .onFailure { Log.e(TAG, "${best.source} fetchLyrics threw", it) }
            .getOrNull()
        if (raw.isNullOrBlank()) {
            Log.w(TAG, "${best.source} fetchLyrics returned null/blank")
            return null
        }
        val parsed = parseLyrics(raw)
        Log.d(TAG, "parsed lyrics: synced=${parsed.synced?.size ?: 0}, plainLen=${parsed.plain?.length ?: 0}")
        return parsed
    }
}

internal fun parseLyrics(raw: String): Lyrics {
    val synced = mutableListOf<LyricLine>()
    var hasTimestamps = false
    raw.lineSequence().forEach { line ->
        val match = lrcLinePattern.find(line) ?: return@forEach
        hasTimestamps = true
        val (minStr, secStr, msStr, text) = match.destructured
        val minutes = minStr.toLongOrNull() ?: return@forEach
        val seconds = secStr.toLongOrNull() ?: return@forEach
        val ms = when {
            msStr.isEmpty() -> 0L
            msStr.length == 3 -> msStr.toLongOrNull() ?: 0L
            else -> (msStr.toLongOrNull() ?: 0L) * 10
        }
        val timestamp = (minutes * 60 + seconds) * 1000 + ms
        synced.add(LyricLine(timestamp = timestamp, text = text.trim()))
    }
    return if (hasTimestamps && synced.isNotEmpty()) {
        Lyrics(plain = null, synced = synced)
    } else {
        Lyrics(plain = raw.trim(), synced = null)
    }
}
