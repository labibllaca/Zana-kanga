package com.labix.navirom.ui.screens

object NfcStickerRegistrationPolicy {
    fun saveImmediately(hasNdef: Boolean, isDuplicate: Boolean): Boolean =
        !hasNdef && !isDuplicate
}
