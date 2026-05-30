package com.devop.m_feishin.data.lyrics

interface RemoteLyricProvider {
    val source: LyricSource
    suspend fun search(query: LyricSearchQuery): List<RemoteLyricSearchResult>
    suspend fun fetchLyrics(id: String): String?
}
