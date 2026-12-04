package com.labix

import com.labix.navirom.player.PlaybackTickerPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTickerPolicyTest {
    @Test
    fun normalPlaybackUsesReducedCadence() {
        assertEquals(500L, PlaybackTickerPolicy.intervalMillis(syncActive = false, primaryPlaying = true, secondaryPlaying = false))
    }

    @Test
    fun activeDualDeckSyncUsesFastCadence() {
        assertEquals(100L, PlaybackTickerPolicy.intervalMillis(syncActive = true, primaryPlaying = true, secondaryPlaying = true))
    }

    @Test
    fun syncCadenceRequiresBothDecksPlaying() {
        assertEquals(500L, PlaybackTickerPolicy.intervalMillis(syncActive = true, primaryPlaying = true, secondaryPlaying = false))
        assertEquals(500L, PlaybackTickerPolicy.intervalMillis(syncActive = true, primaryPlaying = false, secondaryPlaying = true))
    }

    @Test
    fun inactiveSyncUsesNormalCadence() {
        assertEquals(500L, PlaybackTickerPolicy.intervalMillis(syncActive = false, primaryPlaying = false, secondaryPlaying = false))
    }
}
