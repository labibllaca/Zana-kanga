package com.labix.navirom.data.api

import com.labix.navirom.data.model.NaviromAlbum
import com.labix.navirom.data.model.NaviromArtist
import com.labix.navirom.data.model.NaviromTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ServerLibraryCategory { SONGS, ALBUMS, ARTISTS }

sealed interface ServerLibraryPage {
    val items: List<*>
    val hasMore: Boolean

    data class Songs(val page: PagedResult<NaviromTrack>) : ServerLibraryPage {
        override val items: List<NaviromTrack> get() = page.items
        override val hasMore: Boolean get() = page.hasMore
    }

    data class Albums(val page: PagedResult<NaviromAlbum>) : ServerLibraryPage {
        override val items: List<NaviromAlbum> get() = page.items
        override val hasMore: Boolean get() = page.hasMore
    }

    data class Artists(val page: PagedResult<NaviromArtist>) : ServerLibraryPage {
        override val items: List<NaviromArtist> get() = page.items
        override val hasMore: Boolean get() = page.hasMore
    }
}

fun interface ServerLibraryPageLoader {
    suspend fun load(
        category: ServerLibraryCategory,
        query: String,
        offset: Int,
        size: Int,
        albumSort: ServerAlbumSort,
        musicFolderId: String?
    ): Result<ServerLibraryPage>
}

data class PagedListState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = true
)

data class ServerLibraryBrowseState(
    val category: ServerLibraryCategory = ServerLibraryCategory.SONGS,
    val query: String = "",
    val albumSort: ServerAlbumSort = ServerAlbumSort.NAME,
    val songs: PagedListState<NaviromTrack> = PagedListState(),
    val albums: PagedListState<NaviromAlbum> = PagedListState(),
    val artists: PagedListState<NaviromArtist> = PagedListState()
)

