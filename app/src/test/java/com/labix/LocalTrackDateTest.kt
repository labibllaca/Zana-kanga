package com.labix

import com.labix.navirom.data.local.resolveDateAddedSeconds
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalTrackDateTest {
    @Test
    fun usesMediaStoreDateWhenPresent() {
        assertEquals(1_700_000_000L, resolveDateAddedSeconds(1_700_000_000L, 1L))
    }

    @Test
    fun fallsBackToFileModifiedTimeInSeconds() {
        assertEquals(1_700_000_000L, resolveDateAddedSeconds(0L, 1_700_000_000_123L))
    }

    @Test
    fun keepsUnknownDatesAtZero() {
        assertEquals(0L, resolveDateAddedSeconds(0L, 0L))
    }
}
