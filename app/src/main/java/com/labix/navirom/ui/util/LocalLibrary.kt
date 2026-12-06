package com.labix.navirom.ui.util

import com.labix.navirom.data.local.LocalArtistCatalog
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.NaviromAlbum
import com.labix.navirom.data.model.NaviromArtist
import com.labix.navirom.data.model.NaviromTrack

enum class LocalFilesSubTab(val labelKey: String) {
    FOLDERS("local_tab_folders"),
    SONGS("subtab_songs"),
    ALBUMS("subtab_albums"),
    ARTISTS("subtab_artists")
}

enum class LocalSortOrder(val labelKey: String) {
    NAME_ASC("sort_name"),
    NAME_DESC("sort_name_desc"),
    DATE_NEWEST("sort_recent"),
    DATE_OLDEST("sort_oldest"),
    ARTIST_ASC("sort_artist"),
    DURATION_LONGEST("sort_duration_longest"),
    DURATION_SHORTEST("sort_duration_shortest")
}

data class LocalAlbumGroup(
    val album: NaviromAlbum,
    val tracks: List<NaviromTrack>
)

data class LocalArtistGroup(
    val artist: NaviromArtist,
    val tracks: List<NaviromTrack>
)

object LocalLibrarySort {

    fun enabledLocalFolders(
        folders: List<LocalMusicFolder>,
        disabledFolderIds: Set<String>
    ): List<LocalMusicFolder> =
        folders.filter { it.id !in disabledFolderIds && it.tracks.isNotEmpty() }

    fun enabledLocalTracks(
        folders: List<LocalMusicFolder>,
        disabledFolderIds: Set<String>
    ): List<NaviromTrack> =
        enabledLocalFolders(folders, disabledFolderIds).flatMap { it.tracks }

    fun buildAlbums(tracks: List<NaviromTrack>): List<LocalAlbumGroup> =
        tracks
            .groupBy(::albumKey)
            .map { (key, albumTracks) ->
                val first = albumTracks.first()
                LocalAlbumGroup(
                    album = NaviromAlbum(
                        id = key,
                        name = first.album.ifBlank { "Unknown Album" },
                        artist = first.artist,
                        artistId = first.artistId,
                        coverArt = first.coverArtId,
                        coverArtUrl = first.coverArtUrl,
                        songCount = albumTracks.size,
                        durationSeconds = albumTracks.sumOf { it.durationSeconds },
                        year = albumTracks.mapNotNull { it.year }.firstOrNull(),
                        genre = albumTracks.map { it.genre }.firstOrNull { it.isNotBlank() }.orEmpty()
                    ),
                    tracks = albumTracks
                )
            }
            .sortedBy { it.album.name.lowercase() }

    fun buildArtists(tracks: List<NaviromTrack>): List<LocalArtistGroup> =
        tracks
            .flatMap { track ->
                val names = LocalArtistCatalog.artistNames(track.artist)
                    .ifEmpty { listOf("Unknown Artist") }
                names.map { it to track }
            }
            .groupBy({ it.first }, { it.second })
            .map { (name, creditedTracks) ->
                val uniqueTracks = creditedTracks.distinctBy { it.id }
                LocalArtistGroup(
                    artist = NaviromArtist(
                        id = "local_artist:${name.lowercase()}",
                        name = name,
                        coverArt = uniqueTracks.first().coverArtId,
                        coverArtUrl = uniqueTracks.first().coverArtUrl,
                        albumCount = uniqueTracks.map(::albumKey).distinct().size
                    ),
                    tracks = uniqueTracks
                )
            }
            .sortedBy { it.artist.name.lowercase() }

