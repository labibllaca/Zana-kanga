package com.labix

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.activity.ComponentActivity
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.DownloadStatus
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import com.labix.navirom.ui.screens.LocalFilesContent
import com.labix.navirom.ui.util.LocalFilesSubTab
import com.labix.navirom.ui.util.LocalSortOrder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalFolderBulkSelectionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val folders = listOf(folder("/music/one"), folder("/music/two"))
    private val selectAllText get() = NaviromStrings.get("select_all_local_folders", AppLanguage.ENGLISH)
    private val deselectAllText get() = NaviromStrings.get("deselect_all_local_folders", AppLanguage.ENGLISH)

    @Test
    fun headingActionReflectsAndChangesAllFolderSelectionStates() {
        val disabledIds = mutableStateOf(folders.map { it.id }.toSet())
        var selectedAllCalls = 0
        var deselectedAllCalls = 0

        composeRule.setContent {
            MaterialTheme {
                LocalFilesContent(
                    subTab = LocalFilesSubTab.FOLDERS,
                    onSubTabSelected = {},
                    sortOrder = LocalSortOrder.NAME_ASC,
                    searchQuery = "",
                    onSearchQueryChange = {},
                    localTracks = emptyList(),
                    localFolders = folders,
                    disabledLocalFolderIds = disabledIds.value,
                    currentTrack = null,
                    isPlaying = false,
                    downloadStatuses = emptyMap<String, DownloadStatus>(),
                    downloadProgresses = emptyMap(),
                    favoriteIds = emptyList(),
                    appLanguage = AppLanguage.ENGLISH,
                    miniPlayerVisible = false,
                    isScanningLocalAudio = false,
                    onRequestLocalScan = {},
                    onGoToSettings = {},
                    onToggleLocalFolder = {},
                    onSelectAllLocalFolders = {
                        selectedAllCalls++
                        disabledIds.value = emptySet()
                    },
                    onDeselectAllLocalFolders = {
                        deselectedAllCalls++
                        disabledIds.value = folders.map { it.id }.toSet()
                    },
                    onSelectAlbum = {},
                    onSelectArtist = {},
                    onTrackClick = { _, _ -> },
                    onPlayAll = {},
                    onShuffleAll = {},
                    onSmartShuffle = null,
                    onPlayTracksNext = null,
                    onAddTracksToQueue = null,
                    onToggleFavorite = {},
                    onDownloadTrack = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onOpenNfcStickers = {}
                )
            }
        }

        composeRule.onNodeWithText(selectAllText).assertIsDisplayed().performClick()
        composeRule.onNodeWithText(deselectAllText).assertIsDisplayed().performClick()
        composeRule.runOnIdle { disabledIds.value = setOf(folders.last().id) }
        composeRule.onNodeWithText(selectAllText).assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(2, selectedAllCalls)
            assertEquals(1, deselectedAllCalls)
            assertEquals(emptySet<String>(), disabledIds.value)
        }
    }

    @Test
    fun headingBulkActionIsAbsentWhenNoFoldersAreDiscovered() {
        composeRule.setContent {
            MaterialTheme {
                LocalFilesContent(
                    subTab = LocalFilesSubTab.FOLDERS,
                    onSubTabSelected = {},
                    sortOrder = LocalSortOrder.NAME_ASC,
                    searchQuery = "",
                    onSearchQueryChange = {},
                    localTracks = emptyList(),
                    localFolders = emptyList(),
                    disabledLocalFolderIds = emptySet(),
                    currentTrack = null,
                    isPlaying = false,
                    downloadStatuses = emptyMap<String, DownloadStatus>(),
                    downloadProgresses = emptyMap(),
                    favoriteIds = emptyList(),
                    appLanguage = AppLanguage.ENGLISH,
                    miniPlayerVisible = false,
                    isScanningLocalAudio = false,
                    onRequestLocalScan = {},
                    onGoToSettings = {},
                    onToggleLocalFolder = {},
                    onSelectAllLocalFolders = {},
                    onDeselectAllLocalFolders = {},
                    onSelectAlbum = {},
                    onSelectArtist = {},
                    onTrackClick = { _, _ -> },
                    onPlayAll = {},
                    onShuffleAll = {},
                    onSmartShuffle = null,
                    onPlayTracksNext = null,
                    onAddTracksToQueue = null,
                    onToggleFavorite = {},
                    onDownloadTrack = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onOpenNfcStickers = {}
                )
            }
        }

        composeRule.onAllNodesWithText(selectAllText).assertCountEquals(0)
        composeRule.onAllNodesWithText(deselectAllText).assertCountEquals(0)
    }

    private fun folder(path: String): LocalMusicFolder {
        val track = NaviromTrack(id = path, title = "Song", localFilePath = "$path/song.mp3")
        return LocalMusicFolder(
            id = path,
            name = path.substringAfterLast('/'),
            path = path,
            displayPath = path,
            trackCount = 1,
            totalDurationSeconds = 120,
            tracks = listOf(track)
        )
    }
}
