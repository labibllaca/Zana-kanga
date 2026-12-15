package com.labix

import com.labix.navirom.player.NfcStopTimer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NfcStopTimerTest {
    @Test
    fun `expires once after the duration`() = runTest {
        var expiries = 0
        val timer = NfcStopTimer(backgroundScope, onExpire = { expiries++ })

        timer.start(1)
        advanceTimeBy(59_000)
        assertEquals(0, expiries)

        advanceTimeBy(2_000)
        assertEquals(1, expiries)
        assertFalse(timer.isRunning)

        advanceTimeBy(120_000)
        assertEquals(1, expiries)
    }

    @Test
    fun `restart replaces the previous countdown`() = runTest {
        var expiries = 0
        val timer = NfcStopTimer(backgroundScope, onExpire = { expiries++ })

        timer.start(1)
        advanceTimeBy(30_000)
        timer.start(1)
        advanceTimeBy(45_000)
        assertEquals(0, expiries)

        advanceTimeBy(16_000)
        assertEquals(1, expiries)
    }

    @Test
    fun `stop cancels without expiring`() = runTest {
        var expiries = 0
        val timer = NfcStopTimer(backgroundScope, onExpire = { expiries++ })

        timer.start(1)
        advanceTimeBy(10_000)
        assertTrue(timer.isRunning)
        timer.stop()
        advanceTimeBy(120_000)

        assertEquals(0, expiries)
        assertFalse(timer.isRunning)
    }

    @Test
    fun `ticks report remaining seconds`() = runTest {
        val ticks = mutableListOf<Long>()
        val timer = NfcStopTimer(
            backgroundScope,
            onTick = { ticks += it },
            onExpire = {}
        )

        timer.start(minutes = 1)
        advanceTimeBy(5_100)

        assertTrue(ticks.isNotEmpty())
        assertEquals(59L, ticks.first())
    }
}
