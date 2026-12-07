package com.labix

import com.labix.navirom.player.PlaybackFailureKind
import com.labix.navirom.player.PlaybackFailurePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackFailurePolicyTest {

    @Test
    fun ioAndTimeoutErrorsAreTransient() {
        assertEquals(PlaybackFailureKind.TRANSIENT, PlaybackFailurePolicy.classify(1, -1004))
        assertEquals(PlaybackFailureKind.TRANSIENT, PlaybackFailurePolicy.classify(1, -110))
        assertEquals(PlaybackFailureKind.TRANSIENT, PlaybackFailurePolicy.classify(100, 0))
    }

    @Test
    fun decodeErrorsAreFatal() {
        assertEquals(PlaybackFailureKind.FATAL, PlaybackFailurePolicy.classify(1, -1007))
        assertEquals(PlaybackFailureKind.FATAL, PlaybackFailurePolicy.classify(1, -1010))
    }

    @Test
    fun invalidOperationIsIgnored() {
        assertEquals(PlaybackFailureKind.IGNORED, PlaybackFailurePolicy.classify(-38, 0))
        assertEquals(PlaybackFailureKind.IGNORED, PlaybackFailurePolicy.classify(1, -38))
    }

    @Test
    fun retryBackoffGrowsThenCaps() {
        assertEquals(500L, PlaybackFailurePolicy.retryDelayMs(1))
        assertEquals(2_000L, PlaybackFailurePolicy.retryDelayMs(2))
        assertEquals(5_000L, PlaybackFailurePolicy.retryDelayMs(3))
        assertEquals(5_000L, PlaybackFailurePolicy.retryDelayMs(9))
    }

    @Test
    fun stopsRetryingAfterMaxRetries() {
        assertTrue(PlaybackFailurePolicy.hasAttemptsLeft(0))
        assertTrue(PlaybackFailurePolicy.hasAttemptsLeft(2))
        assertFalse(PlaybackFailurePolicy.hasAttemptsLeft(3))
        assertFalse(PlaybackFailurePolicy.shouldTryOtherHost(2))
        assertTrue(PlaybackFailurePolicy.shouldTryOtherHost(3))
    }

    @Test
    fun stallEscalatesFromBufferingToFailure() {
        assertEquals(PlaybackFailurePolicy.StallState.HEALTHY, PlaybackFailurePolicy.stallState(0))
        assertEquals(PlaybackFailurePolicy.StallState.HEALTHY, PlaybackFailurePolicy.stallState(3_999))
        assertEquals(PlaybackFailurePolicy.StallState.BUFFERING, PlaybackFailurePolicy.stallState(4_000))
        assertEquals(PlaybackFailurePolicy.StallState.BUFFERING, PlaybackFailurePolicy.stallState(14_999))
        assertEquals(PlaybackFailurePolicy.StallState.FAILED, PlaybackFailurePolicy.stallState(15_000))
    }
}
