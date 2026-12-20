package com.labix.navirom.data.api

import android.util.Log
import com.labix.navirom.data.api.dto.SubsonicRootResponse
import com.labix.navirom.data.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

import com.labix.navirom.diagnostics.AppDiagnostics
import com.labix.navirom.diagnostics.DiagnosticCodes
import com.labix.navirom.ui.util.TrackOrderingHelper

class NaviromSubsonicClient(
    private val okHttpClient: OkHttpClient = HttpClientProvider.client
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val rootAdapter = moshi.adapter(SubsonicRootResponse::class.java)

    var serverUrl: String = ""
    var alternativeServerUrl: String = ""

    @Volatile
    private var lastPrimaryProbeAt = 0L

    @Volatile
    var activeServerUrl: String = ""

    var username: String = ""
    var password: String = ""
    var clientName: String = "Navirom"
    var apiVersion: String = "1.16.1"
    var activeMusicFolderId: String? = null

    /**
     * [useTokenAuth] is kept for call-site compatibility and ignored: Subsonic
     * salted-token auth is the only mode, the password never goes in a URL.
     */
    @Suppress("UNUSED_PARAMETER")
    fun configure(
        serverUrl: String,
        username: String,
        password: String,
        useTokenAuth: Boolean = true,
        alternativeServerUrl: String = ""
    ) {
        var cleanUrl = serverUrl.trim()
        if (cleanUrl.isNotEmpty()) {
            if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
                cleanUrl = "http://$cleanUrl"
            }
            cleanUrl = cleanUrl.removeSuffix("/")
        }
        this.serverUrl = cleanUrl

        var cleanAltUrl = alternativeServerUrl.trim()
        if (cleanAltUrl.isNotEmpty()) {
            if (!cleanAltUrl.startsWith("http://", ignoreCase = true) && !cleanAltUrl.startsWith("https://", ignoreCase = true)) {
                val proto = if (cleanUrl.startsWith("https://", ignoreCase = true)) "https" else "http"
                cleanAltUrl = "$proto://$cleanAltUrl"
            }
            cleanAltUrl = cleanAltUrl.removeSuffix("/")
        }
        this.alternativeServerUrl = cleanAltUrl

        this.username = username.trim()
        this.password = password

        // Default active server URL to primary if not set or invalid
        if (this.activeServerUrl.isBlank() || (this.activeServerUrl != this.serverUrl && this.activeServerUrl != this.alternativeServerUrl)) {
            this.activeServerUrl = if (this.serverUrl.isNotEmpty()) this.serverUrl else this.alternativeServerUrl
        }
    }

    private fun md5(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildUrl(endpoint: String, queryParams: Map<String, String> = emptyMap()): HttpUrl? {
        val baseUrlToUse = if (activeServerUrl.isNotBlank()) activeServerUrl else serverUrl
        if (baseUrlToUse.isBlank()) return null
        if (username.isBlank()) {
            Log.w("SubsonicClient", "Cannot build URL for '$endpoint' because username is empty")
            return null
        }
        val fullEndpointUrl = "${baseUrlToUse.removeSuffix("/")}/rest/$endpoint"
        val httpUrlBuilder = fullEndpointUrl.toHttpUrlOrNull()?.newBuilder() ?: return null

        httpUrlBuilder.addQueryParameter("u", username)
        httpUrlBuilder.addQueryParameter("v", apiVersion)
        httpUrlBuilder.addQueryParameter("c", clientName)
        httpUrlBuilder.addQueryParameter("f", "json")

        val salt = UUID.randomUUID().toString().replace("-", "").take(12)
        val token = md5(password + salt)
        httpUrlBuilder.addQueryParameter("t", token)
        httpUrlBuilder.addQueryParameter("s", salt)

        queryParams.forEach { (key, value) ->
            httpUrlBuilder.addQueryParameter(key, value)
        }

        return httpUrlBuilder.build()
    }

    
    fun resolveUrl(url: String): String {
        if (url.isBlank()) return ""
        val activePrefix = activeServerUrl
        if (activePrefix.isBlank()) return url
        
        val primary = serverUrl
        val alt = alternativeServerUrl
        
        if (primary.isNotBlank() && url.startsWith(primary) && activePrefix != primary) {
            return url.replaceFirst(primary, activePrefix)
        }
        if (alt.isNotBlank() && url.startsWith(alt) && activePrefix != alt) {
            return url.replaceFirst(alt, activePrefix)
        }
        return url
    }

    fun getStreamUrl(trackId: String): String {
        val url = buildUrl("stream.view", mapOf("id" to trackId))
        return url?.toString() ?: ""
    }

    fun getCoverArtUrl(coverArtId: String, size: Int = 500): String {
        if (coverArtId.isBlank()) return ""
        val url = buildUrl("getCoverArt.view", mapOf("id" to coverArtId, "size" to size.toString()))
        return url?.toString() ?: ""
    }

    private enum class FailureKind { UNREACHABLE, HTTP, AUTH, BAD_RESPONSE }

    private class AttemptFailure(
        val kind: FailureKind,
        val cause: Throwable,
        val statusCode: Int? = null
    )

    private sealed interface Attempt<out T> {
        data class Success<T>(val value: T) : Attempt<T>
        data class Failure(val error: AttemptFailure) : Attempt<Nothing>
    }

    private fun activeBaseUrl(): String = if (activeServerUrl.isNotBlank()) activeServerUrl else serverUrl

    /** The configured host that is not currently active, if any. */
    private fun otherBaseUrl(): String? {
        val other = if (activeServerUrl == serverUrl) alternativeServerUrl else serverUrl
        return other.takeIf { it.isNotBlank() && it != activeServerUrl }
    }

    /** Rebuilds a stored stream/cover-art URL against the other configured host. */
    fun resolveUrlOnOtherHost(url: String): String? {
        if (url.isBlank()) return null
        val target = otherBaseUrl() ?: return null
        val from = when {
            serverUrl.isNotBlank() && url.startsWith(serverUrl) -> serverUrl
            alternativeServerUrl.isNotBlank() && url.startsWith(alternativeServerUrl) -> alternativeServerUrl
            else -> return null
        }
        if (from == target) return null
        return target + url.removePrefix(from)
    }

    private fun isRetryable(kind: FailureKind, statusCode: Int?): Boolean = when (kind) {
        FailureKind.UNREACHABLE -> true
        FailureKind.HTTP -> statusCode == null || statusCode >= 500 || statusCode == 408 || statusCode == 429
        else -> false
    }

    /**
     * While the alternative host is active, periodically probe the primary and
     * switch back as soon as it recovers instead of staying parked on the backup.
     */
    private suspend fun maybeReprobePrimary() {
        if (serverUrl.isBlank() || activeServerUrl == serverUrl) return
        val now = System.currentTimeMillis()
        if (now - lastPrimaryProbeAt < PRIMARY_REPROBE_INTERVAL_MS) return
        lastPrimaryProbeAt = now
        if (probeServer(serverUrl)) {
            Log.i("SubsonicClient", "Primary server recovered, switching back")
            synchronized(this) { activeServerUrl = serverUrl }
        }
    }

    private fun <T> attemptRequest(
        url: HttpUrl,
        transform: (SubsonicRootResponse) -> T
    ): Attempt<T> {
        return try {
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val kind = if (response.code == 401 || response.code == 403) FailureKind.AUTH else FailureKind.HTTP
                    return Attempt.Failure(
                        AttemptFailure(kind, Exception("HTTP Error: ${response.code}"), response.code)
                    )
                }
                val bodyString = response.body?.string()
                    ?: return Attempt.Failure(AttemptFailure(FailureKind.BAD_RESPONSE, Exception("Empty response body")))
                val root = rootAdapter.fromJson(bodyString)
                    ?: return Attempt.Failure(AttemptFailure(FailureKind.BAD_RESPONSE, Exception("Failed to parse JSON")))
                val subResponse = root.subsonicResponse
                    ?: return Attempt.Failure(
                        AttemptFailure(FailureKind.BAD_RESPONSE, Exception("Missing Subsonic response object"))
                    )
                if (subResponse.status != "ok") {
                    val code = subResponse.error?.code ?: -1
                    val message = subResponse.error?.message ?: "Subsonic Error Code $code"
                    val kind = if (code in 40..44) FailureKind.AUTH else FailureKind.BAD_RESPONSE
                    return Attempt.Failure(AttemptFailure(kind, Exception(message), code))
                }
                Attempt.Success(transform(root))
            }
        } catch (e: Exception) {
            Attempt.Failure(AttemptFailure(FailureKind.UNREACHABLE, e))
        }
    }

    private fun logRequestFailure(endpoint: String, error: AttemptFailure) {
        val host = UrlRedaction.redact(activeBaseUrl())
        if (error.kind == FailureKind.AUTH) {
            Log.w("SubsonicClient", "Auth failure for '$endpoint': ${error.cause.message}")
            return
        }
        if (endpoint.startsWith("getLyrics")) {
            Log.d("SubsonicClient", "Lyrics lookup for '$endpoint' failed: ${error.cause.message}")
            return
        }
        val code = when (error.kind) {
            FailureKind.UNREACHABLE -> DiagnosticCodes.NET_CONNECT_FAIL_201
            FailureKind.HTTP -> DiagnosticCodes.NET_HTTP_ERROR_202
            else -> DiagnosticCodes.NET_JSON_PARSE_203
        }
        // Never log the request URL: the Subsonic token/salt lives in its query string.
        AppDiagnostics.logError(
            errorCode = code,
            tag = "SubsonicClient",
            message = "Request '$endpoint' failed on $host: ${error.cause.message}",
            throwable = error.cause.takeIf { error.kind == FailureKind.UNREACHABLE },
            contextInfo = "Host: $host (query parameters redacted)"
        )
    }

    /**
     * One request with: bounded retry on the same host, then a live probe of the
     * other host before switching. Auth and malformed-response failures are never
     * failed over.
     */
    private suspend fun <T> executeRequest(
        endpoint: String,
        params: Map<String, String> = emptyMap(),
        transform: (SubsonicRootResponse) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        if (username.isBlank() || activeBaseUrl().isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Username or server URL is not configured for $endpoint")
            )
        }

        maybeReprobePrimary()

        var failure: AttemptFailure? = null
        var attemptIndex = 0
        while (attemptIndex < SAME_HOST_ATTEMPTS) {
            val url = buildUrl(endpoint, params)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid server URL for $endpoint"))
            when (val attempt = attemptRequest(url, transform)) {
                is Attempt.Success -> return@withContext Result.success(attempt.value)
                is Attempt.Failure -> {
                    failure = attempt.error
                    if (!isRetryable(attempt.error.kind, attempt.error.statusCode)) break
                    if (attemptIndex < SAME_HOST_ATTEMPTS - 1) delay(RETRY_BACKOFF_MS)
                }
            }
            attemptIndex++
        }

        val lastFailure = failure ?: AttemptFailure(FailureKind.UNREACHABLE, Exception("Request failed"))
        var finalFailure = lastFailure
        val failoverHost = otherBaseUrl()
        if (failoverHost != null && isRetryable(lastFailure.kind, lastFailure.statusCode)) {
            Log.w("SubsonicClient", "Request '$endpoint' failed, probing alternative host")
            if (probeServer(failoverHost)) {
                synchronized(this@NaviromSubsonicClient) { activeServerUrl = failoverHost }
                val url = buildUrl(endpoint, params)
                if (url != null) {
                    when (val attempt = attemptRequest(url, transform)) {
                        is Attempt.Success -> return@withContext Result.success(attempt.value)
                        is Attempt.Failure -> finalFailure = attempt.error
                    }
                }
            } else {
                Log.w("SubsonicClient", "Alternative host did not answer the probe; staying on current host")
            }
        }

        logRequestFailure(endpoint, finalFailure)
        Result.failure(finalFailure.cause)
    }

    suspend fun ping(): Result<String> {
        return executeRequest("ping.view") { root ->
            val resp = root.subsonicResponse
            "Connected (v${resp?.version ?: "1.16.1"}, ${resp?.type ?: "Navidrome"} ${resp?.serverVersion ?: ""})"
        }
    }

    suspend fun probeServer(candidateUrl: String, timeoutMs: Long = 1500L): Boolean = withContext(Dispatchers.IO) {
        var cleanUrl = candidateUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://$cleanUrl"
        }
        cleanUrl = cleanUrl.removeSuffix("/")
        val pingUrl = "$cleanUrl/rest/ping.view?u=probe&v=1.16.1&c=Navirom&f=json".toHttpUrlOrNull() ?: return@withContext false

        try {
            val request = Request.Builder().url(pingUrl).build()
            val probeClient = okHttpClient.newBuilder()
                .callTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
                .build()
            probeClient.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                body.contains("subsonic-response", ignoreCase = true) || (response.isSuccessful && body.contains("status"))
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun getMusicFolders(): Result<List<com.labix.navirom.data.api.dto.MusicFolderDto>> {
        return executeRequest("getMusicFolders.view") { root ->
            root.subsonicResponse?.musicFolders?.musicFolder ?: emptyList()
        }
    }

    suspend fun getServerSongsPage(
        query: String,
        offset: Int,
        size: Int,
        musicFolderId: String? = null
    ): Result<PagedResult<NaviromTrack>> {
        val params = serverSearchParams(query, musicFolderId).apply {
            put("songCount", size.toString())
            put("songOffset", offset.toString())
            put("albumCount", "0")
            put("artistCount", "0")
        }
        return executeRequest("search3.view", params) { root ->
            val result = root.subsonicResponse?.searchResult3
            val items = parseSearchResult(result).third
            PagedResult(items, items.size == size)
        }
    }

    suspend fun getServerAlbumsPage(
        query: String,
        offset: Int,
        size: Int,
        sort: ServerAlbumSort,
        musicFolderId: String? = null
    ): Result<PagedResult<NaviromAlbum>> {
        if (query.isBlank()) {
            val params = mutableMapOf(
                "type" to if (sort == ServerAlbumSort.NAME) "alphabeticalByName" else "alphabeticalByArtist",
                "size" to size.toString(),
                "offset" to offset.toString()
            )
            musicFolderId?.let { params["musicFolderId"] = it }
            return executeRequest("getAlbumList2.view", params) { root ->
                val items = (root.subsonicResponse?.albumList2?.album ?: emptyList()).map { dto ->
                    NaviromAlbum(
                        id = dto.id,
                        name = dto.name.ifBlank { dto.title ?: "Untitled Album" },
                        artist = dto.artist ?: "Unknown Artist",
                        artistId = dto.artistId ?: "",
                        coverArt = dto.coverArt ?: "",
                        coverArtUrl = getCoverArtUrl(dto.coverArt ?: dto.id),
                        songCount = dto.songCount ?: 0,
                        durationSeconds = dto.duration ?: 0,
                        year = dto.year,
                        genre = dto.genre ?: ""
                    )
                }
                PagedResult(items, items.size == size)
            }
        }

        val params = serverSearchParams(query, musicFolderId).apply {
            put("songCount", "0")
            put("albumCount", size.toString())
            put("albumOffset", offset.toString())
            put("artistCount", "0")
        }
        return executeRequest("search3.view", params) { root ->
            val items = parseSearchResult(root.subsonicResponse?.searchResult3).second
            PagedResult(items, items.size == size)
        }
    }

    suspend fun getServerArtistsPage(
        query: String,
        offset: Int,
        size: Int,
        musicFolderId: String? = null
    ): Result<PagedResult<NaviromArtist>> {
        val params = serverSearchParams(query, musicFolderId).apply {
            put("songCount", "0")
            put("albumCount", "0")
            put("artistCount", size.toString())
            put("artistOffset", offset.toString())
        }
        return executeRequest("search3.view", params) { root ->
            val items = parseSearchResult(root.subsonicResponse?.searchResult3).first
            PagedResult(items, items.size == size)
        }
    }

    private fun serverSearchParams(query: String, musicFolderId: String?): MutableMap<String, String> =
        mutableMapOf("query" to query).apply {
            musicFolderId?.let { put("musicFolderId", it) }
        }

    suspend fun getAlbums(type: String = "newest", size: Int = 100): Result<List<NaviromAlbum>> {
        val params = mutableMapOf("type" to type, "size" to size.toString())
        activeMusicFolderId?.let { params["musicFolderId"] = it }
        return executeRequest("getAlbumList2.view", params) { root ->
            val albums = root.subsonicResponse?.albumList2?.album ?: emptyList()
            albums.map { dto ->
                NaviromAlbum(
                    id = dto.id,
                    name = dto.name.ifBlank { dto.title ?: "Untitled Album" },
                    artist = dto.artist ?: "Unknown Artist",
                    artistId = dto.artistId ?: "",
                    coverArt = dto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(dto.coverArt ?: dto.id),
                    songCount = dto.songCount ?: 0,
                    durationSeconds = dto.duration ?: 0,
                    year = dto.year,
                    genre = dto.genre ?: ""
                )
            }
        }
    }

    suspend fun getAlbumDetails(albumId: String): Result<Pair<NaviromAlbum, List<NaviromTrack>>> {
        return executeRequest("getAlbum.view", mapOf("id" to albumId)) { root ->
            val albumDto = root.subsonicResponse?.album
            val dirDto = root.subsonicResponse?.directory
            if (albumDto == null && dirDto == null) {
                throw IllegalStateException("Album or directory details not found")
            }

            val album = if (albumDto != null) {
                NaviromAlbum(
                    id = albumDto.id,
                    name = albumDto.name,
                    artist = albumDto.artist ?: "Unknown Artist",
                    artistId = albumDto.artistId ?: "",
                    coverArt = albumDto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(albumDto.coverArt ?: albumDto.id),
                    songCount = albumDto.songCount ?: albumDto.song.size,
                    durationSeconds = albumDto.duration ?: 0,
                    year = albumDto.year,
                    genre = albumDto.genre ?: ""
                )
            } else {
                val songs = dirDto!!.song.ifEmpty { dirDto.child }
                NaviromAlbum(
                    id = dirDto.id,
                    name = dirDto.name,
                    artist = songs.firstOrNull()?.artist ?: "Unknown Artist",
                    artistId = songs.firstOrNull()?.artistId ?: "",
                    coverArt = songs.firstOrNull()?.coverArt ?: dirDto.id,
                    coverArtUrl = getCoverArtUrl(songs.firstOrNull()?.coverArt ?: dirDto.id),
                    songCount = songs.size,
                    durationSeconds = songs.sumOf { it.duration ?: 0 },
                    year = songs.firstOrNull()?.year,
                    genre = songs.firstOrNull()?.genre ?: ""
                )
            }

            val rawSongs = albumDto?.song ?: dirDto?.song?.ifEmpty { dirDto.child } ?: emptyList()
            val tracks = rawSongs.filter { !it.isDir }.map { songDto ->
                NaviromTrack(
                    id = songDto.id,
                    title = songDto.title.ifBlank { "Untitled Track" },
                    artist = songDto.artist ?: album.artist,
                    artistId = songDto.artistId ?: album.artistId,
                    album = songDto.album ?: album.name,
                    albumId = songDto.albumId ?: album.id,
                    durationSeconds = songDto.duration ?: 0,
                    coverArtId = songDto.coverArt ?: album.coverArt,
                    coverArtUrl = getCoverArtUrl(songDto.coverArt ?: songDto.id),
                    streamUrl = getStreamUrl(songDto.id),
                    path = songDto.path ?: "",
                    year = songDto.year ?: album.year,
                    genre = songDto.genre ?: album.genre,
                    bitRate = songDto.bitRate,
                    suffix = songDto.suffix ?: "mp3",
                    trackNumber = songDto.track,
                    discNumber = songDto.discNumber,
                    isFavorite = songDto.starred != null,
                    sizeBytes = songDto.size ?: 0L
                )
            }

            val sortedTracks = TrackOrderingHelper.sortAlbumTracks(tracks)
            Pair(album, sortedTracks)
        }
    }

    suspend fun getArtists(): Result<List<NaviromArtist>> {
        val params = mutableMapOf<String, String>()
        activeMusicFolderId?.let { params["musicFolderId"] = it }
        return executeRequest("getArtists.view", params) { root ->
            val indices = root.subsonicResponse?.artists?.index ?: emptyList()
            val list = mutableListOf<NaviromArtist>()
            for (idx in indices) {
                for (artist in idx.artist) {
                    list.add(
                        NaviromArtist(
                            id = artist.id,
                            name = artist.name,
                            coverArt = artist.coverArt ?: "",
                            coverArtUrl = getCoverArtUrl(artist.coverArt ?: artist.id),
                            albumCount = artist.albumCount ?: 0
                        )
                    )
                }
            }
            list.sortedBy { it.name.lowercase() }
        }
    }

    suspend fun getArtistDetails(artistId: String): Result<Pair<NaviromArtist, List<NaviromAlbum>>> {
        val params = mutableMapOf("id" to artistId)
        return executeRequest("getArtist.view", params) { root ->
            val artistDto = root.subsonicResponse?.artist ?: throw Exception("Artist details not found")
            val artist = NaviromArtist(
                id = artistDto.id,
                name = artistDto.name,
                coverArt = artistDto.coverArt ?: "",
                coverArtUrl = getCoverArtUrl(artistDto.coverArt ?: artistDto.id),
                albumCount = artistDto.albumCount ?: 0
            )
            val albums = artistDto.album.map { dto ->
                NaviromAlbum(
                    id = dto.id,
                    name = dto.name.ifBlank { dto.title ?: "" },
                    artist = dto.artist ?: artist.name,
                    artistId = dto.artistId ?: artist.id,
                    coverArt = dto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(dto.coverArt ?: dto.id),
                    songCount = dto.songCount ?: 0,
                    year = dto.year
                )
            }
            Pair(artist, albums)
        }
    }

    suspend fun getPlaylists(): Result<List<NaviromPlaylist>> {
        return executeRequest("getPlaylists.view") { root ->
            val list = root.subsonicResponse?.playlists?.playlist ?: emptyList()
            list.map { dto ->
                NaviromPlaylist(
                    id = dto.id,
                    name = dto.name,
                    comment = dto.comment ?: "",
                    songCount = dto.songCount,
                    durationSeconds = dto.duration,
                    isPublic = dto.public ?: false,
                    created = dto.created ?: "",
                    coverArt = dto.coverArt ?: "",
                    isLocal = false
                )
            }
        }
    }

    suspend fun getPlaylistDetails(playlistId: String): Result<Pair<NaviromPlaylist, List<NaviromTrack>>> {
        return executeRequest("getPlaylist.view", mapOf("id" to playlistId)) { root ->
            val pDto = root.subsonicResponse?.playlist ?: throw IllegalStateException("Playlist not found")
            val playlist = NaviromPlaylist(
                id = pDto.id,
                name = pDto.name,
                comment = pDto.comment ?: "",
                songCount = pDto.songCount,
                durationSeconds = pDto.duration,
                isPublic = pDto.public ?: false,
                coverArt = pDto.coverArt ?: "",
                isLocal = false
            )

            val tracks = pDto.entry.map { songDto ->
                NaviromTrack(
                    id = songDto.id,
                    title = songDto.title.ifBlank { "Untitled Track" },
                    artist = songDto.artist ?: "Unknown Artist",
                    artistId = songDto.artistId ?: "",
                    album = songDto.album ?: "Unknown Album",
                    albumId = songDto.albumId ?: "",
                    durationSeconds = songDto.duration ?: 0,
                    coverArtId = songDto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(songDto.coverArt ?: songDto.id),
                    streamUrl = getStreamUrl(songDto.id),
                    year = songDto.year,
                    genre = songDto.genre ?: "",
                    suffix = songDto.suffix ?: "mp3",
                    trackNumber = songDto.track,
                    isFavorite = songDto.starred != null,
                    sizeBytes = songDto.size ?: 0L
                )
            }

            Pair(playlist, tracks)
        }
    }

    suspend fun createPlaylist(name: String, songIds: List<String> = emptyList()): Result<String> {
        val params = mutableMapOf("name" to name)
        // Add songs if specified
        return executeRequest("createPlaylist.view", params) { root ->
            "Playlist created"
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return executeRequest("deletePlaylist.view", mapOf("id" to playlistId)) {
            Unit
        }
    }

    suspend fun updatePlaylist(
        playlistId: String,
        songIdToAdd: String? = null,
        songIndexToRemove: Int? = null
    ): Result<Unit> {
        val params = mutableMapOf("playlistId" to playlistId)
        songIdToAdd?.let { params["songIdToAdd"] = it }
        songIndexToRemove?.let { params["songIndexToRemove"] = it.toString() }
        return executeRequest("updatePlaylist.view", params) {
            Unit
        }
    }

    private fun parseSearchResult(result: com.labix.navirom.data.api.dto.SearchResult3Dto?): Triple<List<NaviromArtist>, List<NaviromAlbum>, List<NaviromTrack>> {
        val artists = (result?.artist ?: emptyList()).map {
            NaviromArtist(
                id = it.id,
                name = it.name,
                coverArt = it.coverArt ?: "",
                coverArtUrl = getCoverArtUrl(it.coverArt ?: it.id),
                albumCount = it.albumCount ?: 0
            )
        }
        val albums = (result?.album ?: emptyList()).map {
            NaviromAlbum(
                id = it.id,
                name = it.name.ifBlank { it.title ?: "Untitled" },
                artist = it.artist ?: "Unknown Artist",
                artistId = it.artistId ?: "",
                coverArt = it.coverArt ?: "",
                coverArtUrl = getCoverArtUrl(it.coverArt ?: it.id),
                songCount = it.songCount ?: 0,
                durationSeconds = it.duration ?: 0,
                year = it.year,
                genre = it.genre ?: ""
            )
        }
        val tracks = (result?.song ?: emptyList()).map {
            NaviromTrack(
                id = it.id,
                title = it.title,
                artist = it.artist ?: "Unknown Artist",
                artistId = it.artistId ?: "",
                album = it.album ?: "Unknown Album",
                albumId = it.albumId ?: "",
                durationSeconds = it.duration ?: 0,
                coverArtId = it.coverArt ?: "",
                coverArtUrl = getCoverArtUrl(it.coverArt ?: it.id),
                streamUrl = getStreamUrl(it.id),
                year = it.year,
                genre = it.genre ?: "",
                suffix = it.suffix ?: "mp3",
                isFavorite = it.starred != null
            )
        }
        return Triple(artists, albums, tracks)
    }

    suspend fun search(query: String): Result<Triple<List<NaviromArtist>, List<NaviromAlbum>, List<NaviromTrack>>> {
        val params = mutableMapOf("query" to query, "songCount" to "50", "albumCount" to "20", "artistCount" to "20")
        activeMusicFolderId?.let { params["musicFolderId"] = it }

        val res3 = executeRequest("search3.view", params) { root ->
            val sub = root.subsonicResponse
            parseSearchResult(sub?.searchResult3 ?: sub?.searchResult2 ?: sub?.searchResult)
        }

        if (res3.isSuccess) {
            val data = res3.getOrNull()
            if (data != null && (data.first.isNotEmpty() || data.second.isNotEmpty() || data.third.isNotEmpty())) {
                return res3
            }
        }

        // Fallback attempt to search2.view if search3 returned empty or errored
        val res2 = executeRequest("search2.view", params) { root ->
            val sub = root.subsonicResponse
            parseSearchResult(sub?.searchResult2 ?: sub?.searchResult3 ?: sub?.searchResult)
        }
        if (res2.isSuccess) {
            val data = res2.getOrNull()
            if (data != null && (data.first.isNotEmpty() || data.second.isNotEmpty() || data.third.isNotEmpty())) {
                return res2
            }
        }

        return res3
    }

    suspend fun getRandomTracks(size: Int = 30): Result<List<NaviromTrack>> {
        val params = mutableMapOf("size" to size.toString())
        activeMusicFolderId?.let { params["musicFolderId"] = it }
        return executeRequest("getRandomSongs.view", params) { root ->
            val songs = root.subsonicResponse?.randomSongs?.song ?: emptyList()
            songs.map { songDto ->
                NaviromTrack(
                    id = songDto.id,
                    title = songDto.title,
                    artist = songDto.artist ?: "Unknown Artist",
                    artistId = songDto.artistId ?: "",
                    album = songDto.album ?: "Unknown Album",
                    albumId = songDto.albumId ?: "",
                    durationSeconds = songDto.duration ?: 0,
                    coverArtId = songDto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(songDto.coverArt ?: songDto.id),
                    streamUrl = getStreamUrl(songDto.id),
                    year = songDto.year,
                    genre = songDto.genre ?: "",
                    suffix = songDto.suffix ?: "mp3",
                    isFavorite = songDto.starred != null
                )
            }
        }
    }

    suspend fun getLibrarySongs(size: Int = 500): Result<List<NaviromTrack>> {
        return getRandomTracks(size = size)
    }

    suspend fun starTrack(trackId: String, star: Boolean): Result<Unit> {
        val endpoint = if (star) "star.view" else "unstar.view"
        return executeRequest(endpoint, mapOf("id" to trackId)) {
            Unit
        }
    }

    suspend fun getStarredTracks(): Result<List<NaviromTrack>> {
        val params = mutableMapOf<String, String>()
        activeMusicFolderId?.let { params["musicFolderId"] = it }

        // Try getStarred2.view first
        val res2 = executeRequest("getStarred2.view", params) { root ->
            val starred = root.subsonicResponse?.starred2 ?: root.subsonicResponse?.starred
            starred?.song?.map { songDto ->
                NaviromTrack(
                    id = songDto.id,
                    title = songDto.title,
                    artist = songDto.artist ?: "Unknown Artist",
                    artistId = songDto.artistId ?: "",
                    album = songDto.album ?: "Unknown Album",
                    albumId = songDto.albumId ?: "",
                    durationSeconds = songDto.duration ?: 0,
                    coverArtId = songDto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(songDto.coverArt ?: songDto.id),
                    streamUrl = getStreamUrl(songDto.id),
                    year = songDto.year,
                    genre = songDto.genre ?: "",
                    suffix = songDto.suffix ?: "mp3",
                    isFavorite = true
                )
            } ?: emptyList()
        }
        if (res2.isSuccess && res2.getOrNull()?.isNotEmpty() == true) {
            return res2
        }

        // Fallback to getStarred.view
        return executeRequest("getStarred.view", params) { root ->
            val starred = root.subsonicResponse?.starred2 ?: root.subsonicResponse?.starred
            starred?.song?.map { songDto ->
                NaviromTrack(
                    id = songDto.id,
                    title = songDto.title,
                    artist = songDto.artist ?: "Unknown Artist",
                    artistId = songDto.artistId ?: "",
                    album = songDto.album ?: "Unknown Album",
                    albumId = songDto.albumId ?: "",
                    durationSeconds = songDto.duration ?: 0,
                    coverArtId = songDto.coverArt ?: "",
                    coverArtUrl = getCoverArtUrl(songDto.coverArt ?: songDto.id),
                    streamUrl = getStreamUrl(songDto.id),
                    year = songDto.year,
                    genre = songDto.genre ?: "",
                    suffix = songDto.suffix ?: "mp3",
                    isFavorite = true
                )
            } ?: emptyList()
        }
    }

    suspend fun getLyrics(artist: String, title: String, songId: String? = null): Result<String?> {
        // 1. Try getLyricsBySongId if songId is provided (OpenSubsonic)
        if (!songId.isNullOrBlank()) {
            val byIdResult = try {
                kotlinx.coroutines.withTimeout(3000L) {
                    executeRequest("getLyricsBySongId.view", mapOf("id" to songId)) { root ->
                        val structured = root.subsonicResponse?.lyricsList?.structuredLyrics?.firstOrNull()
                        if (structured != null && structured.line.isNotEmpty()) {
                            // Format into LRC text if structured lines are returned
                            structured.line.joinToString("\n") { item ->
                                val startMs = item.start ?: 0L
                                val min = startMs / 60000
                                val sec = (startMs % 60000) / 1000.0
                                "[%02d:%05.2f]%s".format(min, sec, item.value)
                            }
                        } else {
                            null
                        }
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
            if (byIdResult.isSuccess && !byIdResult.getOrNull().isNullOrBlank()) {
                return byIdResult
            }
        }

        // 2. Try standard getLyrics.view
        val params = mutableMapOf("artist" to artist, "title" to title)
        return executeRequest("getLyrics.view", params) { root ->
            root.subsonicResponse?.lyrics?.value
        }
    }

    companion object {
        private const val SAME_HOST_ATTEMPTS = 2
        private const val RETRY_BACKOFF_MS = 300L
        private const val PRIMARY_REPROBE_INTERVAL_MS = 30_000L

        fun buildAlternativeUrl(defaultProtocol: String, alternativeHost: String, defaultPort: String): String {
            val trimmed = alternativeHost.trim()
            if (trimmed.isBlank()) return ""

            if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                return trimmed.removeSuffix("/")
            }

            val proto = defaultProtocol.ifBlank { "http" }
            val cleanHost = trimmed.removeSuffix("/")

            return if (cleanHost.contains(":")) {
                "$proto://$cleanHost"
            } else if (defaultPort.isNotBlank() && defaultPort != "80" && defaultPort != "443") {
                "$proto://$cleanHost:$defaultPort"
            } else {
                "$proto://$cleanHost"
            }
        }
    }
}
