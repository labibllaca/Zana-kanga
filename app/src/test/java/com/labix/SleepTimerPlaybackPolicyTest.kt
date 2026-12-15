package com.labix

import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.data.model.SleepTimerOptions
import com.labix.navirom.player.SleepTimerPlaybackPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerPlaybackPolicyTest {
    @Test fun startsOnlyWhenEnabledAndTheFolderHasTracks() {
        assertTrue(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(playRandomFromFolder = true), 3))
        assertFalse(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(playRandomFromFolder = true), 0))
        assertFalse(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(), 3))
    }

    @Test fun sleepFolderSessionIsNotPersisted() {
        assertFalse(SleepTimerPlaybackPolicy.shouldPersistSession(sleepFolderSession = true))
        assertTrue(SleepTimerPlaybackPolicy.shouldPersistSession(sleepFolderSession = false))
    }

    @Test fun wakeAlarmTakesOverOnlyFromASleepFolderSessionWithASnapshot() {
        assertTrue(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(true, true))
        assertFalse(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(true, false))
        assertFalse(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(false, true))
    }

    @Test fun settingsFallbackIsSuppressedWhenLocking() {
        assertFalse(SleepTimerPlaybackPolicy.openSettingsOnFailure(SleepTimerOptions(lockScreen = true)))
        assertTrue(SleepTimerPlaybackPolicy.openSettingsOnFailure(SleepTimerOptions()))
        assertTrue(SleepTimerPlaybackPolicy.openSettingsOnFailure(SleepTimerOptions(disableWifi = true)))
    }

    @Test fun localPlaybackDoesNotNeedTheNetwork() {
        assertTrue(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "local_1", title = "Local")))
        assertTrue(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "x", title = "X", streamUrl = "content://media/1")))
        assertFalse(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "x", title = "X", streamUrl = "https://server/stream")))
        assertFalse(SleepTimerPlaybackPolicy.isLocalPlayback(null))
    }
}
