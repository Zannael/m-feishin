package com.devop.m_feishin.data.lyrics

enum class LyricSource(val key: String, val displayName: String) {
    LRCLIB("lrclib", "lrclib.net"),
    NETEASE("netease", "NetEase"),
    GENIUS("genius", "Genius"),
    SIMPMUSIC("simpmusic", "SimpMusic");

    companion object {
        fun fromKey(key: String): LyricSource? = entries.firstOrNull { it.key == key }
    }
}

data class LyricSearchQuery(
    val name: String,
    val artist: String?,
    val album: String?,
    val durationSeconds: Double?,
)

data class RemoteLyricSearchResult(
    val source: LyricSource,
    val id: String,
    val name: String,
    val artist: String,
    val isSynced: Boolean?,
    val score: Double,
)

data class RemoteLyricsResult(
    val source: LyricSource,
    val artist: String,
    val name: String,
    val rawLyrics: String,
)
