package com.labix.navirom.data.nfc

import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer

data class NfcStickerCommand(val folderPath: String)

object NfcStickerCommandCodec {
    const val MIME_TYPE = "application/vnd.navirom.nfc-command+json"
    private const val VERSION = 1
    private const val ACTION_PLAY_RANDOM_FOLDER = "play_random_folder"

    fun encode(command: NfcStickerCommand): ByteArray {
        require(command.folderPath.isNotBlank()) { "Folder path must not be blank" }

        val buffer = Buffer()
        JsonWriter.of(buffer).apply {
            beginObject()
            name("version").value(VERSION)
            name("action").value(ACTION_PLAY_RANDOM_FOLDER)
            name("folderPath").value(command.folderPath)
            endObject()
            close()
        }
        return buffer.readByteArray()
    }

    fun decode(mimeType: String, payload: ByteArray): NfcStickerCommand? {
        if (mimeType != MIME_TYPE) return null
        return try {
            val reader = JsonReader.of(Buffer().write(payload))
            var version: Int? = null
            var action: String? = null
            var folderPath: String? = null

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "version" -> version = reader.nextInt()
                    "action" -> action = reader.nextString()
                    "folderPath" -> folderPath = reader.nextString()
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            if (reader.peek() != JsonReader.Token.END_DOCUMENT ||
                version != VERSION || action != ACTION_PLAY_RANDOM_FOLDER || folderPath.isNullOrBlank()
            ) {
                null
            } else {
                NfcStickerCommand(folderPath)
            }
        } catch (_: Exception) {
            null
        }
    }
}
