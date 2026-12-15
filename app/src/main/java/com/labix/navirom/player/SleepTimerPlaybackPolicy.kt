package com.labix.navirom.player

import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.data.model.SleepTimerOptions

object SleepTimerPlaybackPolicy {
    fun shouldStartRandomFolder(options: SleepTimerOptions, playableTrackCount: Int): Boolean =
        options.playRandomFromFolder && playableTrackCount > 0

    fun shouldPersistSession(sleepFolderSession: Boolean): Boolean = !sleepFolderSession

    fun openSettingsOnFailure(options: SleepTimerOptions): Boolean = !options.lockScreen

    fun shouldHandOverToWakeAlarm(sleepFolderSession: Boolean, hasSnapshot: Boolean): Boolean =
        sleepFolderSession && hasSnapshot

    fun isLocalPlayback(track: NaviromTrack?): Boolean {
        if (track == null) return false
        return track.id.startsWith("local_") ||
            !track.localFilePath.isNullOrBlank() ||
            track.streamUrl.startsWith("content://") ||
            track.streamUrl.startsWith("file://")
    }
}
