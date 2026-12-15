package com.labix.navirom.ui.screens

import com.labix.navirom.data.nfc.NfcStickerWriteResult

internal object NfcStickerRegistrationFlow {
    suspend fun writeThenRegister(
        write: suspend () -> NfcStickerWriteResult,
        register: () -> Unit
    ): NfcStickerWriteResult {
        val result = write()
        if (result == NfcStickerWriteResult.Success) register()
        return result
    }
}
