package com.labix

import com.labix.navirom.data.cache.DownloadProgressPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadProgressPolicyTest {
    @Test
    fun coalescesSmallReadsAndPublishesAtByteThreshold() {
        assertFalse(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 262_143L,
                totalBytes = 1_000_000L,
                lastPublishedBytes = 0L,
                nowMs = 100L,
                lastPublishedAtMs = 0L
            )
        )
        assertTrue(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 262_144L,
                totalBytes = 1_000_000L,
                lastPublishedBytes = 0L,
                nowMs = 100L,
                lastPublishedAtMs = 0L
            )
        )
    }

    @Test
    fun publishesByTimeForUnknownLength() {
        assertFalse(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 8_192L,
                totalBytes = -1L,
                lastPublishedBytes = 0L,
                nowMs = 249L,
                lastPublishedAtMs = 0L
            )
        )
        assertTrue(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 8_192L,
                totalBytes = -1L,
                lastPublishedBytes = 0L,
                nowMs = 250L,
                lastPublishedAtMs = 0L
            )
        )
    }

    @Test
    fun publishesByTimeForSlowKnownLength() {
        assertTrue(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 8_192L,
                totalBytes = 1_000_000L,
                lastPublishedBytes = 0L,
                nowMs = 250L,
                lastPublishedAtMs = 0L
            )
        )
    }

    @Test
    fun alwaysPublishesCompletion() {
        assertTrue(
            DownloadProgressPolicy.shouldPublish(
                downloadedBytes = 1_000_000L,
                totalBytes = 1_000_000L,
                lastPublishedBytes = 950_000L,
                nowMs = 100L,
                lastPublishedAtMs = 0L
            )
        )
    }
}
