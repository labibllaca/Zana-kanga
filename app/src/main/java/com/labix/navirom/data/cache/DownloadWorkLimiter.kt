package com.labix.navirom.data.cache

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class DownloadWorkLimiter(maxConcurrent: Int) {
    private val semaphore = Semaphore(maxConcurrent)

    suspend fun <T> run(block: suspend () -> T): T = semaphore.withPermit { block() }
}
