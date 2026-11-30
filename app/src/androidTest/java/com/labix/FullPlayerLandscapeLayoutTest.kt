package com.labix

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.labix.navirom.data.lyrics.LyricLine
import com.labix.navirom.data.lyrics.LyricsData
import com.labix.navirom.data.model.DownloadStatus
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.data.model.PlaybackState
import com.labix.navirom.ui.components.FullPlayerModal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalTestApi::class)
class FullPlayerLandscapeLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val track = NaviromTrack(
        id = "landscape-test-track",
        title = "Landscape Test Track",
        artist = "Test Artist",
        album = "Test Album",
        durationSeconds = 240
    )

    private val syncedLyrics = LyricsData(
        trackId = track.id,
        isSynced = true,
        syncedLines = listOf(
            LyricLine(timeMs = 0L, text = "Current lyric line"),
            LyricLine(timeMs = 10_000L, text = "Next lyric line")
        )
    )

    @Test
    fun wideLandscapePlacesArtworkLeftOfControlsAndLyricsBelow() {
        val toggleCount = AtomicInteger()
        setPlayer(
            size = DpSize(1000.dp, 600.dp),
            lyricsData = syncedLyrics,
            onTogglePlayPause = { toggleCount.incrementAndGet() }
        )

        val artworkBounds = composeRule.onNodeWithTag("wide_player_artwork")
            .fetchSemanticsNode().boundsInRoot
        val playbackBounds = composeRule.onNodeWithContentDescription("Play/Pause")
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Artwork should be left of playback controls", artworkBounds.center.x < playbackBounds.center.x)

        val controlsBounds = composeRule.onNodeWithTag("wide_player_controls")
            .fetchSemanticsNode().boundsInRoot
        val lyricBounds = composeRule.onNodeWithTag("wide_player_lyric_preview")
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Lyrics should be below the artwork", lyricBounds.top >= artworkBounds.bottom)
        assertTrue("Lyrics should be below the controls", lyricBounds.top >= controlsBounds.bottom)

        composeRule.onNodeWithTag("wide_player_play_pause").performClick()
        assertEquals(1, toggleCount.get())
    }

    @Test
    fun wideLandscapeShowsOnlyCurrentSyncedLyric() {
        setPlayer(size = DpSize(1000.dp, 600.dp), lyricsData = syncedLyrics)

        composeRule.onNodeWithText("Current lyric line").assertIsDisplayed()
        composeRule.onNodeWithText("Next lyric line").assertDoesNotExist()
        composeRule.onNodeWithTag("wide_player_lyric_preview").performClick()
        composeRule.onNodeWithContentDescription("Back to Player").assertIsDisplayed()
    }

    @Test
    fun wideLandscapeOmitsEmptyLyricPreview() {
        setPlayer(size = DpSize(1000.dp, 600.dp), lyricsData = LyricsData())

        composeRule.onNodeWithTag("wide_player_lyric_preview").assertDoesNotExist()
    }

    @Test
    fun dualAudioShowsDeckInsteadOfLyricPreview() {
        setPlayer(
            size = DpSize(1000.dp, 600.dp),
            lyricsData = syncedLyrics,
            isDualAudioEnabled = true
        )

        composeRule.onNodeWithTag("secondary_player_deck").assertIsDisplayed()
        composeRule.onNodeWithTag("wide_player_lyric_preview").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Queue").assertIsDisplayed()
    }

    @Test
    fun shortWideWindowKeepsPlaybackAndUtilityActionsReachable() {
        setPlayer(size = DpSize(600.dp, 400.dp), lyricsData = LyricsData())

        composeRule.onNodeWithTag("wide_player_play_pause").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Queue").assertIsDisplayed()
    }

    @Test
    fun compactPortraitKeepsArtworkAboveTrackDetails() {
        setPlayer(size = DpSize(400.dp, 800.dp), lyricsData = syncedLyrics)

        val artworkBounds = composeRule.onNodeWithTag("full_player_cover_click")
            .fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithText(track.title)
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Portrait artwork should remain above track details", artworkBounds.bottom < titleBounds.top)
        composeRule.onNodeWithTag("wide_player_artwork").assertDoesNotExist()
    }

    private fun setPlayer(
        size: DpSize,
        lyricsData: LyricsData,
        isDualAudioEnabled: Boolean = false,
        onTogglePlayPause: () -> Unit = {}
    ) {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
                MaterialTheme {
                    FullPlayerModal(
                        playbackState = PlaybackState(
                            currentTrack = track,
                            isPlaying = true,
                            currentPositionMs = 3_000L,
                            durationMs = 240_000L
                        ),
                        isFavorite = false,
                        downloadStatus = DownloadStatus.NOT_DOWNLOADED,
                        lyricsData = lyricsData,
                        isDualAudioEnabled = isDualAudioEnabled,
                        onDismiss = {},
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = {},
                        onPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onToggleFavorite = {},
                        onDownloadTrack = {},
                        onOpenQueue = {},
                        onSetSpeed = {},
                        onSetSleepTimer = { _, _ -> }
                    )
                }
            }
        }
    }
}