class ServerLibraryBrowser private constructor(
    private val pageLoader: ServerLibraryPageLoader,
    private val scope: CoroutineScope,
    private val pageSize: Int,
    @Suppress("UNUSED_PARAMETER") marker: Unit
) {
    constructor(client: NaviromSubsonicClient, scope: CoroutineScope, pageSize: Int = 50) : this(
        ServerLibraryPageLoader { category, query, offset, size, sort, folder ->
            when (category) {
                ServerLibraryCategory.SONGS -> client.getServerSongsPage(query, offset, size, folder).map(ServerLibraryPage::Songs)
                ServerLibraryCategory.ALBUMS -> client.getServerAlbumsPage(query, offset, size, sort, folder).map(ServerLibraryPage::Albums)
                ServerLibraryCategory.ARTISTS -> client.getServerArtistsPage(query, offset, size, folder).map(ServerLibraryPage::Artists)
            }
        },
        scope,
        pageSize,
        Unit
    )

    constructor(pageLoader: ServerLibraryPageLoader, scope: CoroutineScope, pageSize: Int = 50) : this(pageLoader, scope, pageSize, Unit)
    private val _state = MutableStateFlow(ServerLibraryBrowseState())
    val state: StateFlow<ServerLibraryBrowseState> = _state.asStateFlow()
    private var requestJob: Job? = null
    private var generation = 0L
    private var folderIds: List<String> = emptyList()
    private val offsets = mutableMapOf<String, Int>()
    private val exhausted = mutableSetOf<String>()
    private val seen = mutableSetOf<String>()

    fun open(
        category: ServerLibraryCategory,
        query: String,
        selectedFolderIds: List<String>,
        albumSort: ServerAlbumSort = ServerAlbumSort.NAME
    ) {
        val normalizedQuery = query.trim()
        if (_state.value.category == category && _state.value.query == normalizedQuery && _state.value.albumSort == albumSort && folderIds == selectedFolderIds) return
        requestJob?.cancel()
        generation++
        folderIds = selectedFolderIds.toList()
        offsets.clear()
        exhausted.clear()
        seen.clear()
        _state.value = ServerLibraryBrowseState(category = category, query = normalizedQuery, albumSort = albumSort)
        setFlags(isLoading = true)
        if (normalizedQuery.isNotEmpty() && normalizedQuery.length < 2) {
            setFlags(isLoading = false, hasMore = false)
            return
        }
        val ticket = generation
        requestJob = scope.launch {
            if (normalizedQuery.isNotEmpty()) delay(250)
            loadPage(ticket, append = false)
        }
    }

    fun loadMore() {
        if (requestJob?.isActive == true || !_state.value.currentList().hasMore) return
        val ticket = generation
        requestJob = scope.launch { loadPage(ticket, append = true) }
    }

    fun clear(selectedFolderIds: List<String>) {
        requestJob?.cancel()
        generation++
        folderIds = selectedFolderIds.toList()
        offsets.clear()
        exhausted.clear()
        seen.clear()
        _state.value = ServerLibraryBrowseState()
    }

    fun retry() {
        val current = _state.value
        if (current.currentList().items.isEmpty()) open(current.category, current.query, folderIds, current.albumSort)
        else loadMore()
    }

    private suspend fun loadPage(ticket: Long, append: Boolean) {
        val category = _state.value.category
        val query = _state.value.query
        setFlags(isLoading = !append, isLoadingMore = append, error = null)
        val folders = folderIds.ifEmpty { listOf(ALL_FOLDERS) }
        var error: String? = null
        for (folder in folders) {
            if (ticket != generation) return
            if (folder in exhausted) continue
            val offset = offsets[folder] ?: 0
            val result = pageLoader.load(
                category,
                query,
                offset,
                pageSize,
                _state.value.albumSort,
                folder.takeUnless { it == ALL_FOLDERS }
            )
            if (ticket != generation) return
            if (result.isFailure) {
                error = result.exceptionOrNull()?.message ?: "Unable to load server library"
                break
            }
            val page = result.getOrThrow()
            offsets[folder] = offset + page.items.size
            if (!page.hasMore) exhausted.add(folder)
            appendItems(page.items, exhausted.size < folders.size)
        }
        if (ticket == generation) {
            setFlags(isLoading = false, isLoadingMore = false, error = error)
        }
    }

    private fun ServerLibraryBrowseState.currentList() = when (category) {
        ServerLibraryCategory.SONGS -> songs
        ServerLibraryCategory.ALBUMS -> albums
        ServerLibraryCategory.ARTISTS -> artists
    }

    private fun setFlags(
        isLoading: Boolean? = null,
        isLoadingMore: Boolean? = null,
        error: String? = null,
        hasMore: Boolean? = null
    ) {
        _state.update { state ->
            fun <T> PagedListState<T>.flags() = copy(
                isLoading = isLoading ?: this.isLoading,
                isLoadingMore = isLoadingMore ?: this.isLoadingMore,
                error = error,
                hasMore = hasMore ?: this.hasMore
            )
            when (state.category) {
                ServerLibraryCategory.SONGS -> state.copy(songs = state.songs.flags())
                ServerLibraryCategory.ALBUMS -> state.copy(albums = state.albums.flags())
                ServerLibraryCategory.ARTISTS -> state.copy(artists = state.artists.flags())
            }
        }
    }

    private fun appendItems(items: List<*>, hasMore: Boolean) {
        val unique = items.filter { item -> item != null && seen.add(itemId(item)) }
        _state.update { state ->
            @Suppress("UNCHECKED_CAST")
            when (state.category) {
                ServerLibraryCategory.SONGS -> state.copy(songs = state.songs.copy(items = state.songs.items + (unique as List<NaviromTrack>), hasMore = hasMore))
                ServerLibraryCategory.ALBUMS -> state.copy(albums = state.albums.copy(items = state.albums.items + (unique as List<NaviromAlbum>), hasMore = hasMore))
                ServerLibraryCategory.ARTISTS -> state.copy(artists = state.artists.copy(items = state.artists.items + (unique as List<NaviromArtist>), hasMore = hasMore))
            }
        }
    }

    private fun itemId(item: Any): String = when (item) {
        is NaviromTrack -> item.id
        is NaviromAlbum -> item.id
        is NaviromArtist -> item.id
        else -> error("Unsupported server library item")
    }

    companion object { private const val ALL_FOLDERS = "__ALL_FOLDERS__" }
}
