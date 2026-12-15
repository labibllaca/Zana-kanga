package com.labix

import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.ui.screens.NfcStickerEditSelection
import org.junit.Assert.assertEquals
import org.junit.Test

class NfcStickerEditSelectionTest {
    @Test
    fun `keeps saved folder when it is no longer discovered`() {
        val choice = NfcStickerEditSelection.resolve(
            selectedFolder = null,
            existingFolderId = "/gone/folder",
            existingFolderPath = "/gone/folder"
        )

        assertEquals("/gone/folder", choice.folderId)
        assertEquals("/gone/folder", choice.folderPath)
    }

    @Test
    fun `uses newly selected folder`() {
        val selected = LocalMusicFolder(
            id = "/music/new", name = "New", path = "/music/new", displayPath = "Music/New",
            trackCount = 1, totalDurationSeconds = 0, tracks = emptyList()
        )

        val choice = NfcStickerEditSelection.resolve(selected, "/music/old", "/music/old")

        assertEquals("/music/new", choice.folderId)
        assertEquals("/music/new", choice.folderPath)
    }
}
