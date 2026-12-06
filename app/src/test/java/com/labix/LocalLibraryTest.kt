package com.labix

import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.NaviromTrack
import com.labix.navirom.ui.util.LocalFilesSubTab
import com.labix.navirom.ui.util.LocalLibrarySort
import com.labix.navirom.ui.util.LocalSortOrder
import com.labix.navirom.ui.util.defaultSortOrder
import com.labix.navirom.ui.util.filterLocalAlbums
import com.labix.navirom.ui.util.filterLocalArtists
import com.labix.navirom.ui.util.filterLocalFolders
import com.labix.navirom.ui.util.filterLocalTracks
import com.labix.navirom.ui.util.sortOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryTest {

    @Test
    fun sortTracks_ordersByTitleBothWays() {
        val tracks = listOf(
            localTrack("1", title = "Beta"),
            localTrack("2", title = "alpha"),
            localTrack("3", title = "Gamma")
        )

        assertEquals(
            listOf("alpha", "Beta", "Gamma"),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.NAME_ASC).map { it.title }
        )
        assertEquals(
            listOf("Gamma", "Beta", "alpha"),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.NAME_DESC).map { it.title }
        )
    }

    @Test
    fun sortTracks_ordersByAddedDateAndKeepsUnknownLast() {
        val tracks = listOf(
            localTrack("old", title = "old", dateAddedSeconds = 100),
            localTrack("undated", title = "undated"),
            localTrack("new", title = "new", dateAddedSeconds = 300)
        )

        assertEquals(
            listOf("new", "old", "undated"),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.DATE_NEWEST).map { it.title }
        )
        assertEquals(
            listOf("old", "new", "undated"),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.DATE_OLDEST).map { it.title }
        )
    }

    @Test
    fun sortTracks_ordersByArtistThenDuration() {
        val tracks = listOf(
            localTrack("1", title = "C", artist = "Alpha", durationSeconds = 100),
            localTrack("2", title = "A", artist = "Alpha", durationSeconds = 300),
            localTrack("3", title = "B", artist = "Zed", durationSeconds = 50)
        )

        assertEquals(
            listOf("Alpha/A", "Alpha/C", "Zed/B"),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.ARTIST_ASC).map { it.artist + "/" + it.title }
        )
        assertEquals(
            listOf(300, 100, 50),
            LocalLibrarySort.sortTracks(tracks, LocalSortOrder.DURATION_LONGEST).map { it.durationSeconds }
        )
    }

    @Test
    fun buildAlbums_groupsByAlbumIdAndFallsBackToAlbumName() {
        val tracks = listOf(
            localTrack("1", album = "Same", albumId = "local_folder_1", durationSeconds = 100, dateAddedSeconds = 300),
            localTrack("2", album = "Same", albumId = "local_folder_1", durationSeconds = 50, dateAddedSeconds = 100),
            localTrack("3", album = "Other", albumId = "local_folder_2", durationSeconds = 70),
            localTrack("4", album = "Loose", albumId = "")
        )

        val albums = LocalLibrarySort.buildAlbums(tracks)

        assertEquals(3, albums.size)
        val firstAlbum = albums.first { it.album.id == "local_folder_1" }
        assertEquals(2, firstAlbum.album.songCount)
        assertEquals(150, firstAlbum.album.durationSeconds)
        assertTrue(albums.any { it.album.id == "local_album:loose" })
    }

    @Test
    fun buildArtists_splitsCreditsAndCountsAlbums() {
        val tracks = listOf(
            localTrack("1", artist = "Artist A feat. Artist B", album = "Album 1", albumId = "album_1"),
            localTrack("2", artist = "Artist B", album = "Album 2", albumId = "album_2"),
            localTrack("3", artist = "Artist A", album = "Album 2", albumId = "album_2")
        )

        val artists = LocalLibrarySort.buildArtists(tracks)
        val artistA = artists.first { it.artist.name == "Artist A" }
        val artistB = artists.first { it.artist.name == "Artist B" }

        assertEquals(2, artistA.tracks.size)
        assertEquals(2, artistA.artist.albumCount)
        assertEquals(2, artistB.tracks.size)
        assertEquals(2, artistB.artist.albumCount)
    }

    @Test
    fun sortAlbums_ordersByNewestAndOldestTrackDate() {
        val albums = LocalLibrarySort.buildAlbums(
            listOf(
                localTrack("a", album = "A", albumId = "a", dateAddedSeconds = 300),
                localTrack("b1", album = "B", albumId = "b", dateAddedSeconds = 100),
                localTrack("b2", album = "B", albumId = "b", dateAddedSeconds = 200)
            )
        )

        assertEquals(
            listOf("a", "b"),
            LocalLibrarySort.sortAlbums(albums, LocalSortOrder.DATE_NEWEST).map { it.album.id }
        )
        assertEquals(
            listOf("b", "a"),
            LocalLibrarySort.sortAlbums(albums, LocalSortOrder.DATE_OLDEST).map { it.album.id }
        )
    }

    @Test
    fun sortFolders_ordersByNameAndDate() {
        val alpha = folder("alpha", "Alpha", "/music/alpha", listOf(localTrack("1", dateAddedSeconds = 100)))
        val beta = folder("beta", "Beta", "/music/beta", listOf(localTrack("2", dateAddedSeconds = 300)))
        val folders = listOf(beta, alpha)

        assertEquals(
            listOf("Alpha", "Beta"),
            LocalLibrarySort.sortFolders(folders, LocalSortOrder.NAME_ASC).map { it.name }
        )
        assertEquals(
            listOf("Beta", "Alpha"),
            LocalLibrarySort.sortFolders(folders, LocalSortOrder.DATE_NEWEST).map { it.name }
        )
        assertEquals(
            listOf("Alpha", "Beta"),
            LocalLibrarySort.sortFolders(folders, LocalSortOrder.DATE_OLDEST).map { it.name }
        )
    }

    @Test
    fun enabledLocalFolders_excludesDisabledAndEmptyFolders() {
        val enabled = folder("a", "A", "/a", listOf(localTrack("1")))
        val disabled = folder("b", "B", "/b", listOf(localTrack("2")))
        val empty = folder("c", "C", "/c", emptyList())

        val result = LocalLibrarySort.enabledLocalFolders(listOf(enabled, disabled, empty), setOf("b"))

        assertEquals(listOf("a"), result.map { it.id })
    }

    @Test
    fun enabledLocalTracks_onlyReturnsEnabledFolderTracks() {
        val enabled = folder("a", "A", "/a", listOf(localTrack("1")))
        val disabled = folder("b", "B", "/b", listOf(localTrack("2")))

        val result = LocalLibrarySort.enabledLocalTracks(listOf(enabled, disabled), setOf("b"))

        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun filters_matchCaseInsensitiveTextAndIgnoreBlankQueries() {
        val tracks = listOf(
            localTrack("1", title = "Alpha Song", artist = "Artist"),
            localTrack("2", title = "Beta Song", artist = "Other")
        )
        assertEquals(2, filterLocalTracks(tracks, "  ").size)
        assertEquals(listOf("1"), filterLocalTracks(tracks, "ART").map { it.id })
        assertTrue(filterLocalTracks(tracks, "missing").isEmpty())

        val folders = listOf(
            folder("a", "Alpha", "Music/Alpha", emptyList()),
            folder("b", "Second", "Music/Second", emptyList())
        )
        assertEquals(listOf("b"), filterLocalFolders(folders, "second").map { it.id })

        val albums = LocalLibrarySort.buildAlbums(
            listOf(
                localTrack("1", album = "First Album", albumId = "a"),
                localTrack("2", album = "Second Album", albumId = "b")
            )
        )
        assertEquals(listOf("b"), filterLocalAlbums(albums, "second").map { it.album.id })

        val artists = LocalLibrarySort.buildArtists(
            listOf(
                localTrack("1", artist = "First Artist"),
                localTrack("2", artist = "Second Artist")
            )
        )
        assertEquals(listOf("Second Artist"), filterLocalArtists(artists, "second").map { it.artist.name })
    }

    @Test
    fun tracksForAlbum_matchesFallbackKeyForBlankAlbumId() {
        val loose = localTrack("1", album = "Loose", albumId = "")

        assertEquals(listOf("1"), LocalLibrarySort.tracksForAlbum(listOf(loose), "local_album:loose").map { it.id })
    }

    @Test
    fun subTabDefaultsAndSortOptions_matchTheDesign() {
        assertEquals(LocalSortOrder.DATE_NEWEST, LocalFilesSubTab.SONGS.defaultSortOrder())
        assertEquals(LocalSortOrder.NAME_ASC, LocalFilesSubTab.ALBUMS.defaultSortOrder())
        assertTrue(
            LocalFilesSubTab.SONGS.sortOptions().containsAll(
                listOf(LocalSortOrder.ARTIST_ASC, LocalSortOrder.DURATION_LONGEST)
            )
        )
        assertFalse(LocalFilesSubTab.ALBUMS.sortOptions().contains(LocalSortOrder.DURATION_LONGEST))
    }

    private fun localTrack(
        id: String,
        title: String = id,
        artist: String = "Artist",
        album: String = "Album",
        albumId: String = "local_folder_1",
        durationSeconds: Int = 100,
        dateAddedSeconds: Long = 0L
    ) = NaviromTrack(
        id = id,
        title = title,
        artist = artist,
        artistId = "local_folder_1",
        album = album,
        albumId = albumId,
        durationSeconds = durationSeconds,
        dateAddedSeconds = dateAddedSeconds
    )

    private fun folder(
        id: String,
        name: String,
        displayPath: String,
        tracks: List<NaviromTrack>
    ) = LocalMusicFolder(
        id = id,
        name = name,
        path = "/music/$id",
        displayPath = displayPath,
        trackCount = tracks.size,
        totalDurationSeconds = tracks.sumOf { it.durationSeconds },
        tracks = tracks
    )
}
