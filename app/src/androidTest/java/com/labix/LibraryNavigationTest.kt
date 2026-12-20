package com.labix

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import com.labix.navirom.data.api.dto.MusicFolderDto
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.LibrarySubTab
import com.labix.navirom.ui.screens.LibraryScreen
import org.junit.Rule
import org.junit.Test

class LibraryNavigationTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun libraryHasOverviewLocalFilesServerAndQuickMixWithoutRemovedTabsOrSourceFilter() {
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    subTab = LibrarySubTab.OVERVIEW,
                    onSubTabSelected = {},
                    albums = emptyList(),
                    artists = emptyList(),
                    quickMixTracks = emptyList(),
                    selectedAlbumId = null,
                    selectedAlbumTracks = emptyList(),
                    currentTrack = null,
                    isPlaying = false,
                    downloadStatuses = emptyMap(),
                    downloadProgresses = emptyMap(),
                    favoriteIds = emptyList(),
                    appLanguage = AppLanguage.ENGLISH,
                    musicFolders = listOf(MusicFolderDto(id = "folder", name = "Music")),
                    onSelectAlbum = {},
                    onTrackClick = { _, _ -> },
                    onPlayAll = {},
                    onShuffleAll = {},
                    onDownloadTracks = {},
                    onToggleFavorite = {},
                    onDownloadTrack = {},
                    onPlayNext = {},
                    onAddToQueue = {}
                )
            }
        }

        listOf("tab_overview", "tab_local_files", "tab_server", "tab_quick_mix").forEach {
            composeRule.onNodeWithTag(it).assertIsDisplayed()
        }
        listOf("tab_newest", "tab_recent", "greeting_source_filter_toggle").forEach {
            composeRule.onAllNodesWithTag(it).assertCountEquals(0)
        }
    }
}
