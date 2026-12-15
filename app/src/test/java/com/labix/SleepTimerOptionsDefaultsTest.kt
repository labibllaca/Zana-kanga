package com.labix

import com.labix.navirom.data.model.SleepTimerOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SleepTimerOptionsDefaultsTest {
    @Test fun newActionsDefaultOff() {
        val options = SleepTimerOptions()
        assertFalse(options.lockScreen)
        assertFalse(options.playRandomFromFolder)
        assertNull(options.randomFolderPath)
    }

    @Test fun copyKeepsRandomFolderSelection() {
        val options = SleepTimerOptions(
            playRandomFromFolder = true,
            randomFolderPath = "/storage/emulated/0/Music/Sleep"
        )
        assertEquals(
            "/storage/emulated/0/Music/Sleep",
            options.copy(lockScreen = true).randomFolderPath
        )
    }
}
