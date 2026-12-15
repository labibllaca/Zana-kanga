package com.labix.navirom.ui.screens

object NfcStickerReaderPolicy {
    fun readerEnabled(waitingForTag: Boolean, hasPendingTag: Boolean): Boolean =
        waitingForTag || hasPendingTag

    fun backAllowed(isWriting: Boolean): Boolean = !isWriting
}
