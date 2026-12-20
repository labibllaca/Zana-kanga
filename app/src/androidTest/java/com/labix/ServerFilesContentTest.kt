package com.labix

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.labix.navirom.data.api.ServerLibraryBrowseState
import com.labix.navirom.data.api.ServerLibraryCategory
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.screens.ServerFilesContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ServerFilesContentTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun serverBrowserShowsOnlySongsAlbumsAndArtistsCategories() {
        composeRule.setContent {
            MaterialTheme {
                ServerFilesContent(
                    state = ServerLibraryBrowseState(),
                    appLanguage = AppLanguage.ENGLISH,
                    currentTrack = null,
                    isPlaying = false,
                    downloadStatuses = emptyMap(),
                    downloadProgresses = emptyMap(),
                    favoriteIds = emptyList(),
                    miniPlayerVisible = false,
                    allowGlobalAlbumSort = true,
                    onOpen = { _, _, _ -> },
                    onLoadMore = {},
                    onRetry = {},
                    onTrackClick = { _, _ -> },
                    onSelectAlbum = {},
                    onSelectArtist = {},
                    onToggleFavorite = {},
                    onDownloadTrack = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddAlbumsToQueue = null,
                    onAddArtistsToQueue = null
                )
            }
        }

        composeRule.onNodeWithText("Songs").assertIsDisplayed()
        composeRule.onNodeWithText("Albums").assertIsDisplayed()
        composeRule.onNodeWithText("Artists").assertIsDisplayed()
        composeRule.onAllNodesWithText("Folders").assertCountEquals(0)
    }

    @Test
    fun oneCharacterServerSearchShowsTheMinimumLengthHint() {
        val searches = mutableListOf<String>()
        composeRule.setContent {
            MaterialTheme {
                ServerFilesContent(
                    state = ServerLibraryBrowseState(),
                    appLanguage = AppLanguage.ENGLISH,
                    currentTrack = null,
                    isPlaying = false,
                    downloadStatuses = emptyMap(),
                    downloadProgresses = emptyMap(),
                    favoriteIds = emptyList(),
                    miniPlayerVisible = false,
                    allowGlobalAlbumSort = true,
                    onOpen = { _, query, _ -> searches += query },
                    onLoadMore = {},
                    onRetry = {},
                    onTrackClick = { _, _ -> },
                    onSelectAlbum = {},
                    onSelectArtist = {},
                    onToggleFavorite = {},
                    onDownloadTrack = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddAlbumsToQueue = null,
                    onAddArtistsToQueue = null
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("a")
        composeRule.onNodeWithText("Enter at least 2 characters to search the server").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf("a"), searches) }
    }
}