    fun sortTracks(tracks: List<NaviromTrack>, order: LocalSortOrder): List<NaviromTrack> =
        when (order) {
            LocalSortOrder.NAME_ASC -> tracks.sortedWith(
                compareBy({ it.title.lowercase() }, { it.artist.lowercase() })
            )
            LocalSortOrder.NAME_DESC -> tracks.sortedWith(
                compareByDescending<NaviromTrack> { it.title.lowercase() }
                    .thenBy { it.artist.lowercase() }
            )
            LocalSortOrder.DATE_NEWEST -> tracks.sortedWith(
                compareByDescending<NaviromTrack> { it.dateAddedSeconds }
                    .thenBy { it.title.lowercase() }
            )
            LocalSortOrder.DATE_OLDEST -> tracks.sortedWith(
                compareBy<NaviromTrack> { it.knownAddedDate() }
                    .thenBy { it.title.lowercase() }
            )
            LocalSortOrder.ARTIST_ASC -> tracks.sortedWith(
                compareBy({ it.artist.lowercase() }, { it.title.lowercase() })
            )
            LocalSortOrder.DURATION_LONGEST -> tracks.sortedWith(
                compareByDescending<NaviromTrack> { it.durationSeconds }
                    .thenBy { it.title.lowercase() }
            )
            LocalSortOrder.DURATION_SHORTEST -> tracks.sortedWith(
                compareBy<NaviromTrack> { it.durationSeconds }
                    .thenBy { it.title.lowercase() }
            )
        }

    fun sortFolders(folders: List<LocalMusicFolder>, order: LocalSortOrder): List<LocalMusicFolder> =
        when (order) {
            LocalSortOrder.DATE_NEWEST -> folders.sortedWith(
                compareByDescending<LocalMusicFolder> { it.newestAddedDate() }
                    .thenBy { it.name.lowercase() }
            )
            LocalSortOrder.DATE_OLDEST -> folders.sortedWith(
                compareBy<LocalMusicFolder> { it.oldestKnownAddedDate() }
                    .thenBy { it.name.lowercase() }
            )
            LocalSortOrder.NAME_DESC -> folders.sortedByDescending { it.name.lowercase() }
            else -> folders.sortedBy { it.name.lowercase() }
        }

    fun sortAlbums(albums: List<LocalAlbumGroup>, order: LocalSortOrder): List<LocalAlbumGroup> =
        when (order) {
            LocalSortOrder.DATE_NEWEST -> albums.sortedWith(
                compareByDescending<LocalAlbumGroup> { it.newestAddedDate() }
                    .thenBy { it.album.name.lowercase() }
            )
            LocalSortOrder.DATE_OLDEST -> albums.sortedWith(
                compareBy<LocalAlbumGroup> { it.oldestKnownAddedDate() }
                    .thenBy { it.album.name.lowercase() }
            )
            LocalSortOrder.NAME_DESC -> albums.sortedWith(
                compareByDescending<LocalAlbumGroup> { it.album.name.lowercase() }
                    .thenBy { it.album.artist.lowercase() }
            )
            LocalSortOrder.ARTIST_ASC -> albums.sortedWith(
                compareBy({ it.album.artist.lowercase() }, { it.album.name.lowercase() })
            )
            else -> albums.sortedWith(
                compareBy({ it.album.name.lowercase() }, { it.album.artist.lowercase() })
            )
        }

    fun sortArtists(artists: List<LocalArtistGroup>, order: LocalSortOrder): List<LocalArtistGroup> =
        when (order) {
            LocalSortOrder.DATE_NEWEST -> artists.sortedWith(
                compareByDescending<LocalArtistGroup> { it.newestAddedDate() }
                    .thenBy { it.artist.name.lowercase() }
            )
            LocalSortOrder.DATE_OLDEST -> artists.sortedWith(
                compareBy<LocalArtistGroup> { it.oldestKnownAddedDate() }
                    .thenBy { it.artist.name.lowercase() }
            )
            LocalSortOrder.NAME_DESC -> artists.sortedByDescending { it.artist.name.lowercase() }
            else -> artists.sortedBy { it.artist.name.lowercase() }
        }

    fun tracksForAlbum(tracks: List<NaviromTrack>, albumId: String): List<NaviromTrack> =
        tracks.filter { albumKey(it) == albumId }
}

