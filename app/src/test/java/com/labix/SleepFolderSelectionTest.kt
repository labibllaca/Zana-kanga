package com.labix

import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.player.SleepFolderSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SleepFolderSelectionTest {
    private fun track(id: String, path: String, streamUrl: String = "content://media/$id") =
        NaviromTrack(id = id, title = id, path = path, streamUrl = streamUrl)

    private val folderA = LocalMusicFolder(
        id = "/music/a", name = "A", path = "/music/a", displayPath = "Music/A",
        trackCount = 2, totalDurationSeconds = 0,
        tracks = listOf(track("a1", "/music/a/a1.mp3"), track("a2", "/music/a/a2.mp3"))
    )
    private val folderB = LocalMusicFolder(
        id = "/music/b", name = "B", path = "/music/b", displayPath = "Music/B",
        trackCount = 1, totalDurationSeconds = 0,
        tracks = listOf(track("b1", "/music/b/b1.mp3"))
    )

    @Test fun returnsOnlyTheSelectedFoldersPlayableTracks() {
        assertEquals(
            listOf("a1", "a2"),
            SleepFolderSelection.tracksForFolder(listOf(folderA, folderB), "/music/a").map { it.id }
        )
    }

    @Test fun matchesByPathWhenTheIdDiffers() {
        val byPath = folderA.copy(id = "stable-a")
        assertEquals(
            listOf("a1", "a2"),
            SleepFolderSelection.tracksForFolder(listOf(byPath), "/music/a").map { it.id }
        )
    }

    @Test fun missingBlankOrEmptySelectionReturnsEmpty() {
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), null).isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), "").isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), "/music/missing").isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA.copy(tracks = emptyList())), "/music/a").isEmpty())
    }

    @Test fun excludesTracksWithoutAStreamOrLocalFile() {
        val dead = track("dead", "/music/a/dead.mp3", streamUrl = "")
        val folder = folderA.copy(tracks = folderA.tracks + dead)
        assertEquals(
            listOf("a1", "a2"),
            SleepFolderSelection.tracksForFolder(listOf(folder), "/music/a").map { it.id }
        )
    }

    @Test fun shuffledQueueContainsEveryTrackOnce() {
        val queue = SleepFolderSelection.shuffledQueue(listOf(folderA), "/music/a", Random(7))
        assertEquals(setOf("a1", "a2"), queue.map { it.id }.toSet())
        assertEquals(2, queue.size)
    }
}
