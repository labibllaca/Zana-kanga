package com.labix

import com.labix.navirom.ui.screens.NfcStickerRegistrationFlow
import com.labix.navirom.data.nfc.NfcStickerWriteResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NfcStickerWriteFlowTest {
    @Test
    fun `registration happens only after successful tag write`() = runTest {
        val events = mutableListOf<String>()

        val result = NfcStickerRegistrationFlow.writeThenRegister(
            write = {
                events += "write-started"
                events += "write-finished"
                NfcStickerWriteResult.Success
            },
            register = { events += "registered" }
        )

        assertEquals(NfcStickerWriteResult.Success, result)
        assertEquals(listOf("write-started", "write-finished", "registered"), events)
    }

    @Test
    fun `failed tag write does not register sticker`() = runTest {
        val events = mutableListOf<String>()

        val result = NfcStickerRegistrationFlow.writeThenRegister(
            write = {
                events += "write-failed"
                NfcStickerWriteResult.ReadOnly
            },
            register = { events += "registered" }
        )

        assertEquals(NfcStickerWriteResult.ReadOnly, result)
        assertEquals(listOf("write-failed"), events)
    }
}