fun LocalFilesSubTab.sortOptions(): List<LocalSortOrder> = when (this) {
    LocalFilesSubTab.FOLDERS -> listOf(
        LocalSortOrder.DATE_NEWEST,
        LocalSortOrder.DATE_OLDEST,
        LocalSortOrder.NAME_ASC,
        LocalSortOrder.NAME_DESC
    )
    LocalFilesSubTab.SONGS -> listOf(
        LocalSortOrder.DATE_NEWEST,
        LocalSortOrder.DATE_OLDEST,
        LocalSortOrder.NAME_ASC,
        LocalSortOrder.NAME_DESC,
        LocalSortOrder.ARTIST_ASC,
        LocalSortOrder.DURATION_LONGEST,
        LocalSortOrder.DURATION_SHORTEST
    )
    LocalFilesSubTab.ALBUMS -> listOf(
        LocalSortOrder.DATE_NEWEST,
        LocalSortOrder.DATE_OLDEST,
        LocalSortOrder.NAME_ASC,
        LocalSortOrder.NAME_DESC,
        LocalSortOrder.ARTIST_ASC
    )
    LocalFilesSubTab.ARTISTS -> listOf(
        LocalSortOrder.DATE_NEWEST,
        LocalSortOrder.DATE_OLDEST,
        LocalSortOrder.NAME_ASC,
        LocalSortOrder.NAME_DESC
    )
}

fun LocalFilesSubTab.defaultSortOrder(): LocalSortOrder =
    if (this == LocalFilesSubTab.SONGS) LocalSortOrder.DATE_NEWEST else LocalSortOrder.NAME_ASC

fun filterLocalFolders(folders: List<LocalMusicFolder>, query: String): List<LocalMusicFolder> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return folders
    return folders.filter {
        it.name.contains(trimmed, ignoreCase = true) ||
            it.displayPath.contains(trimmed, ignoreCase = true)
    }
}

fun filterLocalTracks(tracks: List<NaviromTrack>, query: String): List<NaviromTrack> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return tracks
    return tracks.filter {
        it.title.contains(trimmed, ignoreCase = true) ||
            it.artist.contains(trimmed, ignoreCase = true) ||
            it.album.contains(trimmed, ignoreCase = true)
    }
}

fun filterLocalAlbums(albums: List<LocalAlbumGroup>, query: String): List<LocalAlbumGroup> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return albums
    return albums.filter { it.album.name.contains(trimmed, ignoreCase = true) }
}

fun filterLocalArtists(artists: List<LocalArtistGroup>, query: String): List<LocalArtistGroup> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return artists
    return artists.filter { it.artist.name.contains(trimmed, ignoreCase = true) }
}

private fun albumKey(track: NaviromTrack): String =
    track.albumId.ifBlank { "local_album:${track.album.trim().lowercase()}" }

private fun NaviromTrack.knownAddedDate(): Long =
    dateAddedSeconds.takeIf { it > 0L } ?: Long.MAX_VALUE

private fun LocalMusicFolder.newestAddedDate(): Long =
    tracks.maxOfOrNull { it.dateAddedSeconds } ?: 0L

private fun LocalMusicFolder.oldestKnownAddedDate(): Long =
    tracks.minOfOrNull { it.knownAddedDate() } ?: Long.MAX_VALUE

private fun LocalAlbumGroup.newestAddedDate(): Long =
    tracks.maxOfOrNull { it.dateAddedSeconds } ?: 0L

private fun LocalAlbumGroup.oldestKnownAddedDate(): Long =
    tracks.minOfOrNull { it.knownAddedDate() } ?: Long.MAX_VALUE

private fun LocalArtistGroup.newestAddedDate(): Long =
    tracks.maxOfOrNull { it.dateAddedSeconds } ?: 0L

private fun LocalArtistGroup.oldestKnownAddedDate(): Long =
    tracks.minOfOrNull { it.knownAddedDate() } ?: Long.MAX_VALUE
