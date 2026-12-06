package com.labix

import com.labix.navirom.data.local.LocalArtistCatalog
import com.labix.navirom.data.model.NaviromTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocalArtistCatalogTest {
    @Test
    fun detailsContainOnlySongsAndAlbumsForTheTappedArtist() {
        val tracks = listOf(
            localTrack(id = "local_1", title = "Song A", artist = "Artist A", album = "Album One"),
            localTrack(id = "local_2", title = "Song B", artist = "Artist A", album = "Album Two"),
            localTrack(id = "local_3", title = "Song C", artist = "Artist B", album = "Album One")
        )

        val details = LocalArtistCatalog.find("Artist A", tracks)

        assertNotNull(details)
        assertEquals("Artist A", details!!.artist.name)
        assertEquals(listOf("Song A", "Song B"), details.songs.map { it.title })
        assertEquals(setOf("Album One", "Album Two"), details.albums.map { it.name }.toSet())
        assertEquals(listOf(1, 1), details.albums.map { it.songCount }.sorted())
    }

    @Test
    fun artistLookupIsCaseInsensitiveAndReturnsNullWhenThereAreNoMatches() {
        val tracks = listOf(localTrack(id = "local_1", title = "Song A", artist = "Artist A", album = "Album One"))

        assertEquals(1, LocalArtistCatalog.find("artist a", tracks)?.songs?.size)
        assertNull(LocalArtistCatalog.find("Missing Artist", tracks))
    }

    @Test
    fun eachDisplayedArtistMatchesTracksWithMultipleArtistCredits() {
        val track = localTrack(
            id = "local_duet",
            title = "Shared Song",
            artist = "Artist A feat. Artist B",
            album = "Shared Album"
        )

        assertEquals(listOf("Shared Song"), LocalArtistCatalog.find("Artist A", listOf(track))?.songs?.map { it.title })
        assertEquals(listOf("Shared Song"), LocalArtistCatalog.find("Artist B", listOf(track))?.songs?.map { it.title })
    }

    @Test
    fun localTrackUsesDisplayedArtistNameInsteadOfItsFolderId() {
        val local = localTrack(id = "local_1", title = "Song A", artist = "Artist A", album = "Album One")
        val remote = local.copy(id = "server-track", artistId = "server-artist-42")

        assertEquals("Artist A", LocalArtistCatalog.artistLookupKey(local, "Artist A"))
        assertEquals("server-artist-42", LocalArtistCatalog.artistLookupKey(remote, "Artist A"))
    }

    @Test
    fun findAcceptsLocalArtistId() {
        val tracks = listOf(localTrack(id = "local_1", title = "Song A", artist = "Artist A", album = "Album One"))

        assertEquals(1, LocalArtistCatalog.find("local_artist:artist a", tracks)?.songs?.size)
    }

    private fun localTrack(id: String, title: String, artist: String, album: String) = NaviromTrack(
        id = id,
        title = title,
        artist = artist,
        // LocalAudioRepository assigns the containing folder ID to every track.
        artistId = "local_folder_123",
        album = album,
        albumId = "local_folder_123"
    )
}
