package com.labix

import com.labix.navirom.player.NfcTriggerDecision
import com.labix.navirom.player.NfcTriggerPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class NfcTriggerPolicyTest {
    @Test
    fun `unknown sticker is ignored`() {
        assertEquals(
            NfcTriggerDecision.IGNORE,
            NfcTriggerPolicy.decide(
                isRegistered = false,
                folderPlayable = true,
                wakeAlarmRinging = false,
                sameFolderAlreadyPlaying = false
            )
        )
    }

    @Test
    fun `ringing wake alarm wins over a registered sticker`() {
        assertEquals(
            NfcTriggerDecision.IGNORE,
            NfcTriggerPolicy.decide(
                isRegistered = true,
                folderPlayable = true,
                wakeAlarmRinging = true,
                sameFolderAlreadyPlaying = false
            )
        )
    }

    @Test
    fun `registered sticker with an unusable folder reports no playable tracks`() {
        assertEquals(
            NfcTriggerDecision.NO_PLAYABLE_TRACKS,
            NfcTriggerPolicy.decide(
                isRegistered = true,
                folderPlayable = false,
                wakeAlarmRinging = false,
                sameFolderAlreadyPlaying = false
            )
        )
    }

    @Test
    fun `registered sticker with playable tracks starts the session`() {
        assertEquals(
            NfcTriggerDecision.START,
            NfcTriggerPolicy.decide(
                isRegistered = true,
                folderPlayable = true,
                wakeAlarmRinging = false,
                sameFolderAlreadyPlaying = false
            )
        )
    }

    @Test
    fun `same folder already playing continues without a reshuffle`() {
        assertEquals(
            NfcTriggerDecision.CONTINUE,
            NfcTriggerPolicy.decide(
                isRegistered = true,
                folderPlayable = true,
                wakeAlarmRinging = false,
                sameFolderAlreadyPlaying = true
            )
        )
    }
}
