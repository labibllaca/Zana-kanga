package com.labix

import com.labix.navirom.data.local.NfcStickerEntity
import com.labix.navirom.player.NfcTriggerTargetResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NfcTriggerCommandTest {
    @Test
    fun `command folder takes precedence over registered sticker mapping`() {
        val sticker = sticker(folderPath = "/music/old")

        val target = NfcTriggerTargetResolver.resolve("/music/from-command", sticker)

        assertEquals("/music/from-command", target?.folderPath)
        assertEquals("Bedtime", target?.label)
    }

    @Test
    fun `valid command works without a registered sticker row`() {
        val target = NfcTriggerTargetResolver.resolve("/music/from-command", null)

        assertEquals("/music/from-command", target?.folderPath)
        assertEquals("from-command", target?.label)
    }

    @Test
    fun `missing command falls back to saved uid mapping`() {
        val sticker = sticker(folderPath = "/music/legacy")

        val target = NfcTriggerTargetResolver.resolve(null, sticker)

        assertEquals("/music/legacy", target?.folderPath)
        assertEquals("Bedtime", target?.label)
    }

    @Test
    fun `missing command and sticker mapping have no target`() {
        assertNull(NfcTriggerTargetResolver.resolve(null, null))
    }

    private fun sticker(folderPath: String) = NfcStickerEntity(
        uid = "a1b2c3d4",
        label = "Bedtime",
        folderId = folderPath,
        folderPath = folderPath
    )
}
