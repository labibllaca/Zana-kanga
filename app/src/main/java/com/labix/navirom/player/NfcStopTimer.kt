package com.labix.navirom.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The stop countdown owned by an NFC bedtime session. Restarting replaces the previous
 * countdown; expiry fires exactly once and never runs the general sleep-timer routine.
 */
class NfcStopTimer(
    private val scope: CoroutineScope,
    private val tickMillis: Long = 1_000L,
    private val onTick: (remainingSeconds: Long) -> Unit = {},
    private val onExpire: () -> Unit
) {
    private var job: Job? = null

    val isRunning: Boolean
        get() = job?.isActive == true

    fun start(minutes: Int) {
        startDuration(minutes * 60_000L)
    }

    fun startDuration(durationMillis: Long) {
        stop()
        job = scope.launch {
            var remainingMillis = durationMillis
            while (remainingMillis > 0) {
                delay(tickMillis)
                remainingMillis = (remainingMillis - tickMillis).coerceAtLeast(0L)
                onTick(remainingMillis / 1_000L)
            }
            job = null
            onExpire()
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
