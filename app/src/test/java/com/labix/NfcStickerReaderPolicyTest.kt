package com.labix

import com.labix.navirom.ui.screens.NfcStickerReaderPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcStickerReaderPolicyTest {
    @Test
    fun `reader stays enabled while a scanned tag is pending a write`() {
        assertTrue(NfcStickerReaderPolicy.readerEnabled(waitingForTag = false, hasPendingTag = true))
    }

    @Test
    fun `reader is enabled while waiting for a tag`() {
        assertTrue(NfcStickerReaderPolicy.readerEnabled(waitingForTag = true, hasPendingTag = false))
    }

    @Test
    fun `reader is disabled when no tag interaction is active`() {
        assertFalse(NfcStickerReaderPolicy.readerEnabled(waitingForTag = false, hasPendingTag = false))
    }

    @Test
    fun `back navigation is blocked while writing a tag`() {
        assertFalse(NfcStickerReaderPolicy.backAllowed(isWriting = true))
        assertTrue(NfcStickerReaderPolicy.backAllowed(isWriting = false))
    }
}
