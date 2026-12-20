package com.labix

import com.labix.navirom.data.api.NaviromSubsonicClient
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.labix.navirom.data.api.ServerAlbumSort

class NaviromSubsonicClientPagingTest {
    @Test
    fun songPageRequestsOnlySongsAtTheRequestedOffsetAndFolder() = runBlocking {
        val recorder = RecordingInterceptor(songResponse("song-51"))
        val client = client(recorder)

        val page = client.getServerSongsPage("blue moon", 50, 50, "folder-7").getOrThrow()

        val request = requireNotNull(recorder.request)
        assertEquals("search3.view", request.url.encodedPath.substringAfterLast('/'))
        assertEquals("blue moon", request.url.queryParameter("query"))
        assertEquals("50", request.url.queryParameter("songCount"))
        assertEquals("50", request.url.queryParameter("songOffset"))
        assertEquals("0", request.url.queryParameter("albumCount"))
        assertEquals("0", request.url.queryParameter("artistCount"))
        assertEquals("folder-7", request.url.queryParameter("musicFolderId"))
        assertEquals("song-51", page.items.single().id)
    }

    @Test
    fun unfilteredAlbumPageUsesServerSortAndOffset() = runBlocking {
        val recorder = RecordingInterceptor(albumResponse("album-1"))
        val client = client(recorder)
        val page = client.getServerAlbumsPage("", 100, 50, ServerAlbumSort.ARTIST, "folder-2").getOrThrow()

        val request = requireNotNull(recorder.request)
        assertEquals("getAlbumList2.view", request.url.encodedPath.substringAfterLast('/'))
        assertEquals("alphabeticalByArtist", request.url.queryParameter("type"))
        assertEquals("50", request.url.queryParameter("size"))
        assertEquals("100", request.url.queryParameter("offset"))
        assertEquals("folder-2", request.url.queryParameter("musicFolderId"))
        assertEquals("album-1", page.items.single().id)
    }

    @Test
    fun textAlbumSearchUsesAlbumOffsetAndSuppressesOtherCategories() = runBlocking {
        val recorder = RecordingInterceptor(searchAlbumResponse("album-8"))
        val client = client(recorder)

        val page = client.getServerAlbumsPage("live set", 50, 50, ServerAlbumSort.NAME).getOrThrow()

        val request = requireNotNull(recorder.request)
        assertEquals("search3.view", request.url.encodedPath.substringAfterLast('/'))
        assertEquals("live set", request.url.queryParameter("query"))
        assertEquals("50", request.url.queryParameter("albumCount"))
        assertEquals("50", request.url.queryParameter("albumOffset"))
        assertEquals("0", request.url.queryParameter("songCount"))
        assertEquals("0", request.url.queryParameter("artistCount"))
        assertEquals("album-8", page.items.single().id)
    }

    @Test
    fun artistPageUsesArtistOffsetAndOnlyReportsMoreForAFullPage() = runBlocking {
        val recorder = RecordingInterceptor(artistResponse("artist-1"))
        val client = client(recorder)

        val fullPage = client.getServerArtistsPage("", 25, 1).getOrThrow()

        val fullRequest = requireNotNull(recorder.request)
        assertEquals("search3.view", fullRequest.url.encodedPath.substringAfterLast('/'))
        assertEquals("1", fullRequest.url.queryParameter("artistCount"))
        assertEquals("25", fullRequest.url.queryParameter("artistOffset"))
        assertEquals("0", fullRequest.url.queryParameter("songCount"))
        assertEquals("0", fullRequest.url.queryParameter("albumCount"))
        assertTrue(fullPage.hasMore)

        recorder.body = artistResponse("artist-2", "artist-3")
        val shortPage = client.getServerArtistsPage("", 26, 3).getOrThrow()
        assertFalse(shortPage.hasMore)
    }

    private fun client(recorder: RecordingInterceptor): NaviromSubsonicClient =
        NaviromSubsonicClient(OkHttpClient.Builder().addInterceptor(recorder).build()).apply {
            configure("https://music.example", "listener", "secret")
        }

    private class RecordingInterceptor(var body: String) : Interceptor {
        var request: Request? = null

        override fun intercept(chain: Interceptor.Chain): Response {
            request = chain.request()
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun songResponse(id: String) =
        """{"subsonic-response":{"status":"ok","searchResult3":{"song":[{"id":"$id","title":"A Track","artist":"An Artist"}]}}}"""

    private fun albumResponse(id: String) =
        """{"subsonic-response":{"status":"ok","albumList2":{"album":[{"id":"$id","name":"An Album","artist":"An Artist","songCount":1}]}}}"""

    private fun searchAlbumResponse(id: String) =
        """{"subsonic-response":{"status":"ok","searchResult3":{"album":[{"id":"$id","name":"Live Set","artist":"An Artist","songCount":3}]}}}"""

    private fun artistResponse(vararg ids: String): String =
        ids.joinToString(",") { """{"id":"$it","name":"Artist $it"}""" }
            .let { """{"subsonic-response":{"status":"ok","searchResult3":{"artist":[$it]}}}""" }
}
