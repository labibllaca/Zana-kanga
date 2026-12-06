package com.labix.navirom.data.local

import com.labix.navirom.data.model.NaviromAlbum
import com.labix.navirom.data.model.NaviromArtist
import com.labix.navirom.data.model.NaviromTrack

internal data class LocalArtistDetails(
    val artist: NaviromArtist,
    val albums: List<NaviromAlbum>,
    val songs: List<NaviromTrack>
)

internal object LocalArtistCatalog {
    private val artistSeparator = Regex("[,&/]|\\b(?:feat|ft)\\.?(?=\\s|$)|\\bwith\\b", RegexOption.IGNORE_CASE)

    fun artistNames(artistCredit: String): List<String> =
        artistCredit.split(artistSeparator)
            .map { it.trim() }
            .filter { it.isNotBlank() }

    fun artistLookupKey(track: NaviromTrack, displayedArtist: String): String =
        if (track.artistId.startsWith("local_folder_")) {
            displayedArtist
        } else {
            track.artistId.takeIf { it.isNotBlank() } ?: displayedArtist
        }

    fun find(artistName: String, tracks: List<NaviromTrack>): LocalArtistDetails? {
        val name = artistName.trim().removePrefix("local_artist:").trim()
        if (name.isEmpty()) return null

        val songs = tracks
            .filter { credit -> artistNames(credit.artist).any { it.equals(name, ignoreCase = true) } }
            .distinctBy { it.id }
            .sortedBy { it.title.lowercase() }
        if (songs.isEmpty()) return null

        val albums = songs
            .groupBy { it.album.trim().ifEmpty { "Unknown Album" } }
            .map { (albumName, albumTracks) ->
                val firstTrack = albumTracks.first()
                NaviromAlbum(
                    id = "local_artist_album:${name.lowercase()}:$albumName",
                    name = albumName,
                    artist = name,
                    artistId = "local_artist:${name.lowercase()}",
                    coverArt = firstTrack.coverArtId,
                    coverArtUrl = firstTrack.coverArtUrl,
                    songCount = albumTracks.size,
                    durationSeconds = albumTracks.sumOf { it.durationSeconds },
                    year = albumTracks.mapNotNull { it.year }.firstOrNull(),
                    genre = albumTracks.map { it.genre }.firstOrNull { it.isNotBlank() }.orEmpty()
                )
            }
            .sortedBy { it.name.lowercase() }

        return LocalArtistDetails(
            artist = NaviromArtist(
                id = "local_artist:${name.lowercase()}",
                name = name,
                albumCount = albums.size
            ),
            albums = albums,
            songs = songs
        )
    }
}
