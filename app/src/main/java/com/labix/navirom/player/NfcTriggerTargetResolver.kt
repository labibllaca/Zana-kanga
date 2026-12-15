package com.labix.navirom.player

import com.labix.navirom.data.local.NfcStickerEntity

data class NfcTriggerTarget(val folderPath: String, val label: String)

object NfcTriggerTargetResolver {
    fun resolve(commandFolderPath: String?, sticker: NfcStickerEntity?): NfcTriggerTarget? {
        val folderPath = commandFolderPath?.takeIf { it.isNotBlank() }
            ?: sticker?.folderPath?.takeIf { it.isNotBlank() }
            ?: return null
        val label = sticker?.label?.takeIf { it.isNotBlank() }
            ?: folderPath.trimEnd('/').substringAfterLast('/').ifBlank { folderPath }
        return NfcTriggerTarget(folderPath, label)
    }
}
