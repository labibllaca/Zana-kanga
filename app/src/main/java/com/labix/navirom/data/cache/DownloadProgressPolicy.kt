package com.labix.navirom.data.cache

internal object DownloadProgressPolicy {
    const val MIN_BYTES_DELTA = 262_144L
    const val MIN_INTERVAL_MS = 250L

    fun shouldPublish(
        downloadedBytes: Long,
        totalBytes: Long,
        lastPublishedBytes: Long,
        nowMs: Long,
        lastPublishedAtMs: Long
    ): Boolean =
        (totalBytes > 0L && downloadedBytes >= totalBytes) ||
            downloadedBytes - lastPublishedBytes >= MIN_BYTES_DELTA ||
            nowMs - lastPublishedAtMs >= MIN_INTERVAL_MS
}
