package com.labix.navirom.data.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NfcStickerCommandTest {
    @Test
    fun commandRoundTripsThroughVersionedMimePayload() {
        val command = NfcStickerCommand("/storage/emulated/0/Music/Bedtime")

        val decoded = NfcStickerCommandCodec.decode(
            NfcStickerCommandCodec.MIME_TYPE,
            NfcStickerCommandCodec.encode(command)
        )

        assertEquals(command, decoded)
    }

    @Test
    fun rejectsWrongMimeType() {
        assertNull(NfcStickerCommandCodec.decode("text/plain", "{}".toByteArray()))
    }

    @Test
    fun rejectsMalformedJson() {
        assertNull(NfcStickerCommandCodec.decode(NfcStickerCommandCodec.MIME_TYPE, "{".toByteArray()))
    }

    @Test
    fun rejectsBlankFolderPath() {
        val payload = """{"version":1,"action":"play_random_folder","folderPath":"  "}"""
        assertNull(NfcStickerCommandCodec.decode(NfcStickerCommandCodec.MIME_TYPE, payload.toByteArray()))
    }

    @Test
    fun rejectsUnsupportedVersion() {
        val payload = """{"version":2,"action":"play_random_folder","folderPath":"/music"}"""
        assertNull(NfcStickerCommandCodec.decode(NfcStickerCommandCodec.MIME_TYPE, payload.toByteArray()))
    }

    @Test
    fun rejectsUnsupportedAction() {
        val payload = """{"version":1,"action":"delete_files","folderPath":"/music"}"""
        assertNull(NfcStickerCommandCodec.decode(NfcStickerCommandCodec.MIME_TYPE, payload.toByteArray()))
    }
}
