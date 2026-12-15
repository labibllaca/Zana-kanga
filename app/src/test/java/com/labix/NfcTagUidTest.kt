package com.labix

import com.labix.navirom.data.nfc.NfcTagUid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NfcTagUidTest {
    @Test
    fun `normalizes bytes to uppercase hex`() {
        val uid = byteArrayOf(0x00, 0x0A, 0xFF.toByte())

        assertEquals("000AFF", NfcTagUid.normalize(uid))
    }

    @Test
    fun `keeps a seven byte sticker uid stable`() {
        val uid = byteArrayOf(0x04, 0xA1.toByte(), 0xB2.toByte(), 0xC3.toByte(), 0xD4.toByte(), 0xE5.toByte(), 0xF6.toByte())

        assertEquals("04A1B2C3D4E5F6", NfcTagUid.normalize(uid))
        assertEquals(NfcTagUid.normalize(uid), NfcTagUid.normalize(uid))
    }

    @Test
    fun `returns null for an empty uid`() {
        assertNull(NfcTagUid.normalize(ByteArray(0)))
    }

    @Test
    fun `returns null for null input`() {
        assertNull(NfcTagUid.normalize(null))
    }
}
