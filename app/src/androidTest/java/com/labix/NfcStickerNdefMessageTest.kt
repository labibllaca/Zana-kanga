package com.labix

import android.nfc.NdefRecord
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.labix.navirom.data.nfc.NfcStickerCommand
import com.labix.navirom.data.nfc.NfcStickerCommandCodec
import com.labix.navirom.data.nfc.NfcStickerTagWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NfcStickerNdefMessageTest {
    @Test
    fun commandMessageReplacesPreviousRecordsWithOneNaviromRecord() {
        val command = NfcStickerCommand("/storage/emulated/0/Music/Bedtime")

        val message = NfcStickerTagWriter.createNdefMessage(command)

        assertEquals(1, message.records.size)
        val record = message.records.single()
        assertEquals(NdefRecord.TNF_MIME_MEDIA, record.tnf)
        assertEquals(NfcStickerCommandCodec.MIME_TYPE, record.type.toString(Charsets.US_ASCII))
        assertArrayEquals(command.folderPath.toByteArray(), NfcStickerCommandCodec.decode(record.type.toString(Charsets.US_ASCII), record.payload)?.folderPath?.toByteArray())
    }
}
