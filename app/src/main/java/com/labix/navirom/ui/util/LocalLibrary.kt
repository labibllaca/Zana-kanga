package com.labix.navirom.ui.util

import com.labix.navirom.data.local.LocalArtistCatalog
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.model.NaviromAlbum
import com.labix.navirom.data.model.NaviromArtist
import com.labix.navirom.data.model.NaviromTrack
import java.text.Normalizer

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

private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
private val WHITESPACE = Regex("\\s+")

fun normalizeSearchText(text: String): String {
    if (text.isBlank()) return ""
    val folded = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
    return COMBINING_MARKS.replace(folded, "")
        .replace('ł', 'l')
        .replace('ø', 'o')
        .replace('đ', 'd')
        .replace('æ', 'a')
        .replace('œ', 'o')
        .replace('ß', 's')
}

private fun searchTokens(query: String): List<String> =
    normalizeSearchText(query).split(WHITESPACE).filter { it.isNotEmpty() }

private fun fieldScore(field: String, token: String): Int {
    if (field.isEmpty()) return 0
    if (field == token) return 120
    if (field.startsWith(token)) return 90
    val boundaryIndex = " $token".let { needle -> field.indexOf(needle).takeIf { it >= 0 }?.plus(1) } ?: -1
    if (boundaryIndex == 0) return 80
    if (boundaryIndex > 0) return 70
    val idx = field.indexOf(token)
    if (idx < 0) return 0
    val prev = field[idx - 1]
    return if (prev.isLetterOrDigit()) 40 else 65
}

private fun matchScore(fields: List<String>, tokens: List<String>): Int {
    if (tokens.isEmpty()) return 1
    var total = 0
    for (token in tokens) {
        var best = 0
        for (field in fields) {
            val score = fieldScore(field, token)
            if (score > best) best = score
            if (best >= 120) break
        }
        if (best == 0) return 0
        total += best
    }
    return total
}

fun <T> searchAndRank(items: List<T>, query: String, fieldsOf: (T) -> List<String>): List<T> {
    val tokens = searchTokens(query)
    if (tokens.isEmpty()) return items
    return items.asSequence()
        .mapNotNull { item ->
            val score = matchScore(fieldsOf(item), tokens)
            if (score > 0) score to item else null
        }
        .sortedByDescending { it.first }
        .map { it.second }
        .toList()
}

fun filterLocalFolders(folders: List<LocalMusicFolder>, query: String): List<LocalMusicFolder> =
    searchAndRank(folders, query) { folder ->
        listOf(
            normalizeSearchText(folder.name),
            normalizeSearchText(folder.displayPath)
        )
    }

fun filterLocalTracks(tracks: List<NaviromTrack>, query: String): List<NaviromTrack> =
    searchAndRank(tracks, query) { track ->
        listOf(
            normalizeSearchText(track.title),
            normalizeSearchText(track.artist),
            normalizeSearchText(track.album)
        )
    }

fun filterLocalAlbums(albums: List<LocalAlbumGroup>, query: String): List<LocalAlbumGroup> =
    searchAndRank(albums, query) { group ->
        listOf(
            normalizeSearchText(group.album.name),
            normalizeSearchText(group.album.artist)
        )
    }

fun filterLocalArtists(artists: List<LocalArtistGroup>, query: String): List<LocalArtistGroup> =
    searchAndRank(artists, query) { group ->
        listOf(normalizeSearchText(group.artist.name))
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
