package com.labix

import com.labix.navirom.ui.screens.NfcStickerRegistrationPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcStickerRegistrationPolicyTest {
    @Test
    fun `NDEF tag must wait for explicit warning confirmation`() {
        assertFalse(NfcStickerRegistrationPolicy.saveImmediately(hasNdef = true, isDuplicate = false))
    }

    @Test
    fun `blank non-duplicate tag can be saved immediately`() {
        assertTrue(NfcStickerRegistrationPolicy.saveImmediately(hasNdef = false, isDuplicate = false))
    }

    @Test
    fun `duplicate tag waits for reassignment confirmation`() {
        assertFalse(NfcStickerRegistrationPolicy.saveImmediately(hasNdef = false, isDuplicate = true))
    }
}
