package com.labix.navirom.player

internal object PlaybackTickerPolicy {
    fun intervalMillis(
        syncActive: Boolean,
        primaryPlaying: Boolean,
        secondaryPlaying: Boolean
    ): Long = if (syncActive && primaryPlaying && secondaryPlaying) 100L else 500L
}
