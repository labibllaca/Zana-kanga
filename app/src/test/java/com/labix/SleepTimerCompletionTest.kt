package com.labix

import com.labix.navirom.data.model.SleepTimerOptions
import com.labix.navirom.player.SleepTimerCompletion
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerCompletionTest {
    @Test
    fun pausesClearsThenExecutesActionsWithTheSelectedOptions() = runTest {
        val selectedOptions = SleepTimerOptions(
            disableBluetooth = true,
            disableWifi = false,
            disableMobileData = true,
            disableGps = true
        )
        val events = mutableListOf<String>()
        var executedOptions: SleepTimerOptions? = null

        SleepTimerCompletion.run(
            options = selectedOptions,
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = {
                executedOptions = it
                events += "actions"
            }
        )

        assertEquals(listOf("pause", "clear", "actions"), events)
        assertEquals(selectedOptions, executedOptions)
    }

    @Test
    fun writesTheWakeAlarmSnapshotBeforePausing() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(),
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            onExpirySnapshot = { events += "snapshot" }
        )

        assertEquals(listOf("snapshot", "pause", "clear", "actions"), events)
    }

    @Test
    fun randomPlaybackReplacesPauseAndLockRunsLast() = runTest {
        val events = mutableListOf<String>()
        val selectedOptions = SleepTimerOptions(playRandomFromFolder = true, lockScreen = true)

        SleepTimerCompletion.run(
            options = selectedOptions,
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            startRandomFolderPlayback = { events += "random"; true },
            lockScreen = { events += "lock"; true },
            onExpirySnapshot = { events += "snapshot" }
        )

        assertEquals(listOf("snapshot", "random", "clear", "actions", "lock"), events)
    }

    @Test
    fun pausedFallbackStillRunsActions() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(playRandomFromFolder = true),
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            startRandomFolderPlayback = { false }
        )

        assertEquals(listOf("pause", "clear", "actions"), events)
    }

    @Test
    fun randomPlaybackFailureStillPausesAndRunsActions() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(playRandomFromFolder = true),
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            startRandomFolderPlayback = { error("folder scan failed") },
            onExpirySnapshot = { events += "snapshot" }
        )

        assertEquals(listOf("snapshot", "pause", "clear", "actions"), events)
    }

    @Test
    fun actionFailureDoesNotPreventLock() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(disableWifi = true, lockScreen = true),
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { error("shutdown failed") },
            lockScreen = { events += "lock"; true },
            onExpirySnapshot = { events += "snapshot" }
        )

        assertEquals(listOf("snapshot", "pause", "clear", "lock"), events)
    }

    @Test
    fun snapshotFailureDoesNotAbortTheRestOfTheRoutine() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(lockScreen = true),
            pausePlayback = { events += "pause" },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            lockScreen = { events += "lock"; true },
            onExpirySnapshot = { error("snapshot failed") }
        )

        assertEquals(listOf("pause", "clear", "actions", "lock"), events)
    }

    @Test
    fun pauseFailureStillRunsActionsAndLock() = runTest {
        val events = mutableListOf<String>()

        SleepTimerCompletion.run(
            options = SleepTimerOptions(lockScreen = true),
            pausePlayback = { error("pause failed") },
            clearTimer = { events += "clear" },
            executeActions = { events += "actions" },
            lockScreen = { events += "lock"; true }
        )

        assertEquals(listOf("clear", "actions", "lock"), events)
    }
}
