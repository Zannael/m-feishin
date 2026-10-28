package com.devop.m_feishin.di

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.devop.m_feishin.diagnostics.PlaybackDiagnostics
import com.devop.m_feishin.player.EstimatedLengthDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/**
 * Provides a persistent, bounded on-disk media cache so already-downloaded audio
 * (full tracks and partial segments) is reused. This makes small backward seeks
 * and replays instant and resilient on flaky networks, instead of re-fetching from
 * the server. Mirrors the desktop client's reliance on streamed-segment reuse.
 */
@UnstableApi
@Module
@InstallIn(SingletonComponent::class)
object MediaCacheModule {

    /** Max bytes kept on disk before LRU eviction. ~512 MB ≈ dozens of tracks. */
    private const val MAX_CACHE_BYTES = 512L * 1024 * 1024

    @Provides
    @Singleton
    fun provideMediaCache(@ApplicationContext context: Context): SimpleCache {
        val cacheDir = File(context.cacheDir, "media")
        val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
        return SimpleCache(cacheDir, evictor, StandaloneDatabaseProvider(context))
    }

    /**
     * Read-write cache data source factory. Reads served from cache when present;
     * misses go upstream over HTTP and are written back. Auth is embedded in the
     * stream URL query string, so no custom headers are required.
     */
    @Provides
    @Singleton
    fun provideCacheDataSourceFactory(
        cache: SimpleCache,
        diagnostics: PlaybackDiagnostics,
    ): CacheDataSource.Factory {
        val upstream = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setTransferListener(diagnostics.httpTransferListener)
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(EstimatedLengthDataSource.Factory(upstream))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}
