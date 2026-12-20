package com.labix

import com.labix.navirom.data.api.NaviromSubsonicClient
import com.labix.navirom.data.api.PagedResult
import com.labix.navirom.data.api.ServerLibraryBrowser
import com.labix.navirom.data.api.ServerLibraryCategory
import com.labix.navirom.data.api.ServerLibraryPage
import com.labix.navirom.data.api.ServerLibraryPageLoader
import com.labix.navirom.data.model.NaviromTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ServerLibraryBrowserTest {
    @Test
    fun oneCharacterSearchDoesNotIssueARequest() = runBlocking {
        val recorder = PageRecorder()
        val browser = browser(recorder)

        browser.open(ServerLibraryCategory.SONGS, "a", emptyList())

        assertTrue(browser.state.value.songs.items.isEmpty())
        assertFalse(browser.state.value.songs.isLoading)
        assertFalse(browser.state.value.songs.hasMore)
        assertTrue(recorder.folderIds.isEmpty())
    }

    @Test
    fun selectedFoldersArePagedInSelectionOrderAndDuplicateIdsAreRemoved() = runBlocking {
        val recorder = PageRecorder()
        val browser = browser(recorder)

        browser.open(ServerLibraryCategory.SONGS, "", listOf("folder-b", "folder-a"))
        withTimeout(3_000) { browser.state.first { !it.songs.isLoading } }

        assertEquals(listOf("folder-b", "folder-a"), recorder.folderIds)
        assertEquals(listOf("same-song"), browser.state.value.songs.items.map { it.id })
        assertFalse(browser.state.value.songs.hasMore)
    }

    @Test
    fun loadingMoreAdvancesTheServerOffsetAndAppendsTheNextPage() = runBlocking {
        val recorder = PageRecorder().apply { useOffsetInSongId = true }
        val client = NaviromSubsonicClient(OkHttpClient.Builder().addInterceptor(recorder).build()).apply {
            configure("https://music.example", "listener", "secret")
        }
        val browser = ServerLibraryBrowser(client, CoroutineScope(Dispatchers.Unconfined), pageSize = 1)

        browser.open(ServerLibraryCategory.SONGS, "", listOf("folder-a"))
        withTimeout(3_000) { browser.state.first { !it.songs.isLoading } }
        delay(30)
        browser.loadMore()
        withTimeout(3_000) { browser.state.first { !it.songs.isLoadingMore && it.songs.items.size == 2 } }

        assertEquals(listOf("0", "1"), recorder.offsets)
        assertEquals(listOf("song-0", "song-1"), browser.state.value.songs.items.map { it.id })
        assertTrue(browser.state.value.songs.hasMore)
    }

    @Test
    fun slowSupersededQueryCannotReplaceNewerResults() = runBlocking {
        val recorder = PageRecorder().apply { slowQuery = "old" }
        val browser = browser(recorder)

        browser.open(ServerLibraryCategory.SONGS, "old", emptyList())
        delay(320)
        browser.open(ServerLibraryCategory.SONGS, "new", emptyList())
        withTimeout(3_000) { browser.state.first { it.query == "new" && it.songs.items.isNotEmpty() && !it.songs.isLoading } }
        delay(350)

        assertEquals("new", browser.state.value.query)
        assertEquals(listOf("new-result"), browser.state.value.songs.items.map { it.id })
    }

    @Test
    fun failedAppendKeepsLoadedItemsAndRetryLoadsTheSameCursor() = runBlocking {
        val offsets = mutableListOf<Int>()
        var failAppend = false
        val loader = ServerLibraryPageLoader { _, _, offset, _, _, _ ->
            offsets += offset
            if (failAppend && offset > 0) Result.failure(IOException("offline"))
            else Result.success(ServerLibraryPage.Songs(PagedResult(listOf(NaviromTrack("song-$offset", "Track")), hasMore = true)))
        }
        val browser = ServerLibraryBrowser(loader, CoroutineScope(Dispatchers.Unconfined), pageSize = 1)
        browser.open(ServerLibraryCategory.SONGS, "", listOf("folder-a"))
        withTimeout(3_000) { browser.state.first { !it.songs.isLoading } }
        delay(30)

        failAppend = true
        browser.loadMore()
        withTimeout(3_000) { browser.state.first { it.songs.error != null && !it.songs.isLoadingMore } }
        assertEquals(listOf("song-0"), browser.state.value.songs.items.map { it.id })

        delay(30)
        failAppend = false
        browser.retry()
        withTimeout(3_000) { browser.state.first { it.songs.items.size == 2 && !it.songs.isLoadingMore } }
        assertEquals(listOf("song-0", "song-1"), browser.state.value.songs.items.map { it.id })
        assertEquals(listOf(0, 1, 1), offsets)
    }

    private fun browser(recorder: PageRecorder, pageSize: Int = 50): ServerLibraryBrowser {
        val client = NaviromSubsonicClient(OkHttpClient.Builder().addInterceptor(recorder).build()).apply {
            configure("https://music.example", "listener", "secret")
        }
        return ServerLibraryBrowser(client, CoroutineScope(Dispatchers.Unconfined), pageSize)
    }

    private class PageRecorder : Interceptor {
        val folderIds = mutableListOf<String?>()
        val offsets = mutableListOf<String?>()
        var useOffsetInSongId = false
        var slowQuery: String? = null
        var call = 0

        override fun intercept(chain: Interceptor.Chain): Response {
            folderIds += chain.request().url.queryParameter("musicFolderId")
            val offset = chain.request().url.queryParameter("songOffset")
            offsets += offset
            call++
            val query = chain.request().url.queryParameter("query").orEmpty()
            if (query == slowQuery) runCatching { Thread.sleep(600) }
            val id = when {
                query.isNotBlank() -> "$query-result"
                useOffsetInSongId -> "song-${offset ?: "0"}"
                else -> "same-song"
            }
            val body = """{"subsonic-response":{"status":"ok","searchResult3":{"song":[{"id":"$id","title":"Shared Track","artist":"An Artist"}]}}}"""
            return Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }
}
