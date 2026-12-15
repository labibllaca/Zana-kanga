package com.labix.navirom.player

/** What a sticker tap should do once its registration and folder are known. */
enum class NfcTriggerDecision {
    IGNORE,
    NO_PLAYABLE_TRACKS,
    START,
    CONTINUE
}

object NfcTriggerPolicy {
    fun decide(
        isRegistered: Boolean,
        folderPlayable: Boolean,
        wakeAlarmRinging: Boolean,
        sameFolderAlreadyPlaying: Boolean
    ): NfcTriggerDecision = when {
        !isRegistered -> NfcTriggerDecision.IGNORE
        wakeAlarmRinging -> NfcTriggerDecision.IGNORE
        !folderPlayable -> NfcTriggerDecision.NO_PLAYABLE_TRACKS
        sameFolderAlreadyPlaying -> NfcTriggerDecision.CONTINUE
        else -> NfcTriggerDecision.START
    }
}
