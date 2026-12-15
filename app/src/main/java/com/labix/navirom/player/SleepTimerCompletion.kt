package com.labix.navirom.player

import com.labix.navirom.data.model.SleepTimerOptions

internal object SleepTimerCompletion {
    suspend fun run(
        options: SleepTimerOptions,
        pausePlayback: () -> Unit,
        clearTimer: () -> Unit,
        executeActions: suspend (SleepTimerOptions) -> Unit,
        startRandomFolderPlayback: suspend (SleepTimerOptions) -> Boolean = { false },
        lockScreen: suspend () -> Boolean = { false },
        onExpirySnapshot: () -> Unit = {}
    ) {
        runCatching { onExpirySnapshot() }
        val startedRandom = if (options.playRandomFromFolder) {
            runCatching { startRandomFolderPlayback(options) }.getOrDefault(false)
        } else {
            false
        }
        if (!startedRandom) {
            runCatching { pausePlayback() }
        }
        clearTimer()
        runCatching { executeActions(options) }
        if (options.lockScreen) {
            runCatching { lockScreen() }
        }
    }
}
