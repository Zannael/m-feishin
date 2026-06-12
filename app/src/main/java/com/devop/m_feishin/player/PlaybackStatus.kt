package com.devop.m_feishin.player

/**
 * Explicit, user-facing playback states so the UI can distinguish a user-paused
 * track from network buffering, startup loading, or a stream failure — instead of
 * inferring everything from a single play/pause boolean.
 */
enum class PlaybackStatus {
    /** No media loaded / nothing happening. */
    IDLE,

    /** Track selected, preparing the source and filling the initial buffer. */
    LOADING,

    /** Was playing but ran out of buffered data mid-stream (rebuffering). */
    BUFFERING,

    /** Actively producing audio. */
    PLAYING,

    /** User-initiated pause (ready, has data, intentionally not playing). */
    PAUSED,

    /** Playback failed (network/stream error). */
    ERROR,
}
