package com.labix

import com.labix.navirom.data.cache.DownloadWorkLimiter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadWorkLimiterTest {
    @Test
    fun limitsConcurrentWorkToTwo() = runTest {
        val limiter = DownloadWorkLimiter(maxConcurrent = 2)
        var active = 0
        var maxActive = 0

        val jobs = List(5) {
            async {
                limiter.run {
                    active++
                    maxActive = maxOf(maxActive, active)
                    kotlinx.coroutines.delay(1_000)
                    active--
                }
            }
        }

        advanceUntilIdle()
        jobs.forEach { it.await() }

        assertEquals(2, maxActive)
        assertEquals(0, active)
    }

    @Test
    fun releasesPermitAfterCompletionOrCancellation() = runTest {
        val limiter = DownloadWorkLimiter(maxConcurrent = 1)
        var ranAfterCompletion = false
        limiter.run { }
        limiter.run { ranAfterCompletion = true }
        assertTrue(ranAfterCompletion)

        val entered = CompletableDeferred<Unit>()
        val cancelledWork = launch {
            limiter.run {
                entered.complete(Unit)
                awaitCancellation()
            }
        }
        runCurrent()
        assertTrue(entered.isCompleted)
        cancelledWork.cancelAndJoin()

        var ranAfterCancellation = false
        limiter.run { ranAfterCancellation = true }
        assertTrue(ranAfterCancellation)
    }
}
