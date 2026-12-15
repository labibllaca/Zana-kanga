package com.labix

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.labix.navirom.data.local.NaviromSleepDatabase
import com.labix.navirom.data.local.NfcStickerEntity
import com.labix.navirom.data.local.SleepTriggerEventEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NaviromSleepDatabaseTest {
    private lateinit var database: NaviromSleepDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, NaviromSleepDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun stickerLookupAndEventSnapshotSurviveStickerDeletion() = runBlocking {
        val stickers = database.nfcStickerDao()
        val events = database.sleepTriggerEventDao()

        stickers.upsert(
            NfcStickerEntity(
                uid = "04A1B2C3",
                label = "Bedside",
                folderId = "/music/sleep",
                folderPath = "/music/sleep"
            )
        )
        assertEquals("Bedside", stickers.findByUid("04A1B2C3")?.label)

        events.insert(
            SleepTriggerEventEntity(
                tappedAt = 1_000L,
                stickerUid = "04A1B2C3",
                stickerLabel = "Bedside",
                folderPath = "/music/sleep"
            )
        )

        stickers.delete("04A1B2C3")
        assertNull(stickers.findByUid("04A1B2C3"))

        val remaining = events.getAll()
        assertEquals(1, remaining.size)
        assertEquals("Bedside", remaining.first().stickerLabel)
        assertEquals("/music/sleep", remaining.first().folderPath)
    }
}
