package com.devop.m_feishin.player

import android.os.SystemClock
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator

/**
 * A [LoadControl] that delegates buffer/allocator policy to a [DefaultLoadControl] but
 * caps how far ahead playback buffers at a **runtime-mutable** target. ExoPlayer fixes
 * buffer durations at construction, so this wrapper is how we adapt buffering — and, by
 * extension, how aggressively the next queued track is prefetched — to live conditions
 * (network type, bandwidth, battery, recent rebuffering).
 *
 * The same target governs prefetch: the next playlist item only preloads while total
 * buffered duration sits below [targetBufferDurationUs], so a smaller target on cellular
 * or low battery naturally throttles prefetch and data use.
 */
@UnstableApi
class AdaptiveLoadControl(
    private val delegate: DefaultLoadControl,
) : LoadControl {

    /**
     * Maximum duration to buffer ahead before pausing loading. Updated from the playback
     * thread's monitor. Kept between [MIN_TARGET_US] (a stall-protection floor that is
     * always honoured) and the delegate's own max.
     */
    @Volatile
    var targetBufferDurationUs: Long = DEFAULT_TARGET_US

    @Volatile
    private var lastRebufferRealtimeMs: Long = 0L

    /** True if a rebuffer (mid-stream stall) was observed within [windowMs]. */
    fun rebufferedWithinMs(windowMs: Long): Boolean {
        val last = lastRebufferRealtimeMs
        return last != 0L && SystemClock.elapsedRealtime() - last <= windowMs
    }

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        if (parameters.lastRebufferRealtimeMs != 0L) {
            lastRebufferRealtimeMs = parameters.lastRebufferRealtimeMs
        }
        val buffered = parameters.bufferedDurationUs
        // Always keep a floor of buffered audio, and never stop loading while actively
        // rebuffering — both protect against stalls regardless of the dynamic cap.
        if (parameters.rebuffering || buffered < MIN_TARGET_US) return true
        // Dynamic cap: stop fetching (and stop prefetching the next track) once satisfied.
        if (buffered >= targetBufferDurationUs) return false
        return delegate.shouldContinueLoading(parameters)
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        delegate.shouldStartPlayback(parameters)

    override fun shouldContinuePreloading(
        timeline: Timeline,
        mediaPeriodId: MediaSource.MediaPeriodId,
        bufferedDurationUs: Long,
    ): Boolean = delegate.shouldContinuePreloading(timeline, mediaPeriodId, bufferedDurationUs)

    override fun onPrepared(playerId: PlayerId) = delegate.onPrepared(playerId)

    override fun onStopped(playerId: PlayerId) = delegate.onStopped(playerId)

    override fun onReleased(playerId: PlayerId) = delegate.onReleased(playerId)

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<out ExoTrackSelection>,
    ) = delegate.onTracksSelected(parameters, trackGroups, trackSelections)

    override fun getAllocator(): Allocator = delegate.allocator

    override fun getBackBufferDurationUs(playerId: PlayerId): Long =
        delegate.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        delegate.retainBackBufferFromKeyframe(playerId)

    companion object {
        const val MIN_TARGET_US = 20_000_000L          // 20s stall-protection floor
        const val DEFAULT_TARGET_US = 90_000_000L       // 90s default ahead
    }
}
