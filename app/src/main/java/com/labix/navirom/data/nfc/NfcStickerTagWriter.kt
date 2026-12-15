package com.labix.navirom.data.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class NfcStickerWriteResult(val messageKey: String? = null) {
    Success,
    UnsupportedNdef("nfc_sticker_write_unsupported"),
    ReadOnly("nfc_sticker_write_read_only"),
    TooSmall("nfc_sticker_write_too_small"),
    Failed("nfc_sticker_write_failed")
}

object NfcStickerTagWriter {
    fun createNdefMessage(command: NfcStickerCommand): NdefMessage {
        val record = NdefRecord.createMime(NfcStickerCommandCodec.MIME_TYPE, NfcStickerCommandCodec.encode(command))
        return NdefMessage(arrayOf(record))
    }

    suspend fun write(tag: Tag, command: NfcStickerCommand): NfcStickerWriteResult = withContext(Dispatchers.IO) {
        val ndef = try {
            Ndef.get(tag)
        } catch (_: Exception) {
            null
        } ?: return@withContext NfcStickerWriteResult.UnsupportedNdef

        try {
            ndef.connect()
            if (!ndef.isWritable) return@withContext NfcStickerWriteResult.ReadOnly

            val message = createNdefMessage(command)
            if (message.toByteArray().size > ndef.maxSize) return@withContext NfcStickerWriteResult.TooSmall

            ndef.writeNdefMessage(message)
            NfcStickerWriteResult.Success
        } catch (_: Exception) {
            NfcStickerWriteResult.Failed
        } finally {
            try {
                ndef.close()
            } catch (_: Exception) {
                // The write result is determined by connect/write; close failures do not undo a successful write.
            }
        }
    }
}
