package com.labix.navirom.data.nfc

import java.util.Locale

/** Stable identity of an NFC sticker, taken from the tag UID. */
object NfcTagUid {
    private const val HEX_DIGITS = "0123456789ABCDEF"

    fun normalize(bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        val builder = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            builder.append(HEX_DIGITS[value ushr 4])
            builder.append(HEX_DIGITS[value and 0x0F])
        }
        return builder.toString().uppercase(Locale.ROOT)
    }
}
