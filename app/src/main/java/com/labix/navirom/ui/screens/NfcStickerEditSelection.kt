package com.labix.navirom.ui.screens

import com.labix.navirom.data.local.LocalMusicFolder

data class NfcStickerFolderChoice(val folderId: String, val folderPath: String)

object NfcStickerEditSelection {
    fun resolve(
        selectedFolder: LocalMusicFolder?,
        existingFolderId: String,
        existingFolderPath: String
    ): NfcStickerFolderChoice = selectedFolder?.let {
        NfcStickerFolderChoice(it.id, it.path)
    } ?: NfcStickerFolderChoice(existingFolderId, existingFolderPath)

    fun requiresTagRewrite(existingFolderPath: String, choice: NfcStickerFolderChoice): Boolean =
        existingFolderPath != choice.folderPath

    fun isExpectedTag(expectedUid: String, scannedUid: String): Boolean = expectedUid == scannedUid
}
