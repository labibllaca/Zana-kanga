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

    @Test
    fun `folder change requires rewriting the sticker command`() {
        val choice = NfcStickerEditSelection.resolve(
            selectedFolder = LocalMusicFolder(
                id = "/music/new", name = "New", path = "/music/new", displayPath = "Music/New",
                trackCount = 1, totalDurationSeconds = 0, tracks = emptyList()
            ),
            existingFolderId = "/music/old",
            existingFolderPath = "/music/old"
        )

        assertEquals(true, NfcStickerEditSelection.requiresTagRewrite("/music/old", choice))
        assertEquals(false, NfcStickerEditSelection.requiresTagRewrite("/music/new", choice))
    }

    @Test
    fun `rewrite must use the same registered sticker`() {
        assertEquals(true, NfcStickerEditSelection.isExpectedTag("a1b2", "a1b2"))
        assertEquals(false, NfcStickerEditSelection.isExpectedTag("a1b2", "c3d4"))
    }
}
