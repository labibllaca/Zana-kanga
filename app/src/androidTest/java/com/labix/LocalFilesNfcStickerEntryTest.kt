package com.labix

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.activity.ComponentActivity
import com.labix.navirom.data.model.DownloadStatus
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.screens.LocalFilesContent
import com.labix.navirom.ui.util.LocalFilesSubTab
import com.labix.navirom.ui.util.LocalSortOrder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalFilesNfcStickerEntryTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun foldersSubtabShowsNfcEntryAndOpensStickerManagement() {
        val openCount = mutableIntStateOf(0)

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
                    onOpenNfcStickers = { openCount.intValue++ }
                )
            }
        }

        composeRule.onNodeWithTag("open_nfc_stickers").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, openCount.intValue) }
    }
}
